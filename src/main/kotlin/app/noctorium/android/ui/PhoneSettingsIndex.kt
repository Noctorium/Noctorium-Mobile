package app.noctorium.android.ui

import app.noctorium.language.t
import app.noctorium.core.Destination
import app.noctorium.domain.ProviderType
import app.noctorium.settings.SettingEntry
import app.noctorium.settings.SettingMatch
import app.noctorium.settings.SettingsSearch

/*
 * Settings as the phone has them: the sections the list is grouped into, the pages behind its tiles, and every
 * setting on those pages, by name, with the other words people use for it -- which is what the search box at the
 * top of Settings finds them by (Base's SettingsSearch), and what takes the listener to the one they meant.
 */

/** The groups Settings' tiles are in, top to bottom. */
internal enum class SettingsSection(title: String) {
    YOU("You"),
    LOOK("Look"),
    LISTENING("Listening"),
    SERVICES("Services"),
    PHONE("This phone"),
    ABOUT("About"),
    ;

    private val titleInEnglish = title
    val title: String get() = t(titleInEnglish)
}

/**
 * The pages under Settings, in the order the list shows them, each in its section.
 *
 * Laid out the way the desktop's are: a short list of tiles, each saying where it stands, and one page behind
 * each. What was one long page of everything about the look -- a dozen cards, the length of several screens -- is
 * a page for each part of it now, and the playback page's autoplay has a page of its own.
 *
 * [service] is the service a page signs in to or sets up, for the pages that do: what decides, through Base's
 * [app.noctorium.domain.betaWarning], whether the page opens with the beta warning.
 */
internal enum class SettingsPage(
    title: String,
    val section: SettingsSection,
    val glyph: Glyph,
    val service: ProviderType? = null,
) {
    ACCOUNT("Noctorium account", SettingsSection.YOU, Glyph.INSIGHTS),
    /** The name Noctorium calls the listener by, and the history of what has been played on this phone. */
    PROFILE("Your profile", SettingsSection.YOU, Glyph.ACCOUNT_CIRCLE),
    /** Where the playlists every Noctorium shares are kept. */
    NOCTORIUM_PLAYLISTS("Noctorium playlists", SettingsSection.YOU, Glyph.CLOUD),
    BACKUP("Backup and sync", SettingsSection.YOU, Glyph.SAVE),
    THEME("Theme and colour", SettingsSection.LOOK, Glyph.PALETTE),
    TEXT_AND_LAYOUT("Text and layout", SettingsSection.LOOK, Glyph.TEXT_FIELDS),
    HOME_LOOK("Home", SettingsSection.LOOK, Glyph.HOME),
    PLAYER_BAR("Player bar", SettingsSection.LOOK, Glyph.SMART_DISPLAY),
    NOW_PLAYING("Now playing", SettingsSection.LOOK, Glyph.ALBUM),
    ICONS("Icons", SettingsSection.LOOK, Glyph.ICONS),
    TABS("Tabs", SettingsSection.LOOK, Glyph.TAB),
    PLAYBACK("Playback", SettingsSection.LISTENING, Glyph.GRAPHIC_EQ),
    ENGINE("Engine and song cache", SettingsSection.LISTENING, Glyph.BOLT),
    AUTOPLAY("Autoplay and the queue", SettingsSection.LISTENING, Glyph.ALL_INCLUSIVE),
    SOUND("Sound", SettingsSection.LISTENING, Glyph.EQUALIZER),
    LYRICS("Lyrics", SettingsSection.LISTENING, Glyph.LYRICS),
    SCROBBLING("Scrobbling", SettingsSection.LISTENING, Glyph.HISTORY),
    YOUTUBE("YouTube Music", SettingsSection.SERVICES, Glyph.PLAY_CIRCLE, ProviderType.YOUTUBE_MUSIC),
    SOUNDCLOUD("SoundCloud", SettingsSection.SERVICES, Glyph.CLOUD, ProviderType.SOUNDCLOUD),
    SPOTIFY("Spotify", SettingsSection.SERVICES, Glyph.LIBRARY_MUSIC, ProviderType.SPOTIFY),
    BANDCAMP("Bandcamp", SettingsSection.SERVICES, Glyph.ALBUM, ProviderType.BANDCAMP),

    APPLE_MUSIC("Apple Music", SettingsSection.SERVICES, Glyph.MUSIC_NOTE, ProviderType.APPLE_MUSIC),
    DEEZER("Deezer", SettingsSection.SERVICES, Glyph.HEADPHONES, ProviderType.DEEZER),
    TIDAL("Tidal", SettingsSection.SERVICES, Glyph.WAVES, ProviderType.TIDAL),
    SEARCH("Search", SettingsSection.SERVICES, Glyph.SEARCH),
    PHONE("On this phone", SettingsSection.PHONE, Glyph.PHONE_ANDROID),
    CONNECT("Noctorium Connect", SettingsSection.PHONE, Glyph.DEVICES),
    SAVING("Saving music", SettingsSection.PHONE, Glyph.SAVE),
    UPDATES("Updates", SettingsSection.ABOUT, Glyph.SYSTEM_UPDATE_ALT),
    /** Codes, for things that are not settings yet. */
    EXPERIMENTAL("Experimental", SettingsSection.ABOUT, Glyph.TERMINAL),
    DIAGNOSTICS("Diagnostics", SettingsSection.ABOUT, Glyph.MONITOR_HEART),
    ;

    private val titleInEnglish = title
    val title: String get() = t(titleInEnglish)

    /** "Look › Player bar": where a setting on this page is, as the search says it. */
    val path: String get() = "${section.title} › $title"
}

/**
 * One setting as the phone has it: what the search knows it by, the page and the card it is on, and the
 * preferences it changes, named as the settings file names them (`phone.` and the like for those kept inside
 * another) -- which is how a test makes sure no setting is left out of the search.
 *
 * [whenShown] is said for a setting that is only on its page some of the time -- once signed in, say -- since
 * the search still takes the listener to its card, and should say why it is not there yet.
 */
internal data class PhoneSetting(
    val id: String,
    val title: String,
    val page: SettingsPage,
    val card: String,
    val description: String = "",
    val keywords: List<String> = emptyList(),
    val stores: List<String> = emptyList(),
    val whenShown: String? = null,
    /** The tab the setting is on, for one that is on a tab rather than on its page in Settings: see [LocalTabSetting]. */
    val tab: Destination? = null,
) {
    /** In the language in use, and found by its English name in any. */
    val entry: SettingEntry get() = SettingEntry(id, t(title), page.path, t(description), if (t(title) == title) keywords else keywords + title)
}

/** The setting ids, for the places in the cards that mark where each one is. */
internal object SettingIds {
    const val ACCOUNT = "noctorium-account"
    const val SETTINGS_SYNC = "settings-sync"
    const val BACKUP = "backup"
    const val LYRICS_IN_LATIN = "lyrics-in-latin"
    const val YOUR_NAME = "your-name"
    const val HISTORY = "history"
    const val KEEP_HISTORY = "keep-history"
    const val CLEAR_HISTORY = "clear-history"
    const val THEME = "theme"
    const val ACCENT = "accent"
    const val SURFACES = "surfaces"
    const val TRACK_MENU = "track-menu"
    const val CORNERS = "corners"
    const val LANGUAGE = "language"
    const val TEXT_SIZE = "text-size"
    const val TYPEFACE = "typeface"
    const val CARD_SIZE = "card-size"
    const val HOME_LAYOUT = "home-layout"
    const val TASTE = "taste"
    const val SERVICE_BADGES = "service-badges"
    const val OPENS_ON = "opens-on"
    const val ANIMATIONS = "animations"
    const val HOME_PARTS = "home-parts"
    const val SEEK_BAR = "seek-bar"
    const val PLAYER_BAR_POSITION = "player-bar-position"
    const val PLAYER_BAR_LAYOUT = "player-bar-layout"
    const val TASKBAR_CLOCK = "taskbar-clock"
    const val TIME_DISPLAY = "time-display"
    const val PLAYER_BUTTONS = "player-buttons"
    const val NOW_PLAYING_LAYOUT = "now-playing-layout"
    const val COVER_SHAPE = "cover-shape"
    const val AMBIENT_BACKDROP = "ambient-backdrop"
    const val VISUALISER = "visualiser"
    const val PLAYER_BAR_EDITOR = "player-bar-editor"
    const val NOW_PLAYING_EDITOR = "now-playing-editor"
    const val QUEUE_COLUMNS = "queue-columns"
    const val STATUS_BAR = "status-bar"
    const val ICON_SET = "icon-set"
    const val SERVICE_BADGE_STYLE = "service-badge-style"
    const val APP_ICON = "app-icon"
    const val TABS = "tabs"
    const val SETTINGS_BUTTON = "settings-button"
    const val TAB_LABELS = "tab-labels"
    const val SWIPE_BAR = "swipe-bar"
    const val DOUBLE_TAP = "double-tap"
    const val SPEED = "speed"
    const val SKIP_SILENCE = "skip-silence"
    const val SKIP_NON_MUSIC = "skip-non-music"
    const val NOCTORIUM_ENGINE = "noctorium-engine"
    const val NOCTORIUM_PLAYER = "noctorium-player"
    const val SONG_CACHE = "song-cache"
    const val SLEEP_FADE = "sleep-fade"
    const val CROSSFADE = "crossfade"
    const val RADIO_MIX = "radio-mix"
    const val AUTOPLAY = "autoplay"
    const val AUTOPLAY_FROM = "autoplay-from"
    const val AUTOPLAY_AVOID_RECENT = "autoplay-avoid-recent"
    const val HOME_PLAY = "home-play"
    const val KEEP_QUEUE = "keep-queue"
    const val VOLUME_BOOSTER = "volume-booster"
    const val EQUALISER = "equaliser"
    const val LYRICS_SOURCE = "lyrics-source"
    const val LYRICS_CLOSE_MATCH = "lyrics-close-match"
    const val LYRICS_SIZE = "lyrics-size"
    const val LYRICS_ALIGNMENT = "lyrics-alignment"
    const val LYRICS_DIM = "lyrics-dim"
    const val LYRICS_FONT = "lyrics-font"
    const val LYRICS_SPACING = "lyrics-spacing"
    const val LYRICS_HIGHLIGHT = "lyrics-highlight"
    const val VOLUME_SHAPE = "volume-shape"
    const val VOLUME_STYLE = "volume-style"
    const val VOLUME_OPENS = "volume-opens"
    const val VOLUME_PARTS = "volume-parts"
    const val LIKE_ICON = "like-icon"
    const val BUTTON_SHAPE = "button-shape"
    const val BUTTON_ORDER = "button-order"
    const val DAY_AND_NIGHT = "day-and-night"
    const val OWN_THEMES = "own-themes"
    const val PAGE_PICTURE = "page-picture"
    const val PAGE_MOTION = "page-motion"
    const val MOTION_BEAT = "motion-beat"
    const val SEASONS = "seasons"
    const val DENSITY = "density"
    const val QUEUE_COVERS = "queue-covers"
    const val UI_SOUNDS = "ui-sounds"
    const val TAB_ORDER = "tab-order"
    const val NP_MOTION = "np-motion"
    const val LOOKS = "looks"
    const val LAST_FM = "lastfm"
    const val LIBRE_FM = "librefm"
    const val LISTENBRAINZ = "listenbrainz"
    const val YOUTUBE_SIGN_IN = "youtube-sign-in"
    const val YOUTUBE_HISTORY = "youtube-history"
    const val SOUNDCLOUD_SIGN_IN = "soundcloud-sign-in"
    const val SOUNDCLOUD_PROFILE = "soundcloud-profile"
    const val SPOTIFY_SIGN_IN = "spotify-sign-in"
    const val SPOTIFY_PLAYBACK = "spotify-playback"
    const val SPOTIFY_OWN_APP = "spotify-own-app"
    const val SPOTIFY_PUBLIC_PLAYLISTS = "spotify-public-playlists"
    const val SPOTIFY_IMPORT = "spotify-import"
    const val BANDCAMP_NAME = "bandcamp-name"
    const val BANDCAMP_GENRES = "bandcamp-genres"

    const val APPLE_MUSIC_SIGN_IN = "apple-music-sign-in"
    const val APPLE_MUSIC_DEVELOPER_TOKEN = "apple-music-developer-token"
    const val DEEZER_PROFILE = "deezer-profile"
    const val TIDAL_SIGN_IN = "tidal-sign-in"
    const val TIDAL_APP = "tidal-app"
    const val HYBRID_SEARCH = "hybrid-search"
    const val LINKS_IN_SEARCH = "links-in-search"
    const val KEEP_PLAYING = "keep-playing"
    const val OPEN_LINKS = "open-links"
    const val PLAYER_MODE = "player-mode"
    const val KEEP_ALIVE = "keep-alive"
    const val KEEP_SCREEN_ON = "keep-screen-on"
    const val WIFI_ONLY = "wifi-only"
    const val DATA_SAVER = "data-saver"
    const val HAPTICS = "haptics"
    const val CONNECT_NAME = "connect-name"
    const val CONNECT_ENABLED = "connect-enabled"
    const val CONNECT_TAB = "connect-tab"
    const val TOGETHER = "together"
    const val CONNECT_ADDRESS = "connect-address"
    const val EXPORT_FOLDER = "export-folder"
    const val CHECK_UPDATES = "check-updates"
    const val DIAGNOSTICS = "diagnostics"
    const val NOCTORIUM_PLAYLISTS = "noctorium-playlists"
    const val EXPERIMENTAL = "experimental-codes"
}

/**
 * Every setting the phone has, in the order of its pages, so that among equally good matches the search lists them
 * the way Settings does. The other words are what somebody types who does not know a setting's name: "dark mode"
 * for the theme, "louder" for the booster, "equalizer" spelt the American way.
 */
internal val PHONE_SETTINGS: List<PhoneSetting> = listOf(
    // You
    PhoneSetting(
        SettingIds.ACCOUNT, "Noctorium account", SettingsPage.ACCOUNT, "account",
        "Sign in to count what you listen to, on this phone and the desktop together.",
        listOf("sign in", "log in", "login", "statistics", "stats", "streams", "email", "password", "server", "self-hosted"),
    ),
    PhoneSetting(
        SettingIds.YOUR_NAME, "Your name", SettingsPage.PROFILE, "name",
        "What Noctorium calls you on Home's greeting.",
        listOf("profile", "profile name", "nickname", "greeting", "what to call me", "username"),
        stores = listOf("profileName"),
    ),
    PhoneSetting(
        SettingIds.HISTORY, "History", SettingsPage.PROFILE, "history",
        "Every song you have listened to on this phone, by day, to play again. It stays on this phone.",
        listOf(
            "recently played", "listening history", "play history", "played songs", "song history", "what did i listen to",
            "what was that song", "last played", "previously played", "listened to",
        ),
    ),
    PhoneSetting(
        SettingIds.KEEP_HISTORY, "Keep a history of what I play", SettingsPage.PROFILE, "history",
        "A song goes in once you have heard half a minute of it. Off adds nothing more.",
        listOf("history", "pause history", "stop history", "turn off history", "private", "privacy", "incognito"),
        stores = listOf("keepHistory"),
    ),
    PhoneSetting(
        SettingIds.CLEAR_HISTORY, "Clear history", SettingsPage.PROFILE, "history",
        "Forgets every song in the history on this phone, after asking.",
        listOf("delete history", "erase history", "forget", "remove history", "wipe"),
    ),
    // Look
    PhoneSetting(
        SettingIds.THEME, "Theme", SettingsPage.THEME, "theme",
        "The colours of the whole app, shared with the desktop.",
        listOf(
            "dark mode", "light mode", "night mode", "day mode", "colours", "colors", "appearance", "palette", "windows 98", "windows xp", "skin",
            // The Glow themes, by their names and by what they look like.
            "glow", "afterglow", "cinder", "velvet", "smoke", "black",
        ),
        stores = listOf("theme", "customTheme"),
    ),
    PhoneSetting(
        SettingIds.ACCENT, "Accent colour", SettingsPage.THEME, "colour",
        "The colour of what is lit, chosen, or playing.",
        listOf("accent color", "highlight colour", "highlight color", "tint", "button colour"),
        stores = listOf("accent", "customAccent"),
    ),
    PhoneSetting(
        SettingIds.SURFACES, "Surfaces", SettingsPage.THEME, "colour",
        "Solid or liquid glass, for the buttons and for the page behind them apart, and Material 3 Expressive.",
        listOf("glass", "liquid glass", "blur", "translucent", "transparency", "button surfaces", "background surfaces", "wash", "material 3", "material you", "md3", "m3 expressive", "expressive", "dynamic colour", "dynamic color", "wallpaper colours"),
        stores = listOf("surfaceStyle", "backgroundSurface", "materialExpressive"),
    ),
    PhoneSetting(
        SettingIds.CORNERS, "Corners", SettingsPage.THEME, "colour",
        "How round the corners of cards and buttons are.",
        listOf("rounded corners", "square corners", "radius", "roundness"),
        stores = listOf("cornerStyle"),
    ),
    PhoneSetting(
        SettingIds.LANGUAGE, "Language", SettingsPage.TEXT_AND_LAYOUT, "text",
        "What Noctorium is written in. System follows this phone.",
        listOf("language", "russian", "русский", "english", "английский", "язык", "translate", "translation"),
        stores = listOf("language"),
    ),
    PhoneSetting(
        SettingIds.TEXT_SIZE, "Text size", SettingsPage.TEXT_AND_LAYOUT, "text",
        "Everything at once, on top of the phone's own text size.",
        listOf("font size", "bigger text", "larger text", "smaller text", "zoom", "accessibility", "large print"),
        stores = listOf("textSize"),
    ),
    PhoneSetting(
        SettingIds.TYPEFACE, "Typeface", SettingsPage.TEXT_AND_LAYOUT, "text",
        "The letters everything is set in.",
        listOf("font", "serif", "monospace", "typography", "lettering"),
        stores = listOf("font"),
    ),
    PhoneSetting(
        SettingIds.LOOKS, "Looks", SettingsPage.THEME, "looks",
        "The theme, bars, seek bar, font, volume and lyrics together, in one tap; and your own, kept, exported and imported.",
        listOf("presets", "whole look", "skin", "export look", "import look", "undo look"),
        stores = listOf("savedLooks"),
    ),
    PhoneSetting(
        SettingIds.DAY_AND_NIGHT, "Day and night", SettingsPage.THEME, "day-and-night",
        "One look by day and another by night: with the phone's own, or by the clock.",
        listOf("automatic", "schedule", "follow system", "sunset"),
        stores = listOf("dayAndNight"),
    ),
    PhoneSetting(
        SettingIds.OWN_THEMES, "Your own colours", SettingsPage.THEME, "own-themes",
        "Keep colours of your own by name, and send them as a short code.",
        listOf("share colours", "theme code", "paste code", "saved themes"),
        stores = listOf("savedThemes"),
    ),
    PhoneSetting(
        SettingIds.PAGE_PICTURE, "Picture behind the pages", SettingsPage.THEME, "page-picture",
        "Your own picture behind the pages, with blur and darkness.",
        listOf("wallpaper", "photo", "image behind", "background picture"),
        stores = listOf("pageBackdrop"),
    ),
    PhoneSetting(
        SettingIds.PAGE_MOTION, "Moving scenery", SettingsPage.THEME, "moving-background",
        "Aurora, drift, rain, snow or stars, moving slowly behind the pages.",
        listOf("moving background", "animated background", "live wallpaper", "particles", "aurora", "snow", "rain", "stars"),
        stores = listOf("pageMotion"),
    ),
    PhoneSetting(
        SettingIds.MOTION_BEAT, "Move with the beat", SettingsPage.THEME, "moving-background",
        "The moving background swells a little with the music.",
        listOf("beat", "pulse", "music reactive"),
        stores = listOf("motionWithBeat"),
        whenShown = "with a moving background",
    ),
    PhoneSetting(
        SettingIds.SEASONS, "Seasonal themes", SettingsPage.THEME, "moving-background",
        "Snow in winter, orange and purple at Halloween; your own theme comes back after.",
        listOf("holiday", "christmas", "halloween", "winter", "summer", "festive"),
        stores = listOf("seasons"),
    ),
    PhoneSetting(
        SettingIds.DENSITY, "Density", SettingsPage.TEXT_AND_LAYOUT, "density",
        "Compact, comfortable or spacious: how close together rows and cards sit.",
        listOf("compact", "spacing", "padding", "dense", "spacious"),
        stores = listOf("density"),
    ),
    PhoneSetting(
        SettingIds.QUEUE_COVERS, "Covers in the queue", SettingsPage.TEXT_AND_LAYOUT, "density",
        "Each song in the queue with its cover, or a plain list.",
        listOf("queue artwork", "queue thumbnails"),
        stores = listOf("queueCovers"),
    ),
    PhoneSetting(
        SettingIds.UI_SOUNDS, "Button sounds", SettingsPage.TEXT_AND_LAYOUT, "ui-sounds",
        "Soft, retro or typewriter sounds for the buttons, with their volume and one at start-up.",
        listOf("ui sounds", "click sounds", "sound effects", "beeps", "startup sound"),
        stores = listOf("uiSounds"),
    ),
    PhoneSetting(
        SettingIds.TAB_ORDER, "Order of the tabs", SettingsPage.TABS, "tab-order",
        "The tabs along the bottom in your own order, the same as the desktop's sidebar.",
        listOf("reorder tabs", "move tabs", "tab position", "sidebar order"),
        stores = listOf("sidebar"),
    ),
    PhoneSetting(
        SettingIds.NP_MOTION, "Scenery behind now playing", SettingsPage.NOW_PLAYING, "np-motion",
        "Behind now playing: the visualiser, particles, a slow zoom or an aura.",
        listOf("moving backdrop", "now playing background", "aura", "particles", "zoom", "animated backdrop"),
    ),
    PhoneSetting(
        SettingIds.VOLUME_SHAPE, "Shape of the volume", SettingsPage.PLAYER_BAR, "volume-look",
        "A card, a tall slider, a dial, steps, a pill or a big number.",
        listOf("pop-out", "knob", "vertical slider", "dial", "popup"),
        stores = listOf("volumeLook"),
    ),
    PhoneSetting(
        SettingIds.VOLUME_STYLE, "Look of the volume", SettingsPage.PLAYER_BAR, "volume-look",
        "Liquid glass, neon, retro, studio, paper, the cover's colours or a terminal.",
        listOf("glass volume", "neon volume"),
        stores = listOf("volumeLook"),
    ),
    PhoneSetting(
        SettingIds.VOLUME_OPENS, "How the volume opens", SettingsPage.PLAYER_BAR, "volume-look",
        "On a tap, or always beside its button.",
        listOf("inline volume"),
        stores = listOf("volumeLook"),
    ),
    PhoneSetting(
        SettingIds.VOLUME_PARTS, "What is in the volume", SettingsPage.PLAYER_BAR, "volume-look",
        "The percentage, mute, speed and quick levels, and how far a step goes.",
        listOf("quick levels", "mute button", "volume step"),
        stores = listOf("volumeLook"),
    ),
    PhoneSetting(
        SettingIds.LIKE_ICON, "Like icon", SettingsPage.PLAYER_BAR, "button-looks",
        "A heart, a star or a thumb.",
        listOf("heart", "star", "thumb", "favourite icon"),
        stores = listOf("likeIcon"),
    ),
    PhoneSetting(
        SettingIds.BUTTON_SHAPE, "Play button's shape", SettingsPage.PLAYER_BAR, "button-looks",
        "Round, square or plain.",
        listOf("round button", "square button"),
        stores = listOf("buttonShape"),
    ),
    PhoneSetting(
        SettingIds.BUTTON_ORDER, "Order of the buttons", SettingsPage.PLAYER_BAR, "button-looks",
        "Which of the now playing screen's buttons comes first.",
        listOf("rearrange", "reorder", "move buttons"),
        stores = listOf("playerButtonOrder"),
    ),
    PhoneSetting(
        SettingIds.LYRICS_FONT, "Lyrics typeface", SettingsPage.LYRICS, "lyrics-look",
        "The lyrics in letters of their own.",
        listOf("lyrics font"),
        stores = listOf("lyrics"),
    ),
    PhoneSetting(
        SettingIds.LYRICS_SPACING, "Lyrics line spacing", SettingsPage.LYRICS, "lyrics-look",
        "How wide apart the lines are.",
        listOf("gap between lines"),
        stores = listOf("lyrics"),
    ),
    PhoneSetting(
        SettingIds.LYRICS_HIGHLIGHT, "The line being sung", SettingsPage.LYRICS, "lyrics-look",
        "In colour, on a pill or a size up, with a light round it or not.",
        listOf("karaoke", "highlight", "active line", "lyrics glow"),
        stores = listOf("lyrics"),
    ),
    PhoneSetting(
        SettingIds.HOME_LAYOUT, "Home layout", SettingsPage.TEXT_AND_LAYOUT, "text",
        "How Home is laid out: cards, short lists or big tiles.",
        listOf("home style", "home design", "layouts", "home page look"),
        stores = listOf("homeLayout"),
    ),
    PhoneSetting(
        SettingIds.CARD_SIZE, "Card size", SettingsPage.TEXT_AND_LAYOUT, "text",
        "How large the covers on Home and in the library are.",
        listOf("cover size", "artwork size", "tiles", "thumbnails"),
        stores = listOf("cardSize"),
    ),
    PhoneSetting(
        SettingIds.SERVICE_BADGES, "Service badges", SettingsPage.TEXT_AND_LAYOUT, "text",
        "The little mark on a cover saying which service it is from.",
        listOf("provider icons", "logos", "labels", "badges"),
        stores = listOf("badgePolicy"),
    ),
    PhoneSetting(
        SettingIds.SETTINGS_BUTTON, "Settings button", SettingsPage.TEXT_AND_LAYOUT, "text",
        "On Home beside your picture, or as a tab along the bottom.",
        listOf("settings gear", "gear", "settings tab", "cog", "settings placement"),
        stores = listOf("settingsButton"),
    ),
    PhoneSetting(
        SettingIds.OPENS_ON, "Opens on", SettingsPage.TEXT_AND_LAYOUT, "text",
        "Which screen Noctorium starts on.",
        listOf("start page", "start screen", "launch screen", "first screen", "default tab"),
        stores = listOf("startPage"),
    ),
    PhoneSetting(
        SettingIds.ANIMATIONS, "Animations", SettingsPage.TEXT_AND_LAYOUT, "text",
        "Screens easing in, pages sliding, a new song's name rising into place.",
        listOf("motion", "reduce motion", "transitions", "effects"),
        stores = listOf("animations"),
    ),
    PhoneSetting(
        SettingIds.HOME_PARTS, "What Home shows", SettingsPage.HOME_LOOK, "home",
        "The greeting, Pinned, Jump back in and each service's rows, any of which can be put away.",
        listOf("home screen", "greeting", "pinned", "jump back in", "recently played", "shelves", "rows", "hide"),
        stores = listOf("hiddenHomeParts"),
    ),
    PhoneSetting(
        SettingIds.SEEK_BAR, "Seek bar", SettingsPage.PLAYER_BAR, "player-bar",
        "On the now playing screen, and as the thin line along the player bar.",
        listOf("progress bar", "scrubber", "timeline", "slider", "wave", "position"),
        stores = listOf("progressBarStyle"),
    ),
    PhoneSetting(
        SettingIds.PLAYER_BAR_POSITION, "Where the player bar sits", SettingsPage.PLAYER_BAR, "player-bar",
        "At the foot of the screen above the tabs, or at its head.",
        listOf("top", "bottom", "position", "mini player"),
        stores = listOf("playerBarPosition"),
    ),
    PhoneSetting(
        SettingIds.PLAYER_BAR_LAYOUT, "Player bar layout", SettingsPage.PLAYER_BAR, "player-bar",
        "Classic, Slim, Controls, Spotlight, Floating, Line, Record, Taskbar, Toolbar or Toolbar 2.",
        listOf("mini player", "toolbar", "toolbar 2", "slim", "floating", "taskbar", "controls", "now playing bar"),
        stores = listOf("phone.playerBarStyle"),
    ),
    PhoneSetting(
        SettingIds.TASKBAR_CLOCK, "Show the clock", SettingsPage.PLAYER_BAR, "player-bar",
        "The time in the taskbar's tray, on the Taskbar bar and under the Windows themes.",
        listOf("time", "taskbar clock", "tray"),
        stores = listOf("taskbarClock"),
    ),
    PhoneSetting(
        SettingIds.TIME_DISPLAY, "Time shows", SettingsPage.PLAYER_BAR, "player-bar",
        "The song's length, or the time it has left.",
        listOf("remaining time", "time left", "elapsed", "countdown", "duration"),
        stores = listOf("timeDisplay"),
    ),
    PhoneSetting(
        SettingIds.PLAYER_BUTTONS, "Player buttons", SettingsPage.PLAYER_BAR, "player-buttons",
        "Which buttons the player has: shuffle, repeat, like, lyrics, queue, sleep timer, Connect, volume, speed and stop.",
        listOf("hide buttons", "shuffle button", "repeat button", "like button", "stop button", "sleep timer button", "volume button"),
        stores = listOf("phone.hiddenPlayerButtons", "phone.shownPlayerButtons"),
    ),
    PhoneSetting(
        SettingIds.NOW_PLAYING_LAYOUT, "Now playing layout", SettingsPage.NOW_PLAYING, "now-playing",
        "Noctorium, Old default, Full cover, Record, Cover flow, Sing along, Big type or Playlist.",
        listOf("full screen player", "classic", "old default", "cover flow", "record", "vinyl", "big type", "sing along", "playlist", "table"),
        stores = listOf("phone.nowPlayingLayout"),
    ),
    PhoneSetting(
        SettingIds.TRACK_MENU, "Song menu", SettingsPage.NOW_PLAYING, "now-playing",
        "A song's menu as a sheet up from the bottom, or the old drop-down.",
        listOf("track menu", "three dots", "more options", "context menu", "bottom sheet", "old menu"),
        stores = listOf("phone.trackMenuStyle"),
    ),
    PhoneSetting(
        SettingIds.COVER_SHAPE, "Cover shape", SettingsPage.NOW_PLAYING, "now-playing",
        "Square, rounded or round, on the now playing screen.",
        listOf("artwork shape", "album art", "round cover", "circle"),
        stores = listOf("phone.artworkShape"),
    ),
    PhoneSetting(
        SettingIds.AMBIENT_BACKDROP, "Ambient backdrop", SettingsPage.NOW_PLAYING, "now-playing",
        "Tints the now playing screen with the artwork behind it.",
        listOf("background blur", "artwork background", "glow"),
        stores = listOf("ambientBackdrop"),
    ),
    PhoneSetting(
        SettingIds.PLAYER_BAR_EDITOR, "Customize player bar", SettingsPage.PLAYER_BAR, "player-bar-editor",
        "A player bar of your own, on a page of its own: parts dragged where they go, their sizes and colours, the background, corners and floating.",
        listOf("custom player bar", "player bar editor", "edit the player bar", "build my own bar", "rearrange", "customise bar", "customize bar", "bar height", "floating bar", "bar colour", "bar color", "bar corners", "drag"),
        stores = listOf("customPlayerBar"),
    ),
    PhoneSetting(
        SettingIds.NOW_PLAYING_EDITOR, "Customize Now playing", SettingsPage.NOW_PLAYING, "now-playing-editor",
        "Now playing of your own, on a page of its own: blocks dragged into order, their sizes, colours and alignment, and the background.",
        listOf("custom now playing", "now playing editor", "edit now playing", "rearrange now playing", "customise now playing", "customize now playing", "layout editor", "now playing background", "spinning cover"),
        stores = listOf("customNowPlaying"),
    ),
    PhoneSetting(
        SettingIds.VISUALISER, "Visualiser", SettingsPage.NOW_PLAYING, "playlist-layout",
        "Bars or a level meter drawn from the sound itself, and where Now playing shows it.",
        listOf("visualizer", "spectrum", "analyser", "analyzer", "level meter", "vu meter", "bars", "under the cover", "behind now playing"),
        stores = listOf("visualiser", "visualiserPlace"),
    ),
    PhoneSetting(
        SettingIds.QUEUE_COLUMNS, "Queue columns", SettingsPage.NOW_PLAYING, "playlist-layout",
        "Which columns the Playlist layout's queue has, and in what order.",
        listOf("table", "columns", "track number", "album column", "duration column"),
        stores = listOf("queueColumns"),
    ),
    PhoneSetting(
        SettingIds.STATUS_BAR, "Status bar", SettingsPage.NOW_PLAYING, "playlist-layout",
        "The stream's format and how far into the queue, along the foot of the Playlist layout.",
        listOf("format", "codec", "bitrate", "sample rate", "kbps", "stream info"),
        stores = listOf("statusBar"),
    ),
    PhoneSetting(
        SettingIds.ICON_SET, "Icon set", SettingsPage.ICONS, "icons",
        "The icons every button is drawn with: Standard, Rounded, Outlined, Sharp, Two-tone or Line.",
        listOf("icons", "icon theme", "icon style", "outlined icons", "line icons", "symbols"),
        stores = listOf("iconSet"),
    ),
    PhoneSetting(
        SettingIds.SERVICE_BADGE_STYLE, "Service badge style", SettingsPage.ICONS, "icons",
        "Each service's own mark on the badges that say where a song comes from, or the letters, YTM, SC or SP, as before.",
        listOf(
            "logo", "logos", "service logos", "service icons", "brand icons", "provider icons", "badge", "badges", "marks",
            "letters", "abbreviations", "youtube logo", "spotify logo", "soundcloud logo", "simple icons",
        ),
        stores = listOf("serviceBadgeStyle"),
    ),
    PhoneSetting(
        SettingIds.APP_ICON, "App icon", SettingsPage.ICONS, "icons",
        "Noctorium's own icon on the home screen: the new purple drawing, or the classic winged one.",
        listOf("app icon", "launcher icon", "home screen icon", "old icon", "classic icon", "new icon", "change icon", "icon changer"),
        stores = listOf("appIconStyle"),
    ),
    PhoneSetting(
        SettingIds.TABS, "Tabs along the bottom", SettingsPage.TABS, "tabs",
        "Which of Search, Link, Library, Downloads, Queue and Connect have a tab.",
        listOf("navigation bar", "bottom bar", "hide tabs", "search tab", "library tab", "downloads tab", "link tab", "queue tab", "hide queue"),
        stores = listOf("phone.hiddenDestinations"),
    ),
    PhoneSetting(
        SettingIds.TAB_LABELS, "Labels under the tabs", SettingsPage.TABS, "tabs",
        "Off leaves the icons alone, which buys a little height.",
        listOf("tab names", "navigation labels", "icons only"),
        stores = listOf("phone.navigationLabels"),
    ),
    // Listening
    PhoneSetting(
        SettingIds.SWIPE_BAR, "Swipe the player bar", SettingsPage.PLAYBACK, "playback",
        "Sideways to move through the queue.",
        listOf("gestures", "swipe to skip", "swipe to change song"),
        stores = listOf("phone.swipeToChangeTrack"),
    ),
    PhoneSetting(
        SettingIds.DOUBLE_TAP, "Double tap the cover jumps", SettingsPage.PLAYBACK, "playback",
        "Back or forward by five, ten or thirty seconds.",
        listOf("seek step", "skip forward", "rewind", "ten seconds", "gestures"),
        stores = listOf("phone.seekStepSeconds"),
    ),
    PhoneSetting(
        SettingIds.SPEED, "Speed", SettingsPage.PLAYBACK, "playback",
        "Faster or slower, keeping the pitch.",
        listOf("playback speed", "tempo", "faster", "slower", "podcast speed", "rate"),
        stores = listOf("playbackSpeed", "phone.playbackSpeed"),
    ),
    PhoneSetting(
        SettingIds.SKIP_SILENCE, "Skip silence", SettingsPage.PLAYBACK, "playback",
        "Shortens gaps and long quiet intros.",
        listOf("silence", "gaps", "trim silence"),
        stores = listOf("phone.skipSilence"),
    ),
    PhoneSetting(
        SettingIds.SKIP_NON_MUSIC, "Skip what is not the music", SettingsPage.PLAYBACK, "playback",
        "Intros, outros, sponsor reads and talking in YouTube videos, as SponsorBlock marks them.",
        listOf("sponsorblock", "sponsor", "intro", "outro", "skip ads", "non-music"),
        stores = listOf("skipNonMusic"),
    ),
    PhoneSetting(
        SettingIds.NOCTORIUM_ENGINE, "Engine", SettingsPage.ENGINE, "engine",
        "The original engine (NewPipe) or Noctorium's own, which finds songs faster.",
        listOf("engine", "newpipe", "faster", "search engine", "extractor", "noctorium engine", "default engine"),
        stores = listOf("noctoriumEngine"),
    ),
    PhoneSetting(
        SettingIds.NOCTORIUM_PLAYER, "Player", SettingsPage.ENGINE, "engine",
        "The standard player (Media3) or Noctorium's own, which is new.",
        listOf("player", "media3", "exoplayer", "noctorium player", "own player"),
        stores = listOf("noctoriumPlayer"),
    ),
    PhoneSetting(
        SettingIds.SONG_CACHE, "Song cache", SettingsPage.ENGINE, "song-cache",
        "Songs kept on the phone as they play, to play again at once and with no signal.",
        listOf("cache", "offline", "keep songs", "storage", "empty cache", "clear cache", "load next song ahead", "preload", "instant skip"),
        stores = listOf("songCache", "songCacheMb", "loadNextAhead"),
    ),
    PhoneSetting(
        SettingIds.CROSSFADE, "Crossfade", SettingsPage.PLAYBACK, "playback",
        "Each song fades into the next instead of stopping first.",
        listOf("crossfade", "fade", "blend", "mix", "transition", "gap", "same loudness", "normalize", "volume leveling", "replaygain"),
        stores = listOf("crossfadeSeconds", "sameLoudness"),
    ),
    PhoneSetting(
        SettingIds.RADIO_MIX, "Radio: your songs or new ones", SettingsPage.AUTOPLAY, "autoplay",
        "How much of a radio from a song, an artist or a mood is songs you already play and like.",
        listOf("radio", "mood", "mix", "familiar", "new", "discover"),
        stores = listOf("radioFamiliarPercent"),
    ),
    PhoneSetting(
        SettingIds.TASTE, "Your taste and Discover weekly", SettingsPage.AUTOPLAY, "autoplay",
        "The artists and moods Home and your mixes are made from, a playlist of new songs each Monday, and the first-time setup again.",
        listOf("taste", "artists", "moods", "discover weekly", "new music", "new releases", "follow", "notification", "first-time setup", "setup", "onboarding", "welcome"),
        stores = listOf("taste", "discoverWeekly", "discoverWeek", "followedArtists", "announceReleases"),
    ),
    PhoneSetting(
        SettingIds.SLEEP_FADE, "Sleep timer fade", SettingsPage.PLAYBACK, "playback",
        "How long a sleep timer takes to fade the music out.",
        listOf("sleep timer", "fade out", "bedtime"),
        stores = listOf("sleepFadeSeconds", "sleepTimerMinutes", "phone.sleepTimerMinutes"),
    ),
    PhoneSetting(
        SettingIds.AUTOPLAY, "Keep playing when the queue ends", SettingsPage.AUTOPLAY, "autoplay",
        "Autoplay: songs like the last one, once the queue runs out.",
        listOf("autoplay", "radio", "endless", "continue playing", "infinite"),
        stores = listOf("autoplay"),
    ),
    PhoneSetting(
        SettingIds.AUTOPLAY_FROM, "Where autoplay's songs come from", SettingsPage.AUTOPLAY, "autoplay",
        "The same service as the last song, or YouTube Music's radio for all.",
        listOf("autoplay source", "radio source", "related songs"),
        stores = listOf("autoplayFrom"),
    ),
    PhoneSetting(
        SettingIds.AUTOPLAY_AVOID_RECENT, "Skip songs played lately", SettingsPage.AUTOPLAY, "autoplay",
        "Autoplay leaves out what you have heard lately.",
        listOf("no repeats", "variety", "fresh songs"),
        stores = listOf("autoplayAvoidRecent"),
    ),
    PhoneSetting(
        SettingIds.HOME_PLAY, "Playing a song from Home or a search", SettingsPage.AUTOPLAY, "autoplay",
        "Autoplay after it, as a radio started from it, or the rest of its shelf or results.",
        listOf("home", "search", "search results", "shelf", "start radio", "song radio", "what plays next"),
        stores = listOf("homePlay"),
    ),
    PhoneSetting(
        SettingIds.KEEP_QUEUE, "Keep the queue between launches", SettingsPage.AUTOPLAY, "autoplay",
        "Noctorium opens with the queue it closed with.",
        listOf("remember queue", "restore queue", "resume", "save queue"),
        stores = listOf("keepQueue"),
    ),
    PhoneSetting(
        SettingIds.VOLUME_BOOSTER, "Volume booster", SettingsPage.SOUND, "booster",
        "Louder than the phone's loudest, up to 1000%, behind a limiter.",
        listOf("louder", "boost", "amplify", "loudness", "volume", "gain", "too quiet"),
        stores = listOf("volumeBoostPercent", "lastVolumeBoostPercent"),
    ),
    PhoneSetting(
        SettingIds.EQUALISER, "Equaliser", SettingsPage.SOUND, "equaliser",
        "Ten bands, presets and a preamp, through the phone's own equaliser.",
        listOf("equalizer", "eq", "bass", "treble", "presets", "preamp", "tone"),
        stores = listOf("equalizer"),
    ),
    PhoneSetting(
        SettingIds.LYRICS_SOURCE, "Open lyrics on", SettingsPage.LYRICS, "lyrics-source",
        "Which of the eight lyric sources is read first.",
        listOf("lyrics provider", "lrclib", "musixmatch", "genius", "words", "karaoke"),
        stores = listOf("lyricsProvider"),
    ),
    PhoneSetting(
        SettingIds.NOCTORIUM_PLAYLISTS, "Noctorium playlists", SettingsPage.NOCTORIUM_PLAYLISTS, "noctorium-playlists",
        "Playlists on every device you use Noctorium on, kept on your Noctorium account, in your Google Drive or a folder.",
        listOf("sync", "cloud", "google drive", "backup", "computer", "every device", "cross platform"),
        stores = listOf("playlistCloud"),
    ),
    PhoneSetting(
        SettingIds.SETTINGS_SYNC, "Keep my settings the same everywhere", SettingsPage.BACKUP, "settings-sync",
        "Your themes, player bars and playback settings on every device of your Noctorium account.",
        listOf("settings sync", "sync settings", "synchronise", "synchronize", "cloud", "other devices", "same settings"),
        stores = listOf("settingsSync"),
    ),
    PhoneSetting(
        SettingIds.BACKUP, "Backup", SettingsPage.BACKUP, "backup",
        "Saves your settings to a file, and puts them back from one.",
        listOf("backup", "back up", "export settings", "import settings", "restore", "save settings", "new phone", "undo restore"),
    ),
    PhoneSetting(
        SettingIds.LYRICS_IN_LATIN, "Lyrics in Latin letters too", SettingsPage.LYRICS, "lyrics-in-latin",
        "Under lyrics in another script, how each line sounds: Japanese, Korean, Chinese, Russian, Greek and more.",
        listOf("romaji", "romanized", "romanised", "romanization", "pinyin", "transliteration", "sing along", "japanese", "korean", "chinese", "cyrillic", "pronunciation"),
        stores = listOf("lyricsInLatin"),
    ),
    PhoneSetting(
        SettingIds.LYRICS_CLOSE_MATCH, "Warn when lyrics are a close match", SettingsPage.LYRICS, "lyrics-close-match",
        "The note above lyrics found for a song under another name, that they may not be its own.",
        listOf("close match", "wrong lyrics", "lyrics warning", "approximate", "reupload", "uploaded"),
        stores = listOf("lyricsCloseMatchWarning"),
    ),
    PhoneSetting(
        SettingIds.LYRICS_SIZE, "Lyrics size", SettingsPage.LYRICS, "lyrics-look",
        "How large the lyrics are set.",
        listOf("lyrics text size", "bigger lyrics", "lyrics font"),
        stores = listOf("lyrics"),
    ),
    PhoneSetting(
        SettingIds.LYRICS_ALIGNMENT, "Lyrics lined up", SettingsPage.LYRICS, "lyrics-look",
        "Against the left, the right, or centred.",
        listOf("alignment", "centre", "center", "left", "right"),
        stores = listOf("lyrics"),
    ),
    PhoneSetting(
        SettingIds.LYRICS_DIM, "Dim the other lines", SettingsPage.LYRICS, "lyrics-look",
        "So the eye finds the line being sung.",
        listOf("highlight current line", "karaoke", "fade lines"),
        stores = listOf("lyrics"),
    ),
    // Last.fm and Libre.fm sign in on a page of their own, and both cards keep that page to copy while the sign-in
    // waits -- for a browser that did not open it -- so both are found by what the button there says.
    PhoneSetting(
        SettingIds.LAST_FM, "Last.fm", SettingsPage.SCROBBLING, "lastfm",
        "Counts what you listen to, wherever you listen.",
        listOf("scrobble", "scrobbling", "lastfm", "last fm", "copy link", "sign-in link", "browser did not open"),
        stores = listOf("lastFmUsername"),
    ),
    PhoneSetting(
        SettingIds.LIBRE_FM, "Libre.fm", SettingsPage.SCROBBLING, "librefm",
        "The free scrobbling service, signed in to on its own page as Last.fm is.",
        listOf("scrobble", "scrobbling", "librefm", "libre fm", "gnu fm", "open source", "copy link", "sign-in link", "browser did not open"),
        stores = listOf("libreFmUsername"),
    ),
    PhoneSetting(
        SettingIds.LISTENBRAINZ, "ListenBrainz", SettingsPage.SCROBBLING, "listenbrainz",
        "Scrobbling to ListenBrainz, with a user token.",
        listOf("scrobble", "scrobbling", "listen brainz", "token", "musicbrainz"),
        stores = listOf("listenBrainzUsername"),
    ),
    // Services
    PhoneSetting(
        SettingIds.YOUTUBE_SIGN_IN, "YouTube Music sign-in", SettingsPage.YOUTUBE, "youtube",
        "Your playlists and likes, through YouTube's own sign-in page.",
        listOf("youtube", "google account", "log in", "cookies", "channel", "brand account"),
        stores = listOf("youtubeCookies", "youtubePageId", "youtubeChannelName", "youtubeAuthUser", "youtubeChannelPhoto", "youtubeUserAgent", "youtubeBrowser"),
    ),
    PhoneSetting(
        SettingIds.YOUTUBE_HISTORY, "Add what I play to my YouTube Music history", SettingsPage.YOUTUBE, "youtube",
        "So YouTube Music's own recommendations learn from it too.",
        listOf("watch history", "recommendations", "youtube history"),
        stores = listOf("youtubeHistory"),
        whenShown = "Once signed in to YouTube Music.",
    ),
    PhoneSetting(
        SettingIds.SOUNDCLOUD_SIGN_IN, "SoundCloud sign-in", SettingsPage.SOUNDCLOUD, "soundcloud",
        "Your likes and playlists, through SoundCloud's own sign-in page.",
        listOf("soundcloud", "log in", "cookies"),
        stores = listOf("soundCloudCookies", "soundCloudBrowser"),
    ),
    PhoneSetting(
        SettingIds.SOUNDCLOUD_PROFILE, "SoundCloud profile name", SettingsPage.SOUNDCLOUD, "soundcloud",
        "SoundCloud finds your own playlists by it.",
        listOf("soundcloud username", "profile"),
        stores = listOf("soundCloudUsername"),
    ),
    PhoneSetting(
        SettingIds.SPOTIFY_SIGN_IN, "Spotify sign-in", SettingsPage.SPOTIFY, "spotify",
        "Your playlists, liked songs and search, with any account; Premium plays in Spotify's app.",
        listOf("spotify", "connect spotify", "premium", "log in"),
        stores = listOf("spotifyAccountName", "spotifyCanPlay"),
    ),
    PhoneSetting(
        SettingIds.SPOTIFY_PLAYBACK, "Play Spotify songs on Spotify", SettingsPage.SPOTIFY, "spotify",
        "In your Spotify app, on this phone, a computer or a speaker, rather than matched on YouTube Music.",
        listOf("spotify connect", "spotify app", "play on spotify", "spotify device"),
        stores = listOf("spotifyPlayback", "spotifyDevice"),
    ),
    PhoneSetting(
        SettingIds.SPOTIFY_OWN_APP, "Use your own Spotify app", SettingsPage.SPOTIFY, "spotify",
        "Sign in through a Spotify app of your own, with its Client ID.",
        listOf("client id", "developer", "dashboard", "redirect"),
        stores = listOf("spotifyClientId"),
    ),
    // The two ways in that need no sign-in, found by what somebody whose sign-in Spotify refuses would type: that
    // they have no Premium, the playlist they want, or the file Spotify sent them by its name.
    PhoneSetting(
        SettingIds.SPOTIFY_PUBLIC_PLAYLISTS, "Spotify public playlists", SettingsPage.SPOTIFY, "spotify-public",
        "Follow public Spotify playlists by their links, with no sign-in and no Premium; their first 100 songs.",
        listOf(
            "public playlist", "playlist link", "follow playlist", "follow a playlist", "share link", "spotify link",
            "without premium", "no premium", "without signing in", "no sign-in", "without an account",
        ),
        stores = listOf("spotifyPublicPlaylists"),
    ),
    PhoneSetting(
        SettingIds.SPOTIFY_IMPORT, "Import from Spotify's data download", SettingsPage.SPOTIFY, "spotify-import",
        "Your Spotify playlists and Liked Songs, from the file Spotify sends you, as playlists of Noctorium's own.",
        listOf(
            "import spotify", "spotify import", "liked songs", "spotify liked songs", "my_spotify_data", "my_spotify_data.zip",
            "download your data",
            "account data", "privacy settings", "zip", "private playlists", "without premium", "no premium",
        ),
    ),
    PhoneSetting(
        SettingIds.BANDCAMP_NAME, "Bandcamp name", SettingsPage.BANDCAMP, "bandcamp",
        "Your collection and wishlist in the library; no sign-in needed.",
        listOf("bandcamp", "collection", "wishlist", "fan"),
        stores = listOf("bandcampUsername"),
    ),
    PhoneSetting(
        SettingIds.BANDCAMP_GENRES, "Bandcamp genres on Home", SettingsPage.BANDCAMP, "bandcamp-genres",
        "A row on Home of what sells best on Bandcamp in each genre picked.",
        listOf("genres", "best sellers", "bandcamp rows"),
        stores = listOf("bandcampGenres"),
    ),

    // Apple Music signs in on Apple's own page, with pasting the web player's cookie as the way round it; the
    // storefront is the account's, so it is found here too.
    PhoneSetting(
        SettingIds.APPLE_MUSIC_SIGN_IN, "Apple Music sign-in", SettingsPage.APPLE_MUSIC, "apple-music",
        "Your library and Home's rows, through Apple's own sign-in page. Search and links work without it.",
        listOf(
            "apple", "apple id", "itunes", "log in", "cookie", "media-user-token", "paste cookie", "storefront", "country",
        ),
        stores = listOf("appleMusicSignedIn", "appleMusicStorefront"),
    ),
    PhoneSetting(
        SettingIds.APPLE_MUSIC_DEVELOPER_TOKEN, "Apple Music developer token", SettingsPage.APPLE_MUSIC, "apple-music-token",
        "Read Apple Music with a MusicKit developer token of your own, rather than the one its web player is served.",
        listOf("musickit", "developer", "token", "jwt", "apple developer"),
    ),
    PhoneSetting(
        SettingIds.DEEZER_PROFILE, "Deezer profile", SettingsPage.DEEZER, "deezer",
        "Your public playlists, loved tracks and albums in the library, and Deezer's rows on Home; no sign-in needed.",
        listOf("deezer", "loved tracks", "favourites", "favorites", "profile link", "profile number"),
        stores = listOf("deezerProfileId", "deezerProfileName"),
    ),
    PhoneSetting(
        SettingIds.TIDAL_SIGN_IN, "Tidal sign-in", SettingsPage.TIDAL, "tidal",
        "Your collection and your mixes, through Tidal's own sign-in page in the browser.",
        listOf("tidal", "connect tidal", "log in", "collection", "mixes"),
        stores = listOf("tidalUserId", "tidalAccountName", "tidalCountry"),
    ),
    PhoneSetting(
        SettingIds.TIDAL_APP, "Your Tidal app", SettingsPage.TIDAL, "tidal-app",
        "The client id, and the secret if you like, of an app you register at developer.tidal.com.",
        listOf("client id", "client secret", "secret", "developer", "dashboard", "redirect", "developer.tidal.com"),
    ),
    PhoneSetting(
        SettingIds.HYBRID_SEARCH, "Hybrid search", SettingsPage.SEARCH, "hybrid",
        "The services the Hybrid chip on Search asks at once.",
        listOf("search all services", "which services", "search sources", "all services"),
        stores = listOf("hybridSearch"),
    ),
    PhoneSetting(
        SettingIds.LINKS_IN_SEARCH, "Play links pasted into Search", SettingsPage.SEARCH, "links-in-search",
        "A music link pasted into the search box plays at once, with no need for the Link page.",
        listOf("paste link", "link in search", "play link", "url", "links page"),
        stores = listOf("playLinksFromSearch"),
    ),
    // This phone
    PhoneSetting(
        SettingIds.PLAYER_MODE, "Player mode", SettingsPage.PHONE, "player-mode",
        "Noctorium as this phone's home screen, turning a spare phone into a music player.",
        listOf("launcher", "home screen", "mp3 player", "music player", "dedicated", "kiosk", "spare phone", "ipod"),
    ),
    PhoneSetting(
        SettingIds.KEEP_PLAYING, "Keep playing when the phone locks", SettingsPage.PHONE, "keep-playing",
        "Letting Noctorium run in the background, so the music carries on with the screen off.",
        listOf("background", "battery", "battery optimisation", "battery optimization", "stops when locked", "doze"),
        stores = listOf("phone.askedAboutBackground"),
    ),
    PhoneSetting(
        SettingIds.OPEN_LINKS, "Open music links in Noctorium", SettingsPage.PHONE, "open-links",
        "Song, album and playlist links tapped in a chat or a browser open here and play.",
        listOf("open by default", "supported links", "default app", "links", "open links", "youtube links", "spotify links", "soundcloud links"),
    ),
    // What somebody types whose phone keeps closing Noctorium: that it gets killed, that it stops playing, what their
    // phone's own settings call the switch it needs, and the site everybody is sent to about it.
    PhoneSetting(
        SettingIds.KEEP_ALIVE, "Keep Noctorium alive", SettingsPage.PHONE, "keep-alive",
        "Keeps it running in the background with a quiet notification, and brings it back when the phone stops it.",
        listOf(
            "keep alive", "keepalive", "stay alive", "background", "running in the background", "killed", "gets killed",
            "closes by itself", "app closes", "stops playing", "music stops", "keeps stopping", "battery", "battery saver",
            "autostart", "auto start", "auto-launch", "app launch", "never sleeping", "dontkillmyapp", "power manager",
            "after restart", "after reboot", "start on boot", "notification", "restricted", "unrestricted",
            "background activity", "allow background activity", "switch apps", "stops when i switch apps", "battery usage",
        ),
        stores = listOf("phone.keepAlive"),
    ),
    PhoneSetting(
        SettingIds.KEEP_SCREEN_ON, "Keep the screen on", SettingsPage.PHONE, "phone",
        "While something is playing.",
        listOf("screen timeout", "stay awake", "screen off", "wake"),
        stores = listOf("phone.keepScreenOn"),
    ),
    PhoneSetting(
        SettingIds.WIFI_ONLY, "Download on Wi-Fi only", SettingsPage.PHONE, "phone",
        "Refuses downloads on mobile data.",
        listOf("wifi", "mobile data", "metered", "cellular", "downloads"),
        stores = listOf("phone.downloadOnWifiOnly"),
    ),
    PhoneSetting(
        SettingIds.DATA_SAVER, "Data saver", SettingsPage.PHONE, "phone",
        "Lower-quality audio, to use less data.",
        listOf("audio quality", "streaming quality", "low quality", "mobile data", "bandwidth"),
        stores = listOf("phone.dataSaver"),
    ),
    PhoneSetting(
        SettingIds.HAPTICS, "Haptics", SettingsPage.PHONE, "phone",
        "A short tick when a control does something.",
        listOf("vibration", "vibrate", "feedback", "buzz"),
        stores = listOf("phone.haptics"),
    ),
    PhoneSetting(
        SettingIds.CONNECT_TAB, "Your devices, and where the music is", SettingsPage.CONNECT, "connect",
        "Every device with what it is playing, on the Connect tab: play here, or on any of them.",
        listOf(
            "connect tab", "devices", "play on computer", "play on another device", "speaker", "where is the music", "move the music",
            "transfer", "hand over", "controlled from", "playing on",
        ),
        tab = Destination.CONNECT,
    ),
    PhoneSetting(
        SettingIds.TOGETHER, "Listen together", SettingsPage.CONNECT, "connect",
        "A room where you and your friends hear the same song at the same moment.",
        listOf("room", "party", "friends", "jam", "group session", "room code"),
        tab = Destination.TOGETHER,
    ),
    PhoneSetting(
        SettingIds.CONNECT_ADDRESS, "Add a device by its address", SettingsPage.CONNECT, "connect",
        "On the Connect tab, for a network that keeps your devices from seeing each other.",
        listOf("ip address", "address", "port", "device not found", "can't find computer", "manual", "firewall"),
        whenShown = "Once Connect is on and signed in.",
        tab = Destination.CONNECT,
    ),
    PhoneSetting(
        SettingIds.CONNECT_NAME, "Name this phone", SettingsPage.CONNECT, "connect",
        "What your other devices call this one.",
        listOf("device name", "phone name"),
        stores = listOf("connect.deviceName"),
    ),
    // The switch, by its own name, and by every way of saying "turn it off": the one thing people come looking for
    // Connect in Settings to do, which is why it is first among Connect's when all they type is "connect".
    PhoneSetting(
        SettingIds.CONNECT_ENABLED, "Noctorium Connect", SettingsPage.CONNECT, "connect",
        "On or off. On, this phone finds your other devices on the same Wi-Fi, and they can find it.",
        listOf(
            "turn off connect", "turn on connect", "disable connect", "enable connect", "switch off connect", "switch on connect",
            "connect off", "connect on", "stop announcing", "hide this phone", "let my other devices find this one", "cast",
            "remote control", "other devices", "handoff",
        ),
        stores = listOf("connect.enabled", "connect.deviceId"),
    ),
    PhoneSetting(
        SettingIds.EXPORT_FOLDER, "Folder for saved music", SettingsPage.SAVING, "saving",
        "Where songs saved to the phone go.",
        listOf("export", "save", "download folder", "mp3", "music folder", "storage"),
        stores = listOf("exportFolder"),
    ),
    // About
    PhoneSetting(
        SettingIds.CHECK_UPDATES, "Look for updates automatically", SettingsPage.UPDATES, "updates",
        "When you open Noctorium, and every six hours. Nothing downloads without asking.",
        listOf("update", "new version", "upgrade", "github", "release"),
        stores = listOf("updates.checkOnLaunch", "updates.dismissedVersion"),
    ),
    PhoneSetting(
        SettingIds.EXPERIMENTAL, "Codes", SettingsPage.EXPERIMENTAL, "experimental",
        "Things that are not settings yet: type a code and press Enter.",
        listOf("experimental", "code", "codes", "easter egg", "secret", "cheat"),
    ),
    PhoneSetting(
        SettingIds.DIAGNOSTICS, "Diagnostics", SettingsPage.DIAGNOSTICS, "diagnostics",
        "Check what this phone can reach and play.",
        listOf("troubleshooting", "test connection", "debug", "problems", "not working"),
    ),
)

/**
 * What the settings file keeps that is not a setting on the phone, and why: the desktop's own, and what is
 * remembered rather than chosen. With [PHONE_SETTINGS]' stores, every preference is accounted for -- a test
 * holds to that, so a setting added to Base is not quietly left out of the phone's search.
 */
internal val NOT_PHONE_SETTINGS: Map<String, String> = mapOf(
    "settingsSyncAsked" to "Not a setting: whether keeping settings with the account was offered since signing in.",
    "seasonApplied" to "Not a setting: the season whose theme is on, which the seasons set themselves.",
    "playlistPlayedAt" to "Not a setting: when each playlist was last played from, for the Library's order.",
    "pinnedPlaylists" to "Not a setting: the playlists pinned in the Library, pinned and unpinned there.",
    "themeBeforeSeason" to "Not a setting: the theme a season took the place of, to put back after it.",
    "miniPlayerSkin" to "The mini player's skin: the desktop's and the web player's, which have a mini player.",
    "lookBefore" to "Not a setting: how things were before the last look, for its Undo.",
    "themeBefore" to "Not a setting: whether themes followed the day before the last look, for its Undo.",
    "shadowPicture" to "A secret, kept out of search: only the code in Experimental shows it.",
    "setupDone" to "Not a setting: whether the first-time setup has been finished or skipped, which it sets itself.",
    "setupStep" to "Not a setting: where the first-time setup was left.",
    "setupQuick" to "Not a setting: which way through the first-time setup was taken.",
    "playerBarStyle" to "The desktop's player bar; the phone's is phone.playerBarStyle.",
    "hoverControls" to "Controls that appear under a pointer: a phone has no pointer.",
    "backgroundDepth" to "The desktop window's background.",
    "desktop" to "The desktop's own settings.",
    "discord" to "Discord's presence needs its desktop app.",
    "discordPresenceEnabled" to "Discord's presence needs its desktop app.",
    "remoteControl" to "The remote control at localhost:6932 is the desktop's: a phone serves no page for a browser to open.",
    "searchMode" to "The Search page's chip, remembered as it was left.",
    "streamWidgets" to "Stream widgets are served by the desktop, for OBS on the same computer.",
)

/** Settings matching [query], best first. */
internal fun searchPhoneSettings(query: String): List<Pair<PhoneSetting, SettingMatch>> {
    val byId = PHONE_SETTINGS.associateBy(PhoneSetting::id)
    return SettingsSearch.search(query, PHONE_SETTINGS.map(PhoneSetting::entry)).map { byId.getValue(it.entry.id) to it }
}
