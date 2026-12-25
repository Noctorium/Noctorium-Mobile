package app.noctorium.android.ui

import app.noctorium.language.t
import android.content.ClipData
import android.content.ClipboardManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.noctorium.core.AppState
import app.noctorium.settings.ButtonShape
import app.noctorium.settings.FontChoice
import app.noctorium.settings.LikeIcon
import app.noctorium.settings.NoctoriumPreferences
import app.noctorium.settings.PageBackdrop
import app.noctorium.settings.PlayerButton
import app.noctorium.settings.SavedTheme
import app.noctorium.settings.SettingsState
import app.noctorium.settings.ShadowPicture
import app.noctorium.settings.ThemeCode
import app.noctorium.settings.ThemeMode
import app.noctorium.settings.ThemePreset
import app.noctorium.settings.ThemeSkin
import app.noctorium.settings.VolumeColours
import app.noctorium.settings.VolumeLook
import app.noctorium.settings.VolumeOpens
import app.noctorium.settings.VolumeShape
import app.noctorium.settings.VolumeStyle
import app.noctorium.settings.WholeLook
import app.noctorium.settings.colours
import app.noctorium.settings.contrastRatio
import app.noctorium.settings.hardToRead
import app.noctorium.settings.inOrder
import app.noctorium.settings.movedButton
import app.noctorium.settings.offeredThemes
import app.noctorium.settings.resolvedAccent
import app.noctorium.settings.themeColours
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.roundToInt

/*
 * What came with 0.50 on the phone: the volume's own look, day and night, the listener's themes, picture and whole
 * looks, and the player's buttons. The desktop's MoreLooks, in the phone's own rows.
 */

// --- What the screens read ---

/** The playing cover's colour where something is drawn in it, null otherwise. */
internal val LocalCoverColour = compositionLocalOf<Long?> { null }
internal val LocalButtonShape = staticCompositionLocalOf { ButtonShape.ROUND }
internal val LocalLikeIcon = staticCompositionLocalOf { LikeIcon.HEART }
internal val LocalButtonOrder = staticCompositionLocalOf<List<PlayerButton>> { emptyList() }

/** The listener's picture, already blurred, and how much of the page's colour lies over it. */
internal class PagePicture(val image: ImageBitmap, val dim: Float)

internal val LocalPagePicture = compositionLocalOf<PagePicture?> { null }

/** Tools in the listener's order. */
@Composable
internal fun ToolsInOrder(group: List<PlayerButton>, draw: @Composable (PlayerButton) -> Unit) {
    group.inOrder(LocalButtonOrder.current).forEach { button -> key(button) { draw(button) } }
}

/** Follows the phone's light and dark for as long as it is on screen. */
@Composable
internal fun FollowSystemTheme(state: AppState) {
    val dark = isSystemInDarkTheme()
    LaunchedEffect(dark) { state.setSystemDark(dark) }
}

/** The longest side the picture is kept at, before its blur: behind everything, it need be no sharper. */
private const val PICTURE_LONGEST = 1440

@Composable
internal fun rememberPagePicture(backdrop: PageBackdrop): PagePicture? {
    val image by produceState<ImageBitmap?>(null, backdrop.picture, backdrop.stamp, backdrop.blur) {
        value = if (!backdrop.shown) null else withContext(Dispatchers.IO) { runCatching { blurredPicture(File(backdrop.picture), backdrop.blur) }.getOrNull() }
    }
    return image?.let { PagePicture(it, backdrop.dim / 100f) }
}

private fun blurredPicture(file: File, blur: Int): ImageBitmap? {
    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    BitmapFactory.decodeFile(file.path, bounds)
    var sample = 1
    while (max(bounds.outWidth, bounds.outHeight) / (sample * 2) >= PICTURE_LONGEST) sample *= 2
    val whole = BitmapFactory.decodeFile(file.path, BitmapFactory.Options().apply { inSampleSize = sample }) ?: return null
    if (blur <= 0) return whole.asImageBitmap()
    // Android's own blur begins at 12: made smaller and large again it is soft on every version, and cheap.
    val small = (1f / (1f + blur * .55f)).coerceAtLeast(24f / max(whole.width, whole.height))
    val tiny = Bitmap.createScaledBitmap(whole, (whole.width * small).roundToInt().coerceAtLeast(2), (whole.height * small).roundToInt().coerceAtLeast(2), true)
    val half = Bitmap.createScaledBitmap(tiny, (tiny.width * 3).coerceAtMost(whole.width), (tiny.height * 3).coerceAtMost(whole.height), true)
    return Bitmap.createScaledBitmap(half, whole.width, whole.height, true).asImageBitmap()
}

/** [picture] filling the page, cropped rather than squashed, with [page] over it. */
internal fun DrawScope.drawPagePicture(picture: PagePicture, page: Color, window: Size = size) {
    if (window.width <= 0f || window.height <= 0f) return
    val image = picture.image
    val scale = max(window.width / image.width, window.height / image.height)
    val shown = IntSize((image.width * scale).roundToInt(), (image.height * scale).roundToInt())
    drawImage(image, dstOffset = IntOffset(((window.width - shown.width) / 2).roundToInt(), ((window.height - shown.height) / 2).roundToInt()), dstSize = shown)
    drawRect(page.copy(alpha = picture.dim), size = window)
}

// --- The volume ---

@Composable
internal fun volumeColours(look: VolumeLook, preferences: NoctoriumPreferences): VolumeColours =
    look.style.colours(preferences.themeColours(), preferences.resolvedAccent(LocalCoverColour.current), LocalCoverColour.current)

internal fun volumeCorner(style: VolumeStyle): Dp = when (style) {
    VolumeStyle.RETRO -> 0.dp
    VolumeStyle.TERMINAL -> 2.dp
    VolumeStyle.PAPER -> 6.dp
    VolumeStyle.STUDIO -> 8.dp
    else -> 22.dp
}

/** [content] on the style's own face, with everything in it in the style's colours. */
@Composable
internal fun VolumeFrame(look: VolumeLook, colours: VolumeColours, content: @Composable () -> Unit) {
    if (look.style == VolumeStyle.THEME) {
        CompositionLocalProvider(LocalVolumeInk provides Color(colours.text)) { content() }
        return
    }
    val text = Color(colours.text)
    val lit = Color(colours.lit)
    val on = if (contrastRatio(0xFFFFFFFF, colours.lit) >= 3.0) Color.White else Color.Black
    val shape = RoundedCornerShape(volumeCorner(look.style))
    // A pop-up is a window of its own on Android, so the page cannot be bent through it as it is under the player:
    // here glass is clear with a bright rim and a sheen, and the page shows faintly through -- no more than that, or the buttons under it are read as its own.
    val glass = look.style == VolumeStyle.GLASS
    val face = Color(colours.face).copy(alpha = if (glass) .86f else 1f)
    MaterialTheme(
        colorScheme = MaterialTheme.colorScheme.copy(
            primary = lit, onPrimary = on, primaryContainer = lit.copy(alpha = .25f), onPrimaryContainer = text,
            secondaryContainer = lit.copy(alpha = .28f), onSecondaryContainer = text,
            surface = face, onSurface = text, onSurfaceVariant = Color(colours.quiet), outline = Color(colours.quiet).copy(alpha = .6f),
            outlineVariant = Color(colours.quiet).copy(alpha = .5f), surfaceVariant = Color(colours.track), surfaceContainerHighest = Color(colours.track),
        ),
        typography = if (look.style == VolumeStyle.TERMINAL) remember { noctoriumTypography(FontChoice.MONO) } else MaterialTheme.typography,
    ) {
        CompositionLocalProvider(LocalVolumeInk provides text, LocalContentColor provides text, LocalSkin provides ThemeSkin.STANDARD) {
            Box(
                Modifier
                    .clip(shape)
                    .background(face)
                    .then(if (glass) Modifier.background(Brush.verticalGradient(listOf(Color.White.copy(alpha = .20f), Color.Transparent))) else Modifier)
                    .border(1.dp, if (glass) Color.White.copy(alpha = .35f) else Color(colours.edge), shape),
            ) { content() }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun VolumeLookCard(settings: SettingsState, state: AppState) {
    val look = settings.preferences.volumeLook
    SettingsCardShell {
        CardHeading(Glyph.VOLUME_UP.image, t("Volume pop-out"))
        Note(t("What the volume button opens: its shape, its own theme, and what is in it."))
        VolumePreview(look, settings.preferences)
        Spacer(Modifier.height(10.dp))
        SettingAnchor(SettingIds.VOLUME_SHAPE) {
            OptionRow(t("Shape")) { VolumeShape.entries.forEach { shape -> Chip(shape.displayName, look.shape == shape) { state.updateVolumeLook { copy(shape = shape) } } } }
            Note(look.shape.description)
        }
        SettingAnchor(SettingIds.VOLUME_STYLE) {
            OptionRow(t("Its own theme")) { VolumeStyle.entries.forEach { style -> Chip(style.displayName, look.style == style) { state.updateVolumeLook { copy(style = style) } } } }
            Note(look.style.description)
        }
        SettingAnchor(SettingIds.VOLUME_OPENS) {
            OptionRow(t("Opens")) {
                // A finger has no way of pointing without touching.
                Chip(t("On tap"), look.opens != VolumeOpens.INLINE) { state.updateVolumeLook { copy(opens = VolumeOpens.CLICK) } }
                Chip(VolumeOpens.INLINE.displayName, look.opens == VolumeOpens.INLINE) { state.updateVolumeLook { copy(opens = VolumeOpens.INLINE) } }
            }
        }
        SettingAnchor(SettingIds.VOLUME_PARTS) {
            Toggle(t("Percentage"), t("The volume as a figure."), look.percentage) { on -> state.updateVolumeLook { copy(percentage = on) } }
            Toggle(t("Mute button"), t("Shown while muted even when off here."), look.mute) { on -> state.updateVolumeLook { copy(mute = on) } }
            Toggle(t("Boost button"), t("Shown while boosted even when off here."), look.boost) { on -> state.updateVolumeLook { copy(boost = on) } }
            Toggle(t("Speed"), t("The playback speed under the volume."), look.speed) { on -> state.updateVolumeLook { copy(speed = on) } }
            Toggle(t("Quick levels"), t("25, 50, 75 and 100% as buttons."), look.quickLevels) { on -> state.updateVolumeLook { copy(quickLevels = on) } }
            OptionRow(t("Step")) { VolumeLook.STEPS.forEach { step -> Chip("$step%", look.step == step) { state.updateVolumeLook { copy(step = step) } } } }
        }
    }
}

@Composable
internal fun VolumePreview(look: VolumeLook, preferences: NoctoriumPreferences) {
    var level by remember { mutableFloatStateOf(.62f) }
    val colours = volumeColours(look, preferences)
    Box(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(Brush.linearGradient(listOf(MaterialTheme.colorScheme.primary.copy(alpha = .4f), MaterialTheme.colorScheme.surfaceVariant)))
            .padding(16.dp),
        contentAlignment = Alignment.Center,
    ) {
        VolumeFrame(look, colours) {
            Column(Modifier.width(230.dp).padding(14.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                if (look.percentage && look.shape != VolumeShape.NUMBER && look.shape != VolumeShape.DIAL) {
                    Text("${(level * 100).roundToInt()}%", color = Color(colours.text), fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                    Spacer(Modifier.height(6.dp))
                }
                VolumeFace(look, colours, level, false, { level = it })
            }
        }
    }
}

@Composable
private fun Chip(name: String, selected: Boolean, choose: () -> Unit) =
    SkinnedFilterChip(selected = selected, onClick = choose, label = { Text(name, fontSize = 11.sp) })

@Composable
private fun Note(text: String) =
    Text(text, color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 11.sp, modifier = Modifier.padding(top = 2.dp, bottom = 10.dp))

// --- The player's buttons ---

/** The tools at the top of the now playing screen, in the order they come. */
internal val TOP_TOOLS = listOf(PlayerButton.DEVICES, PlayerButton.SPEED, PlayerButton.SLEEP_TIMER, PlayerButton.LYRICS, PlayerButton.QUEUE)

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun ButtonLookCard(settings: SettingsState, state: AppState) {
    val preferences = settings.preferences
    SettingsCardShell {
        CardHeading(Glyph.FAVORITE_BORDER.image, t("Button looks"))
        Spacer(Modifier.height(8.dp))
        SettingAnchor(SettingIds.LIKE_ICON) {
            OptionRow(t("Like icon")) { LikeIcon.entries.forEach { icon -> Chip(icon.displayName, preferences.likeIcon == icon) { state.setLikeIcon(icon) } } }
        }
        SettingAnchor(SettingIds.BUTTON_SHAPE) {
            OptionRow(t("Play button")) { ButtonShape.entries.forEach { shape -> Chip(shape.displayName, preferences.buttonShape == shape) { state.setButtonShape(shape) } } }
        }
        SettingAnchor(SettingIds.BUTTON_ORDER) {
            Text(t("Order of the buttons at the top"), fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
            val shown = TOP_TOOLS.inOrder(preferences.playerButtonOrder)
            shown.forEachIndexed { i, button ->
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(button.displayName, fontSize = 13.sp, modifier = Modifier.weight(1f))
                    SkinnedTextButton({ state.movePlayerButton(button, -placesTo(shown, i, -1, preferences.playerButtonOrder), shown) }, enabled = i > 0) { Text(t("Earlier"), fontSize = 12.sp) }
                    SkinnedTextButton({ state.movePlayerButton(button, placesTo(shown, i, 1, preferences.playerButtonOrder), shown) }, enabled = i < shown.lastIndex) { Text(t("Later"), fontSize = 12.sp) }
                }
            }
            SkinnedTextButton({ state.resetPlayerButtonOrder() }, enabled = preferences.playerButtonOrder.isNotEmpty()) { Text(t("As they were"), fontSize = 12.sp) }
        }
    }
}

/** How many places in the whole order it takes to pass the next button of [shown] on that side: others may lie between. */
internal fun placesTo(shown: List<PlayerButton>, index: Int, way: Int, order: List<PlayerButton>): Int {
    val all = movedButton(order.ifEmpty { shown }, shown[index], 0)
    val next = shown.getOrNull(index + way) ?: return 0
    return abs(all.indexOf(next) - all.indexOf(shown[index]))
}

// --- Day and night ---

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun DayAndNightCard(settings: SettingsState, state: AppState) {
    val both = settings.preferences.dayAndNight
    SettingsCardShell(anchor = SettingIds.DAY_AND_NIGHT) {
        CardHeading(Glyph.BEDTIME.image, t("Day and night"))
        Spacer(Modifier.height(8.dp))
        OptionRow(t("When each theme is on")) { ThemeMode.entries.forEach { mode -> Chip(mode.displayName, both.mode == mode) { state.updateDayAndNight { copy(mode = mode) } } } }
        Note(both.mode.description)
        if (both.mode != ThemeMode.ONE) {
            OptionRow(t("By day")) { offeredThemes.forEach { theme -> Chip(theme.displayName, both.day == theme) { state.updateDayAndNight { copy(day = theme) } } } }
            OptionRow(t("By night")) { offeredThemes.forEach { theme -> Chip(theme.displayName, both.night == theme) { state.updateDayAndNight { copy(night = theme) } } } }
        }
        if (both.mode == ThemeMode.CLOCK) {
            HourRow(t("Day starts"), both.dayStarts) { at -> state.updateDayAndNight { copy(dayStarts = at) } }
            HourRow(t("Night starts"), both.nightStarts) { at -> state.updateDayAndNight { copy(nightStarts = at) } }
        }
    }
}

@Composable
private fun HourRow(name: String, minutes: Int, change: (Int) -> Unit) {
    var dragging by remember(minutes) { mutableFloatStateOf(minutes.toFloat()) }
    fun quarter() = ((dragging / 15f).roundToInt() * 15).coerceIn(0, 24 * 60 - 15)
    Text("$name at %02d:%02d".format(quarter() / 60, quarter() % 60), fontSize = 13.sp)
    SkinnedSlider(value = dragging, onValueChange = { dragging = it }, valueRange = 0f..(24f * 60f - 15f), onValueChangeFinished = { change(quarter()) })
}

// --- The listener's own themes ---

@Composable
internal fun OwnThemesCard(settings: SettingsState, state: AppState) {
    val preferences = settings.preferences
    val context = LocalContext.current
    var name by remember { mutableStateOf("") }
    var code by remember { mutableStateOf("") }
    var said by remember { mutableStateOf<String?>(null) }
    SettingsCardShell(anchor = SettingIds.OWN_THEMES) {
        CardHeading(Glyph.PALETTE.image, t("Your themes"))
        Note(t("Keep any theme's colours under a name of your own, and send one to somebody as a short code."))
        preferences.savedThemes.forEach { theme ->
            val active = preferences.theme == ThemePreset.CUSTOM && preferences.customTheme == theme.colours
            Row(verticalAlignment = Alignment.CenterVertically) {
                listOf(theme.colours.background, theme.colours.text, theme.colours.accent).forEach {
                    Box(Modifier.size(14.dp).background(Color(it), CircleShape).border(1.dp, MaterialTheme.colorScheme.outlineVariant, CircleShape))
                    Spacer(Modifier.width(3.dp))
                }
                Text(theme.name, fontSize = 13.sp, fontWeight = if (active) FontWeight.Bold else FontWeight.Normal, modifier = Modifier.weight(1f).padding(start = 5.dp), maxLines = 1, overflow = TextOverflow.Ellipsis)
                SkinnedTextButton({ state.wearSavedTheme(theme) }, enabled = !active) { Text(t("Use"), fontSize = 12.sp) }
                SkinnedTextButton({
                    context.getSystemService(ClipboardManager::class.java)?.setPrimaryClip(ClipData.newPlainText(t("Noctorium theme"), ThemeCode.write(theme)))
                    said = t("The code for {0} is copied.", theme.name)
                }) { Text(t("Code"), fontSize = 12.sp) }
                IconButton({ state.forgetTheme(theme.name) }, Modifier.size(36.dp)) { Icon(Glyph.CLOSE.image, t("Forget {0}", theme.name), Modifier.size(16.dp)) }
            }
        }
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(name, { name = it.take(SavedTheme.LONGEST_NAME) }, label = { Text(t("Keep the theme in use as"), fontSize = 11.sp) }, singleLine = true, modifier = Modifier.weight(1f))
            SkinnedTextButton({ state.saveTheme(name, preferences.themeColours()); name = "" }, enabled = name.isNotBlank()) { Text(t("Keep")) }
        }
        Spacer(Modifier.height(6.dp))
        val read = remember(code) { ThemeCode.read(code) }
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(code, { code = it.take(240) }, label = { Text(t("Paste a theme code"), fontSize = 11.sp) }, singleLine = true, isError = code.isNotBlank() && read == null, modifier = Modifier.weight(1f))
            SkinnedTextButton({ state.takeThemeCode(code)?.let { said = t("{0} is yours now.", it.name); code = "" } }, enabled = read != null) { Text(t("Use it")) }
        }
        if (code.isNotBlank() && read == null) Text(t("That is not a whole theme code. One starts with {0}", ThemeCode.PREFIX), color = MaterialTheme.colorScheme.error, fontSize = 11.sp)
        read?.let { theme ->
            Box(Modifier.padding(top = 6.dp).background(Color(theme.colours.background), RoundedCornerShape(8.dp)).border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(8.dp)).padding(horizontal = 12.dp, vertical = 8.dp)) {
                Column {
                    Text(theme.name, color = Color(theme.colours.text), fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                    Text(t("Quieter writing"), color = Color(theme.colours.subtext), fontSize = 11.sp)
                    Box(Modifier.padding(top = 4.dp).width(64.dp).height(5.dp).background(Color(theme.colours.accent), CircleShape))
                }
            }
            theme.colours.hardToRead().forEach { Text(it, color = MaterialTheme.colorScheme.error, fontSize = 11.sp) }
        }
        said?.let { Note(it) }
    }
}

// --- The picture ---

@Composable
internal fun PagePictureCard(settings: SettingsState, state: AppState) {
    val backdrop = settings.preferences.pageBackdrop
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var refused by remember { mutableStateOf(false) }
    // Android's own photo picker: no permission asked for, and only the one picture chosen is lent.
    val pick = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) scope.launch {
            refused = !withContext(Dispatchers.IO) {
                runCatching {
                    context.contentResolver.openInputStream(uri)?.use { state.setPagePicture(it.readNBytesCompat(ShadowPicture.LARGEST + 1)) } ?: false
                }.getOrDefault(false)
            }
        }
    }
    SettingsCardShell(anchor = SettingIds.PAGE_PICTURE) {
        CardHeading(Glyph.PALETTE.image, t("Background picture"))
        Note(t("Your own picture behind the pages, with any theme. It is copied into Noctorium on this phone and goes nowhere else."))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            SkinnedTextButton({ pick.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) }) { Text(if (backdrop.shown) t("Change picture") else t("Add a picture")) }
            if (backdrop.shown) SkinnedTextButton({ state.forgetPagePicture() }) { Text(t("Remove")) }
        }
        if (refused) Text(t("That is not a picture Noctorium can use: a PNG, JPEG, WebP or GIF of 25 MB or less."), color = MaterialTheme.colorScheme.error, fontSize = 11.sp)
        if (backdrop.shown) {
            Amount(t("Blur"), backdrop.blur, 0..PageBackdrop.MOST_BLUR) { blur -> state.updatePageBackdrop { copy(blur = blur) } }
            Amount(t("Darkness"), backdrop.dim, PageBackdrop.LEAST_DIM..95) { dim -> state.updatePageBackdrop { copy(dim = dim) } }
        }
    }
}

@Composable
internal fun Amount(name: String, value: Int, range: IntRange, change: (Int) -> Unit) {
    var dragging by remember(value) { mutableFloatStateOf(value.toFloat()) }
    Text("$name ${dragging.roundToInt()}", fontSize = 13.sp)
    SkinnedSlider(value = dragging, onValueChange = { dragging = it }, valueRange = range.first.toFloat()..range.last.toFloat(), onValueChangeFinished = { change(dragging.roundToInt()) })
}

// --- Whole looks ---

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun WholeLooksCard(settings: SettingsState, state: AppState) {
    val preferences = settings.preferences
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var name by remember { mutableStateOf("") }
    var said by remember { mutableStateOf<String?>(null) }
    var saving by remember { mutableStateOf<WholeLook?>(null) }
    val save = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        val look = saving
        saving = null
        if (uri != null && look != null) scope.launch {
            val done = withContext(Dispatchers.IO) { runCatching { context.contentResolver.openOutputStream(uri)!!.use { it.write(WholeLook.write(look).encodeToByteArray()) } }.isSuccess }
            said = if (done) t("{0} is saved.", look.name) else t("It could not be saved there.")
        }
    }
    val open = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) scope.launch {
            val text = withContext(Dispatchers.IO) { runCatching { context.contentResolver.openInputStream(uri)?.use { it.readNBytesCompat(64 * 1024 + 1) }?.decodeToString() }.getOrNull() }
            val look = text?.let(state::takeLookFile)
            said = if (look == null) t("That file is not a Noctorium look.") else t("{0} is kept with your looks.", look.name)
        }
    }
    SettingsCardShell(anchor = SettingIds.LOOKS) {
        CardHeading(Glyph.PALETTE.image, t("Looks"))
        Note(t("The theme, bars, seek bar, font, volume and lyrics together, in one tap. Only how Noctorium looks: never your accounts or files."))
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            WholeLook.BUILT_IN.forEach { look ->
                val colours = look.theme?.colours ?: preferences.themeColours()
                Surface(onClick = { state.wearLook(look); said = null }, shape = RoundedCornerShape(12.dp), color = Color(colours.background), border = BorderStroke(1.dp, Color(colours.accent).copy(alpha = .6f))) {
                    Column(Modifier.width(96.dp).padding(12.dp)) {
                        Text(look.name, color = Color(colours.text), fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                        Spacer(Modifier.height(6.dp))
                        Box(Modifier.width(48.dp).height(5.dp).background(Color(colours.accent), CircleShape))
                    }
                }
            }
        }
        if (preferences.lookBefore != null) SkinnedTextButton({ state.undoLook() }) { Text(t("Undo the last look")) }
        preferences.savedLooks.forEach { look ->
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(look.name, fontSize = 13.sp, modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                SkinnedTextButton({ state.wearLook(look) }) { Text(t("Use"), fontSize = 12.sp) }
                SkinnedTextButton({ saving = look; save.launch("${look.name.filter { it.isLetterOrDigit() || it in " -_" }.ifBlank { "look" }}.noctoriumlook.json") }) { Text(t("Export"), fontSize = 12.sp) }
                IconButton({ state.forgetLook(look.name) }, Modifier.size(36.dp)) { Icon(Glyph.CLOSE.image, t("Forget {0}", look.name), Modifier.size(16.dp)) }
            }
        }
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(name, { name = it.take(SavedTheme.LONGEST_NAME) }, label = { Text(t("Keep how it looks now as"), fontSize = 11.sp) }, singleLine = true, modifier = Modifier.weight(1f))
            SkinnedTextButton({ state.saveLook(name); name = "" }, enabled = name.isNotBlank()) { Text(t("Keep")) }
        }
        SkinnedTextButton({ open.launch(arrayOf("application/json", "application/octet-stream", "text/plain")) }) { Text(t("Import a look")) }
        said?.let { Note(it) }
    }
}

// --- Home's other layouts ---

/** A row of Home as a short list. */
@Composable
internal fun HomeListRow(title: String, line: String?, cover: @Composable () -> Unit, open: () -> Unit) {
    Row(Modifier.fillMaxWidth().clickable(onClick = open).padding(horizontal = 20.dp, vertical = 5.dp), verticalAlignment = Alignment.CenterVertically) {
        cover()
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(title, fontWeight = FontWeight.SemiBold, fontSize = 14.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            if (!line.isNullOrBlank()) Text(line, color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

/** How many of a row Home's compact list shows, and how wide a cover is in its big tiles. */
internal const val HOME_LIST_MOST = 5
internal val HOME_TILE = 236.dp
