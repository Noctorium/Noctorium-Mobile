package app.noctorium.android.ui

import android.Manifest
import android.annotation.SuppressLint
import android.content.pm.PackageManager
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.MediaRecorder
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import app.noctorium.core.AppState
import app.noctorium.songfind.FoundSong
import app.noctorium.songfind.ListeningSource
import app.noctorium.songfind.Shazam
import app.noctorium.songfind.ShazamSignature
import coil.compose.AsyncImage
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.coroutines.coroutineContext

/** The microphone, at the 16 kHz in one channel Shazam's fingerprint is made from. */
internal class MicrophoneSource @SuppressLint("MissingPermission") constructor() : ListeningSource {
    private val record = AudioRecord(
        MediaRecorder.AudioSource.MIC,
        ShazamSignature.SAMPLE_RATE,
        AudioFormat.CHANNEL_IN_MONO,
        AudioFormat.ENCODING_PCM_16BIT,
        maxOf(AudioRecord.getMinBufferSize(ShazamSignature.SAMPLE_RATE, AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT), 16_000),
    ).also { it.startRecording() }

    override suspend fun read(into: ShortArray, offset: Int, count: Int): Int = withContext(Dispatchers.IO) {
        if (!coroutineContext.isActive) return@withContext -1
        record.read(into, offset, minOf(count, 1_600)).let { if (it < 0) -1 else it }
    }

    override fun close() {
        runCatching { record.stop() }
        record.release()
    }
}

/** Where a listen is: the ring while listening, then the song or why there is none. */
internal sealed interface Finding {
    data class Listening(val heard: Float) : Finding
    data class Found(val song: FoundSong) : Finding
    data object NotFound : Finding
    data class Failed(val message: String) : Finding
    data object NoMicrophone : Finding
}

/** Song Find's button, for the Search page's corner: opens [SongFindDialog]. */
@Composable
internal fun SongFindButton(state: AppState) {
    var open by remember { mutableStateOf(false) }
    IconButton(onClick = { open = true }) {
        Icon(Glyph.GRAPHIC_EQ.image, contentDescription = "Song Find: which song is playing?", Modifier.size(24.dp))
    }
    if (open) SongFindDialog(state, onClose = { open = false })
}

/**
 * Song Find inside Noctorium: listens through the microphone, asks Shazam after 4, 8 and 12 seconds, and shows the
 * song with Play and Add to queue, which play YouTube Music's best match for it here.
 */
@Composable
internal fun SongFindDialog(state: AppState, onClose: () -> Unit, otherAssistant: (() -> Unit)? = null) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var finding by remember { mutableStateOf<Finding>(Finding.Listening(0f)) }
    var attempt by remember { mutableIntStateOf(0) }
    var busy by remember { mutableStateOf(false) }
    val granted = { ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED }
    val ask = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { yes ->
        if (yes) attempt++ else finding = Finding.NoMicrophone
    }
    LaunchedEffect(attempt) {
        if (!granted()) {
            ask.launch(Manifest.permission.RECORD_AUDIO)
            return@LaunchedEffect
        }
        finding = Finding.Listening(0f)
        finding = try {
            Shazam().listen(MicrophoneSource()) { heard -> finding = Finding.Listening(heard) }
                ?.let { Finding.Found(it) } ?: Finding.NotFound
        } catch (error: app.noctorium.songfind.SongFindException) {
            Finding.Failed(error.message ?: "Shazam could not be asked")
        } catch (error: IllegalStateException) {
            Finding.Failed("The microphone could not be opened")
        }
    }

    fun playing(add: Boolean) {
        val song = (finding as? Finding.Found)?.song ?: return
        busy = true
        scope.launch {
            val track = state.playableFound(song)
            busy = false
            when {
                track == null -> finding = Finding.Failed("\"${song.title}\" was not found to play here")
                add -> { state.addToQueue(track); onClose() }
                else -> { state.playFromSearch(track); onClose() }
            }
        }
    }

    SkinnedAlertDialog(
        onDismissRequest = onClose,
        title = "Song Find",
        text = { SongFindBody(finding) },
        confirmButton = {
            when (finding) {
                is Finding.Found -> Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    SkinnedOutlinedButton({ playing(add = true) }, enabled = !busy) { Text("Add to queue") }
                    SkinnedButton({ playing(add = false) }, enabled = !busy) { Text("Play") }
                }
                is Finding.Listening -> SkinnedTextButton(onClose) { Text("Stop") }
                else -> SkinnedButton({ attempt++ }) { Text("Try again") }
            }
        },
        dismissButton = {
            Row {
                otherAssistant?.let { SkinnedTextButton(it) { Text("Gemini") } }
                if (finding !is Finding.Listening) SkinnedTextButton(onClose) { Text("Close") }
            }
        },
    )
}

/**
 * Song Find on the power button: Android lets the listener, and only the listener, choose the app that holding it
 * opens, so this explains and opens the page where they choose. The quick settings tile needs nothing.
 */
@Composable
internal fun SongFindSettingsCard() {
    val context = LocalContext.current
    SettingsCardShell {
        CardHeading(Glyph.GRAPHIC_EQ.image, "Song Find")
        Spacer(Modifier.height(8.dp))
        SettingAnchor(SettingIds.SONG_FIND) {
            Text(
                "Find the song playing near you from the button in Search's corner, from the Song Find tile in quick " +
                    "settings, or by holding the power button: choose Noctorium as the digital assistant app. That takes " +
                    "Gemini's place there; the card keeps a Gemini button. On Samsung phones the side key opens Bixby instead, " +
                    "so use the tile, or set a double press of the side key to open Noctorium.",
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                fontSize = 11.sp,
            )
            Spacer(Modifier.height(8.dp))
            SkinnedOutlinedButton({
                val picker = android.content.Intent(android.provider.Settings.ACTION_VOICE_INPUT_SETTINGS)
                val apps = android.content.Intent(android.provider.Settings.ACTION_MANAGE_DEFAULT_APPS_SETTINGS)
                runCatching { context.startActivity(picker) }.recoverCatching { context.startActivity(apps) }
            }) { Text("Use the power button for Song Find") }
        }
    }
}

/** What the card says for each step: shared by the dialog and the power button's card. */
@Composable
internal fun SongFindBody(finding: Finding) {
    Column(Modifier.fillMaxWidth()) {
        when (finding) {
            is Finding.Listening -> {
                Text("Listening… hold the phone near the music.", fontSize = 14.sp)
                Spacer(Modifier.height(14.dp))
                LinearProgressIndicator(progress = { finding.heard }, modifier = Modifier.fillMaxWidth())
            }
            is Finding.Found -> Row(verticalAlignment = Alignment.CenterVertically) {
                AsyncImage(
                    model = finding.song.cover,
                    contentDescription = null,
                    modifier = Modifier.size(72.dp).clip(RoundedCornerShape(10.dp)),
                )
                Spacer(Modifier.width(14.dp))
                Column(Modifier.weight(1f)) {
                    Text(finding.song.title, fontWeight = FontWeight.Bold, fontSize = 17.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
                    Text(finding.song.artist, fontSize = 14.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    listOfNotNull(finding.song.album, finding.song.year).joinToString(" · ").takeIf(String::isNotEmpty)?.let {
                        Text(it, fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
            }
            Finding.NotFound -> Text("No song was recognised. Try closer to the music, or where it is louder.", fontSize = 14.sp)
            is Finding.Failed -> Text(finding.message, fontSize = 14.sp)
            Finding.NoMicrophone -> Text("Song Find needs the microphone to hear the song. Allow it to try again.", fontSize = 14.sp)
        }
    }
}

/**
 * What a TikTok link in Search is doing: reading it, finding its song (TikTok's name for the sound, then Shazam on
 * the sound itself), and the song in "From TikTok" -- or, when nobody knows the sound, a name asked for it.
 */
@Composable
internal fun TikTokCard(state: AppState) {
    val ui by state.ui.collectAsState()
    val finding by state.tikTok.collectAsState()
    Column(
        Modifier.padding(horizontal = 16.dp).fillMaxWidth().clip(RoundedCornerShape(16.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Text("TikTok", fontWeight = FontWeight.Bold, fontSize = 17.sp)
        when (val now = finding) {
            app.noctorium.social.TikTokFinding.Idle -> {
                Text("Its song is found and put in “${app.noctorium.core.FROM_TIKTOK}”.", fontSize = 13.sp)
                SkinnedButton({ state.openTikTok(ui.searchQuery) }) { Text("Find its song") }
            }
            is app.noctorium.social.TikTokFinding.Working -> {
                Text(now.doing, fontSize = 13.sp)
                LinearProgressIndicator(Modifier.fillMaxWidth())
            }
            is app.noctorium.social.TikTokFinding.Naming -> {
                var name by remember(now) { mutableStateOf(now.sound.caption.substringBefore('#').trim().take(60)) }
                Text("Nobody knows this sound, so it was kept as it is. What should it be called?", fontSize = 13.sp)
                androidx.compose.material3.OutlinedTextField(name, { name = it.take(120) }, singleLine = true, modifier = Modifier.fillMaxWidth())
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    SkinnedTextButton({ state.clearTikTok() }) { Text("Throw away") }
                    SkinnedButton({ state.keepTikTokSound(name) }) { Text("Keep it") }
                }
            }
            is app.noctorium.social.TikTokFinding.Done -> {
                Text(now.message, fontSize = 13.sp)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    SkinnedOutlinedButton({ state.addToQueue(now.track) }) { Text("Add to queue") }
                    SkinnedButton({ state.playFromSearch(now.track) }) { Text("Play") }
                }
            }
            is app.noctorium.social.TikTokFinding.Failed -> {
                Text(now.message, fontSize = 13.sp)
                SkinnedButton({ state.openTikTok(ui.searchQuery) }) { Text("Try again") }
            }
        }
    }
}