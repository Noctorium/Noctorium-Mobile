package app.noctorium.android.ui

import app.noctorium.language.Language
import app.noctorium.language.t
import androidx.compose.foundation.selection.toggleable
import androidx.compose.ui.semantics.Role
import androidx.compose.material3.Switch
import app.noctorium.settings.LyricsSpacing
import app.noctorium.settings.LyricsHighlight
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.noctorium.core.AppState
import app.noctorium.lyrics.LyricsProviderId
import app.noctorium.scrobble.AudioscrobblerSite
import app.noctorium.settings.AccentPreset
import app.noctorium.settings.ArtworkShape
import app.noctorium.settings.FontChoice
import app.noctorium.settings.HomePart
import app.noctorium.settings.PhonePlayerBarStyle
import app.noctorium.settings.LyricsAlignment
import app.noctorium.settings.LyricsSize
import app.noctorium.settings.PlayerButton
import app.noctorium.settings.ThemeColours
import app.noctorium.settings.ThemeGlow
import app.noctorium.settings.ThemePreset
import app.noctorium.settings.offeredThemes
import app.noctorium.settings.ThemeSkin
import app.noctorium.settings.contrastRatio
import app.noctorium.settings.parseHexColour
import app.noctorium.settings.themeColours
import app.noctorium.settings.themeGlow
import app.noctorium.settings.toHexColour
import app.noctorium.settings.BadgePolicy
import app.noctorium.settings.CardSize
import app.noctorium.settings.CornerStyle
import app.noctorium.settings.SurfaceStyle
import app.noctorium.settings.TextSize
import app.noctorium.settings.PlayerBarPosition
import app.noctorium.settings.ScrobbleConnectionStatus
import app.noctorium.settings.ScrobbleServiceState
import app.noctorium.settings.SettingsState
import app.noctorium.settings.StartPage
import app.noctorium.settings.SettingsButton
import app.noctorium.settings.TimeDisplay

/*
 * How Noctorium looks, with the desktop's own choices reaching the phone: the cards of Settings' Look section.
 *
 * The same preferences object drives both, so most of what is here is a setting the desktop already has --
 * the theme, the accent, card size, badges, the seek bar, which screen opens first, and the time readout.
 * One of the desktop's is left out because it describes a thing a phone has not got: hover controls need a
 * pointer to hover. The player bar's position used to be left out on the same reasoning and was not the same
 * case at all -- a phone screen has a top, and some people want the bar there.
 *
 * Then the ways of making it one's own: an accent of the listener's own colour, the typeface, what Home is
 * made of, which of the player's buttons are there at all, the icons, and the Playlist layout's table.
 */

/**
 * What Home is made of. Each part can be put away and brought back; the service rows go together by
 * service, since a listener who does not want SoundCloud's suggestions does not want any of them.
 */
@Composable
internal fun HomeLookCard(settings: SettingsState, state: AppState) {
    val hidden = settings.preferences.hiddenHomeParts
    SettingsCardShell {
        CardHeading(Glyph.HOME.image, t("Home"))
        Spacer(Modifier.height(6.dp))
        SettingAnchor(SettingIds.HOME_PARTS) {
            HomePart.entries.forEach { part ->
                Toggle(part.displayName, part.description, part !in hidden) { shown ->
                    state.setHomePartHidden(part, hidden = !shown)
                }
            }
        }
    }
}

/**
 * The buttons on the phone's player, the bar and the full screen both, each of which can go.
 *
 * Play, pause, next and previous are not offered: a player without them is not one. Nor is the queue,
 * which on a phone is a tab rather than a button. The sleep timer and Connect come back by themselves
 * while they are in use, and the card says so, so a hidden one is never a timer nobody can find.
 */
@Composable
internal fun PlayerButtonsCard(settings: SettingsState, state: AppState) {
    val hidden = settings.preferences.phone.hiddenPlayerButtons
    SettingsCardShell {
        CardHeading(Glyph.TUNE.image, t("Player buttons"))
        Text(
            t("Play, pause, next and previous always stay. A hidden sleep timer or Connect button still appears while it is in use."),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            fontSize = 11.sp,
            modifier = Modifier.padding(top = 4.dp, bottom = 6.dp),
        )
        val asked = settings.preferences.phone.shownPlayerButtons
        SettingAnchor(SettingIds.PLAYER_BUTTONS) {
            PHONE_PLAYER_BUTTONS.forEach { button ->
                Toggle(button.displayName, playerButtonWhere(button), showsPlayerButton(hidden, button, shown = asked)) { shown ->
                    state.updatePhone { choosingPlayerButton(button, shown) }
                }
            }
        }
    }
}

/** Where on the phone's player each button sits, so switching it off is not a guess at what goes. */
private fun playerButtonWhere(button: PlayerButton): String = when (button) {
    PlayerButton.SHUFFLE -> t("On the full screen, and on the Slim and Toolbar player bars.")
    PlayerButton.REPEAT -> t("On the full screen, and on the Slim and Toolbar player bars.")
    PlayerButton.LIKE -> t("The heart under the track on the full screen, and on the Toolbar 2 player bar.")
    PlayerButton.LYRICS -> t("The Aa at the top of the full screen.")
    PlayerButton.SLEEP_TIMER -> t("The moon at the top of the full screen.")
    PlayerButton.DEVICES -> t("Noctorium Connect, at the top of the full screen.")
    PlayerButton.VOLUME -> t("Volume, mute and the boost, beside the heart on the full screen.")
    PlayerButton.SPEED -> t("The dial under the seek bar on the full screen. It stays while the speed is not normal.")
    PlayerButton.QUEUE -> t("Beside the Aa at the top of the full screen; it opens the queue over the song. On Toolbar 2, the Queue tab.")
    PlayerButton.STOP -> t("Back to the start of the song, beside play on the full screen and on Toolbar 2. Off until asked for; the Toolbar player bar always has it.")
}

/** What Noctorium calls you, on the home screen's greeting. */
@Composable
internal fun ProfileNameCard(settings: SettingsState, state: AppState) {
    val preferences = settings.preferences
    var name by remember(preferences.profileName) { mutableStateOf(preferences.profileName) }
    SettingsCardShell {
        CardHeading(Glyph.ACCOUNT_CIRCLE.image, t("Your name"))
        Spacer(Modifier.height(10.dp))
        SettingAnchor(SettingIds.YOUR_NAME) {
            OutlinedTextField(
                name,
                { name = it.take(60) },
                label = { Text(t("Your name")) },
                singleLine = true,
                trailingIcon = {
                    if (name != preferences.profileName) {
                        SkinnedTextButton({ state.setProfileName(name) }) { Text(t("Save")) }
                    }
                },
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun ThemeCard(settings: SettingsState, state: AppState) {
    val preferences = settings.preferences
    SettingsCardShell {
        CardHeading(Glyph.PALETTE.image, t("Theme"))
        Text(
            t("Noctorium's own, and the palettes you may know from your editor. The desktop and the phone share it."),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            fontSize = 11.sp,
            modifier = Modifier.padding(top = 4.dp, bottom = 10.dp),
        )
        SettingAnchor(SettingIds.THEME) {
            // The themes, by family: "Mocha" on its own means nothing and "Catppuccin Mocha" does. Each chip
            // carries the theme's page with its accent on it, and a Glow theme's light, so the choice can be made by eye.
            offeredThemes.groupBy { it.family }.forEach { (family, presets) ->
                ChoiceRow(t("Theme · {0}", family)) {
                    presets.forEach { preset ->
                        val colours = preset.colours ?: preferences.customTheme
                        SkinnedFilterChip(
                            selected = preferences.theme == preset,
                            onClick = { state.setTheme(preset) },
                            label = { Text(preset.displayName, fontSize = 11.sp) },
                            leadingIcon = {
                                Surface(
                                    color = Color(colours.background),
                                    shape = RoundedCornerShape(4.dp),
                                    border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                    modifier = Modifier.size(16.dp),
                                ) {
                                    preset.glow?.let { SwatchGlow(it) }
                                    androidx.compose.foundation.layout.Box(
                                        Modifier.padding(4.dp).size(8.dp),
                                    ) {
                                        Surface(color = Color(colours.accent), shape = RoundedCornerShape(50), modifier = Modifier.size(8.dp)) {}
                                    }
                                }
                            },
                        )
                    }
                }
            }
            if (preferences.theme == ThemePreset.CUSTOM) {
                CustomThemeEditor(preferences.customTheme, state::setCustomTheme)
                Spacer(Modifier.height(10.dp))
            }
        }
    }
}

/**
 * A Glow theme's light across its chip's little page: drawn as the page's is, in the colour it has with nothing
 * playing, but [SWATCH_GLOW] times as strong, since at sixteen points the light as faint as it is on a whole screen
 * would be a page of black, and the chip is there to say red, plum or grey.
 */
@Composable
private fun SwatchGlow(glow: ThemeGlow) {
    val swatch = glow.copy(strength = (glow.strength * SWATCH_GLOW).coerceAtMost(.85f))
    Canvas(Modifier.fillMaxSize()) {
        swatch.placement.shapes.forEach { drawRect(glowBrush(swatch, it, Color(swatch.colour), size)) }
    }
}

private const val SWATCH_GLOW = 2.5f

@Composable
internal fun ColourCard(settings: SettingsState, state: AppState) {
    val preferences = settings.preferences
    SettingsCardShell {
        CardHeading(Glyph.COLOR_LENS.image, t("Colour and surfaces"))
        Spacer(Modifier.height(10.dp))

        SettingAnchor(SettingIds.ACCENT) {
            ChoiceRow(t("Accent")) {
                AccentPreset.entries.forEach { accent ->
                    val swatch = accent.argb
                        ?: preferences.themeColours().accent.takeIf { accent == AccentPreset.THEME }
                        ?: (AccentPreview.argb ?: preferences.customAccent).takeIf { accent == AccentPreset.CUSTOM }
                    SkinnedFilterChip(
                        selected = preferences.accent == accent,
                        onClick = { state.setAccent(accent) },
                        label = { Text(accent.displayName, fontSize = 11.sp) },
                        leadingIcon = swatch?.let { argb ->
                            {
                                Surface(
                                    color = Color(argb.toInt()),
                                    shape = RoundedCornerShape(50),
                                    modifier = Modifier.size(12.dp),
                                ) {}
                            }
                        },
                    )
                }
            }
            // The colour itself, only once "Your own" is the accent: offered to everybody, it would be a large
            // square of controls in the way of the rest of the card for a choice most people never make.
            if (preferences.accent == AccentPreset.CUSTOM) {
                AccentPicker(preferences.customAccent, state::setCustomAccent)
            }
        }

        SettingAnchor(SettingIds.SURFACES) {
            // The buttons and the page apart, so glass buttons can float over a solid page or solid ones over the wash.
            ChoiceRow(t("Button surfaces")) {
                SurfaceStyle.entries.forEach { style ->
                    SkinnedFilterChip(
                        selected = preferences.surfaceStyle == style,
                        onClick = { state.setSurfaceStyle(style) },
                        label = { Text(style.displayName, fontSize = 11.sp) },
                    )
                }
            }
            Text(
                if (preferences.surfaceStyle.isGlass) t("The player, the tabs and the search box float as glass, bending what scrolls beneath them.")
                else t("The player, the tabs and the search box in the theme's own colours."),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                fontSize = 11.sp,
                modifier = Modifier.padding(bottom = 10.dp),
            )
            val background = preferences.backgroundSurface ?: preferences.surfaceStyle
            ChoiceRow(t("Background surfaces")) {
                SurfaceStyle.entries.forEach { style ->
                    SkinnedFilterChip(
                        selected = background == style,
                        onClick = { state.setBackgroundSurface(style) },
                        label = { Text(style.displayName, fontSize = 11.sp) },
                    )
                }
            }
            Text(
                if (background.isGlass) t("The page takes the colour of the cover playing, blurred, for the glass to bend.")
                else t("The page in the theme's own colour."),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                fontSize = 11.sp,
                modifier = Modifier.padding(bottom = 10.dp),
            )
            Row(
                Modifier.fillMaxWidth().toggleable(preferences.materialExpressive, role = Role.Switch, onValueChange = state::setMaterialExpressive).padding(vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(Modifier.weight(1f)) {
                    Text(t("Material 3 Expressive"), fontSize = 13.sp)
                    Text(
                        t("Big rounded shapes, and from Android 12 the colours of your wallpaper in place of the theme's."),
                        color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 11.sp, lineHeight = 15.sp,
                    )
                }
                Spacer(Modifier.width(12.dp))
                Switch(preferences.materialExpressive, onCheckedChange = null)
            }
        }

        SettingAnchor(SettingIds.CORNERS) {
            ChoiceRow(t("Corners")) {
                CornerStyle.entries.forEach { corner ->
                    SkinnedFilterChip(
                        selected = preferences.cornerStyle == corner,
                        onClick = { state.setCornerStyle(corner) },
                        label = { Text(corner.displayName, fontSize = 11.sp) },
                    )
                }
            }
        }
        // Said rather than left to be found out: under a Windows theme the two choices above wait for another one.
        if (LocalSkin.current != ThemeSkin.STANDARD) {
            Text(
                t("The Windows themes draw their own corners, bars and taskbar, so the glass and the corners come back with any other theme."),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                fontSize = 11.sp,
            )
        }
    }
}

@Composable
internal fun TextAndLayoutCard(settings: SettingsState, state: AppState) {
    val preferences = settings.preferences
    SettingsCardShell {
        CardHeading(Glyph.TEXT_FIELDS.image, t("Text and layout"))
        Spacer(Modifier.height(10.dp))

        SettingAnchor(SettingIds.LANGUAGE) {
            ChoiceRow(t("Language")) {
                Language.entries.forEach { language ->
                    SkinnedFilterChip(
                        selected = preferences.language == language,
                        onClick = { state.setLanguage(language) },
                        label = { Text(if (language == Language.SYSTEM) t("System") else language.displayName, fontSize = 11.sp) },
                    )
                }
            }
            Text(
                t("What Noctorium is written in. System follows this phone."),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                fontSize = 11.sp,
                modifier = Modifier.padding(bottom = 10.dp),
            )
        }

        SettingAnchor(SettingIds.TEXT_SIZE) {
            ChoiceRow(t("Text size")) {
                TextSize.entries.forEach { size ->
                    SkinnedFilterChip(
                        selected = preferences.textSize == size,
                        onClick = { state.setTextSize(size) },
                        label = { Text(size.displayName, fontSize = 11.sp) },
                    )
                }
            }
            Text(
                t("Everything at once, on top of the phone's own text size."),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                fontSize = 11.sp,
                modifier = Modifier.padding(bottom = 10.dp),
            )
        }

        SettingAnchor(SettingIds.TYPEFACE) {
            // Each chip is set in its own typeface, so the choice is made by looking rather than by name.
            ChoiceRow(t("Typeface")) {
                FontChoice.entries.forEach { font ->
                    SkinnedFilterChip(
                        selected = preferences.font == font,
                        onClick = { state.setFont(font) },
                        label = { Text(font.displayName, fontSize = 12.sp, fontFamily = font.family()) },
                        leadingIcon = { Text("Aa", fontSize = 13.sp, fontWeight = FontWeight.SemiBold, fontFamily = font.family()) },
                    )
                }
            }
            Text(
                preferences.font.description,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                fontSize = 11.sp,
                modifier = Modifier.padding(bottom = 10.dp),
            )
        }

        SettingAnchor(SettingIds.HOME_LAYOUT) {
            ChoiceRow(t("Home layout")) {
                app.noctorium.settings.HomeLayout.entries.forEach { layout ->
                    SkinnedFilterChip(
                        selected = preferences.homeLayout == layout,
                        onClick = { state.setHomeLayout(layout) },
                        label = { Text(layout.displayName, fontSize = 11.sp) },
                    )
                }
            }
            Text(
                preferences.homeLayout.description,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                fontSize = 11.sp,
                modifier = Modifier.padding(bottom = 10.dp),
            )
        }

        SettingAnchor(SettingIds.CARD_SIZE) {
            ChoiceRow(t("Card size")) {
                CardSize.entries.forEach { size ->
                    SkinnedFilterChip(
                        selected = preferences.cardSize == size,
                        onClick = { state.setCardSize(size) },
                        label = { Text(size.displayName, fontSize = 11.sp) },
                    )
                }
            }
        }

        SettingAnchor(SettingIds.SERVICE_BADGES) {
            ChoiceRow(t("Service badges")) {
                BadgePolicy.entries.forEach { policy ->
                    SkinnedFilterChip(
                        selected = preferences.badgePolicy == policy,
                        onClick = { state.setBadgePolicy(policy) },
                        label = { Text(policy.displayName, fontSize = 11.sp) },
                    )
                }
            }
        }

        SettingAnchor(SettingIds.OPENS_ON) {
            ChoiceRow(t("Opens on")) {
                StartPage.entries.forEach { page ->
                    SkinnedFilterChip(
                        selected = preferences.startPage == page,
                        onClick = { state.setStartPage(page) },
                        label = { Text(page.displayName, fontSize = 11.sp) },
                    )
                }
            }
        }

        SettingAnchor(SettingIds.SETTINGS_BUTTON) {
            ChoiceRow(t("Settings button")) {
                SettingsButton.entries.forEach { placement ->
                    SkinnedFilterChip(
                        selected = preferences.settingsButton == placement,
                        onClick = { state.setSettingsButton(placement) },
                        label = { Text(placement.displayName, fontSize = 11.sp) },
                    )
                }
            }
        }

        SettingAnchor(SettingIds.ANIMATIONS) {
            Toggle(
                t("Animations"),
                t("Screens ease in, pages slide, and a new track's name rises into place. Off makes every change instant."),
                preferences.animations,
                onChange = state::setAnimations,
            )
        }
    }
}

@Composable
internal fun PlayerBarCard(settings: SettingsState, state: AppState) {
    val preferences = settings.preferences
    val playback by state.playback.collectAsStateWithLifecycle()
    SettingsCardShell {
        CardHeading(Glyph.SMART_DISPLAY.image, t("Player bar"))
        Spacer(Modifier.height(10.dp))

        SettingAnchor(SettingIds.SEEK_BAR) {
            // Each drawn as it will be, the Bars from the song that is playing, so the choice is made by eye.
            Text(t("Seek bar"), fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
            Text(
                t("On the now playing screen, and as the thin line along the player bar."),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                fontSize = 11.sp,
                modifier = Modifier.padding(bottom = 6.dp),
            )
            SeekBarPicker(preferences.progressBarStyle, playback.track?.queueKey ?: PREVIEW_SEED, state::setProgressBarStyle)
            Text(
                preferences.progressBarStyle.description,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                fontSize = 11.sp,
                modifier = Modifier.padding(bottom = 10.dp),
            )
        }

        SettingAnchor(SettingIds.PLAYER_BAR_POSITION) {
            ChoiceRow(t("Where it sits")) {
                PlayerBarPosition.entries.forEach { position ->
                    SkinnedFilterChip(
                        selected = preferences.playerBarPosition == position,
                        onClick = { state.setPlayerBarPosition(position) },
                        label = { Text(position.displayName, fontSize = 11.sp) },
                    )
                }
            }
        }

        SettingAnchor(SettingIds.PLAYER_BAR_LAYOUT) {
            Text(t("Layout"), fontSize = 12.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(bottom = 6.dp))
            PlayerBarPicker(preferences.phone.playerBarStyle) { layout -> state.updatePhone { copy(playerBarStyle = layout) } }
            Text(
                preferences.phone.playerBarStyle.description,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                fontSize = 11.sp,
                modifier = Modifier.padding(bottom = 10.dp),
            )
        }
        // Only while there is a taskbar to have a clock -- the Taskbar bar, or under the Windows themes the tabs --
        // and said, rather than gone, while there is not: the search finds it, and should not find nothing.
        val taskbar = LocalSkin.current != ThemeSkin.STANDARD || preferences.phone.playerBarStyle == PhonePlayerBarStyle.TASKBAR
        SettingAnchor(SettingIds.TASKBAR_CLOCK) {
            Toggle(
                t("Show the clock"),
                if (taskbar) {
                    t("The time in the taskbar's tray, as Windows showed it. Off gives its room to the buttons beside it.")
                } else {
                    t("The time in a taskbar's tray: on the Taskbar player bar, and under the Windows themes.")
                },
                preferences.taskbarClock,
                enabled = taskbar,
                onChange = state::setTaskbarClock,
            )
            Spacer(Modifier.height(6.dp))
        }

        SettingAnchor(SettingIds.TIME_DISPLAY) {
            ChoiceRow(t("Time shows")) {
                TimeDisplay.entries.forEach { display ->
                    SkinnedFilterChip(
                        selected = preferences.timeDisplay == display,
                        onClick = { state.setTimeDisplay(display) },
                        label = { Text(display.displayName, fontSize = 11.sp) },
                    )
                }
            }
        }
    }
}

/** What the Bars preview is made from while nothing is playing: any song's row is better than an even one. */
private const val PREVIEW_SEED = "noctorium"

/**
 * How the full-screen player looks: how it is laid out, the cover's shape, and whether its colours spill onto
 * the page.
 */
@Composable
internal fun NowPlayingLookCard(settings: SettingsState, state: AppState) {
    val preferences = settings.preferences
    SettingsCardShell {
        CardHeading(Glyph.ALBUM.image, t("Now playing"))
        Spacer(Modifier.height(10.dp))

        SettingAnchor(SettingIds.NOW_PLAYING_LAYOUT) {
            Text(t("Layout"), fontSize = 12.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(bottom = 6.dp))
            NowPlayingPicker(preferences.phone.nowPlayingLayout) { layout -> state.updatePhone { copy(nowPlayingLayout = layout) } }
            Text(
                preferences.phone.nowPlayingLayout.description,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                fontSize = 11.sp,
                modifier = Modifier.padding(bottom = 10.dp),
            )
        }

        SettingAnchor(SettingIds.TRACK_MENU) {
            ChoiceRow(t("Song menu")) {
                app.noctorium.settings.TrackMenuStyle.entries.forEach { style ->
                    SkinnedFilterChip(
                        selected = preferences.phone.trackMenuStyle == style,
                        onClick = { state.updatePhone { copy(trackMenuStyle = style) } },
                        label = { Text(style.displayName, fontSize = 11.sp) },
                    )
                }
            }
            Text(
                preferences.phone.trackMenuStyle.description,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                fontSize = 11.sp,
                modifier = Modifier.padding(bottom = 10.dp),
            )
        }

        SettingAnchor(SettingIds.COVER_SHAPE) {
            ChoiceRow(t("Cover shape")) {
                ArtworkShape.entries.forEach { shape ->
                    SkinnedFilterChip(
                        selected = preferences.phone.artworkShape == shape,
                        onClick = { state.updatePhone { copy(artworkShape = shape) } },
                        label = { Text(shape.displayName, fontSize = 11.sp) },
                    )
                }
            }
        }

        SettingAnchor(SettingIds.AMBIENT_BACKDROP) {
            Toggle(
                t("Ambient backdrop"),
                // A Glow theme's light is its backdrop, so there the switch counts only where the desktop asked for the cover.
                if (preferences.themeGlow == null) {
                    t("Tints the now playing screen with the artwork behind it.")
                } else {
                    t("On a Glow theme its own light is the backdrop, and the artwork is behind it only when the desktop's backdrop is the blurred cover.")
                },
                preferences.ambientBackdrop,
                onChange = state::setAmbientBackdrop,
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun ChoiceRow(label: String, chips: @Composable () -> Unit) {
    Column(Modifier.padding(bottom = 10.dp)) {
        Text(label, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
        Spacer(Modifier.height(4.dp))
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) { chips() }
    }
}

/**
 * Last.fm, Libre.fm and ListenBrainz, which count what is listened to wherever it is listened to.
 *
 * Last.fm and Libre.fm sign in the one way, since Libre.fm speaks Last.fm's own protocol: the service's page opens
 * in the browser, the listener allows Noctorium there, and the sign-in here finishes by itself. So they are one card
 * with two names ([AudioscrobblerCard]). ListenBrainz takes a token pasted in, as on the desktop.
 */
@Composable
internal fun LastFmCard(settings: SettingsState, state: AppState) = AudioscrobblerCard(
    AudioscrobblerSite.LAST_FM,
    settings.scrobbling.lastFm,
    anchor = SettingIds.LAST_FM,
    about = t("Counts what you listen to, wherever you listen. You sign in on Last.fm's own page."),
    connect = state::beginLastFmLogin,
    finish = state::finishLastFmLogin,
    disconnect = state::disconnectLastFm,
    state = state,
)

@Composable
internal fun LibreFmCard(settings: SettingsState, state: AppState) = AudioscrobblerCard(
    AudioscrobblerSite.LIBRE_FM,
    settings.scrobbling.libreFm,
    anchor = SettingIds.LIBRE_FM,
    about = t("The free scrobbling service. You sign in on its own page, as with Last.fm."),
    connect = state::beginLibreFmLogin,
    finish = state::finishLibreFmLogin,
    disconnect = state::disconnectLibreFm,
    state = state,
)

/**
 * A service that signs in the way Last.fm does, [site], as [service] stands: not connected, starting, waiting for
 * Noctorium to be allowed on its page, connected, or refused.
 *
 * Whatever went wrong is said in the error colour, with the button to connect again under it, so a sign-in the
 * service stopped taking -- which keeps the scrobbles to send once it is back -- does not read as a quiet "not
 * connected".
 */
@Composable
private fun AudioscrobblerCard(
    site: AudioscrobblerSite,
    service: ScrobbleServiceState,
    anchor: String,
    about: String,
    connect: () -> Unit,
    finish: () -> Unit,
    disconnect: () -> Unit,
    state: AppState,
) {
    SettingsCardShell(anchor = anchor) {
        CardHeading(Glyph.HISTORY.image, site.displayName)
        Text(
            about,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            fontSize = 11.sp,
            modifier = Modifier.padding(top = 4.dp, bottom = 8.dp),
        )
        when (service.status) {
            ScrobbleConnectionStatus.CONNECTED -> {
                Text(service.username?.let { t("Connected as {0}", it) } ?: t("Connected."), fontSize = 13.sp)
                Spacer(Modifier.height(8.dp))
                SkinnedOutlinedButton(disconnect) { Text(t("Disconnect")) }
            }
            ScrobbleConnectionStatus.AWAITING_APPROVAL -> ScrobblerWaiting(site, service, finish, cancel = disconnect, state)
            ScrobbleConnectionStatus.CONNECTING -> Row(verticalAlignment = Alignment.CenterVertically) {
                CircularProgressIndicator(Modifier.size(14.dp), strokeWidth = 2.dp)
                Spacer(Modifier.width(8.dp))
                Text(service.message ?: t("Starting {0} sign-in…", site.displayName), fontSize = 12.sp)
            }
            ScrobbleConnectionStatus.ERROR -> {
                Text(service.message ?: t("Something went wrong."), color = MaterialTheme.colorScheme.error, fontSize = 12.sp)
                Spacer(Modifier.height(8.dp))
                SkinnedButton(connect) { Text(t("Connect again")) }
            }
            ScrobbleConnectionStatus.DISCONNECTED -> {
                Text(service.message ?: t("Not connected."), color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 12.sp)
                Spacer(Modifier.height(8.dp))
                SkinnedButton(connect) { Text(t("Sign in")) }
            }
        }
    }
}

/**
 * A sign-in waiting for Noctorium to be allowed on [site]'s page.
 *
 * Allowing it there, in whichever browser, finishes the sign-in here by itself; Finish sign-in is for a wait that
 * has stopped looking, or one carried over from before Noctorium was last closed. The page is kept for as long as
 * the wait lasts, for a phone whose browser did not open it or a page closed too soon: Copy link and Open again
 * reach it, and its address is set out in words that can be selected, to be read or pressed on.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ScrobblerWaiting(
    site: AudioscrobblerSite,
    service: ScrobbleServiceState,
    finish: () -> Unit,
    cancel: () -> Unit,
    state: AppState,
) {
    Text(service.message ?: t("Allow Noctorium on {0}'s page, and it connects by itself.", site.displayName), fontSize = 12.sp)
    service.approvalUrl?.let { page ->
        Spacer(Modifier.height(6.dp))
        SelectionContainer {
            Text(
                page,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                fontSize = 10.sp,
                fontFamily = FontFamily.Monospace,
                lineHeight = 13.sp,
            )
        }
    }
    Spacer(Modifier.height(10.dp))
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        SkinnedButton(finish) { Text(t("Finish sign-in")) }
        service.approvalUrl?.let { page ->
            SkinnedOutlinedButton({ state.copyScrobblerSignInLink(site) }) {
                Icon(Glyph.CONTENT_COPY.image, null, Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text(t("Copy link"))
            }
            SkinnedOutlinedButton({ state.openExternalUrl(page) }) {
                Icon(Glyph.OPEN_IN_NEW.image, null, Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text(t("Open again"))
            }
        }
        // Centred on its row: under the Windows themes a text button is the smaller push button of a dialog's Cancel.
        SkinnedTextButton(cancel, Modifier.align(Alignment.CenterVertically)) { Text(t("Cancel")) }
    }
}

@Composable
internal fun ListenBrainzCard(settings: SettingsState, state: AppState) {
    val scrobbling = settings.scrobbling
    var token by remember { mutableStateOf("") }

    SettingsCardShell(anchor = SettingIds.LISTENBRAINZ) {
        CardHeading(Glyph.HISTORY.image, "ListenBrainz")
        Spacer(Modifier.height(6.dp))
        Text(
            scrobbling.listenBrainz.username?.let { t("Connected as {0}", it) } ?: t("Not connected."),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            fontSize = 11.sp,
        )
        if (scrobbling.listenBrainz.status == ScrobbleConnectionStatus.CONNECTED) {
            Spacer(Modifier.height(8.dp))
            SkinnedOutlinedButton(state::disconnectListenBrainz) { Text(t("Disconnect")) }
        } else {
            Spacer(Modifier.height(8.dp))
            OutlinedTextField(
                token,
                { token = it.trim() },
                label = { Text(t("User token")) },
                singleLine = true,
                supportingText = { Text(t("From listenbrainz.org, under Settings.")) },
                modifier = Modifier.fillMaxWidth(),
            )
            Spacer(Modifier.height(8.dp))
            SkinnedButton({ state.connectListenBrainz(token) }, enabled = token.isNotBlank()) { Text(t("Sign in")) }
        }
    }
}

/**
 * Which lyric source every song opens on. The rest are still asked; this one is shown first when it has an
 * answer. The same choice the row of sources above the lyrics makes, shown here so it can be put back.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun LyricsCard(settings: SettingsState, state: AppState) {
    val preferred = settings.preferences.lyricsProvider

    SettingsCardShell(anchor = SettingIds.LYRICS_SOURCE) {
        CardHeading(Glyph.LYRICS.image, t("Open lyrics on"))
        Spacer(Modifier.height(6.dp))
        Text(
            t("Eight sources are asked at once. Choose one to read first whenever it has the song, or let the best answer win. Tapping a source above the lyrics changes this too."),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            fontSize = 11.sp,
        )
        Spacer(Modifier.height(10.dp))
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            SkinnedFilterChip(
                selected = preferred == null,
                onClick = state::clearPreferredLyricsProvider,
                label = { Text(t("The best answer"), fontSize = 11.sp) },
            )
            LyricsProviderId.entries.forEach { provider ->
                SkinnedFilterChip(
                    selected = preferred == provider,
                    onClick = { state.selectLyricsProvider(provider) },
                    label = { Text(provider.displayName, fontSize = 11.sp) },
                )
            }
        }
    }
}

/**
 * How the lyrics are set: their size, the edge they sit against, and whether the lines not being sung step
 * back. Three lines drawn exactly as the lyrics will be sit above the choices, since "Large" and "Huge"
 * mean little until they are seen at the size of a phone.
 */
@Composable
internal fun LyricsLookCard(settings: SettingsState, state: AppState) {
    val look = settings.preferences.lyrics

    SettingsCardShell {
        CardHeading(Glyph.FORMAT_SIZE.image, t("How lyrics look"))
        Spacer(Modifier.height(10.dp))
        Surface(
            color = MaterialTheme.colorScheme.background.copy(alpha = .6f),
            shape = RoundedCornerShape(10.dp),
            modifier = Modifier.fillMaxWidth().padding(bottom = 10.dp),
        ) {
            Column(Modifier.padding(horizontal = 8.dp, vertical = 6.dp)) {
                LyricLine(t("A line already sung"), active = false, synced = true, look = look)
                LyricLine(t("The line being sung"), active = true, synced = true, look = look)
                LyricLine(t("A line still to come"), active = false, synced = true, look = look)
            }
        }

        SettingAnchor(SettingIds.LYRICS_SIZE) {
            ChoiceRow(t("Size")) {
                LyricsSize.entries.forEach { size ->
                    SkinnedFilterChip(
                        selected = look.size == size,
                        onClick = { state.updateLyricsLook { copy(size = size) } },
                        label = { Text(size.displayName, fontSize = 11.sp) },
                    )
                }
            }
        }
        SettingAnchor(SettingIds.LYRICS_ALIGNMENT) {
            ChoiceRow(t("Lined up")) {
                LyricsAlignment.entries.forEach { alignment ->
                    SkinnedFilterChip(
                        selected = look.alignment == alignment,
                        onClick = { state.updateLyricsLook { copy(alignment = alignment) } },
                        label = { Text(alignment.displayName, fontSize = 11.sp) },
                    )
                }
            }
        }
        SettingAnchor(SettingIds.LYRICS_DIM) {
            Toggle(
                t("Dim the other lines"),
                t("So the eye finds the one being sung. Off sets every line at full strength, with that one in the accent."),
                look.dimOtherLines,
            ) { dim -> state.updateLyricsLook { copy(dimOtherLines = dim) } }
        }
        SettingAnchor(SettingIds.LYRICS_FONT) {
            ChoiceRow(t("Typeface")) {
                (listOf<FontChoice?>(null) + FontChoice.entries).forEach { font ->
                    SkinnedFilterChip(selected = look.font == font, onClick = { state.updateLyricsLook { copy(font = font) } }, label = { Text(font?.displayName ?: t("As everywhere"), fontSize = 11.sp) })
                }
            }
        }
        SettingAnchor(SettingIds.LYRICS_SPACING) {
            ChoiceRow(t("Line spacing")) {
                LyricsSpacing.entries.forEach { spacing ->
                    SkinnedFilterChip(selected = look.spacing == spacing, onClick = { state.updateLyricsLook { copy(spacing = spacing) } }, label = { Text(spacing.displayName, fontSize = 11.sp) })
                }
            }
        }
        SettingAnchor(SettingIds.LYRICS_HIGHLIGHT) {
            ChoiceRow(t("The line being sung")) {
                LyricsHighlight.entries.forEach { highlight ->
                    SkinnedFilterChip(selected = look.highlight == highlight, onClick = { state.updateLyricsLook { copy(highlight = highlight) } }, label = { Text(highlight.displayName, fontSize = 11.sp) })
                }
            }
            Toggle(t("Light round it"), t("A soft light round the line being sung."), look.glow) { on -> state.updateLyricsLook { copy(glow = on) } }
        }
    }
}

/**
 * Six hex colours and a switch: the listener's own theme.
 *
 * Applied only when every field reads as a colour, and warned about -- not refused -- when the writing
 * would sit too close to the page to read. Six boxes that take the values people copy out of a palette's
 * README are what a theme actually arrives as.
 */
@Composable
private fun CustomThemeEditor(current: ThemeColours, apply: (ThemeColours) -> Unit) {
    var background by remember(current) { mutableStateOf(current.background.toHexColour()) }
    var panel by remember(current) { mutableStateOf(current.panel.toHexColour()) }
    var card by remember(current) { mutableStateOf(current.card.toHexColour()) }
    var text by remember(current) { mutableStateOf(current.text.toHexColour()) }
    var subtext by remember(current) { mutableStateOf(current.subtext.toHexColour()) }
    var accent by remember(current) { mutableStateOf(current.accent.toHexColour()) }
    var light by remember(current) { mutableStateOf(current.light) }

    val parsed = listOf(background, panel, card, text, subtext, accent).map(::parseHexColour)
    val complete = parsed.all { it != null }
    val readable = complete && contrastRatio(parsed[3]!!, parsed[0]!!) >= 4.5

    Column(Modifier.padding(bottom = 6.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(t("Your colours"), fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            HexField(t("Background"), background, Modifier.weight(1f)) { background = it }
            HexField(t("Panel"), panel, Modifier.weight(1f)) { panel = it }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            HexField(t("Card"), card, Modifier.weight(1f)) { card = it }
            HexField(t("Text"), text, Modifier.weight(1f)) { text = it }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            HexField(t("Muted text"), subtext, Modifier.weight(1f)) { subtext = it }
            HexField(t("Accent"), accent, Modifier.weight(1f)) { accent = it }
        }
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(t("Light theme"), fontSize = 13.sp)
                Text(t("Dark writing on a pale page."), color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 11.sp)
            }
            SkinnedSwitch(light, { light = it })
        }
        if (complete && !readable) {
            Text(
                t("The text and the background are too close to read comfortably (contrast {0}, where 4.5 is the floor).", "%.1f".format(contrastRatio(parsed[3]!!, parsed[0]!!))),
                color = MaterialTheme.colorScheme.error,
                fontSize = 11.sp,
            )
        }
        SkinnedButton(
            onClick = { apply(ThemeColours(parsed[0]!!, parsed[1]!!, parsed[2]!!, parsed[3]!!, parsed[4]!!, parsed[5]!!, light)) },
            enabled = complete,
        ) { Text(t("Apply")) }
    }
}

@Composable
private fun HexField(label: String, value: String, modifier: Modifier, change: (String) -> Unit) {
    val colour = parseHexColour(value)
    OutlinedTextField(
        value,
        { change(it.take(9)) },
        label = { Text(label, fontSize = 11.sp) },
        singleLine = true,
        isError = colour == null,
        leadingIcon = {
            Surface(
                color = colour?.let { Color(it) } ?: Color.Transparent,
                shape = RoundedCornerShape(50),
                border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                modifier = Modifier.size(14.dp),
            ) {}
        },
        modifier = modifier,
    )
}
