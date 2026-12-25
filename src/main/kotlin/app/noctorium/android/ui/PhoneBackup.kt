package app.noctorium.android.ui

import app.noctorium.language.t
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.noctorium.account.Person
import app.noctorium.core.AppState
import app.noctorium.settings.SettingsState
import app.noctorium.settings.SettingsWords
import coil.compose.AsyncImage
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.LocalDate

/** Settings › Backup and sync: the same settings on every device. */
@Composable
internal fun SettingsSyncCard(settings: SettingsState, state: AppState) {
    val account by state.account.collectAsStateWithLifecycle()
    val sync by state.settingsSyncState.collectAsStateWithLifecycle()
    SettingsCardShell(anchor = SettingIds.SETTINGS_SYNC) {
        CardHeading(Glyph.CLOUD.image, SettingsWords.SYNC)
        Spacer(Modifier.height(6.dp))
        Toggle(
            SettingsWords.SYNC_SWITCH, if (account.signedIn) SettingsWords.SYNC_ABOUT else SettingsWords.SYNC_SIGNED_OUT,
            settings.preferences.settingsSync, enabled = account.signedIn && !sync.busy, onChange = state::setSettingsSync,
        )
        sync.problem?.let { Text(it, color = MaterialTheme.colorScheme.error, fontSize = 12.sp) }
        if (settings.preferences.settingsSync) SkinnedTextButton(state::deleteSyncedSettings, enabled = !sync.busy) { Text(SettingsWords.SYNC_DELETE) }
    }
}

/** Settings › Backup and sync: this phone's settings in a file, through the system's own file picker. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun BackupCard(state: AppState) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val undo by state.canUndoRestore.collectAsStateWithLifecycle()
    var said by remember { mutableStateOf<String?>(null) }
    var restoring by remember { mutableStateOf<String?>(null) }
    val save = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        if (uri != null) scope.launch {
            val done = withContext(Dispatchers.IO) { runCatching { context.contentResolver.openOutputStream(uri)!!.use { it.write(state.settingsBackup().encodeToByteArray()) } }.isSuccess }
            said = if (done) t("Your settings are saved.") else t("It could not be saved there.")
        }
    }
    // Any file: a file manager often does not know a .json for what it is.
    val open = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) scope.launch {
            val text = withContext(Dispatchers.IO) { runCatching { context.contentResolver.openInputStream(uri)?.use { it.readNBytesCompat(1_000_000) }?.decodeToString() }.getOrNull() }
            val changes = text?.let(state::settingsBackupChanges)
            said = if (changes == null) SettingsWords.NOT_A_BACKUP else if (changes.isEmpty()) SettingsWords.NOTHING_TO_CHANGE else null
            restoring = text.takeIf { !changes.isNullOrEmpty() }
        }
    }
    SettingsCardShell(anchor = SettingIds.BACKUP) {
        CardHeading(Glyph.SAVE.image, SettingsWords.BACKUP)
        Spacer(Modifier.height(6.dp))
        Text(SettingsWords.BACKUP_ABOUT, color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 12.sp, lineHeight = 16.sp)
        Spacer(Modifier.height(10.dp))
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            SkinnedButton({ save.launch(t("Noctorium settings {0}.json", LocalDate.now())) }) { Text(SettingsWords.BACKUP_SAVE) }
            SkinnedTextButton({ open.launch(arrayOf("*/*")) }) { Text(SettingsWords.BACKUP_RESTORE) }
            if (undo) SkinnedTextButton({ state.undoRestore(); said = null }) { Text(SettingsWords.BACKUP_UNDO) }
        }
        said?.let { Text(it, color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 12.sp) }
    }
    restoring?.let { backup ->
        val changes = remember(backup) { state.settingsBackupChanges(backup).orEmpty() }
        SkinnedAlertDialog(
            onDismissRequest = { restoring = null },
            title = SettingsWords.RESTORE_TITLE,
            text = { Text(SettingsWords.whatChanges(changes)) },
            confirmButton = { SkinnedTextButton({ state.restoreSettings(backup); restoring = null }) { Text(t("Restore")) } },
            dismissButton = { SkinnedTextButton({ restoring = null }) { Text(t("Cancel")) } },
        )
    }
}

/** What settings sync has to ask: whether to have it, once after signing in, and whose settings to keep. */
@Composable
internal fun SettingsSyncDialogs(state: AppState) {
    val sync by state.settingsSyncState.collectAsStateWithLifecycle()
    if (sync.offer) {
        SkinnedAlertDialog(
            onDismissRequest = state::declineSettingsSync,
            title = SettingsWords.OFFER_TITLE,
            text = { Text(SettingsWords.OFFER) },
            confirmButton = { SkinnedTextButton({ state.setSettingsSync(true) }) { Text(SettingsWords.OFFER_YES) } },
            dismissButton = { SkinnedTextButton(state::declineSettingsSync) { Text(t("Not now")) } },
        )
    } else if (sync.choose) {
        SkinnedAlertDialog(
            onDismissRequest = { state.setSettingsSync(false) },
            title = SettingsWords.CHOOSE_TITLE,
            text = { Text(sync.problem ?: SettingsWords.CHOOSE) },
            confirmButton = { SkinnedTextButton({ state.chooseSettings(theAccounts = true) }, enabled = !sync.busy) { Text(SettingsWords.CHOOSE_ACCOUNT) } },
            dismissButton = { SkinnedTextButton({ state.chooseSettings(theAccounts = false) }, enabled = !sync.busy) { Text(SettingsWords.CHOOSE_THIS) } },
        )
    }
}

/** Home's Friends row: who shows what they play and is playing now, to play it too or to join them. */
@Composable
internal fun FriendsRow(friends: List<Person>, state: AppState) {
    Column(Modifier.padding(top = 14.dp)) {
        ShelfHeading(t("Friends"), t("What they are playing now"))
        Spacer(Modifier.height(10.dp))
        LazyRow(contentPadding = PaddingValues(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            items(friends, key = Person::username) { FriendCard(it, state) }
        }
    }
}

@Composable
private fun FriendCard(person: Person, state: AppState) {
    val track = person.nowPlaying ?: return
    Surface(color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = .5f), shape = RoundedCornerShape(14.dp)) {
        Column(Modifier.width(260.dp).padding(start = 12.dp, end = 12.dp, top = 12.dp, bottom = 2.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                val circle = Modifier.size(42.dp).clip(CircleShape)
                if (person.avatarUrl != null) AsyncImage(person.avatarUrl, null, circle, contentScale = ContentScale.Crop)
                else Box(circle.background(MaterialTheme.colorScheme.primaryContainer), contentAlignment = Alignment.Center) { Text(person.name.take(1).uppercase(), fontWeight = FontWeight.Bold) }
                Spacer(Modifier.width(10.dp))
                Column(Modifier.weight(1f)) {
                    Text(person.name, color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(track.title, fontWeight = FontWeight.SemiBold, fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    if (track.artist.isNotBlank()) Text(track.artist, color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
            Row {
                SkinnedTextButton({ state.playWhatTheyPlay(track) }) { Text(t("Play it too"), fontSize = 12.sp) }
                person.room?.let { room -> SkinnedTextButton({ state.joinRoom(room) }) { Text(t("Listen together"), fontSize = 12.sp) } }
            }
        }
    }
}
