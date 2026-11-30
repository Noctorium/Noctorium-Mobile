package app.noctorium.android.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.noctorium.account.NoctoriumUser
import app.noctorium.account.PeopleList
import app.noctorium.account.Person
import app.noctorium.core.AppState
import coil.compose.AsyncImage

/**
 * People, on the account screen: the listener's username and whether their profile is public, and finding and
 * following others. Two people who follow each other are friends.
 */
@Composable
internal fun PeopleCard(state: AppState, user: NoctoriumUser, busy: Boolean) {
    // A service from before usernames has no people either.
    val mine = user.username ?: return
    val people by state.people.collectAsState()
    var username by remember(mine) { mutableStateOf(mine) }
    LaunchedEffect(mine) { state.showPeople(PeopleList.FRIENDS) }
    SettingsCardShell {
        CardHeading(Glyph.ACCOUNT_CIRCLE.image, "People")
        Spacer(Modifier.height(10.dp))
        OutlinedTextField(username, { username = it.trim() }, label = { Text("Username") }, prefix = { Text("@") }, singleLine = true, modifier = Modifier.fillMaxWidth())
        Spacer(Modifier.height(6.dp))
        SkinnedButton({ state.changeNoctoriumProfile("username", mapOf("username" to username)) }, enabled = !busy && username.isNotBlank() && username != mine) { Text("Save username") }
        Row(
            Modifier.fillMaxWidth().toggleable(user.private, enabled = !busy, role = Role.Switch) { state.changeNoctoriumProfile("privacy", mapOf("private" to it.toString())) }.padding(vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f)) {
                Text("Private profile", fontSize = 13.sp)
                Text(
                    if (user.private) "Only friends see the rest of your profile. People can still find you." else "Public: everyone on Noctorium sees your profile.",
                    color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 11.sp, lineHeight = 15.sp,
                )
            }
            Spacer(Modifier.width(12.dp))
            Switch(user.private, onCheckedChange = null)
        }
        OutlinedTextField(people.query, state::searchPeople, label = { Text("Find people by username or name") }, singleLine = true, modifier = Modifier.fillMaxWidth())
        if (!people.searching) {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.padding(top = 6.dp)) {
                PeopleList.entries.forEach { list ->
                    FilterChip(people.list == list, { state.showPeople(list) }, label = { Text("${list.label} ${user.count(list)}", fontSize = 11.sp, maxLines = 1) })
                }
            }
        }
        people.error?.let { Text(it, color = MaterialTheme.colorScheme.error, fontSize = 12.sp, modifier = Modifier.padding(top = 6.dp)) }
        people.opened?.let { PersonRow(it, state, 52.dp, opened = true) }
        when {
            people.loading -> LinearProgressIndicator(Modifier.fillMaxWidth().padding(top = 8.dp))
            people.found.isEmpty() && people.error == null ->
                Text(people.nobody, color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 12.sp, modifier = Modifier.padding(top = 8.dp))
            else -> people.found.forEach { PersonRow(it, state, 40.dp, opened = false) }
        }
    }
}

@Composable
private fun PersonRow(person: Person, state: AppState, size: Dp, opened: Boolean) {
    Row(Modifier.fillMaxWidth().padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
        Row(
            Modifier.weight(1f).clickable(onClickLabel = if (opened) "Close" else "Open profile") { if (opened) state.closePerson() else state.openPerson(person.username) },
            verticalAlignment = Alignment.CenterVertically,
        ) {
            val circle = Modifier.size(size).clip(CircleShape)
            if (person.avatarUrl != null) AsyncImage(person.avatarUrl, null, circle, contentScale = ContentScale.Crop)
            else Box(circle.background(MaterialTheme.colorScheme.primaryContainer), contentAlignment = Alignment.Center) { Text(person.name.take(1).uppercase(), fontWeight = FontWeight.Bold) }
            Spacer(Modifier.width(10.dp))
            Column {
                Text(person.name, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(person.line, color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                if (opened && person.about.isNotEmpty()) Text(person.about, color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 11.sp, lineHeight = 15.sp)
            }
        }
        // Taking a follower off is on their opened profile, where there is room for it.
        if (opened) {
            if (person.followsYou) SkinnedTextButton({ state.removeFollower(person) }) { Text("Remove follower") }
        } else if (person.following) SkinnedTextButton({ state.followPerson(person) }) { Text(person.followLabel) }
        else SkinnedButton({ state.followPerson(person) }) { Text(person.followLabel) }
    }
}
