package app.noctorium.android.ui

import app.noctorium.language.t
import app.noctorium.settings.HomeLayout
import kotlinx.coroutines.launch
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import app.noctorium.library.TrackEdit
import app.noctorium.core.ProviderFilter
import app.noctorium.core.SearchMode
import app.noctorium.core.SearchKind
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.focus.focusRequester
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.CompositionLocalProvider
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.repeatOnLifecycle
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.noctorium.core.AppState
import app.noctorium.core.libraryKey
import app.noctorium.core.Destination
import app.noctorium.domain.isArtistPage
import app.noctorium.domain.isLikedCollection
import app.noctorium.domain.HomeSection
import app.noctorium.domain.pageUrl
import app.noctorium.domain.pluralTracks
import app.noctorium.domain.Playlist
import app.noctorium.domain.editableOnService
import app.noctorium.domain.PlaylistVisibility
import app.noctorium.domain.shownVisibility
import app.noctorium.domain.ProviderType
import app.noctorium.domain.Track
import app.noctorium.downloads.DownloadStage
import app.noctorium.settings.HomePart
import app.noctorium.settings.NoctoriumPreferences
import app.noctorium.settings.ThemeSkin
import app.noctorium.settings.withoutHidden
import kotlin.math.roundToInt


/**
 * A page title, sitting under the status bar. Every screen starts with one.
 *
 * Under the Windows skins it is the window's title bar, with the subtitle and the page's buttons on a
 * toolbar beneath it, and [close] -- when there is somewhere to close to -- as the title bar's close button.
 */
@Composable
internal fun ScreenTitle(
    title: String,
    subtitle: String? = null,
    close: (() -> Unit)? = null,
    action: @Composable (() -> Unit)? = null,
    /** Something small beside the title itself, as the search's Music / Radio switch is. */
    beside: @Composable (() -> Unit)? = null,
    titleSize: androidx.compose.ui.unit.TextUnit = 26.sp,
    /** Something before the title, as Home's profile picture is. */
    leading: @Composable (() -> Unit)? = null,
) {
    if (LocalSkin.current != ThemeSkin.STANDARD) {
        leading?.let { Box(Modifier.padding(start = 16.dp, top = 8.dp)) { it() } }
        SkinScreenTitle(title, subtitle, close, action)
        beside?.let { Box(Modifier.padding(start = 16.dp)) { it() } }
        return
    }
    Row(
        Modifier.fillMaxWidth().padding(start = 20.dp, end = 12.dp, top = 14.dp, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        leading?.let {
            it()
            Spacer(Modifier.width(12.dp))
        }
        Column(Modifier.weight(1f)) {
            if (beside == null) {
                Text(title, fontSize = titleSize, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
            } else {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(title, fontSize = 26.sp, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.width(10.dp))
                    beside()
                }
            }
            subtitle?.let {
                Text(it, color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
        action?.invoke()
    }
}

@Composable
internal fun ScreenScaffold(content: @Composable () -> Unit) {
    // A player floating at the top under glass covers the title, and the title is not in the list, so no
    // amount of list padding moves it: the first attempt pushed the list down, left the title underneath
    // the pane, and opened a gap between them. The scaffold takes the top inset itself, for the title,
    // and tells the list inside that it is spent -- the way consumed window insets work.
    val chrome = LocalChromeInsets.current
    Column(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.statusBars).padding(top = chrome.top)) {
        CompositionLocalProvider(LocalChromeInsets provides chrome.copy(top = 0.dp)) { content() }
    }
}

// --- Home ---

@Composable
internal fun HomeScreen(state: AppState) {
    val ui by state.ui.collectAsStateWithLifecycle()
    val settings by state.settings.collectAsStateWithLifecycle()
    val preferences = settings.preferences
    val hidden = preferences.hiddenHomeParts
    // Whatever the listener put away is taken out here, before anything below decides what to show, so an
    // empty Home is judged by what is actually on it.
    val sections = ui.homeSections.withoutHidden(hidden)
    val recent = if (HomePart.RECENT in hidden) emptyList() else ui.recentTracks
    val servicesHidden = serviceRowsAllHidden(hidden)
    val everythingHidden = hidden.containsAll(HomePart.entries - HomePart.GREETING)
    // Asked for only while Home is on the screen, and never with the row put away.
    val friends by state.friendsPlaying.collectAsStateWithLifecycle()
    val showFriends = HomePart.FRIENDS !in hidden
    val owner = androidx.lifecycle.compose.LocalLifecycleOwner.current
    LaunchedEffect(showFriends, owner) {
        if (showFriends) owner.lifecycle.repeatOnLifecycle(androidx.lifecycle.Lifecycle.State.STARTED) { state.followFriends() }
    }

    // Stats, from the picture's menu, in Home's place until back or its own arrow.
    var statsOpen by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf(false) }
    if (statsOpen) {
        StatsScreen(state) { statsOpen = false }
        return
    }

    var yearOpen by remember { mutableStateOf(false) }
    if (yearOpen) YearInReviewDialog(state) { yearOpen = false }
    ScreenScaffold {
        // Without the greeting the page is still a page and still needs its reload, so it keeps a plain
        // title rather than losing the row.
        // The profile picture top-left, opening the account; the Settings button top-right when it lives on Home.
        val actions: @Composable () -> Unit = {
            if (yearInReviewSeason()) SkinnedTextButton({ yearOpen = true }) { Text(t("Your year")) }
            IconButton({ state.refreshHome() }) { Icon(Glyph.REFRESH.image, t("Reload")) }
            if (preferences.settingsButton == app.noctorium.settings.SettingsButton.HOME) {
                IconButton({ state.navigate(Destination.SETTINGS) }) { Icon(Glyph.SETTINGS.image, t("Settings")) }
            }
        }
        // The picture opens a small menu: the account, or the stats.
        val picture: @Composable () -> Unit = {
            var menu by remember { mutableStateOf(false) }
            Box {
                AccountPicture(state, 36.dp) { menu = true }
                DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                    DropdownMenuItem(
                        text = { Text(t("Account")) },
                        leadingIcon = { Icon(Glyph.ACCOUNT_CIRCLE.image, null) },
                        onClick = { menu = false; state.navigate(Destination.ACCOUNT) },
                    )
                    DropdownMenuItem(
                        text = { Text(t("Listen together")) },
                        leadingIcon = { Icon(Glyph.DEVICES.image, null) },
                        onClick = { menu = false; state.navigate(Destination.TOGETHER) },
                    )
                    DropdownMenuItem(
                        text = { Text(t("Stats")) },
                        leadingIcon = { Icon(Glyph.INSIGHTS.image, null) },
                        onClick = { menu = false; statsOpen = true },
                    )
                    DropdownMenuItem(
                        text = { Text(t("Year in review")) },
                        leadingIcon = { Icon(Glyph.INSIGHTS.image, null) },
                        onClick = { menu = false; yearOpen = true },
                    )
                }
            }
        }
        if (HomePart.GREETING in hidden) {
            ScreenTitle(t("Home"), action = actions, leading = picture)
        } else {
            // Your name, small enough that the subtitle fits under it without the bar turning chunky; signed
            // out, the greeting stands in for it.
            val user = state.account.collectAsStateWithLifecycle().value.user
            ScreenTitle(
                user?.displayName ?: greeting(),
                subtitle = t("What is on, and what you were listening to"),
                action = actions,
                leading = picture,
                titleSize = 20.sp,
            )
        }

        // Pulled down at the top, Home shows a search bar above its rows -- the phone's Ctrl+F.
        val homeList = androidx.compose.foundation.lazy.rememberLazyListState()
        var searching by remember { mutableStateOf(false) }
        val pull = rememberPullToSearch(homeList) { searching = true }
        // No stretch at the top: Android's takes a pull past the top for itself, leaving none for the bar.
        @OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
        androidx.compose.runtime.CompositionLocalProvider(androidx.compose.foundation.LocalOverscrollConfiguration provides null) {
        LazyColumn(Modifier.nestedScroll(pull), state = homeList, contentPadding = chromePadding(24.dp)) {
            item(key = "home:search") {
                androidx.compose.animation.AnimatedVisibility(
                    searching,
                    enter = androidx.compose.animation.expandVertically() + androidx.compose.animation.fadeIn(),
                    exit = androidx.compose.animation.shrinkVertically() + androidx.compose.animation.fadeOut(),
                ) {
                    HomeSearchBar(state) { searching = false }
                }
            }
            item {
                // Scrolls sideways rather than squeezing: with a fourth service the last chip was crushed
                // into a tall empty pill on a narrow phone.
                Row(
                    Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    ProviderFilter.entries.forEach { filter ->
                        SkinnedFilterChip(
                            selected = ui.providerFilter == filter,
                            onClick = { state.setFilter(filter) },
                            label = { Text(filter.label(), fontSize = 12.sp) },
                        )
                    }
                }
            }
            // A radio for each mood, sideways like the filters, and the radio starting or playing named under them.
            item(key = "home:moods") {
                val radio by state.radio.collectAsStateWithLifecycle()
                Row(
                    Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 2.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    app.noctorium.radio.Mood.entries.forEach { mood ->
                        SkinnedFilterChip(
                            selected = radio.name == "${mood.label} radio",
                            onClick = { state.startMoodRadio(mood) },
                            label = { Text(mood.label, fontSize = 12.sp) },
                        )
                    }
                }
                val said = when {
                    radio.starting -> t("Starting {0}…", radio.name)
                    radio.problem != null -> radio.problem
                    radio.name != null -> t("Playing {0}", radio.name)
                    else -> null
                }
                said?.let { Text(it, color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 12.sp, modifier = Modifier.padding(horizontal = 20.dp)) }
            }

            ui.errorMessage?.let { message ->
                item {
                    Text(
                        message,
                        color = MaterialTheme.colorScheme.error,
                        fontSize = 12.sp,
                        modifier = Modifier.padding(horizontal = 20.dp, vertical = 10.dp),
                    )
                }
            }

            // The listener's own row first: what they decided to keep within reach beats what happened to
            // be played last, which beats anything the services suggest.
            val pinned = if (HomePart.PINNED in hidden) {
                emptyList()
            } else {
                ui.pinnedTracks.filter {
                    ui.providerFilter == ProviderFilter.ALL || it.provider.name == ui.providerFilter.name
                }
            }
            if (pinned.isNotEmpty()) {
                item { TrackCarousel(t("Pinned"), t("Kept here by you"), pinned, state, preferences) }
            }
            if (recent.isNotEmpty()) {
                item { TrackCarousel(t("Jump back in"), t("Where you left off"), recent, state, preferences) }
            }
            if (showFriends && friends.isNotEmpty() && ui.providerFilter == ProviderFilter.ALL) {
                item { FriendsRow(friends, state) }
            }

            // No spinner for rows that would be taken away the moment they arrived.
            if (ui.homeLoading && ui.homeSections.isEmpty() && !servicesHidden) {
                item {
                    Box(Modifier.fillMaxWidth().padding(40.dp), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator(Modifier.size(28.dp), strokeWidth = 3.dp)
                    }
                }
            }

            items(sections.filter { it.matches(ui.providerFilter) }, key = HomeSection::id) { section ->
                // A row is one kind or the other. The services build them that way, and a strip mixing
                // cards that play with cards that open would make every tap a guess.
                if (section.playlists.isNotEmpty()) {
                    PlaylistCarousel(section.title, section.subtitle, section.playlists, state, preferences)
                } else {
                    TrackCarousel(section.title, section.subtitle, section.tracks, state, preferences)
                }
            }

            if (everythingHidden) {
                item {
                    EmptyNote(
                        t("Home is all put away"),
                        t("Every part of it is switched off. Bring back the ones you want under Settings, Customization, Home."),
                    )
                }
            } else if (!ui.homeLoading && sections.isEmpty() && recent.isEmpty()) {
                item {
                    EmptyNote(
                        t("Nothing here yet"),
                        t("Search for something, or connect an account under Settings to see your own music."),
                    )
                }
            }
        }
        }
    }
}

/**
 * A row of cards that scrolls sideways.
 *
 * The phone's answer to the desktop's shelf. Cards rather than rows because a horizontal strip is how a
 * phone shows "here are some things" without spending the whole screen on six of them.
 */
@Composable
private fun TrackCarousel(
    title: String,
    subtitle: String?,
    tracks: List<Track>,
    state: AppState,
    preferences: NoctoriumPreferences,
) {
    if (tracks.isEmpty()) return
    val width = if (preferences.homeLayout == HomeLayout.TILES) HOME_TILE else preferences.cardSize.phoneWidth() * preferences.density.coverScale
    val showBadges = preferences.badgePolicy.showsFor(tracks)
    Column(Modifier.padding(top = 14.dp)) {
        ShelfHeading(title, subtitle)
        Spacer(Modifier.height(10.dp))
        if (preferences.homeLayout == HomeLayout.COMPACT) {
            tracks.take(HOME_LIST_MOST).forEach { track ->
                HomeListRow(track.title, track.artistLine.ifBlank { track.provider.displayName }, { Artwork(track.artworkUrl, 46.dp, corner = 8.dp) }) { state.playFromHome(track, tracks) }
            }
            return@Column
        }
        LazyRow(
            contentPadding = PaddingValues(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            items(tracks, key = { it.queueKey }) { track ->
                Column(
                    Modifier
                        .width(width)
                        // As the listener chose: a radio from the song, or the rest of the shelf after it.
                        .clickable { state.playFromHome(track, tracks) },
                ) {
                    Box {
                        Artwork(track.artworkUrl, width, corner = 10.dp)
                        if (showBadges) ProviderBadge(track, Modifier.padding(6.dp), onArtwork = true)
                    }
                    Spacer(Modifier.height(6.dp))
                    Text(
                        track.title,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 13.sp,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        track.artistLine.ifBlank { track.provider.displayName },
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        fontSize = 11.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}

/** A row's name over it, the way every shelf on Home and in Search begins. */
@Composable
internal fun ShelfHeading(title: String, subtitle: String?) {
    Column(Modifier.padding(horizontal = 20.dp)) {
        Text(title, fontWeight = FontWeight.Bold, fontSize = 17.sp)
        subtitle?.let {
            Text(it, color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 11.sp)
        }
    }
}

/**
 * Asking for a name, and for which account it belongs to when there is more than one.
 *
 * Private, without asking. A playlist made on a phone in one tap is not one somebody meant to publish,
 * and making it public later is a choice they can go and make; the other way round is not recoverable.
 *
 * The chooser appears only when it is a real choice. Somebody signed into one service does not want to be
 * asked which one, and the caption says where the playlist will end up either way.
 *
 * With no account to offer, nothing is made. This used to fall back to YouTube Music, which made a SoundCloud
 * song's playlist on YouTube, empty, and would have handed YouTube anything else that had no account here.
 */
@OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
@Composable
private fun NewPlaylistDialog(
    services: List<ProviderType>,
    dismiss: () -> Unit,
    /** What a Noctorium playlist would be: where it is kept, or that somewhere has yet to be chosen. */
    noctoriumNote: String,
    /** Whether there is a Noctorium account to make one on with friends. */
    togetherReady: Boolean,
    create: (String, PlaylistChoice) -> Unit,
) {
    var name by remember { mutableStateOf("") }
    val choices = listOfNotNull(PlaylistChoice.Noctorium, PlaylistChoice.Local, PlaylistChoice.Together.takeIf { togetherReady }) + services.map(PlaylistChoice::OnService)
    var choice by remember { mutableStateOf<PlaylistChoice>(PlaylistChoice.Noctorium) }
    SkinnedAlertDialog(
        onDismissRequest = dismiss,
        title = t("New playlist"),
        text = {
            Column {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    singleLine = true,
                    label = { Text(t("Name")) },
                )
                Spacer(Modifier.height(12.dp))
                androidx.compose.foundation.layout.FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    choices.forEach { option ->
                        SkinnedFilterChip(
                            selected = option == choice,
                            onClick = { choice = option },
                            label = { Text(option.label) },
                        )
                    }
                }
                Spacer(Modifier.height(8.dp))
                Text(
                    when (val chosen = choice) {
                        PlaylistChoice.Noctorium -> noctoriumNote
                        PlaylistChoice.Local -> t("Stays on this phone only, any service.")
                        PlaylistChoice.Together -> t("You invite friends, and everybody adds songs.")
                        is PlaylistChoice.OnService -> t("Made on {0}, and private until you say otherwise.", chosen.service.displayName)
                    },
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    fontSize = 11.sp,
                )
            }
        },
        confirmButton = {
            SkinnedTextButton(
                enabled = name.isNotBlank(),
                onClick = { create(name.trim(), choice) },
            ) { Text(t("Create")) }
        },
        dismissButton = { SkinnedTextButton(dismiss) { Text(t("Cancel")) } },
    )
}

/** Where a new playlist is made: everywhere Noctorium is, on this phone only, or on a service's account. */
internal sealed interface PlaylistChoice {
    val label: String

    data object Noctorium : PlaylistChoice { override val label get() = t("Noctorium playlist") }
    data object Local : PlaylistChoice { override val label get() = t("Local playlist") }
    data object Together : PlaylistChoice { override val label get() = t("Together with friends") }
    data class OnService(val service: ProviderType) : PlaylistChoice { override val label get() = t("On {0}", service.displayName) }
}

/** The accounts a playlist can actually be made on, in the order the rest of the application names them. */
@Composable
private fun playlistServices(state: AppState): List<ProviderType> {
    val settings by state.settings.collectAsStateWithLifecycle()
    val likes by state.likes.collectAsStateWithLifecycle()
    return buildList {
        if (settings.preferences.youtubeCookies.cookieFile.isNotBlank()) add(ProviderType.YOUTUBE_MUSIC)
        // The session, not the cookie file: SoundCloud's playlists are written with the token, and a
        // saved file whose session has ended would offer a button that can only fail.
        if (likes.soundCloudReady) add(ProviderType.SOUNDCLOUD)
    }
}

/**
 * A row of playlist and album cards, which open rather than play.
 *
 * Most of what a service puts on its home page is this: the mixes it has made, the albums it thinks are
 * worth a look. A card leads to the playlist screen the library already uses, which is why tapping one
 * also moves to the library -- that screen lives there, and opening something the listener cannot see
 * would be the same as doing nothing.
 *
 * An artist is a card too, from a search of Bandcamp, Spotify, Apple Music, Deezer or Tidal: opened, it is
 * everything they have put out, or their most played.
 * It is drawn round and says "Artist", so it is not mistaken for one record of theirs.
 */
@Composable
internal fun PlaylistCarousel(
    title: String,
    subtitle: String?,
    playlists: List<Playlist>,
    state: AppState,
    preferences: NoctoriumPreferences,
) {
    // Once each: a service that lists the same album twice would otherwise stop the row with a repeated key.
    val shown = remember(playlists) { playlists.distinctBy(Playlist::playlistKey) }
    if (shown.isEmpty()) return
    val width = if (preferences.homeLayout == HomeLayout.TILES) HOME_TILE else preferences.cardSize.phoneWidth() * preferences.density.coverScale
    // A Hybrid search's albums and artists come from several services, as a mixed shelf's songs do.
    val showBadges = preferences.badgePolicy.showsForServices(shown.map(Playlist::provider))
    Column(Modifier.padding(top = 14.dp)) {
        ShelfHeading(title, subtitle)
        Spacer(Modifier.height(10.dp))
        if (preferences.homeLayout == HomeLayout.COMPACT) {
            shown.take(HOME_LIST_MOST).forEach { playlist ->
                HomeListRow(playlist.title, playlist.ownerName, { Artwork(playlist.artworkUrl, 46.dp, corner = if (isArtistPlaylist(playlist)) 23.dp else 8.dp) }) {
                    state.openPlaylist(playlist)
                    state.navigate(Destination.LIBRARY)
                }
            }
            return@Column
        }
        LazyRow(
            contentPadding = PaddingValues(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            items(shown, key = Playlist::playlistKey) { playlist ->
                val artist = isArtistPlaylist(playlist)
                Column(
                    Modifier
                        .width(width)
                        .clickable {
                            state.openPlaylist(playlist)
                            state.navigate(Destination.LIBRARY)
                        },
                ) {
                    Box {
                        Artwork(playlist.artworkUrl, width, corner = if (artist) width / 2 else 10.dp)
                        // On a round artist, where the circle is, rather than out in the corner beyond it.
                        if (showBadges) {
                            ProviderBadge(playlist.provider, Modifier.padding(if (artist) width * ROUND_BADGE_INSET else 6.dp), onArtwork = true)
                        }
                    }
                    Spacer(Modifier.height(6.dp))
                    Text(
                        playlist.title,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 13.sp,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        cardCaption(playlist),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        fontSize = 11.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}

/**
 * Liked songs as the library heads them, all of them or a service's: a wide card in the theme's colours, a heart, the collection's name
 * as the service calls it -- Liked Music, Liked tracks, Liked Songs -- and whose it is.
 */
/** What the heart does to a song, said of the service it goes to, or of Noctorium's own Likes where it goes to none. */
internal fun likeLabel(track: Track, liked: Boolean, likes: app.noctorium.core.LikeState): String = when {
    liked -> t("Remove from likes")
    likes.onService(track) -> t("Like on {0}", track.provider.displayName)
    else -> t("Add to Likes")
}

@Composable
internal fun LikedCard(title: String, about: List<String>, open: () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    Box(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 5.dp)
            .height(84.dp)
            .clip(RoundedCornerShape(18.dp))
            .background(androidx.compose.ui.graphics.Brush.linearGradient(listOf(scheme.primary.copy(alpha = .9f), scheme.tertiary.copy(alpha = .6f), scheme.primaryContainer)))
            .clickable(onClick = open),
    ) {
        Row(Modifier.fillMaxSize().padding(horizontal = 16.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier.size(52.dp).clip(RoundedCornerShape(14.dp)).background(scheme.onPrimary.copy(alpha = .18f)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(Glyph.FAVORITE.image, null, Modifier.size(28.dp), tint = scheme.onPrimary)
            }
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f)) {
                Text(title, color = scheme.onPrimary, fontSize = 18.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(
                    about.joinToString(" · "),
                    color = scheme.onPrimary.copy(alpha = .85f),
                    fontSize = 12.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Icon(Glyph.PLAY_ARROW.image, null, Modifier.size(24.dp), tint = scheme.onPrimary.copy(alpha = .9f))
        }
    }
}

/**
 * Home's pull: a drag down with Home already at its top, past [PULL_TO_SEARCH], calls [reveal]. Only a finger's own
 * drag counts -- a fling that runs into the top is not a pull.
 */
@Composable
internal fun rememberPullToSearch(list: androidx.compose.foundation.lazy.LazyListState, reveal: () -> Unit): NestedScrollConnection {
    val threshold = with(androidx.compose.ui.platform.LocalDensity.current) { PULL_TO_SEARCH.toPx() }
    val onReveal by androidx.compose.runtime.rememberUpdatedState(reveal)
    return remember(list, threshold) {
        object : NestedScrollConnection {
            var pulled = 0f

            // Whether the list has run into its top: scroll was left over going down. Android's stretch then takes
            // every further pull itself, so from there the pull is counted before the list sees it.
            var atTop = false

            fun add(amount: Float) {
                pulled += amount
                if (pulled >= threshold) {
                    pulled = 0f
                    atTop = false
                    onReveal()
                }
            }

            override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
                if (source != NestedScrollSource.UserInput) return Offset.Zero
                if (available.y < 0f) pulled = 0f
                else if (atTop && available.y > 0f) add(available.y)
                return Offset.Zero
            }

            override fun onPostScroll(consumed: Offset, available: Offset, source: NestedScrollSource): Offset {
                if (source != NestedScrollSource.UserInput) return Offset.Zero
                // Scroll left over going down is a list already at its top. (Not canScrollBackward: the bar's own
                // item is empty while hidden, and an empty first item is not counted as the first one seen.)
                if (consumed.y != 0f) atTop = false
                if (available.y > 0f && !atTop) {
                    atTop = true
                    add(available.y)
                }
                return Offset.Zero
            }

            override suspend fun onPreFling(available: androidx.compose.ui.unit.Velocity): androidx.compose.ui.unit.Velocity {
                pulled = 0f
                atTop = false
                return androidx.compose.ui.unit.Velocity.Zero
            }
        }
    }
}

/** How far Home is pulled down, at its top, to show its search bar. */
private val PULL_TO_SEARCH = 64.dp

/**
 * The search bar a pull shows on Home: typing searches as the Search page does, the first songs (or stations,
 * artists and playlists, by the kind chosen) are listed under it to play or open, and "All results" goes to Search.
 */
@Composable
private fun HomeSearchBar(state: AppState, close: () -> Unit) {
    val ui by state.ui.collectAsStateWithLifecycle()
    val playback by state.playback.collectAsStateWithLifecycle()
    var text by remember { mutableStateOf("") }
    val focus = remember { androidx.compose.ui.focus.FocusRequester() }
    androidx.compose.runtime.LaunchedEffect(Unit) { runCatching { focus.requestFocus() } }
    val keyboard = androidx.compose.ui.platform.LocalSoftwareKeyboardController.current
    Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp)) {
        // Where the bar searches and what it looks for, as two small menus: the services (Hybrid, YouTube Music,
        // SoundCloud...) and Music, Radio, Artists or Playlists. Radio has its stations from everywhere, so no service.
        Row(Modifier.fillMaxWidth().padding(bottom = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            if (ui.searchKind != SearchKind.RADIO && ui.searchKind != SearchKind.LYRICS && ui.searchKind != SearchKind.USERS) {
                SearchModePill(ui.searchMode, state::setSearchMode)
                Spacer(Modifier.width(8.dp))
            }
            SearchKindPill(ui.searchKind, state::setSearchKind, kinds = state.searchKinds())
        }
        OutlinedTextField(
            text,
            { typed ->
                text = typed
                state.search(typed)
            },
            placeholder = { Text(ui.searchKind.placeholder(), maxLines = 1, overflow = TextOverflow.Ellipsis) },
            leadingIcon = { Icon(ui.searchKind.glyph().image, null, Modifier.size(20.dp)) },
            trailingIcon = {
                IconButton({
                    keyboard?.hide()
                    close()
                }) { Icon(Glyph.CLOSE.image, t("Close search")) }
            },
            singleLine = true,
            shape = RoundedCornerShape(16.dp),
            colors = searchFieldColours(),
            keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(imeAction = androidx.compose.ui.text.input.ImeAction.Search),
            keyboardActions = androidx.compose.foundation.text.KeyboardActions(onSearch = {
                keyboard?.hide()
                if (state.openSearchLink(text)) close() else state.navigate(Destination.SEARCH)
            }),
            modifier = Modifier.fillMaxWidth().glassField(16.dp).focusRequester(focus),
        )
        val current = ui.searchQuery == text && text.isNotBlank()
        if (current && ui.searchLoading && ui.searchResults.tracks.isEmpty() && ui.searchResults.playlists.isEmpty() && ui.radioStations.isEmpty()) {
            androidx.compose.material3.LinearProgressIndicator(Modifier.fillMaxWidth().padding(top = 8.dp))
        }
        if (current) {
            when (ui.searchKind) {
                SearchKind.MUSIC, SearchKind.LYRICS -> ui.searchResults.tracks.take(HOME_SEARCH_RESULTS).forEach { track ->
                    TrackRow(track, state, isCurrent = playback.track?.queueKey == track.queueKey) {
                        keyboard?.hide()
                        state.playFromSearch(track, ui.searchResults.tracks)
                    }
                }
                SearchKind.RADIO -> ui.radioStations.take(HOME_SEARCH_RESULTS).forEach { station ->
                    TrackRow(station, state, isCurrent = playback.track?.queueKey == station.queueKey) {
                        keyboard?.hide()
                        state.playStation(station)
                    }
                }
                SearchKind.ARTISTS, SearchKind.PLAYLISTS -> ui.searchResults.playlists.distinctBy { it.playlistKey }.take(HOME_SEARCH_RESULTS).forEach { playlist ->
                    PlaylistRow(
                        title = playlist.title,
                        detail = listOfNotNull(playlist.ownerName.takeIf { !playlist.isArtistPage() }, playlist.provider.displayName).joinToString(" · "),
                        artworkUrl = playlist.artworkUrl,
                    ) {
                        keyboard?.hide()
                        state.openPlaylist(playlist)
                        state.navigate(Destination.LIBRARY)
                    }
                }
                // People, and a profile, need the Search page's room: "All results" opens it.
                SearchKind.USERS -> Unit
            }
            androidx.compose.material3.TextButton({
                keyboard?.hide()
                state.navigate(Destination.SEARCH)
            }) { Text(t("All results")) }
        }
    }
}

/** Which services a search asks, as a small menu: Hybrid, YouTube Music, SoundCloud and the rest. */
@Composable
internal fun SearchModePill(mode: SearchMode, choose: (SearchMode) -> Unit) {
    var open by remember { mutableStateOf(false) }
    val accent = MaterialTheme.colorScheme.primary
    Box {
        Row(
            Modifier
                .clip(RoundedCornerShape(8.dp))
                .clickable { open = true }
                .padding(start = 4.dp, end = 2.dp, top = 6.dp, bottom = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(Glyph.SEARCH.image, null, Modifier.size(14.dp), tint = accent)
            Spacer(Modifier.width(4.dp))
            Text(mode.displayName, fontSize = 13.sp, fontWeight = FontWeight.Medium, color = accent)
            Icon(Glyph.EXPAND_MORE.image, t("Which services"), Modifier.size(16.dp), tint = accent)
        }
        DropdownMenu(open, { open = false }) {
            SearchMode.entries.forEach { option ->
                DropdownMenuItem(
                    text = { Text(option.displayName, fontWeight = if (option == mode) FontWeight.SemiBold else FontWeight.Normal) },
                    onClick = {
                        open = false
                        choose(option)
                    },
                    trailingIcon = { if (option == mode) Icon(Glyph.CHECK.image, null, tint = accent) },
                )
            }
        }
    }
}

/** How many results the bar a pull shows lists before "All results". */
private const val HOME_SEARCH_RESULTS = 5

private fun HomeSection.matches(filter: ProviderFilter): Boolean = filter.matches(provider)

private fun ProviderFilter.label(): String = displayName

/**
 * How far in from the corner of a round artist's card its badge sits, as a share of the card's width: about where
 * the circle crosses the diagonal, a seventh of the way in, a little less so the badge rests on the rim.
 */
private const val ROUND_BADGE_INSET = .12f

private fun greeting(): String = when (java.time.LocalTime.now().hour) {
    in 5..11 -> t("Good morning")
    in 12..17 -> t("Good afternoon")
    in 18..22 -> t("Good evening")
    else -> t("Still up")
}

// --- Search ---

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun SearchScreen(state: AppState) {
    val ui by state.ui.collectAsStateWithLifecycle()
    val playback by state.playback.collectAsStateWithLifecycle()
    val settings by state.settings.collectAsStateWithLifecycle()

    ScreenScaffold {
        // Music or Radio, small, beside the heading and above the box: what the page searches, with the box
        // left to be a box.
        ScreenTitle(
            t("Search"),
            close = { state.navigate(Destination.HOME) },
            beside = { SearchKindPill(ui.searchKind, state::setSearchKind, kinds = state.searchKinds()) },
        )
        OutlinedTextField(
            ui.searchQuery,
            state::search,
            // What to type rather than where it goes: the chips below say where, and a list of services
            // here went out of date the moment a third arrived.
            placeholder = { Text(ui.searchKind.placeholder(), maxLines = 1, overflow = TextOverflow.Ellipsis) },
            leadingIcon = { Icon(Glyph.SEARCH.image, null, Modifier.size(20.dp)) },
            trailingIcon = {
                if (ui.searchLoading) CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp)
            },
            singleLine = true,
            shape = if (LocalGlassButtons.current) RoundedCornerShape(16.dp) else OutlinedTextFieldDefaults.shape,
            colors = searchFieldColours(),
            // Search on the keyboard: a link in the box plays, as the Link page would.
            keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(imeAction = androidx.compose.ui.text.input.ImeAction.Search),
            keyboardActions = androidx.compose.foundation.text.KeyboardActions(onSearch = { state.openSearchLink(ui.searchQuery) }),
            modifier = Modifier.padding(horizontal = 16.dp).fillMaxWidth().glassField(16.dp),
        )
        Spacer(Modifier.height(8.dp))

        // A TikTok link is not searched: its song is found and put in "From TikTok", said here as it goes.
        if (app.noctorium.social.TikTok.findLink(ui.searchQuery) != null) {
            TikTokCard(state)
            return@ScreenScaffold
        }

        if (ui.searchKind == SearchKind.RADIO) {
            // Where the stations are from, in place of the services: Radio Browser is the only one asked.
            RadioCountryPicker(ui, state::setRadioCountry, Modifier.padding(horizontal = 16.dp))
            Spacer(Modifier.height(8.dp))
            RadioResults(ui, state, playback.track)
            return@ScreenScaffold
        }

        if (ui.searchKind == SearchKind.USERS) {
            Column(Modifier.verticalScroll(rememberScrollState()).padding(bottom = 24.dp)) { UsersResults(state) }
            return@ScreenScaffold
        }

        /*
         * Which services get asked, rather than which answers get kept.
         *
         * This started as a phone-only setting that filtered the results after they arrived, which was
         * worse in both directions: asking SoundCloud for twenty tracks and showing the four that came
         * from it is not a SoundCloud search, and it cost a YouTube request nobody wanted. core already
         * had a mode that aims the request, including YouTube videos, which the filter could not express
         * at all.
         */
        // A line of lyrics goes to YouTube Music whatever is chosen here, so the choice is not offered.
        if (ui.searchKind != SearchKind.LYRICS) FlowRow(
            Modifier.fillMaxWidth().padding(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            SearchMode.entries.forEach { mode ->
                SkinnedFilterChip(
                    selected = ui.searchMode == mode,
                    onClick = { state.setSearchMode(mode) },
                    label = { Text(mode.displayName, fontSize = 11.sp) },
                )
            }
        }
        Spacer(Modifier.height(8.dp))

        val results = ui.searchResults.tracks
        // Albums and artists, from the services that answer with them -- Bandcamp's, Spotify's, Apple Music's,
        // Deezer's and Tidal's releases and the people behind them. They open as playlists, the way an album on
        // Home does.
        val releases = ui.searchResults.playlists
        val signInFirst = searchSignInHint(ui.searchMode, settings.spotify.connected, settings.tidal.readsCatalogue)
        when {
            ui.searchQuery.isBlank() -> EmptyNote(
                t("Find something"),
                signInFirst ?: t("Most services answer a search without an account, so this works straight away."),
            )
            // A link is played, not searched for: say so rather than "Nothing found" under the song it started.
            results.isEmpty() && releases.isEmpty() && !ui.searchLoading && app.noctorium.domain.hasMusicLink(ui.searchQuery) -> EmptyNote(
                t("A music link"),
                ui.errorMessage ?: t("Press Search on the keyboard to play it, if it is not playing already."),
            )
            results.isEmpty() && releases.isEmpty() && !ui.searchLoading -> EmptyNote(
                t("Nothing found"),
                // Why, when a service said: a search a service refused is not one where nothing matched.
                ui.errorMessage ?: signInFirst ?: t("Nothing matched \"{0}\".", ui.searchQuery),
            )
            // A Playlists search: one row each, with whose it is and where from.
            ui.searchKind == SearchKind.PLAYLISTS -> LazyColumn(Modifier.skinList(), contentPadding = chromePadding(24.dp)) {
                items(releases.distinctBy { it.playlistKey }, key = { it.playlistKey }) { playlist ->
                    PlaylistRow(
                        title = playlist.title,
                        detail = listOfNotNull(playlist.ownerName, playlist.provider.displayName, playlist.trackCount?.let(::pluralTracks)).joinToString(" · "),
                        artworkUrl = playlist.artworkUrl,
                    ) {
                        state.openPlaylist(playlist)
                        state.navigate(Destination.LIBRARY)
                    }
                }
            }
            else -> LazyColumn(Modifier.skinList(), contentPadding = chromePadding(24.dp)) {
                if (releases.isNotEmpty()) {
                    item(key = "search:releases") {
                        PlaylistCarousel(
                            if (releases.all { it.isArtistPage() }) t("Artists") else t("Albums and artists"),
                            servicesNamed(releases.map { it.provider }),
                            releases,
                            state,
                            settings.preferences,
                        )
                    }
                    if (results.isNotEmpty()) {
                        item(key = "search:songs") {
                            Box(Modifier.padding(top = 18.dp, bottom = 4.dp)) { ShelfHeading(t("Songs"), null) }
                        }
                    }
                }
                items(results, key = { it.queueKey }) { track ->
                    TrackRow(
                        track,
                        state,
                        isCurrent = playback.track?.queueKey == track.queueKey,
                    ) { state.playFromSearch(track, results) }
                }
            }
        }
    }
}

// --- Library ---

@Composable
internal fun LibraryScreen(state: AppState) {
    val unordered by state.library.collectAsStateWithLifecycle()
    val preferences = state.settings.collectAsStateWithLifecycle().value.preferences
    val pinned = preferences.pinnedPlaylists
    // Pinned first, then the latest played: see LibraryState.ordered.
    val library = remember(unordered, pinned, preferences.playlistPlayedAt) { unordered.ordered(preferences) }
    val downloads by state.downloadState.collectAsStateWithLifecycle()

    // Opening the library is what asks for it; the state itself decides whether that means a fetch.
    androidx.compose.runtime.LaunchedEffect(Unit) { state.refreshLibrary() }

    val services = playlistServices(state)

    // Into a playlist from the right and back out to the list, as Settings does.
    val view = library.openPlaylist?.let { "playlist:${it.playlistKey}" }
        ?: library.openLocalPlaylist?.let { "local:${it.id}" }
        ?: "list"
    MotionContent(view, Modifier.fillMaxSize(), kind = MotionKind.PAGE, forward = { _, to -> to != "list" }) { shown ->
        // Kept once let go of, so a page sliding away still shows what it showed.
        val service = rememberLast(library.openPlaylist?.takeIf { "playlist:${it.playlistKey}" == shown })
        val local = rememberLast(library.openLocalPlaylist?.takeIf { "local:${it.id}" == shown })
        when {
            shown.startsWith("playlist:") -> service?.let {
                // An artist has a page of their own, not a playlist's.
                val artist = library.openArtist?.takeIf { _ -> library.openPlaylist?.playlistKey == it.playlistKey }
                if (artist != null) ArtistScreen(it, artist, library.openPlaylistLoading, library.openPlaylistError, state)
                else PlaylistScreen(it, library.openPlaylistLoading, library.openPlaylistError, library.notice, library.noticeIsProblem, state)
            }
            shown.startsWith("local:") -> local?.let { LocalPlaylistScreen(it, library.notice, services, state) }
            else -> LibraryList(library, downloads, services, state, pinned)
        }
    }
}

/** The library itself: what is kept on the phone, the playlists made here, and the ones from the accounts. */
@Composable
private fun LibraryList(
    library: app.noctorium.core.LibraryState,
    downloads: app.noctorium.downloads.DownloadsState,
    services: List<ProviderType>,
    state: AppState,
    pinned: List<String>,
) {
    var naming by remember { mutableStateOf(false) }
    var smart by remember { mutableStateOf(false) }
    val invites by state.playlistInvites.collectAsStateWithLifecycle()
    if (smart) {
        SmartPlaylistDialog(t("New smart playlist"), "", app.noctorium.playlists.SmartRules(), readyMade = true) { name, rules ->
            smart = false
            if (name != null && rules != null) state.createSmartPlaylist(name, rules)?.let(state::openLocalPlaylist)
        }
    }
    if (naming) {
        val sync by state.playlistSyncState.collectAsStateWithLifecycle()
        NewPlaylistDialog(
            services = services,
            dismiss = { naming = false },
            noctoriumNote = noctoriumPlaylistNote(sync),
            togetherReady = state.account.collectAsStateWithLifecycle().value.user != null,
            create = { name, choice ->
                when (choice) {
                    PlaylistChoice.Noctorium -> state.createPlaylist(name, noctorium = true)
                    PlaylistChoice.Local -> state.createPlaylist(name)
                    PlaylistChoice.Together -> state.createSharedPlaylist(name)
                    is PlaylistChoice.OnService -> state.createPlaylist(name, choice.service)
                }
                naming = false
            },
        )
    }

    ScreenScaffold {
        ScreenTitle(t("Library"), t("Your playlists, and what is kept on this phone"), close = { state.navigate(Destination.HOME) }) {
            // Only where there is an account to make one on. A button that can only explain why it does
            // not work is worse than no button.
            // Always: a Noctorium or local playlist needs no account, as only a service's playlist once did.
            run {
                IconButton({ naming = true }) { Icon(Glyph.ADD.image, t("New playlist")) }
                IconButton({ smart = true }) { Icon(Glyph.TUNE.image, t("New smart playlist")) }
            }
            IconButton({ state.refreshLibrary(force = true) }) { Icon(Glyph.REFRESH.image, t("Reload")) }
        }

        LazyColumn(Modifier.skinList(), contentPadding = chromePadding(24.dp)) {
            // Every liked song first, then each service's own, as wide cards: what is opened most, found first.
            library.likes?.let { likes ->
                item(key = "likes") { LikedCard(likes.title, listOf(pluralTracks(likes.trackCount), t("All in one place"))) { state.openLocalPlaylist(likes) } }
            }
            library.playlists.filter { it.isLikedCollection() }.forEach { liked ->
                item(key = "liked:" + liked.playlistKey) { LikedCard(liked.title, listOfNotNull(liked.provider.displayName, liked.trackCount?.let(::pluralTracks))) { state.openPlaylist(liked) } }
            }
            if (downloads.entries.isNotEmpty() || downloads.active.isNotEmpty()) {
                item { DownloadsCard(downloads, state) }
            }

            library.notice?.let { notice ->
                item {
                    Text(
                        notice,
                        color = MaterialTheme.colorScheme.primary,
                        fontSize = 12.sp,
                        modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp),
                    )
                }
            }

            items(invites, key = { "invite:" + it.id }) { PlaylistInviteCard(it, state) }
            if (library.madeHere.isNotEmpty()) {
                item { SectionHeading(t("Made in Noctorium")) }
                items(library.madeHere, key = { it.id }) { playlist ->
                    PlaylistRow(
                        title = playlist.title,
                        // A Noctorium playlist may have been made on another device, so "made here" is not said of one.
                        detail = if (playlist.smart != null) t("Smart playlist{0}", (if (playlist.synced) t(" · Noctorium playlist") else ""))
                        else pluralTracks(playlist.trackCount) + " · " +
                            if (playlist.shared != null) playlist.shared!!.line
                            else if (playlist.synced && playlist.importedFrom == null) t("Noctorium playlist")
                            else (if (playlist.synced) t("Noctorium playlist · ") else "") + localPlaylistOrigin(playlist),
                        artworkUrl = null,
                        pinned = playlist.libraryKey in pinned,
                        pin = { state.togglePin(playlist.libraryKey) },
                    ) { state.openLocalPlaylist(playlist) }
                }
            }

            when {
                library.loading && library.playlists.isEmpty() -> item {
                    Box(Modifier.fillMaxWidth().padding(40.dp), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator(Modifier.size(28.dp), strokeWidth = 3.dp)
                    }
                }
                library.playlists.isEmpty() && library.localPlaylists.isEmpty() -> item {
                    EmptyNote(
                        t("No playlists yet"),
                        library.errorMessage
                            ?: t("Make one with + above -- a Noctorium playlist is on every device you use Noctorium on. Or connect YouTube Music, SoundCloud, Spotify, Apple Music or Tidal under Settings to see yours from there."),
                    )
                }
                // Only playlists of this phone's own: nothing from an account to list under them.
                library.playlists.isEmpty() -> {}
                else -> {
                    // A service that could not be read, above the ones that could: otherwise a Spotify that
                    // refused sits silently behind a list of SoundCloud playlists, as though it had none.
                    library.errorMessage?.let { message ->
                        item {
                            Text(
                                message,
                                color = MaterialTheme.colorScheme.error,
                                fontSize = 12.sp,
                                modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp),
                            )
                        }
                    }
                    item { SectionHeading(t("From your accounts")) }
                    items(library.playlists.filterNot { it.isLikedCollection() }, key = { it.playlistKey }) { playlist ->
                        PlaylistRow(
                            title = playlist.title,
                            // An album or an artist saved on Deezer, Tidal or Apple Music says so, among the playlists.
                            detail = playlistLine(
                                playlist,
                                playlist.shownVisibility?.takeIf { it != PlaylistVisibility.PUBLIC }?.displayName,
                                playlist.trackCount?.let(::pluralTracks),
                            ),
                            artworkUrl = playlist.artworkUrl,
                            pinned = playlist.libraryKey in pinned,
                            pin = { state.togglePin(playlist.libraryKey) },
                        ) { state.openPlaylist(playlist) }
                    }
                }
            }
        }
    }
}

@Composable
private fun SectionHeading(text: String) {
    Text(
        text,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        fontSize = 12.sp,
        fontWeight = FontWeight.SemiBold,
        modifier = Modifier.padding(start = 20.dp, top = 16.dp, bottom = 6.dp),
    )
}

@Composable
private fun PlaylistRow(
    title: String,
    detail: String,
    artworkUrl: String?,
    pinned: Boolean = false,
    pin: (() -> Unit)? = null,
    open: () -> Unit,
) {
    Row(
        Modifier.fillMaxWidth().clickable(onClick = open).padding(horizontal = 16.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Artwork(artworkUrl, 52.dp)
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(title, fontWeight = FontWeight.SemiBold, fontSize = 15.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            // Two lines, so that a public Spotify playlist's note that it is only the first hundred songs, which comes
            // last, after the service, the count and whose it is, is not the part cut off.
            Text(
                detail,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                fontSize = 12.sp,
                lineHeight = 16.sp,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
        // Pins the playlist to the top of the Library: lit while it is pinned.
        if (pin != null) IconButton(pin) {
            Icon(
                if (pinned) Glyph.PUSH_PIN.image else Glyph.PUSH_PIN_OUTLINE.image,
                if (pinned) t("Unpin") else t("Pin to the top"),
                tint = if (pinned) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

/** One playlist, opened. Loads in two passes the way the desktop does, so it appears before it is complete. */
@Composable
private fun PlaylistScreen(playlist: Playlist, loading: Boolean, error: String?, notice: String?, noticeIsProblem: Boolean, state: AppState) {
    val playback by state.playback.collectAsStateWithLifecycle()
    val downloads by state.downloadState.collectAsStateWithLifecycle()

    ScreenScaffold {
        val subtitle = playlistLine(playlist)
        val actions: @Composable () -> Unit = {
            if (playlist.tracks.isNotEmpty()) {
                // The whole playlist kept in one tap, and greyed out once there is nothing left to keep. Not
                // there at all for a Bandcamp album, none of which may be kept: those lead to
                // their page instead.
                val missing = downloadsWanted(playlist.tracks, state::canKeep) {
                    downloads.isDownloaded(state.downloadableTrack(it))
                }
                if (missing != null) {
                    IconButton({ state.downloadAll(playlist.tracks) }, enabled = missing > 0) {
                        Icon(
                            if (missing > 0) Glyph.DOWNLOAD.image else Glyph.DOWNLOAD_DONE.image,
                            if (missing > 0) t("Download {0}", missing) else t("All downloaded"),
                        )
                    }
                }
                IconButton({ state.playPlaylist(playlist) }) { Icon(Glyph.PLAY_ARROW.image, t("Play this playlist")) }
            }
        }
        // A window's title bar under the Windows skins, closed by its cross; the row it always was otherwise.
        if (LocalSkin.current != ThemeSkin.STANDARD) {
            SkinScreenTitle(playlist.title, subtitle, state::closePlaylist) { Row { actions() } }
        } else {
            Row(
                Modifier.fillMaxWidth().padding(start = 4.dp, end = 12.dp, top = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(state::closePlaylist) { Icon(Glyph.ARROW_BACK.image, t("Back to the library")) }
                Column(Modifier.weight(1f)) {
                    Text(playlist.title, fontSize = 20.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(
                        subtitle,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        fontSize = 12.sp,
                    )
                }
                actions()
            }
        }

        // The account's own playlists can have who sees them changed, be renamed and deleted from here. A YouTube
        // playlist's own page says whether it is the listener's, and that page is what is loading, so its controls
        // wait for it rather than standing on somebody else's playlist for the second it takes.
        val youTube = playlist.provider == ProviderType.YOUTUBE_MUSIC || playlist.provider == ProviderType.YOUTUBE_VIDEO
        if (playlist.editableOnService() && !(youTube && loading)) ServicePlaylistControls(playlist, notice, state)
        servicePage(playlist.provider, playlist.sourceUrl)?.let { page ->
            ServicePageAction(openOnLabel(playlist.provider), page, state)
        }
        notice?.let {
            Text(
                it,
                // A change the service turned down reads as one, not in the colour of one that went through.
                color = if (noticeIsProblem) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary,
                fontSize = 12.sp,
                modifier = Modifier.padding(horizontal = 20.dp, vertical = 6.dp),
            )
        }

        error?.let {
            Text(it, color = MaterialTheme.colorScheme.error, fontSize = 12.sp, modifier = Modifier.padding(20.dp))
        }

        when {
            loading && playlist.tracks.isEmpty() -> Box(
                Modifier.fillMaxWidth().padding(40.dp),
                contentAlignment = Alignment.Center,
            ) { CircularProgressIndicator(Modifier.size(28.dp), strokeWidth = 3.dp) }

            playlist.tracks.isEmpty() -> EmptyNote(t("Nothing in here"), t("This playlist came back empty."))

            else -> LazyColumn(Modifier.skinList(), contentPadding = chromePadding(24.dp)) {
                // The account's own YouTube playlists can be put in order from here, as on YouTube Music.
                val reorderable = (playlist.provider == ProviderType.YOUTUBE_MUSIC || playlist.provider == ProviderType.YOUTUBE_VIDEO) &&
                    (playlist.id.startsWith("PL") || playlist.id.startsWith("VL"))
                itemsIndexed(playlist.tracks, key = { _, track -> track.queueKey }) { index, track ->
                    // Rows glide to their new places when one moves or is taken out, instead of jumping.
                    Box(if (LocalMotion.current) Modifier.animateItem() else Modifier) {
                        TrackRow(
                            track,
                            state,
                            isCurrent = playback.track?.queueKey == track.queueKey,
                            trailing = if (!reorderable) null else {
                                {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        IconButton({ state.moveInYouTubePlaylist(index, index - 1) }, enabled = index > 0, modifier = Modifier.size(36.dp)) {
                                            Icon(Glyph.KEYBOARD_ARROW_UP.image, t("Move up"))
                                        }
                                        IconButton(
                                            { state.moveInYouTubePlaylist(index, index + 1) },
                                            enabled = index < playlist.tracks.lastIndex,
                                            modifier = Modifier.size(36.dp),
                                        ) { Icon(Glyph.KEYBOARD_ARROW_DOWN.image, t("Move down")) }
                                        TrackMenuButton(track, state)
                                    }
                                }
                            },
                        ) { state.playPlaylist(playlist, startAt = track) }
                    }
                }
            }
        }
    }
}

/** What is kept on the phone, and what is arriving. */
@Composable
private fun DownloadsCard(downloads: app.noctorium.downloads.DownloadsState, state: AppState) {
    Surface(
        color = cardColour(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = .45f)),
        shape = RoundedCornerShape(14.dp),
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
    ) {
        Column(Modifier.padding(14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Glyph.DOWNLOAD_DONE.image, null, Modifier.size(20.dp), tint = MaterialTheme.colorScheme.primary)
                Spacer(Modifier.width(10.dp))
                Column(Modifier.weight(1f)) {
                    Text(t("Available offline"), fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
                    Text(
                        pluralTracks(downloads.entries.size) +
                            if (downloads.active.isNotEmpty()) t(" · {0} on the way", downloads.active.size) else "",
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        fontSize = 11.sp,
                    )
                }
                if (downloads.entries.isNotEmpty()) {
                    IconButton({ state.playDownloads() }) { Icon(Glyph.PLAY_ARROW.image, t("Play downloads")) }
                }
            }
            downloads.active.forEach { job ->
                Spacer(Modifier.height(8.dp))
                Text(job.track.title, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Spacer(Modifier.height(4.dp))
                if (job.stage == DownloadStage.FAILED) {
                    Text(
                        job.detail ?: t("Could not download this one."),
                        color = MaterialTheme.colorScheme.error,
                        fontSize = 11.sp,
                    )
                } else {
                    LinearProgressIndicator(
                        progress = { job.progress },
                        modifier = Modifier.fillMaxWidth().height(3.dp),
                    )
                }
            }
        }
    }
}

/** A search box's colours: its own outline, or under glass only a faint one while typing, the glass being the box. */
@Composable
private fun searchFieldColours() = if (LocalGlassButtons.current) {
    OutlinedTextFieldDefaults.colors(
        unfocusedBorderColor = Color.Transparent,
        focusedBorderColor = MaterialTheme.colorScheme.primary.copy(alpha = .55f),
        unfocusedContainerColor = Color.Transparent,
        focusedContainerColor = Color.Transparent,
    )
} else {
    OutlinedTextFieldDefaults.colors()
}

// --- The menu every track row carries ---

/**
 * A list with things of its own to do with the track puts them around the track's: [first] before everything -- the
 * history's Play -- and [last] after it, where taking the track out of that list goes. Each is handed what closes
 * the menu.
 */
@Composable
internal fun TrackMenuButton(
    track: Track,
    state: AppState,
    first: @Composable (close: () -> Unit) -> Unit = {},
    last: @Composable (close: () -> Unit) -> Unit = {},
) {
    var open by remember { mutableStateOf(false) }
    var editOpen by remember { mutableStateOf(false) }
    val likes by state.likes.collectAsStateWithLifecycle()
    val downloads by state.downloadState.collectAsStateWithLifecycle()
    val ui by state.ui.collectAsStateWithLifecycle()
    val onDisk = state.downloadableTrack(track)
    val job = downloads.jobFor(onDisk)
    val kept = downloads.isDownloaded(onDisk)
    // A Bandcamp song is heard here and kept nowhere, so its menu leads to its page instead of to a
    // download.
    val keepable = state.canKeep(track)
    val pinned = ui.pinnedTracks.any { it.queueKey == track.queueKey }

    var addOpen by remember { mutableStateOf(false) }
    val context = androidx.compose.ui.platform.LocalContext.current
    val scope = androidx.compose.runtime.rememberCoroutineScope()

    if (editOpen) {
        EditTrackDialog(track, ui.trackEdits[track.queueKey], state) { editOpen = false }
    }
    if (addOpen) {
        AddToPlaylistDialog(track, state) { addOpen = false }
    }

    // The sheet is the default; the old drop-down for anyone who asked for it back, and under the Windows themes,
    // whose menus were drop-downs.
    val settings by state.settings.collectAsStateWithLifecycle()
    val sheet = settings.preferences.phone.trackMenuStyle == app.noctorium.settings.TrackMenuStyle.SHEET &&
        LocalSkin.current == ThemeSkin.STANDARD
    val canAddToPlaylist = playlistAccountFor(track) != null

    // Every action but the sheet's three big buttons, which the sheet has as buttons rather than lines.
    val items: @Composable () -> Unit = {
            first { open = false }
            if (!sheet) DropdownMenuItem(
                text = { Text(t("Play next")) },
                leadingIcon = { Icon(Glyph.PLAYLIST_PLAY.image, null) },
                onClick = { state.playNext(track); open = false },
            )
            DropdownMenuItem(
                text = { Text(t("Add to queue")) },
                leadingIcon = { Icon(Glyph.QUEUE_MUSIC.image, null) },
                onClick = { state.addToQueue(track); open = false },
            )
            if (track.provider != app.noctorium.domain.ProviderType.RADIO) {
                DropdownMenuItem(
                    text = { Text(t("Start radio")) },
                    leadingIcon = { Icon(Glyph.RADIO.image, null) },
                    onClick = { state.startRadio(track); open = false },
                )
                // In a radio, a thumbs down: skipped, and kept out of it.
                if (state.radio.collectAsStateWithLifecycle().value.name != null && state.queue.state.value.tracks.any { it.queueKey == track.queueKey }) {
                    DropdownMenuItem(
                        text = { Text(t("Not for this radio")) },
                        leadingIcon = { Icon(Glyph.REMOVE_CIRCLE_OUTLINE.image, null) },
                        onClick = { state.notForThisRadio(track); open = false },
                    )
                }
            }
            // The artist's page on the service the song came from: YouTube Music's artist, the SoundCloud profile.
            if (opensArtist(track)) {
                // Each artist of a song made by several -- "ODESZA, Theodore Shapiro" -- has their own page to go to.
                val artists = track.artists.filter { it.name.isNotBlank() }.distinctBy { it.name }.take(4)
                if (artists.size > 1) {
                    artists.forEach { artist ->
                        DropdownMenuItem(
                            text = { Text(t("Go to {0}", artist.name), maxLines = 1) },
                            leadingIcon = { Icon(Glyph.ACCOUNT_CIRCLE.image, null) },
                            onClick = { state.openArtist(artist, track); open = false },
                        )
                    }
                } else {
                    DropdownMenuItem(
                        text = { Text(t("Go to {0}", artists.firstOrNull()?.name ?: track.artistLine), maxLines = 1) },
                        leadingIcon = { Icon(Glyph.ACCOUNT_CIRCLE.image, null) },
                        onClick = { state.openArtistOf(track); open = false },
                    )
                }
            }
            // The sheet has the like at its head.
            if (likes.supports(track) && !sheet) {
                val liked = likes.isLiked(track)
                DropdownMenuItem(
                    text = { Text(likeLabel(track, liked, likes)) },
                    leadingIcon = { Icon(if (liked) Glyph.FAVORITE.image else Glyph.FAVORITE_BORDER.image, null) },
                    onClick = { state.toggleLike(track); open = false },
                )
            }
            when {
                job != null && job.stage != DownloadStage.FAILED -> DropdownMenuItem(
                    text = { Text(t("Downloading… {0}%", (job.progress * 100).roundToInt())) },
                    leadingIcon = { Icon(Glyph.DOWNLOADING.image, null) },
                    onClick = { state.cancelDownload(onDisk.queueKey); open = false },
                )
                job != null -> DropdownMenuItem(
                    text = { Text(t("Download failed — try again")) },
                    leadingIcon = { Icon(Glyph.ERROR_OUTLINE.image, null, tint = MaterialTheme.colorScheme.error) },
                    onClick = { state.cancelDownload(onDisk.queueKey); state.downloadTrack(track); open = false },
                )
                kept -> DropdownMenuItem(
                    text = { Text(t("Remove download")) },
                    leadingIcon = { Icon(Glyph.DOWNLOAD_DONE.image, null, tint = MaterialTheme.colorScheme.primary) },
                    onClick = { state.deleteDownload(onDisk.queueKey); open = false },
                )
                keepable -> DropdownMenuItem(
                    text = { Text(t("Download for offline")) },
                    leadingIcon = { Icon(Glyph.DOWNLOAD.image, null) },
                    onClick = { state.downloadTrack(track); open = false },
                )
            }
            if (keepable) {
                DropdownMenuItem(
                    text = { Text(t("Save a copy…")) },
                    leadingIcon = { Icon(Glyph.SAVE_ALT.image, null) },
                    onClick = { state.exportTrack(track); open = false },
                )
            }
            servicePage(track.provider, track.pageUrl)?.let {
                DropdownMenuItem(
                    text = { Text(openOnLabel(track.provider)) },
                    leadingIcon = { Icon(Glyph.OPEN_IN_NEW.image, null) },
                    onClick = { state.openExternalUrl(it); open = false },
                )
            }
            // Wherever the track's own service keeps playlists. Not Spotify, whose playlists are read
            // here and not written to, not a local file, which belongs to no account at all, and not Bandcamp,
            // whose lists are what a fan bought.
            //
            // This said YouTube only, left behind when the dialog underneath it learned about SoundCloud:
            // the dialog could add a SoundCloud track to a SoundCloud playlist perfectly well and no menu
            // ever opened it. Which is worth remembering -- changing what a screen can do and not the one
            // line that decides whether anybody reaches it leaves no trace at all.
            if (canAddToPlaylist && !sheet) {
                DropdownMenuItem(
                    text = { Text(t("Add to playlist…")) },
                    leadingIcon = { Icon(Glyph.PLAYLIST_ADD.image, null) },
                    onClick = { open = false; addOpen = true },
                )
            }
            HorizontalDivider()
            DropdownMenuItem(
                text = { Text(if (pinned) t("Unpin from Home") else t("Pin to Home")) },
                leadingIcon = { Icon(if (pinned) Glyph.PUSH_PIN.image else Glyph.PUSH_PIN_OUTLINE.image, null) },
                onClick = { state.togglePin(track); open = false },
            )
            DropdownMenuItem(
                text = { Text(t("Edit details…")) },
                leadingIcon = { Icon(Glyph.EDIT.image, null) },
                onClick = { open = false; editOpen = true },
            )
            if (!sheet) DropdownMenuItem(
                text = { Text(t("Copy link")) },
                leadingIcon = { Icon(Glyph.LINK.image, null) },
                onClick = { state.copyTrackLink(track); open = false },
            )
            DropdownMenuItem(
                text = { Text(t("Share card")) },
                leadingIcon = { Icon(Glyph.SHARE.image, null) },
                onClick = { open = false; scope.launch(kotlinx.coroutines.Dispatchers.Main) { shareCard(context, state, track) } },
            )
            last { open = false }
    }

    Box {
        IconButton({ open = true }) {
            Icon(Glyph.MORE_VERT.image, t("Track actions"), tint = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        if (!sheet) {
            DropdownMenu(expanded = open, onDismissRequest = { open = false }) { items() }
        } else if (open) {
            TrackMenuSheet(
                track,
                state,
                close = { open = false },
                addToPlaylist = if (canAddToPlaylist) ({ open = false; addOpen = true }) else null,
                items = items,
            )
        }
    }
}

/**
 * A song's menu as a sheet up from the bottom: the song at the top with its like and a close, its three commonest
 * actions as big buttons, and the rest as lines beneath them.
 */
@OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
@Composable
private fun TrackMenuSheet(
    track: Track,
    state: AppState,
    close: () -> Unit,
    addToPlaylist: (() -> Unit)?,
    items: @Composable () -> Unit,
) {
    val likes by state.likes.collectAsStateWithLifecycle()
    androidx.compose.material3.ModalBottomSheet(
        onDismissRequest = close,
        sheetState = androidx.compose.material3.rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = MaterialTheme.colorScheme.surfaceContainer,
    ) {
        Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(bottom = 12.dp)) {
            Row(Modifier.fillMaxWidth().padding(start = 20.dp, end = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                Artwork(track.artworkUrl, 44.dp, corner = 6.dp)
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text(track.title, fontSize = 17.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(
                        listOfNotNull(track.artistLine.ifBlank { null }, track.durationMs?.let(::formatDuration)).joinToString(" • "),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        fontSize = 13.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                if (likes.supports(track)) {
                    val liked = likes.isLiked(track)
                    IconButton({ state.toggleLike(track) }, enabled = !likes.isBusy(track)) {
                        Icon(
                            if (liked) Glyph.FAVORITE.image else Glyph.FAVORITE_BORDER.image,
                            if (liked) t("Remove from likes") else t("Like"),
                            tint = if (liked) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                        )
                    }
                }
                IconButton(close) { Icon(Glyph.CLOSE.image, t("Close")) }
            }
            HorizontalDivider(Modifier.padding(top = 12.dp))
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 14.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                SheetTile(Glyph.PLAYLIST_PLAY, t("Play next"), Modifier.weight(1f)) { state.playNext(track); close() }
                if (addToPlaylist != null) SheetTile(Glyph.PLAYLIST_ADD, t("Save to playlist"), Modifier.weight(1f), addToPlaylist)
                SheetTile(Glyph.LINK, t("Copy link"), Modifier.weight(1f)) { state.copyTrackLink(track); close() }
            }
            items()
        }
    }
}

/** One of the sheet's big buttons: a rounded tile with the icon, and its name under it. */
@Composable
private fun SheetTile(glyph: Glyph, label: String, modifier: Modifier = Modifier, onClick: () -> Unit) {
    Column(modifier.clip(RoundedCornerShape(12.dp)).clickable(onClick = onClick), horizontalAlignment = Alignment.CenterHorizontally) {
        Box(
            Modifier.fillMaxWidth().height(64.dp).clip(RoundedCornerShape(12.dp)).background(MaterialTheme.colorScheme.surfaceContainerHighest),
            contentAlignment = Alignment.Center,
        ) { Icon(glyph.image, null) }
        Spacer(Modifier.height(8.dp))
        Text(label, fontSize = 13.sp, textAlign = androidx.compose.ui.text.style.TextAlign.Center, maxLines = 2)
    }
}

/**
 * Choosing which playlist a track goes into, or making one to hold it.
 *
 * The listing is the library's, which is the same one the library screen shows, so a playlist made a
 * moment ago is already here. Asking for it on opening covers the case this is reached from Home, where
 * nothing has loaded the library yet.
 */
@Composable
internal fun AddToPlaylistDialog(track: Track, state: AppState, dismiss: () -> Unit) {
    val library by state.library.collectAsStateWithLifecycle()
    var naming by remember { mutableStateOf(false) }

    androidx.compose.runtime.LaunchedEffect(Unit) { state.refreshLibrary() }

    if (naming) {
        val sync by state.playlistSyncState.collectAsStateWithLifecycle()
        NewPlaylistDialog(
            // A playlist made to hold this track is made where the track can go into it: SoundCloud's
            // playlists take SoundCloud tracks and nothing else, and the same is true of YouTube Music's.
            services = playlistServices(state).filter { it == playlistAccountFor(track) },
            dismiss = { naming = false },
            noctoriumNote = noctoriumPlaylistNote(sync),
            togetherReady = state.account.collectAsStateWithLifecycle().value.user != null,
            create = { name, choice ->
                when (choice) {
                    PlaylistChoice.Noctorium -> state.createPlaylist(name, firstTrack = track, noctorium = true)
                    PlaylistChoice.Local -> state.createPlaylist(name, firstTrack = track)
                    PlaylistChoice.Together -> state.createSharedPlaylist(name, listOf(track))
                    is PlaylistChoice.OnService -> state.createPlaylist(name, choice.service, listOf(track))
                }
                naming = false
                dismiss()
            },
        )
        return
    }

    // Only the ones this track can actually join. A SoundCloud track in a YouTube Music playlist is not
    // something either service will accept, so offering it would only produce a failure at the end.
    val writable = playlistsToAddTo(track, library.playlists)
    // The playlists made in Noctorium take any song from any service, so they are always offered, first.
    // Not a smart one, whose songs are its rules' to choose, nor Likes, which is the heart's.
    val own = library.madeHere.filter { it.smart == null }

    SkinnedAlertDialog(
        onDismissRequest = dismiss,
        title = t("Add to playlist"),
        text = {
            if (writable.isEmpty() && own.isEmpty()) {
                Text(
                    t("No playlists of your own yet. Make one and this track goes into it."),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    fontSize = 13.sp,
                )
            } else {
                // Bounded, because an account can have a great many and a dialog cannot grow forever.
                Column(Modifier.heightIn(max = 320.dp).verticalScroll(rememberScrollState())) {
                    own.forEach { playlist ->
                        Text(
                            playlist.title + if (playlist.synced) "  ☁" else if (playlist.shared != null) "  👥" else "",
                            fontSize = 15.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    state.addTrackToPlaylist(playlist.id, track)
                                    dismiss()
                                }
                                .padding(vertical = 13.dp),
                        )
                    }
                    writable.forEach { playlist ->
                        Text(
                            playlist.title,
                            fontSize = 15.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    state.addTrackToPlaylist(playlist, track)
                                    dismiss()
                                }
                                .padding(vertical = 13.dp),
                        )
                    }
                }
            }
        },
        confirmButton = { SkinnedTextButton({ naming = true }) { Text(t("New playlist…")) } },
        dismissButton = { SkinnedTextButton(dismiss) { Text(t("Cancel")) } },
    )
}

/**
 * Where the listener corrects what a service calls a track.
 *
 * Uploader titles are the reason this exists: "Artist - Song (Official Video) [4K]" credited to a channel.
 * Both fields start as whatever is showing now; a field left as it is stays the service's own, and the
 * third button forgets the edit altogether. Nothing here is sent anywhere -- it is this phone's opinion.
 */
@Composable
internal fun EditTrackDialog(track: Track, existing: TrackEdit?, state: AppState, dismiss: () -> Unit) {
    var title by remember { mutableStateOf(track.title) }
    var artist by remember { mutableStateOf(track.artistLine) }
    SkinnedAlertDialog(
        onDismissRequest = dismiss,
        title = t("Edit details"),
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    t("Changes what this track is called here, in the queue, in lyrics searches and in what is scrobbled. Only on this phone; the service is not told."),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    fontSize = 12.sp,
                )
                OutlinedTextField(title, { title = it }, label = { Text(t("Title")) }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(artist, { artist = it }, label = { Text(t("Artist")) }, singleLine = true, modifier = Modifier.fillMaxWidth())
            }
        },
        confirmButton = {
            SkinnedTextButton({
                state.editTrack(
                    track,
                    title.takeIf { it.trim() != track.title.trim() || existing?.title != null },
                    artist.takeIf { it.trim() != track.artistLine.trim() || existing?.artist != null },
                )
                dismiss()
            }) { Text(t("Save")) }
        },
        dismissButton = {
            Row {
                if (existing != null) {
                    SkinnedTextButton({ state.clearTrackEdit(track); dismiss() }) { Text(t("Use the service's")) }
                }
                SkinnedTextButton(dismiss) { Text(t("Cancel")) }
            }
        },
    )
}
