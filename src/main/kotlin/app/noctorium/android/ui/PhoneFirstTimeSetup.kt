package app.noctorium.android.ui

import app.noctorium.language.t
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.noctorium.core.AppState
import app.noctorium.core.LinkAction
import app.noctorium.core.LinkStatus
import app.noctorium.core.SearchMode
import app.noctorium.domain.Playlist
import app.noctorium.domain.ProviderType
import app.noctorium.radio.Mood
import app.noctorium.settings.SetupStep
import app.noctorium.settings.SoundPreset
import coil.compose.AsyncImage
import kotlinx.coroutines.delay

/**
 * The first-time setup on the phone, in place of everything else until it is finished or skipped. The steps and what
 * they say are the core's ([SetupStep]), as on every Noctorium, and where it was left is kept there too, so closing the
 * app halfway comes back to the same step. "Sign in" on the accounts step opens the phone's own sign-in for that
 * service and the setup carries on after it. Back goes back a step, and from the first step skips nothing: it closes
 * the app as Back always does there.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun PhoneFirstTimeSetup(state: AppState, signIn: (ProviderType) -> Unit) {
    val settings = state.settings.collectAsStateWithLifecycle().value
    val preferences = settings.preferences
    val ui by state.ui.collectAsStateWithLifecycle()
    val step = preferences.setupStep
    val quick = preferences.setupQuick
    val scheme = MaterialTheme.colorScheme
    val go = { to: SetupStep -> state.setSetupStep(to, quick) }
    BackHandler(enabled = step.previous(quick) != null) { step.previous(quick)?.let(go) }

    Surface(Modifier.fillMaxSize(), color = scheme.background) {
        Column(Modifier.fillMaxSize().safeDrawingPadding().padding(horizontal = 24.dp, vertical = 16.dp)) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Row(Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    val path = SetupStep.path(quick)
                    path.forEach { s ->
                        Box(
                            Modifier.size(if (s == step) 20.dp else 7.dp, 7.dp).clip(CircleShape)
                                .background(if (path.indexOf(s) <= path.indexOf(step)) scheme.primary else scheme.onSurface.copy(alpha = .18f)),
                        )
                    }
                }
                if (step != SetupStep.DONE) TextButton(state::finishSetup) { Text(t("Skip setup")) }
            }
            Column(
                Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()).padding(top = 28.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text(SetupStep.progress(step, quick).uppercase(), color = scheme.primary, fontSize = 11.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.4.sp)
                Spacer(Modifier.height(8.dp))
                Text(step.title, fontSize = 28.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center, lineHeight = 34.sp)
                Spacer(Modifier.height(10.dp))
                Text(step.about, color = scheme.onSurfaceVariant, fontSize = 14.sp, textAlign = TextAlign.Center, lineHeight = 20.sp)
                Spacer(Modifier.height(24.dp))
                when (step) {
                    SetupStep.WELCOME -> Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Button({ state.setSetupStep(SetupStep.QUICK[1], quick = true) }, Modifier.fillMaxWidth()) { Text(t("Quick start — about a minute")) }
                        OutlinedButton({ state.setSetupStep(SetupStep.entries[1], quick = false) }, Modifier.fillMaxWidth()) { Text(t("Set it up my way")) }
                    }
                    SetupStep.RESTORE -> NoctoriumAccountCard(state)
                    SetupStep.LOOK -> {
                        FlowRow(
                            Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.CenterHorizontally),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            SetupStep.themes.forEach { theme ->
                                val colours = theme.colours ?: return@forEach
                                val chosen = preferences.theme == theme
                                Column(
                                    Modifier.width(140.dp).clip(RoundedCornerShape(14.dp))
                                        .border(BorderStroke(if (chosen) 2.dp else 1.dp, if (chosen) scheme.primary else scheme.onSurface.copy(alpha = .14f)), RoundedCornerShape(14.dp))
                                        .clickable { state.setTheme(theme) }
                                        .padding(10.dp),
                                ) {
                                    Row(Modifier.fillMaxWidth().height(40.dp).clip(RoundedCornerShape(9.dp))) {
                                        Box(Modifier.weight(1f).fillMaxSize().background(Color(colours.background)))
                                        Box(Modifier.weight(1f).fillMaxSize().background(Color(colours.card)))
                                        Box(Modifier.weight(1f).fillMaxSize().background(Color(colours.accent)))
                                    }
                                    Spacer(Modifier.height(6.dp))
                                    Text(theme.displayName, fontSize = 13.sp, fontWeight = if (chosen) FontWeight.Bold else FontWeight.Normal)
                                }
                            }
                        }
                        Spacer(Modifier.height(16.dp))
                        LookCodeField(state)
                    }
                    SetupStep.TASTE -> TastePicker(state)
                    SetupStep.BRING -> BringYourMusic(state, settings, signIn)
                    SetupStep.SOUND -> Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        val chosen = SoundPreset.of(preferences)
                        SoundPreset.entries.forEach { preset ->
                            ChoiceRadioRow(preset.title, preset.about, selected = chosen == preset, enabled = true) { state.applySoundPreset(preset) }
                        }
                        SwitchRow(t("Autoplay"), t("Songs like the last one, when the queue runs out"), preferences.autoplay, state::setAutoplay)
                    }
                    SetupStep.SEARCH -> Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        SetupStep.searchModes.forEach { mode ->
                            SkinnedFilterChip(
                                selected = ui.searchMode == mode,
                                onClick = { state.setSearchMode(mode) },
                                label = { Text(if (mode == SearchMode.HYBRID) t("Every service at once") else mode.displayName, fontSize = 14.sp) },
                            )
                        }
                    }
                    SetupStep.DONE -> Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        val taste = preferences.taste
                        if (!taste.isEmpty) {
                            Text(
                                t("Your mix is made from {0}.", (taste.artists.take(3) + taste.moods.map { it.label.lowercase() }).joinToString(", ")),
                                color = scheme.onSurfaceVariant, fontSize = 13.sp, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth(),
                            )
                        }
                        SwitchRow(
                            t("Discover weekly"),
                            t("A playlist of songs you haven't heard, new every Monday"),
                            preferences.discoverWeekly,
                            state::setDiscoverWeekly,
                        )
                    }
                }
            }
            Row(Modifier.fillMaxWidth().padding(top = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                step.previous(quick)?.let { back -> TextButton({ go(back) }) { Text(t("Back")) } }
                Spacer(Modifier.weight(1f))
                val next = step.next(quick)
                when {
                    step == SetupStep.WELCOME -> Unit
                    next == null -> Button(state::startFirstMix) { Text(if (preferences.taste.isEmpty) t("Start listening") else t("Play my first mix")) }
                    else -> Button({ go(next) }) { Text(t("Next")) }
                }
            }
        }
    }
}

@Composable
private fun SwitchRow(title: String, about: String, on: Boolean, change: (Boolean) -> Unit) {
    val scheme = MaterialTheme.colorScheme
    Surface(shape = RoundedCornerShape(14.dp), color = scheme.surfaceVariant.copy(alpha = .5f)) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(title, fontWeight = FontWeight.SemiBold)
                Text(about, color = scheme.onSurfaceVariant, fontSize = 12.sp)
            }
            Switch(on, change)
        }
    }
}

/** A look somebody shared (a NOCT1 code), worn at once. */
@Composable
private fun LookCodeField(state: AppState) {
    var code by rememberSaveable { mutableStateOf("") }
    var said by remember { mutableStateOf<String?>(null) }
    OutlinedTextField(code, { code = it; said = null }, Modifier.fillMaxWidth(), label = { Text(t("Or paste a look code")) }, singleLine = true)
    if (code.isNotBlank()) {
        TextButton({ said = if (state.takeThemeCode(code.trim()) != null) t("Wearing it.") else t("That isn't a look code.") }) { Text(t("Wear it")) }
    }
    said?.let { Text(it, color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 12.sp) }
}

/** Moods to tap, and artists found by name and tapped: the [app.noctorium.settings.Taste] the first mix and Home are made from. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun TastePicker(state: AppState) {
    val taste = state.settings.collectAsStateWithLifecycle().value.preferences.taste
    val scheme = MaterialTheme.colorScheme
    FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Mood.entries.forEach { mood ->
            SkinnedFilterChip(selected = mood in taste.moods, onClick = { state.toggleTasteMood(mood) }, label = { Text(mood.label) })
        }
    }
    Spacer(Modifier.height(18.dp))
    var query by rememberSaveable { mutableStateOf("") }
    var found by remember { mutableStateOf<List<Playlist>>(emptyList()) }
    LaunchedEffect(query) {
        if (query.isBlank()) { found = emptyList(); return@LaunchedEffect }
        delay(350)
        // Each service answers with its own page for the same artist: one name, one circle.
        found = runCatching { state.searchArtistsQuietly(query) }.getOrDefault(emptyList()).distinctBy { it.title.trim().lowercase() }.take(9)
    }
    OutlinedTextField(query, { query = it }, Modifier.fillMaxWidth(), label = { Text(t("Search for an artist")) }, singleLine = true)
    Spacer(Modifier.height(12.dp))
    val shown = found.map { it.title to it.artworkUrl } + taste.artists.filterNot { name -> found.any { it.title.equals(name, ignoreCase = true) } }.map { it to null }
    FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.CenterHorizontally), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        shown.forEach { (name, picture) ->
            val chosen = taste.artists.any { it.equals(name, ignoreCase = true) }
            Column(Modifier.width(92.dp).clickable { state.toggleTasteArtist(name) }, horizontalAlignment = Alignment.CenterHorizontally) {
                Box(
                    Modifier.size(76.dp).clip(CircleShape).background(scheme.surfaceVariant)
                        .border(BorderStroke(if (chosen) 3.dp else 0.dp, if (chosen) scheme.primary else Color.Transparent), CircleShape),
                    contentAlignment = Alignment.Center,
                ) {
                    if (picture != null) AsyncImage(picture, name, Modifier.fillMaxSize().clip(CircleShape), contentScale = ContentScale.Crop)
                    else Text(name.take(1).uppercase(), fontSize = 28.sp, fontWeight = FontWeight.Bold)
                }
                Spacer(Modifier.height(4.dp))
                Text(name, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, fontWeight = if (chosen) FontWeight.Bold else FontWeight.Normal)
            }
        }
    }
    if (taste.artists.isNotEmpty()) {
        Spacer(Modifier.height(10.dp))
        val left = SetupStep.ARTISTS_WANTED - taste.artists.size
        Text(if (left > 0) t("{0} chosen — {1} more makes a better mix", taste.artists.size, left) else t("{0} chosen", taste.artists.size), color = scheme.primary, fontSize = 12.sp)
    }
}

/** Playlists from elsewhere: the Spotify data download, a playlist link, and the two services' own sign-ins. */
@Composable
private fun BringYourMusic(state: AppState, settings: app.noctorium.settings.SettingsState, signIn: (ProviderType) -> Unit) {
    val scheme = MaterialTheme.colorScheme
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        var link by rememberSaveable { mutableStateOf("") }
        val opened by state.linkState.collectAsStateWithLifecycle()
        OutlinedTextField(link, { link = it }, Modifier.fillMaxWidth(), label = { Text(t("A playlist link: YouTube, Spotify, SoundCloud…")) }, singleLine = true)
        Row(verticalAlignment = Alignment.CenterVertically) {
            Button({ state.openLink(link, LinkAction.KEEP); link = "" }, enabled = link.isNotBlank() && opened.status != LinkStatus.OPENING) { Text(t("Bring it in")) }
            Spacer(Modifier.width(10.dp))
            if (opened.action == LinkAction.KEEP) {
                when (opened.status) {
                    LinkStatus.OPENING -> Text(t("Reading the playlist…"), fontSize = 12.sp, color = scheme.onSurfaceVariant)
                    LinkStatus.DONE, LinkStatus.FAILED -> opened.message?.let { Text(it, fontSize = 12.sp, color = if (opened.status == LinkStatus.FAILED) scheme.error else scheme.primary) }
                    LinkStatus.IDLE -> Unit
                }
            }
        }
        SpotifyImportCard(settings, state)
        listOf(ProviderType.YOUTUBE_MUSIC, ProviderType.SOUNDCLOUD).forEach { service ->
            OutlinedButton({ signIn(service) }, Modifier.fillMaxWidth()) { Text(t("Sign in to {0}", service.displayName)) }
        }
        Text(t("Spotify, Deezer and the rest are in Settings."), color = scheme.onSurfaceVariant, fontSize = 12.sp, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
    }
}
