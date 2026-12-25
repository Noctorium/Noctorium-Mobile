package app.noctorium.android.ui

import app.noctorium.language.t
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.noctorium.core.AppState
import app.noctorium.settings.SettingsState

/**
 * Updating, on the phone.
 *
 * Noctorium is sideloaded, so nothing else is going to update it. The APK is fetched, checked against the
 * checksum the release published, and handed to Android's own package installer, which shows its own
 * screen and asks again. Nothing is replaced without that second answer.
 */
@Composable
internal fun UpdateCard(settings: SettingsState, state: AppState) {
    val updates by state.updates.collectAsStateWithLifecycle()
    val available = updates.available
    val file = available?.file

    SettingsCardShell {
        CardHeading(Glyph.SYSTEM_UPDATE_ALT.image, t("Updates"))
        Text(
            when {
                // The same version offered again: this is another device's build, and this brings the device's own.
                available != null && available.version.toString() == updates.currentVersion ->
                    t("{0} is the Noctorium made for this device. Installing it keeps everything you have.", available.file?.name ?: t("Another build"))
                available != null -> t("Noctorium {0} is out. You have {1}.", available.version, updates.currentVersion)
                updates.currentVersion.isBlank() -> t("This build does not say which version it is.")
                else -> t("You have {0}, which is the newest.", updates.currentVersion)
            },
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            fontSize = 11.sp,
        )

        if (available != null && file != null && available.sha256 != null) {
            Spacer(Modifier.height(4.dp))
            Text(
                "${file.name} · ${megabytes(file.bytes)}",
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                fontSize = 11.sp,
            )
        }

        updates.downloading?.let { fraction ->
            Spacer(Modifier.height(10.dp))
            LinearProgressIndicator({ fraction }, Modifier.fillMaxWidth())
            Text(
                t("Downloading… {0}%", (fraction * 100).toInt()),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                fontSize = 11.sp,
            )
        }

        Spacer(Modifier.height(8.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
            if (available != null && file != null && available.sha256 != null) {
                SkinnedButton({ state.installUpdate() }, enabled = !updates.busy) {
                    Text(if (updates.downloading != null) t("Downloading…") else t("Update"), fontSize = 13.sp)
                }
            }
            if (available != null) {
                SkinnedTextButton({ state.openReleasePage() }) { Text(t("What's new"), fontSize = 13.sp) }
            }
            SkinnedTextButton({ state.checkForUpdates() }, enabled = !updates.busy) {
                Text(if (updates.checking) t("Checking…") else t("Check now"), fontSize = 13.sp)
            }
        }

        updates.message?.let {
            Text(it, color = MaterialTheme.colorScheme.primary, fontSize = 11.sp)
        }

        SettingAnchor(SettingIds.CHECK_UPDATES) { Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(t("Look for updates automatically"), fontSize = 13.sp)
                Text(
                    t("When you open Noctorium, and every six hours. Nothing downloads without asking."),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    fontSize = 11.sp,
                )
            }
            SkinnedSwitch(settings.preferences.updates.checkOnLaunch, state::setUpdateCheckOnLaunch)
        } }

        if (available != null) {
            Text(
                t("Android will ask before it installs anything, and the first time it will ask you to allow Noctorium to install apps at all."),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                fontSize = 11.sp,
            )
        }
    }
}

private fun megabytes(bytes: Long): String =
    if (bytes <= 0) t("size unknown") else "%.0f MB".format(bytes / 1_048_576.0)

/**
 * The one time updating interrupts: the launch check found something and nobody has been told.
 *
 * Until now the answer only ever appeared on the settings screen, which means it only reached people who
 * already suspected there was something to find. On a sideloaded phone app, where nothing else is going
 * to do the updating, that is a release sitting unnoticed indefinitely.
 *
 * A question with two answers and no third state. Nothing counts down, nothing installs if the dialog is
 * ignored, and tapping away is the same as saying no. No is remembered, so this asks once per version
 * rather than once per launch -- and the settings card still has all of it for anybody who shuts this
 * and then changes their mind.
 */
@Composable
internal fun UpdatePrompt(state: AppState) {
    val updates by state.updates.collectAsStateWithLifecycle()
    val offer = updates.prompt ?: return
    // Whether Noctorium can do it, or can only point at the page: a release with no file for this phone,
    // or none that published a checksum, is one it will not fetch and run unseen.
    val itself = updates.canInstall && offer.file != null && offer.sha256 != null
    SkinnedAlertDialog(
        onDismissRequest = state::dismissUpdate,
        // Opaque even under glass. A pane of glass in the middle of the page is the effect; a modal you
        // can read the track list through is a modal competing with what it is covering.
        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 1f),
        icon = { Icon(Glyph.SYSTEM_UPDATE_ALT.image, null) },
        title = t("Noctorium {0} is out", offer.version),
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    if (updates.currentVersion.isBlank()) {
                        t("Do you want to update?")
                    } else {
                        t("You have {0}. Do you want to update?", updates.currentVersion)
                    },
                    fontSize = 14.sp,
                )
                Text(
                    if (itself) {
                        t("Noctorium downloads it{0} and hands it to Android's installer, which asks again before anything is replaced.", (offer.file?.bytes?.takeIf { it > 0 }?.let { " (${megabytes(it)})" } ?: ""))
                    } else {
                        t("There is no file here this phone can install, so this opens the release page.")
                    },
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    fontSize = 12.sp,
                )
            }
        },
        confirmButton = {
            SkinnedButton(state::acceptUpdate) { Text(if (itself) t("Update") else t("Open the release page")) }
        },
        dismissButton = { SkinnedTextButton(state::dismissUpdate) { Text(t("Not now")) } },
    )
}
