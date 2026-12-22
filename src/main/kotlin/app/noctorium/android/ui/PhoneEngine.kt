package app.noctorium.android.ui

import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.noctorium.core.AppState
import app.noctorium.playback.SongCache
import app.noctorium.settings.SettingsState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Which engine finds songs, the original (NewPipe) or Noctorium's own: the Engine and song cache page. */
@Composable
internal fun EngineChoiceCard(settings: SettingsState, state: AppState) {
    val noctorium = settings.preferences.noctoriumEngine
    SettingsCardShell {
        CardHeading(Glyph.BOLT.image, "Engine")
        Spacer(Modifier.height(10.dp))
        SettingAnchor(SettingIds.NOCTORIUM_ENGINE) {
            OptionRow("Find songs with") {
                SkinnedFilterChip(selected = !noctorium, onClick = { state.setNoctoriumEngine(false) }, label = { Text("Original engine", fontSize = 11.sp) })
                SkinnedFilterChip(selected = noctorium, onClick = { state.setNoctoriumEngine(true) }, label = { Text("Noctorium engine", fontSize = 11.sp) })
            }
            Text(
                "The original is NewPipe, as Noctorium has always used, and the default. The Noctorium engine is its own: it finds " +
                    "YouTube and SoundCloud songs and their audio faster, and what it cannot find, the original still does.",
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                fontSize = 11.sp,
            )
        }
        Spacer(Modifier.height(14.dp))
        val ours = settings.preferences.noctoriumPlayer
        val fallback by state.playerFallback.collectAsStateWithLifecycle()
        SettingAnchor(SettingIds.NOCTORIUM_PLAYER) {
            OptionRow("Play songs with") {
                SkinnedFilterChip(selected = !ours, onClick = { state.setNoctoriumPlayer(false) }, label = { Text("Standard player", fontSize = 11.sp) })
                SkinnedFilterChip(selected = ours, onClick = { state.setNoctoriumPlayer(true) }, label = { Text("Noctorium player", fontSize = 11.sp) })
            }
            Text(
                "The standard player is Media3, as Noctorium has always used, and the default. The Noctorium player is its own, new and " +
                    "growing: no equaliser, volume booster, speed, crossfade, visualiser or song cache yet, and a song it cannot play yet " +
                    "plays on the standard one. Changes from the next song.",
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                fontSize = 11.sp,
            )
            if (ours) fallback?.let { Text(it, color = MaterialTheme.colorScheme.error, fontSize = 11.sp) }
        }
    }
}

/** Keeping songs as they play, how much room they have, and emptying it. */
@Composable
internal fun SongCacheCard(settings: SettingsState, state: AppState) {
    val preferences = settings.preferences
    var used by remember { mutableStateOf<Long?>(null) }
    var emptied by remember { mutableIntStateOf(0) }
    val scope = rememberCoroutineScope()
    LaunchedEffect(emptied, preferences.songCache, preferences.songCacheMb) {
        used = withContext(Dispatchers.IO) { state.songCacheBytes() }
    }
    SettingsCardShell {
        CardHeading(Glyph.SAVE.image, "Song cache")
        Spacer(Modifier.height(10.dp))
        SettingAnchor(SettingIds.SONG_CACHE) {
            Toggle(
                "Keep songs as they play",
                "Once a song has loaded whole it is kept on the phone, so playing it again starts at once and works with no signal. With either engine. Never radio.",
                preferences.songCache,
                onChange = state::setSongCache,
            )
            Toggle(
                "Load the next song ahead",
                "While a song plays, the next one in the queue is saved whole, so skipping to it starts at once. Only on Wi-Fi, and only with the song cache on.",
                preferences.loadNextAhead && preferences.songCache,
                enabled = preferences.songCache,
                onChange = state::setLoadNextAhead,
            )
            OptionRow("At most") {
                SongCache.SIZES_MB.forEach { mb ->
                    SkinnedFilterChip(
                        selected = preferences.songCacheMb == mb,
                        onClick = { state.setSongCacheSize(mb) },
                        label = { Text(SongCache.describe(mb * SongCache.MB), fontSize = 11.sp) },
                    )
                }
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    used?.let { "Kept now: ${SongCache.describe(it)}. The songs played longest ago make room first." } ?: "Measuring…",
                    Modifier.weight(1f),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    fontSize = 11.sp,
                )
                SkinnedOutlinedButton({
                    scope.launch {
                        withContext(Dispatchers.IO) { state.clearSongCache() }
                        emptied++
                    }
                }, enabled = (used ?: 0L) > 0L) { Text("Empty") }
            }
        }
    }
}
