package app.noctorium.android.ui

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.noctorium.account.NOCTORIUM_DOMAIN
import app.noctorium.account.NoctoriumServer
import app.noctorium.account.OTHER_SERVER_ABOUT
import app.noctorium.account.ServerChoice
import app.noctorium.core.AppState
import app.noctorium.language.t

/** Under signing in: which Noctorium server it is to, and choosing one somebody else runs. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun ServerChooser(state: AppState, choice: ServerChoice) {
    var choosing by remember(choice.current) { mutableStateOf(false) }
    var typed by remember(choice.current) { mutableStateOf("") }
    val quiet = MaterialTheme.colorScheme.onSurfaceVariant
    fun close() { choosing = false; state.forgetFoundServer() }

    HorizontalDivider(Modifier.padding(vertical = 14.dp))
    Text(t("Server"), fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
    Spacer(Modifier.height(4.dp))
    val found = choice.found
    when {
        found != null -> {
            ServerLines(found)
            Spacer(Modifier.height(6.dp))
            Text(found.signupsLine, color = quiet, fontSize = 12.sp, lineHeight = 16.sp)
            Spacer(Modifier.height(6.dp))
            Text(OTHER_SERVER_ABOUT, fontSize = 12.sp, lineHeight = 16.sp)
            Spacer(Modifier.height(10.dp))
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                SkinnedButton({ state.useServer(found) }, enabled = !choice.looking) { Text(t("Use this server")) }
                TextButton(::close) { Text(t("Cancel")) }
            }
        }
        choosing -> {
            OutlinedTextField(
                typed, { typed = it }, label = { Text(t("The server's address")) }, placeholder = { Text("music.example.com") }, singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri, autoCorrectEnabled = false),
                modifier = Modifier.fillMaxWidth(),
            )
            Spacer(Modifier.height(8.dp))
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                SkinnedButton({ state.findServer(typed) }, enabled = !choice.looking && typed.isNotBlank()) { Text(if (choice.looking) t("Looking…") else t("Look it up")) }
                TextButton(::close) { Text(t("Cancel")) }
            }
        }
        else -> {
            if (choice.current == null) Text("Noctorium ($NOCTORIUM_DOMAIN)", fontSize = 13.sp) else {
                ServerLines(choice.current!!)
                Spacer(Modifier.height(6.dp))
                Text(OTHER_SERVER_ABOUT, color = quiet, fontSize = 12.sp, lineHeight = 16.sp)
            }
            Spacer(Modifier.height(8.dp))
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                SkinnedOutlinedButton({ choosing = true }, enabled = !choice.looking) { Text(t("Use another server")) }
                if (choice.current != null) TextButton({ state.useServer(null) }, enabled = !choice.looking) { Text(t("Go back to Noctorium's own")) }
            }
        }
    }
    choice.problem?.let {
        Spacer(Modifier.height(6.dp))
        Text(it, color = MaterialTheme.colorScheme.error, fontSize = 12.sp)
    }
}

@Composable
private fun ServerLines(server: NoctoriumServer) {
    Text(server.name, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
    if (server.name != server.address) Text(server.address, color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 12.sp)
}