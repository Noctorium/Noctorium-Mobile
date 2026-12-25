package app.noctorium.android.ui

import app.noctorium.language.t
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.noctorium.core.AppState

/**
 * What a TikTok link in Search is doing: reading it, finding its song (TikTok's name for the sound, then Shazam on
 * the sound itself), and the song in "From TikTok" -- or, when nobody knows the sound, a name asked for it.
 */
@Composable
internal fun TikTokCard(state: AppState) {
    val ui by state.ui.collectAsStateWithLifecycle()
    val finding by state.tikTok.collectAsStateWithLifecycle()
    Column(
        Modifier.padding(horizontal = 16.dp).fillMaxWidth().clip(RoundedCornerShape(16.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Text("TikTok", fontWeight = FontWeight.Bold, fontSize = 17.sp)
        when (val now = finding) {
            app.noctorium.social.TikTokFinding.Idle -> {
                Text(t("Its song is found and put in “{0}”.", app.noctorium.core.FROM_TIKTOK), fontSize = 13.sp)
                SkinnedButton({ state.openTikTok(ui.searchQuery) }) { Text(t("Find its song")) }
            }
            is app.noctorium.social.TikTokFinding.Working -> {
                Text(now.doing, fontSize = 13.sp)
                LinearProgressIndicator(Modifier.fillMaxWidth())
            }
            is app.noctorium.social.TikTokFinding.Naming -> {
                var name by remember(now) { mutableStateOf(now.sound.caption.substringBefore('#').trim().take(60)) }
                Text(t("Nobody knows this sound, so it was kept as it is. What should it be called?"), fontSize = 13.sp)
                androidx.compose.material3.OutlinedTextField(name, { name = it.take(120) }, singleLine = true, modifier = Modifier.fillMaxWidth())
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    SkinnedTextButton({ state.clearTikTok() }) { Text(t("Throw away")) }
                    SkinnedButton({ state.keepTikTokSound(name) }) { Text(t("Keep it")) }
                }
            }
            is app.noctorium.social.TikTokFinding.Done -> {
                Text(now.message, fontSize = 13.sp)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    SkinnedOutlinedButton({ state.addToQueue(now.track) }) { Text(t("Add to queue")) }
                    SkinnedButton({ state.playFromSearch(now.track) }) { Text(t("Play")) }
                }
            }
            is app.noctorium.social.TikTokFinding.Failed -> {
                Text(now.message, fontSize = 13.sp)
                SkinnedButton({ state.openTikTok(ui.searchQuery) }) { Text(t("Try again")) }
            }
        }
    }
}
