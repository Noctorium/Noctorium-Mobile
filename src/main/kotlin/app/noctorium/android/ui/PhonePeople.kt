package app.noctorium.android.ui

import app.noctorium.language.t
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.lifecycle.compose.collectAsStateWithLifecycle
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
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun PeopleCard(state: AppState, user: NoctoriumUser, busy: Boolean) {
    // A service from before usernames has no people either.
    val mine = user.username ?: return
    val people by state.people.collectAsStateWithLifecycle()
    var username by remember(mine) { mutableStateOf(mine) }
    LaunchedEffect(mine) { state.showPeople(PeopleList.FRIENDS) }
    SettingsCardShell {
        CardHeading(Glyph.ACCOUNT_CIRCLE.image, t("People"))
        Spacer(Modifier.height(10.dp))
        OutlinedTextField(username, { username = it.trim() }, label = { Text(t("Username")) }, prefix = { Text("@") }, singleLine = true, modifier = Modifier.fillMaxWidth())
        Spacer(Modifier.height(6.dp))
        SkinnedButton({ state.changeNoctoriumProfile("username", mapOf("username" to username)) }, enabled = !busy && username.isNotBlank() && username != mine) { Text(t("Save username")) }
        Row(
            Modifier.fillMaxWidth().toggleable(user.private, enabled = !busy, role = Role.Switch) { state.changeNoctoriumProfile("privacy", mapOf("private" to it.toString())) }.padding(vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f)) {
                Text(t("Private profile"), fontSize = 13.sp)
                Text(
                    if (user.private) t("Only friends see the rest of your profile. People can still find you.") else t("Public: everyone on Noctorium sees your profile."),
                    color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 11.sp, lineHeight = 15.sp,
                )
            }
            Spacer(Modifier.width(12.dp))
            Switch(user.private, onCheckedChange = null)
        }
        Row(
            Modifier.fillMaxWidth().toggleable(user.shareListening, enabled = !busy, role = Role.Switch) { state.changeNoctoriumProfile("share-listening", mapOf("shareListening" to it.toString())) }.padding(vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f)) {
                Text(t("Share what I'm playing"), fontSize = 13.sp)
                Text(
                    t("What you play now and played last, on your profile, for whoever can see it."),
                    color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 11.sp, lineHeight = 15.sp,
                )
            }
            Spacer(Modifier.width(12.dp))
            Switch(user.shareListening, onCheckedChange = null)
        }
        Row(
            Modifier.fillMaxWidth().toggleable(user.friendsActivity, enabled = !busy, role = Role.Switch) { state.changeNoctoriumProfile("friends-activity", mapOf("friendsActivity" to it.toString())) }.padding(vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f)) {
                Text(t("Show friends what I'm playing"), fontSize = 13.sp)
                Text(app.noctorium.account.FRIENDS_ACTIVITY_ABOUT, color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 11.sp, lineHeight = 15.sp)
            }
            Spacer(Modifier.width(12.dp))
            Switch(user.friendsActivity, onCheckedChange = null)
        }
        Row(
            Modifier.fillMaxWidth().toggleable(user.findable, enabled = !busy, role = Role.Switch) { state.changeNoctoriumProfile("findable", mapOf("findable" to it.toString())) }.padding(vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f)) {
                Text(t("Let people on other servers find me"), fontSize = 13.sp)
                Text(app.noctorium.account.FINDABLE_ABOUT, color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 11.sp, lineHeight = 15.sp)
                state.server.collectAsStateWithLifecycle().value.fullName(mine)?.let { Text(t("There you are {0}.", it), color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 11.sp, lineHeight = 15.sp) }
            }
            Spacer(Modifier.width(12.dp))
            Switch(user.findable, onCheckedChange = null)
        }
        OutlinedTextField(people.query, state::searchPeople, label = { Text(t("Find people by username or name")) }, singleLine = true, modifier = Modifier.fillMaxWidth())
        if (!people.searching) {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.padding(top = 6.dp)) {
                PeopleList.entries.forEach { list ->
                    FilterChip(people.list == list, { state.showPeople(list) }, label = { Text("${list.label} ${user.count(list)}", fontSize = 11.sp, maxLines = 1) })
                }
            }
        }
        people.error?.let { Text(it, color = MaterialTheme.colorScheme.error, fontSize = 12.sp, modifier = Modifier.padding(top = 6.dp)) }
        people.opened?.let {
            PersonRow(it, state, 52.dp, opened = true)
            PersonListening(it, state)
        }
        when {
            people.loading -> LinearProgressIndicator(Modifier.fillMaxWidth().padding(top = 8.dp))
            people.found.isEmpty() && people.error == null ->
                Text(people.nobody, color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 12.sp, modifier = Modifier.padding(top = 8.dp))
            else -> people.found.forEach { PersonRow(it, state, 40.dp, opened = false) }
        }
    }
}

/** Search's Users: the people found as the name is typed, and the one opened, with what they are listening to. */
@Composable
internal fun UsersResults(state: AppState) {
    val people by state.people.collectAsStateWithLifecycle()
    Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
        people.error?.let { Text(it, color = MaterialTheme.colorScheme.error, fontSize = 13.sp, modifier = Modifier.padding(vertical = 6.dp)) }
        people.opened?.let {
            PersonRow(it, state, 56.dp, opened = true)
            PersonListening(it, state)
            HorizontalDivider(Modifier.padding(vertical = 8.dp))
        }
        when {
            people.loading -> LinearProgressIndicator(Modifier.fillMaxWidth().padding(top = 8.dp))
            !people.searching -> Text(t("Type a username or a name."), color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 13.sp)
            people.found.isEmpty() && people.error == null -> Text(people.nobody, color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 13.sp)
            else -> people.found.forEach { PersonRow(it, state, 44.dp, opened = false) }
        }
    }
}

/** What an opened profile's owner plays now and played last, where they let it be seen. */
@Composable
internal fun PersonListening(person: Person, state: AppState) {
    if (!person.visible) return
    val plays = person.recentPlays
    if (plays == null) {
        Text(t("{0} keeps what they listen to to themselves.", person.name), color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 12.sp, modifier = Modifier.padding(vertical = 4.dp))
        return
    }
    val now = person.nowPlaying
    Text(t("Now playing"), fontSize = 12.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(top = 6.dp, bottom = 4.dp))
    if (now == null) Text(t("Nothing right now."), color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 12.sp)
    else Row(verticalAlignment = Alignment.CenterVertically) {
        AsyncImage(now.artworkUrl, null, Modifier.size(48.dp).clip(MaterialTheme.shapes.small), contentScale = ContentScale.Crop)
        Spacer(Modifier.width(10.dp))
        Column(Modifier.weight(1f)) {
            Text(now.title, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(now.artist, color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        SkinnedTextButton({ state.playWhatTheyPlay(now) }) { Text(t("Play it here")) }
    }
    if (plays.isNotEmpty()) {
        Text(t("Recently played"), fontSize = 12.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(top = 10.dp, bottom = 2.dp))
        plays.forEach { play ->
            Text("${play.title} · ${play.artist}", fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(vertical = 2.dp))
        }
    }
}

@Composable
internal fun PersonRow(person: Person, state: AppState, size: Dp, opened: Boolean) {
    Row(Modifier.fillMaxWidth().padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
        Row(
            Modifier.weight(1f).clickable(onClickLabel = if (opened) t("Close") else t("Open profile")) { if (opened) state.closePerson() else state.openPerson(person.username) },
            verticalAlignment = Alignment.CenterVertically,
        ) {
            val circle = Modifier.size(size).clip(CircleShape)
            if (person.avatarUrl != null) AsyncImage(person.avatarUrl, null, circle, contentScale = ContentScale.Crop)
            else Box(circle.background(MaterialTheme.colorScheme.primaryContainer), contentAlignment = Alignment.Center) { Text(person.name.take(1).uppercase(), fontWeight = FontWeight.Bold) }
            Spacer(Modifier.width(10.dp))
            Column {
                Text(person.name, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(person.line, color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 11.sp, maxLines = if (opened) 4 else 1, overflow = TextOverflow.Ellipsis)
                if (opened && person.about.isNotEmpty()) Text(person.about, color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 11.sp, lineHeight = 15.sp)
                // Taking a follower off is on their opened profile, where there is room for it.
                if (opened && person.followsYou) SkinnedTextButton({ state.removeFollower(person) }) { Text(t("Remove follower")) }
            }
        }
        if (opened) return@Row
        Spacer(Modifier.width(8.dp))
        if (person.following) SkinnedTextButton({ state.followPerson(person) }) { Text(person.followLabel) }
        else SkinnedButton({ state.followPerson(person) }) { Text(person.followLabel) }
    }
}
