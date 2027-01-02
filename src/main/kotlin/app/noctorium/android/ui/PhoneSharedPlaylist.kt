package app.noctorium.android.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.noctorium.account.PeopleReply
import app.noctorium.core.AppState
import app.noctorium.language.t
import app.noctorium.playlists.LocalPlaylist
import app.noctorium.playlists.SharedInvite
import coil.compose.AsyncImage

/** A friend asking the listener into a playlist, above the Library's own. */
@Composable
internal fun PlaylistInviteCard(invite: SharedInvite, state: AppState) {
    Box(Modifier.padding(horizontal = 16.dp, vertical = 6.dp)) {
        SettingsCardShell {
            Text(invite.title, fontWeight = FontWeight.SemiBold, fontSize = 15.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
            Text(t("{0} invites you to make it together", invite.from.name), color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 12.sp, lineHeight = 16.sp)
            Row(Modifier.fillMaxWidth().padding(top = 6.dp), horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End), verticalAlignment = Alignment.CenterVertically) {
                SkinnedTextButton({ state.answerPlaylistInvite(invite, join = false) }) { Text(t("Decline")) }
                SkinnedButton({ state.answerPlaylistInvite(invite, join = true) }) { Text(t("Join")) }
            }
        }
    }
}

/** Who is in a shared playlist and, for its owner, putting them out of it and inviting friends. */
@Composable
internal fun SharedPeopleDialog(playlist: LocalPlaylist, state: AppState, dismiss: () -> Unit, friends: suspend () -> PeopleReply = state::friends) {
    val shared = playlist.shared ?: return
    var found by remember { mutableStateOf<PeopleReply?>(null) }
    LaunchedEffect(shared.owned) { if (shared.owned) found = friends() }
    SkinnedAlertDialog(
        onDismissRequest = dismiss,
        title = t("Who is in it"),
        text = {
            Column(Modifier.heightIn(max = 420.dp).verticalScroll(rememberScrollState())) {
                shared.members.forEach { member ->
                    PersonLine(member.name, member.avatarUrl, if (member.owner) t("Made it") else if (member.joined) "@${member.username}" else t("Invited, has not joined yet")) {
                        if (shared.owned && !member.owner) SkinnedTextButton({ state.removeFromPlaylist(playlist.id, member) }) { Text(t("Remove"), maxLines = 1) }
                    }
                }
                if (!shared.owned) return@Column
                Spacer(Modifier.height(12.dp))
                Text(t("Invite friends"), fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                Spacer(Modifier.height(4.dp))
                val reply = found
                val others = reply?.people.orEmpty().filter { friend -> shared.members.none { it.username == friend.username } }
                when {
                    reply == null -> LinearProgressIndicator(Modifier.fillMaxWidth())
                    reply.error != null -> Text(reply.error!!, color = MaterialTheme.colorScheme.error, fontSize = 12.sp)
                    others.isEmpty() -> Text(
                        if (reply.people.isEmpty()) t("Friends are people who follow each other. Find them under You › Your Noctorium profile.") else t("All your friends are in it."),
                        color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 12.sp, lineHeight = 16.sp,
                    )
                    else -> others.forEach { friend ->
                        PersonLine(friend.name, friend.avatarUrl, "@${friend.username}") {
                            SkinnedTextButton({ state.inviteToPlaylist(playlist.id, friend) }) { Text(t("Invite"), maxLines = 1) }
                        }
                    }
                }
            }
        },
        confirmButton = { SkinnedTextButton(dismiss) { Text(t("Done")) } },
    )
}

@Composable
private fun PersonLine(name: String, avatarUrl: String?, line: String, action: @Composable () -> Unit) {
    Row(Modifier.fillMaxWidth().padding(vertical = 5.dp), verticalAlignment = Alignment.CenterVertically) {
        val circle = Modifier.size(38.dp).clip(CircleShape)
        if (avatarUrl != null) AsyncImage(avatarUrl, null, circle, contentScale = ContentScale.Crop)
        else Box(circle.background(MaterialTheme.colorScheme.primaryContainer), contentAlignment = Alignment.Center) { Text(name.take(1).uppercase(), fontWeight = FontWeight.Bold) }
        Spacer(Modifier.width(10.dp))
        Column(Modifier.weight(1f)) {
            Text(name, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(line, color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 11.sp, lineHeight = 14.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
        }
        action()
    }
}
