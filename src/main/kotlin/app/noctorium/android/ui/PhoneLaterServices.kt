package app.noctorium.android.ui

import app.noctorium.language.t
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.noctorium.core.AppState
import app.noctorium.domain.ProviderType
import app.noctorium.settings.SettingsState

/*
 * The later services, on their pages in Settings: Apple Music, Deezer and Tidal. None of them plays
 * its own audio anywhere but in its own apps, so every one of their songs plays matched to the same recording on
 * YouTube Music, as a Spotify song does without Premium; each card says so once.
 *
 * Each is set up its own way, as Base reaches it: Apple Music by signing in on Apple's own page inside Noctorium;
 * Deezer by naming a public profile, as Bandcamp is by a fan's name; and Tidal through a Tidal app of the
 * listener's own and a sign-in in the browser, as Spotify's own app is.
 */

/** What every one of the three says about where its songs are played from. */
private val MATCHED: String get() = t("Its songs play matched to the same recordings on YouTube Music: its own audio plays only in its own apps.")

/**
 * Apple Music, through the token Apple's web player keeps once somebody is signed in to it.
 *
 * Searching it, its albums, artists and playlists, and its links answer anybody; signing in adds the library and
 * Home's rows. The sign-in is Apple's own page inside Noctorium, which hands the token over by itself; pasting the
 * web player's media-user-token cookie from a browser is the way round a page that will not finish.
 */
@Composable
internal fun AppleMusicCard(settings: SettingsState, state: AppState, signIn: (ProviderType) -> Unit) {
    val apple = settings.appleMusic
    val focus = LocalFocusManager.current
    var pasteOpen by remember { mutableStateOf(false) }
    var pasted by remember { mutableStateOf("") }

    fun usePasted() {
        if (pasted.isBlank() || apple.checking) return
        focus.clearFocus()
        state.completeAppleMusicSignIn(pasted)
        // Gone from the screen and from here as soon as it is handed over: it is a sign-in, not a note.
        pasted = ""
    }

    SettingsCardShell(anchor = SettingIds.APPLE_MUSIC_SIGN_IN) {
        CardHeading(SettingsPage.APPLE_MUSIC.glyph.image, "Apple Music", tint = ProviderType.APPLE_MUSIC.tint())
        Spacer(Modifier.height(6.dp))
        if (apple.connected) {
            Text(t("Signed in."), fontSize = 12.sp)
            Text(
                t("Your playlists, albums and songs are in the library, and Home has rows from Apple Music. {0}", MATCHED),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                fontSize = 11.sp,
                modifier = Modifier.padding(top = 4.dp),
            )
        } else {
            Text(
                t("Searching Apple Music, its albums, artists and playlists, and its links work without signing in. Sign in on Apple's own page for your library and rows on Home. {0}", MATCHED),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                fontSize = 12.sp,
            )
        }
        if (apple.storefront.isNotBlank()) {
            Text(
                t("Storefront: {0}", apple.storefront.uppercase()) +
                    if (apple.connected) t(", your account's.") else t(", from this phone's country until you sign in."),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                fontSize = 11.sp,
                modifier = Modifier.padding(top = 6.dp),
            )
        }
        Spacer(Modifier.height(10.dp))
        if (apple.connected) {
            SkinnedOutlinedButton(state::disconnectAppleMusic, enabled = !apple.checking) { Text(t("Disconnect")) }
        } else {
            SkinnedButton({ signIn(ProviderType.APPLE_MUSIC) }, enabled = !apple.checking) { Text(t("Sign in on music.apple.com")) }
            Spacer(Modifier.height(6.dp))
            Row(
                Modifier.fillMaxWidth().clickable { pasteOpen = !pasteOpen }.padding(vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(t("Paste the media-user-token cookie instead"), fontWeight = FontWeight.SemiBold, fontSize = 13.sp, modifier = Modifier.weight(1f))
                Icon(if (pasteOpen) Glyph.EXPAND_LESS.image else Glyph.EXPAND_MORE.image, if (pasteOpen) t("Fold away") else t("Show"))
            }
            if (pasteOpen) {
                Text(
                    t("From a browser signed in on music.apple.com: the media-user-token cookie there, on its own or as a Cookie: line, however the browser copies it."),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    fontSize = 11.sp,
                )
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    pasted,
                    { pasted = it.take(8_000) },
                    label = { Text("media-user-token") },
                    // Hidden as a password is: whoever holds it is signed in to Apple Music as you.
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password, imeAction = ImeAction.Done),
                    keyboardActions = KeyboardActions(onDone = { usePasted() }),
                    maxLines = 3,
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(Modifier.height(8.dp))
                SkinnedButton({ usePasted() }, enabled = pasted.isNotBlank() && !apple.checking) { Text(t("Use this")) }
            }
        }
        if (apple.checking) Checking(t("Checking with Apple…"))
        apple.message?.let { Note(it) }
    }
}

/**
 * A MusicKit developer token of the listener's own, folded away: Apple Music is read with the one its web player is
 * served unless one is given, and this is for somebody who has an Apple Developer account and would rather use it.
 */
@Composable
internal fun AppleMusicTokenCard(settings: SettingsState, state: AppState) {
    val apple = settings.appleMusic
    val focus = LocalFocusManager.current
    var open by remember { mutableStateOf(false) }
    var token by remember { mutableStateOf("") }

    SettingsCardShell(anchor = SettingIds.APPLE_MUSIC_DEVELOPER_TOKEN) {
        Row(Modifier.fillMaxWidth().clickable { open = !open }, verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(t("Your own developer token"), fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
                Text(
                    if (apple.ownDeveloperToken) t("In use.") else t("Optional. Without one, Apple Music is read as its web player reads it."),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    fontSize = 11.sp,
                )
            }
            Icon(if (open) Glyph.EXPAND_LESS.image else Glyph.EXPAND_MORE.image, if (open) t("Fold away") else t("Show"))
        }
        if (open) {
            Spacer(Modifier.height(8.dp))
            Text(
                t("A MusicKit developer token you made with a key from your own Apple Developer account. It is kept in this phone's secure store and never shown again."),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                fontSize = 11.sp,
            )
            Spacer(Modifier.height(8.dp))
            OutlinedTextField(
                token,
                { token = it.trim().take(4_000) },
                label = { Text(t("Developer token")) },
                visualTransformation = PasswordVisualTransformation(),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password, imeAction = ImeAction.Done),
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
            Spacer(Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                SkinnedButton({ focus.clearFocus(); state.setAppleMusicDeveloperToken(token); token = "" }, enabled = token.isNotBlank()) {
                    Text(t("Use this token"))
                }
                if (apple.ownDeveloperToken) {
                    SkinnedOutlinedButton({ focus.clearFocus(); token = ""; state.setAppleMusicDeveloperToken("") }) { Text(t("Remove")) }
                }
            }
        }
    }
}

/**
 * Deezer, which needs no sign-in: a public profile is shown to anybody, so its link or its number is all it takes to
 * bring its playlists, loved tracks and albums into the library, with Deezer's charts and editors' picks on Home.
 *
 * Checked with Deezer when it is saved, as Bandcamp's name is, so a mistyped number is a message rather than an empty
 * library. Searching Deezer and its links want no profile at all, and the card says so.
 */
@Composable
internal fun DeezerCard(settings: SettingsState, state: AppState) {
    val deezer = settings.deezer
    val saved = deezer.profileId
    val focus = LocalFocusManager.current
    var typed by remember(saved) { mutableStateOf(saved) }
    // Only a profile other than the one kept is worth asking Deezer about; a share link says which only once followed.
    val number = deezerProfileNumber(typed)
    val canSave = !deezer.checking && typed.isNotBlank() && (number == null || number != saved)

    fun save() {
        if (!canSave) return
        focus.clearFocus()
        state.setDeezerProfile(typed)
    }

    SettingsCardShell(anchor = SettingIds.DEEZER_PROFILE) {
        CardHeading(SettingsPage.DEEZER.glyph.image, "Deezer", tint = ProviderType.DEEZER.tint())
        Spacer(Modifier.height(6.dp))
        Text(
            t("No sign-in is needed. Give your Deezer profile, by its link or the number at the end of deezer.com/profile/<number>, and its public playlists, loved tracks and albums appear in the library, with Deezer's charts and editors' picks on Home. Searching Deezer and its links work without one."),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            fontSize = 12.sp,
        )
        Text(MATCHED, color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 11.sp, modifier = Modifier.padding(top = 6.dp))
        Spacer(Modifier.height(10.dp))
        OutlinedTextField(
            typed,
            { typed = it.take(300) },
            label = { Text(t("Your Deezer profile")) },
            placeholder = { Text("deezer.com/profile/123456") },
            singleLine = true,
            supportingText = { Text(t("Its link, a share link, or its number.")) },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri, imeAction = ImeAction.Done),
            keyboardActions = KeyboardActions(onDone = { save() }),
            modifier = Modifier.fillMaxWidth(),
        )
        Spacer(Modifier.height(8.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            SkinnedButton({ save() }, enabled = canSave) { Text(t("Save")) }
            if (saved.isNotBlank()) {
                SkinnedOutlinedButton({ focus.clearFocus(); state.setDeezerProfile("") }, enabled = !deezer.checking) { Text(t("Remove")) }
            }
        }
        deezerStatus(deezer)?.let { status ->
            Spacer(Modifier.height(10.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (deezer.checking) {
                    CircularProgressIndicator(Modifier.size(14.dp), strokeWidth = 2.dp)
                    Spacer(Modifier.width(8.dp))
                }
                Text(status, fontSize = 12.sp)
            }
        }
        deezer.message?.let { Note(it) }
    }
}

/**
 * Tidal's sign-in, on Tidal's own page in the browser, with the reply caught on this phone as Spotify's is.
 *
 * There is no Tidal app of Noctorium's own yet, so until the listener has given one of theirs (see [TidalAppCard])
 * there is nothing to sign in through, and the card says that first, in so many words, rather than offering a
 * Connect that can only fail.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun TidalCard(settings: SettingsState, state: AppState) {
    val tidal = settings.tidal
    SettingsCardShell(anchor = SettingIds.TIDAL_SIGN_IN) {
        CardHeading(SettingsPage.TIDAL.glyph.image, "Tidal", tint = ProviderType.TIDAL.tint())
        Spacer(Modifier.height(6.dp))
        Text(
            when {
                !tidal.configured ->
                    t("Tidal lets other apps in only through an app registered with it, and Noctorium has none of its own yet. Register one of your own, free, at developer.tidal.com and give its client id below; then connect here.")
                tidal.connected && tidal.accountName.isNotBlank() ->
                    t("Signed in as {0}. Your collection is in the library, and your mixes are on Home.", tidal.accountName)
                tidal.connected -> t("Signed in. Your collection is in the library, and your mixes are on Home.")
                tidal.readsCatalogue ->
                    t("Tidal can be searched already. Connect it to bring your collection into the library and your mixes to Home: you sign in on Tidal's own page, in your browser.")
                else ->
                    t("Connect Tidal to search it, and to bring your collection into the library and your mixes to Home. You sign in on Tidal's own page, in your browser.")
            },
            color = if (tidal.configured) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface,
            fontSize = 12.sp,
        )
        Text(MATCHED, color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 11.sp, modifier = Modifier.padding(top = 6.dp))
        Spacer(Modifier.height(10.dp))
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            if (tidal.connected) {
                SkinnedOutlinedButton(state::connectTidal, enabled = !tidal.connecting) { Text(t("Reconnect")) }
                SkinnedOutlinedButton(state::disconnectTidal, enabled = !tidal.connecting) { Text(t("Disconnect")) }
            } else {
                SkinnedButton(state::connectTidal, enabled = tidal.configured && !tidal.connecting) { Text(t("Connect Tidal")) }
            }
        }
        if (tidal.connecting) Checking(t("Waiting for Tidal in your browser…"))
        tidal.message?.let { Note(it) }
    }
}

/**
 * A Tidal app to sign in through instead of Noctorium's: one the listener registers at developer.tidal.com, with this phone's
 * redirect address among its redirect URIs, and its client id here -- and its secret too, if Tidal is to be searched
 * without signing in.
 *
 * Folded away unless there is no app at all, since nothing works without one. Both are kept in the
 * credential store and never read back, so the fields start empty and the heading says whether one is in use.
 */
@Composable
internal fun TidalAppCard(settings: SettingsState, state: AppState) {
    val tidal = settings.tidal
    val focus = LocalFocusManager.current
    var open by remember(tidal.configured) { mutableStateOf(!tidal.configured) }
    var clientId by remember { mutableStateOf("") }
    var secret by remember { mutableStateOf("") }

    SettingsCardShell(anchor = SettingIds.TIDAL_APP) {
        Row(Modifier.fillMaxWidth().clickable { open = !open }, verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(t("Your Tidal app"), fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
                Text(
                    when {
                        tidal.ownApp -> t("In use.")
                        tidal.configured -> t("Optional while Noctorium's own is in use.")
                        else -> t("Needed until Noctorium has a Tidal app of its own.")
                    },
                    color = if (tidal.configured) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.error,
                    fontSize = 11.sp,
                )
            }
            Icon(if (open) Glyph.EXPAND_LESS.image else Glyph.EXPAND_MORE.image, if (open) t("Fold away") else t("Show"))
        }
        if (open) {
            Spacer(Modifier.height(8.dp))
            Text(
                t("Create an app at developer.tidal.com, add this address to its redirect URIs exactly as it is written, then give its client id below. Its secret is optional: with it, Tidal can be searched without signing in."),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                fontSize = 11.sp,
            )
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(tidal.redirectUri, fontSize = 10.sp, fontFamily = FontFamily.Monospace, modifier = Modifier.weight(1f))
                IconButton(state::copyTidalRedirectUri, Modifier.size(30.dp)) {
                    Icon(Glyph.CONTENT_COPY.image, t("Copy the redirect address"), Modifier.size(15.dp))
                }
            }
            SkinnedOutlinedButton(state::openTidalDeveloperPortal) {
                Icon(Glyph.OPEN_IN_NEW.image, null, Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text(t("Open developer.tidal.com"))
            }
            Spacer(Modifier.height(10.dp))
            OutlinedTextField(
                clientId,
                { clientId = it.trim().take(128) },
                label = { Text(t("Client id")) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
            Spacer(Modifier.height(8.dp))
            OutlinedTextField(
                secret,
                { secret = it.trim().take(256) },
                label = { Text(t("Client secret, if you like")) },
                singleLine = true,
                visualTransformation = PasswordVisualTransformation(),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                supportingText = { Text(t("Both are kept in this phone's secure store.")) },
                modifier = Modifier.fillMaxWidth(),
            )
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                SkinnedButton(
                    {
                        focus.clearFocus()
                        state.configureTidalApplication(clientId, secret)
                        // Kept in the credential store now, and not on the screen.
                        clientId = ""
                        secret = ""
                    },
                    enabled = clientId.isNotBlank() && !tidal.connecting,
                ) { Icon(Glyph.SAVE.image, null, Modifier.size(16.dp)); Spacer(Modifier.width(6.dp)); Text(t("Use this app")) }
                if (tidal.ownApp) {
                    SkinnedOutlinedButton({ focus.clearFocus(); clientId = ""; secret = ""; state.configureTidalApplication("", "") }) {
                        Text(t("Remove"))
                    }
                }
            }
        }
    }
}

/** A spinner with what is being waited for, under a card's buttons. */
@Composable
private fun Checking(what: String) {
    Spacer(Modifier.height(10.dp))
    Row(verticalAlignment = Alignment.CenterVertically) {
        CircularProgressIndicator(Modifier.size(14.dp), strokeWidth = 2.dp)
        Spacer(Modifier.width(8.dp))
        Text(what, fontSize = 12.sp)
    }
}

/** What the service said about the last thing done, under everything else on its card. */
@Composable
private fun Note(text: String) {
    Spacer(Modifier.height(8.dp))
    Text(text, color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 11.sp)
}
