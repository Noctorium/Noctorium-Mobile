package app.noctorium.android.ui

import app.noctorium.language.t
import android.content.Intent
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.noctorium.core.AppState
import app.noctorium.core.Destination
import app.noctorium.together.TogetherState
import coil.compose.AsyncImage
import com.google.zxing.BarcodeFormat
import com.google.zxing.EncodeHintType
import com.google.zxing.qrcode.QRCodeWriter
import com.google.zxing.qrcode.decoder.ErrorCorrectionLevel

/** Listen Together's own page, from the picture's menu on Home. */
@Composable
internal fun TogetherScreen(state: AppState) {
    ScreenScaffold {
        ScreenTitle(t("Listen together"), t("The same song at the same moment as your friends"), close = { state.navigate(Destination.HOME) })
        Column(Modifier.verticalScroll(rememberScrollState()).padding(bottom = 24.dp)) { TogetherCard(state) }
    }
}

/**
 * Listen Together, on its page and the Connect tab: making or joining a room with other people, and, in one, its code to send
 * them, who is there, and whose the controls are. What plays is the player's own to show.
 */
@Composable
internal fun TogetherCard(state: AppState) {
    val together by state.together.collectAsStateWithLifecycle()
    val signedIn = state.account.collectAsStateWithLifecycle().value.signedIn
    SettingsCardShell {
        CardHeading(Glyph.DEVICES.image, t("Listen together"))
        Line(if (signedIn || together.inRoom) together.says else t("Rooms are for people with a Noctorium account."))
        together.message?.let { Text(it, color = MaterialTheme.colorScheme.primary, fontSize = 12.sp, modifier = Modifier.padding(top = 6.dp)) }
        Spacer(Modifier.height(8.dp))
        when {
            together.inRoom -> InTheRoom(together, state)
            signedIn -> MakeOrJoin(together.busy, state)
            else -> SkinnedButton({ state.navigate(Destination.ACCOUNT) }) { Text(t("Sign in")) }
        }
    }
}

@Composable
private fun Line(text: String) {
    Text(text, color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 12.sp, lineHeight = 16.sp, modifier = Modifier.padding(top = 6.dp))
}

@Composable
private fun MakeOrJoin(busy: Boolean, state: AppState) {
    var code by remember { mutableStateOf("") }
    SkinnedButton(state::startRoom, enabled = !busy) { Text(t("Start a room")) }
    Spacer(Modifier.height(8.dp))
    Row(verticalAlignment = Alignment.CenterVertically) {
        OutlinedTextField(code, { code = it.take(80) }, label = { Text(t("Room code or link")) }, singleLine = true, modifier = Modifier.weight(1f))
        Spacer(Modifier.width(8.dp))
        SkinnedButton({ state.joinRoom(code) }, enabled = !busy && code.isNotBlank()) { Text(t("Join")) }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun InTheRoom(together: TogetherState, state: AppState) {
    val context = LocalContext.current
    Text(together.code.orEmpty(), fontSize = 28.sp, fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
    FlowRow(Modifier.padding(vertical = 8.dp), horizontalArrangement = Arrangement.spacedBy(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        together.view?.members.orEmpty().forEach { member ->
            Row(verticalAlignment = Alignment.CenterVertically) {
                member.avatar?.let {
                    AsyncImage(it, null, Modifier.size(24.dp).clip(CircleShape))
                    Spacer(Modifier.width(7.dp))
                }
                Text(if (member.host) t("{0} (host)", member.name) else member.name, fontSize = 13.sp)
            }
        }
    }
    if (together.isHost) {
        val everyone = together.view?.room?.everyone == true
        Row(
            Modifier.fillMaxWidth().toggleable(everyone, role = Role.Switch, onValueChange = state::setRoomForEveryone).padding(vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(t("Everyone can play, pause and skip"), fontSize = 13.sp, modifier = Modifier.weight(1f))
            Spacer(Modifier.width(12.dp))
            Switch(everyone, onCheckedChange = null)
        }
        val party = together.view?.room?.party == true
        Row(
            Modifier.fillMaxWidth().toggleable(party, role = Role.Switch, onValueChange = state::setRoomParty).padding(vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f)) {
                Text(t("Party"), fontSize = 13.sp)
                Text(t("Friends with a Noctorium account add songs from their phone's browser, no app needed"), fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Spacer(Modifier.width(12.dp))
            Switch(party, onCheckedChange = null)
        }
    }
    together.partyLink?.let { link ->
        Column(Modifier.fillMaxWidth().padding(vertical = 8.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            QrCode(link, Modifier.size(200.dp))
            Text(t("Scan to add songs: {0}", link.substringAfter("://")), fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = 6.dp))
        }
    }
    Row {
        SkinnedButton(
            {
                val send = Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, together.link)
                runCatching { context.startActivity(Intent.createChooser(send, null)) }
            },
        ) { Text(t("Send the link")) }
        Spacer(Modifier.width(8.dp))
        SkinnedTextButton(state::leaveRoom) { Text(t("Leave")) }
    }
}

/** [text] as a QR code, dark on light whatever the theme, as a phone's camera reads best. */
@Composable
private fun QrCode(text: String, modifier: Modifier = Modifier) {
    val matrix = remember(text) {
        QRCodeWriter().encode(text, BarcodeFormat.QR_CODE, 0, 0, mapOf(EncodeHintType.MARGIN to 2, EncodeHintType.ERROR_CORRECTION to ErrorCorrectionLevel.M))
    }
    Canvas(modifier.background(Color.White)) {
        val cell = size.minDimension / matrix.width
        for (y in 0 until matrix.height) for (x in 0 until matrix.width) {
            if (matrix.get(x, y)) drawRect(Color.Black, Offset(x * cell, y * cell), Size(cell + 0.5f, cell + 0.5f))
        }
    }
}