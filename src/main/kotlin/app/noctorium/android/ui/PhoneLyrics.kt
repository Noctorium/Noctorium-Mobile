package app.noctorium.android.ui

import app.noctorium.language.t
import app.noctorium.settings.LyricsSpacing
import app.noctorium.settings.LyricsHighlight
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.material3.LocalTextStyle
import androidx.compose.foundation.clickable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.background
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.interaction.DragInteraction
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.noctorium.settings.LyricsAlignment
import app.noctorium.settings.LyricsLook
import androidx.compose.ui.unit.Dp
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.noctorium.core.AppState
import app.noctorium.domain.Track
import app.noctorium.lyrics.LyricsProviderId
import app.noctorium.lyrics.LyricsProviderOutcome
import app.noctorium.lyrics.LyricsProviderStatus
import app.noctorium.lyrics.LyricsUiState
import app.noctorium.lyrics.isLyricsPage
import kotlinx.coroutines.delay

/**
 * Lyrics that keep up with the music.
 *
 * The line being sung sits in the middle of the screen, large and bright, and the page moves to keep it
 * there -- the way every other player does it, and the way a phone on a desk across the room has to work,
 * since nobody is going to walk over and scroll. A reader who does scroll is left alone for a few seconds
 * and then the page finds its place again.
 *
 * The sources sit in a row above the words, so switching is a tap on the lyrics themselves rather than a
 * trip to Settings and back. Picking one also makes it the source every later song opens on, whenever it
 * has an answer -- the same choice Settings shows.
 */
@Composable
internal fun LyricsPane(lyrics: LyricsUiState, positionMs: Long, track: Track, state: AppState) {
    val selected = lyrics.outcomes.firstOrNull { it.provider == lyrics.selectedProvider }
    val result = selected?.result
    val pageHere by state.lyricsPageHere.collectAsStateWithLifecycle()
    val opensHere = result?.sourceUrl?.let(::isLyricsPage) == true && result.lines.isEmpty()

    Column(Modifier.fillMaxSize()) {
        LyricsSources(lyrics, refresh = { state.loadLyrics(track, forceRefresh = true) }, choose = state::selectLyricsProvider)
        PhoneCloseMatchNote(result, track.queueKey, state)
        // The gap underneath keeps the last line in view clear of the song's title, which sits right below.
        Box(Modifier.weight(1f).fillMaxWidth().padding(bottom = 14.dp), contentAlignment = Alignment.Center) {
            when {
                // Kept through the search for the next song's lyrics, so the page is not put away in between.
                pageHere && (opensHere || lyrics.loading) ->
                    LyricsPageHere(result?.sourceUrl?.takeIf { opensHere && result.pageSought }, LyricsProviderId.GENIUS.displayName, state)
                lyrics.loading && result == null -> CircularProgressIndicator(Modifier.padding(16.dp), strokeWidth = 3.dp)
                result != null && result.lines.isNotEmpty() -> FollowingLyrics(result, positionMs, state)
                result?.sourceUrl != null -> LyricsElsewhere(result, state)
                selected != null -> LyricsNote(nothingFrom(selected))
                else -> LyricsNote(lyrics.errorMessage ?: t("No lyrics found for this one."))
            }
        }
    }
}

/**
 * Every source, with the ones that found something first.
 *
 * Sorted rather than left in asking order, so what can actually be read is in reach of a thumb without
 * scrolling, and the sources with nothing sit at the end, dimmed, still there to try.
 */
@Composable
private fun LyricsSources(lyrics: LyricsUiState, refresh: () -> Unit, choose: (LyricsProviderId) -> Unit) {
    val ordered = remember(lyrics.outcomes) { lyrics.outcomes.sortedBy { usefulness(it) } }
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        LazyRow(
            Modifier.weight(1f),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            contentPadding = PaddingValues(end = 4.dp),
        ) {
            items(ordered, key = { it.provider.name }) { outcome ->
                val empty = outcome.status != LyricsProviderStatus.FOUND && outcome.status != LyricsProviderStatus.LINK_ONLY &&
                    outcome.status != LyricsProviderStatus.SEARCHING
                SkinnedFilterChip(
                    selected = lyrics.selectedProvider == outcome.provider,
                    onClick = { choose(outcome.provider) },
                    label = {
                        Text(
                            outcome.provider.displayName + if (outcome.result?.synced == true) t(" · Synced") else "",
                            fontSize = 11.sp,
                            color = if (empty) MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = .6f) else Color.Unspecified,
                        )
                    },
                    leadingIcon = { SourceStatus(outcome.status) },
                )
            }
        }
        IconButton(refresh, Modifier.size(36.dp)) {
            Icon(Glyph.REFRESH.image, t("Ask every source again"), Modifier.size(18.dp))
        }
    }
}

/** Lines found, then a link, then still asking, then nothing: the order a listener would try them in. */
private fun usefulness(outcome: LyricsProviderOutcome): Int = when {
    outcome.result?.lines?.isNotEmpty() == true && outcome.result?.synced == true -> 0
    outcome.result?.lines?.isNotEmpty() == true -> 1
    outcome.status == LyricsProviderStatus.LINK_ONLY -> 2
    outcome.status == LyricsProviderStatus.SEARCHING -> 3
    else -> 4
}

@Composable
private fun SourceStatus(status: LyricsProviderStatus) {
    when (status) {
        LyricsProviderStatus.SEARCHING -> CircularProgressIndicator(Modifier.size(12.dp), strokeWidth = 1.5.dp)
        LyricsProviderStatus.FOUND -> Icon(Glyph.CHECK_CIRCLE.image, null, Modifier.size(14.dp), tint = MaterialTheme.colorScheme.primary)
        LyricsProviderStatus.LINK_ONLY -> Icon(Glyph.OPEN_IN_NEW.image, null, Modifier.size(14.dp), tint = MaterialTheme.colorScheme.primary)
        LyricsProviderStatus.NEEDS_KEY -> Icon(Glyph.KEY.image, null, Modifier.size(14.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
        LyricsProviderStatus.ERROR -> Icon(Glyph.ERROR_OUTLINE.image, null, Modifier.size(14.dp), tint = MaterialTheme.colorScheme.error)
        LyricsProviderStatus.NOT_FOUND -> Icon(Glyph.REMOVE_CIRCLE_OUTLINE.image, null, Modifier.size(14.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

/**
 * Fades what scrolls to the top and bottom edges into the page, instead of slicing it off.
 *
 * A line cut straight across at the bottom sat hard against the song's title beneath, and the two read as
 * one run of text. Faded, the lyrics visibly end where the title begins. Drawn off screen and masked, so the
 * fade is in the lyrics themselves and works over any backdrop the now playing screen has behind them.
 */
private fun Modifier.fadingEdges(top: Dp, bottom: Dp): Modifier = this
    .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
    .drawWithContent {
        drawContent()
        val height = size.height.coerceAtLeast(1f)
        drawRect(
            brush = Brush.verticalGradient(
                0f to Color.Transparent,
                (top.toPx() / height).coerceIn(0f, .45f) to Color.Black,
                (1f - bottom.toPx() / height).coerceIn(.55f, 1f) to Color.Black,
                1f to Color.Transparent,
            ),
            blendMode = BlendMode.DstIn,
        )
    }

/** Why a source that was picked shows nothing, and what to do instead. */
private fun nothingFrom(outcome: LyricsProviderOutcome): String {
    val name = outcome.provider.displayName
    return when (outcome.status) {
        LyricsProviderStatus.SEARCHING -> t("Waiting for {0}…", name)
        LyricsProviderStatus.NEEDS_KEY -> t("{0} needs its own key before Noctorium can ask it. Pick another source above.", name)
        LyricsProviderStatus.ERROR -> t("{0} did not answer properly. Refresh to ask again, or pick another source above.", name)
        else -> t("{0} has nothing for this song. Pick another source above.", name)
    }
}

@Composable
private fun LyricsNote(message: String) {
    Text(
        message,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        fontSize = 13.sp,
        textAlign = TextAlign.Center,
        modifier = Modifier.padding(horizontal = 12.dp),
    )
}

/** A source that knows where the lyrics are but may not show them here. */
@Composable
private fun LyricsElsewhere(result: app.noctorium.lyrics.LyricsResult, state: AppState) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        LyricsNote(result.message ?: t("{0} has these lyrics on its own site.", result.provider.displayName))
        Spacer(Modifier.height(12.dp))
        result.sourceUrl?.let { url ->
            if (isLyricsPage(url)) {
                SkinnedTonalButton({ state.showLyricsPageHere(true) }) { Text(t("Show it here")) }
                SkinnedTextButton({ state.openExternalUrl(url) }) { Text(t("Open in browser")) }
            } else SkinnedTonalButton({ state.openExternalUrl(url) }) {
                Icon(Glyph.OPEN_IN_NEW.image, null, Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text(t("Open {0}", result.provider.displayName))
            }
        }
    }
}

@Composable
private fun FollowingLyrics(result: app.noctorium.lyrics.LyricsResult, positionMs: Long, state: AppState) {
    val listState = rememberLazyListState()
    val density = LocalDensity.current
    val settings by state.settings.collectAsStateWithLifecycle()
    val look = settings.preferences.lyrics

    // The last line whose moment has come. Plain lyrics carry no moments, so nothing is lit and the whole
    // thing simply reads as text, which is right.
    val activeIndex = remember(result.lines, positionMs) {
        if (!result.synced) -1 else result.lines.indexOfLast { (it.startTimeMs ?: Long.MAX_VALUE) <= positionMs }
    }

    /*
     * A hand on the page pauses the following.
     *
     * isScrollInProgress cannot tell a finger from the animation below, so the drag interactions are
     * watched instead: only a real touch counts, and following resumes a few seconds after the last one.
     */
    var lastTouchedAt by remember { mutableLongStateOf(0L) }
    var handHeld by remember { mutableStateOf(false) }
    LaunchedEffect(listState) {
        listState.interactionSource.interactions.collect { interaction ->
            if (interaction is DragInteraction.Start) lastTouchedAt = System.currentTimeMillis()
        }
    }
    LaunchedEffect(lastTouchedAt) {
        if (lastTouchedAt == 0L) return@LaunchedEffect
        handHeld = true
        delay(4_000)
        handHeld = false
    }

    BoxWithConstraints(Modifier.fillMaxSize()) {
        // Half a screen of padding at each end lets the first and last lines sit in the middle too.
        val endPadding = maxHeight / 2

        LaunchedEffect(activeIndex, handHeld, result.provider) {
            if (activeIndex < 0 || handHeld) return@LaunchedEffect
            val lineHeight = listState.layoutInfo.visibleItemsInfo.firstOrNull { it.index == activeIndex }?.size
                ?: with(density) { (52.dp * look.size.scale).roundToPx() }
            /*
             * The offset is measured from the padding boundary, not the top of the screen.
             *
             * With half a viewport of padding above the first line, an item scrolled to offset zero has
             * its top exactly at the centre line; half its own height further up puts its middle there.
             * The first version added another half viewport on top of the padding and put the line being
             * sung one full screen down -- always the first line just below the visible ones, which is why
             * it moved and yet nothing ever looked highlighted.
             */
            listState.animateScrollToItem(activeIndex, scrollOffset = lineHeight / 2)
        }

        Column(Modifier.fillMaxSize()) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text(
                    if (result.synced) t("Synced lyrics, following the song") else t("Plain lyrics"),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    fontSize = 10.sp,
                    modifier = Modifier.weight(1f),
                )
                val lyrics by state.lyrics.collectAsStateWithLifecycle()
                if (lyrics.foreign) {
                    val latin = settings.preferences.lyricsInLatin
                    lyrics.lettersProblem?.let { Text(it, color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 10.sp, modifier = Modifier.weight(1f)) }
                    SkinnedFilterChip(selected = latin, onClick = { state.setLyricsInLatin(!latin) }, label = { Text(t("Latin letters"), fontSize = 11.sp) })
                    Spacer(Modifier.width(4.dp))
                }
                result.sourceUrl?.let { url ->
                    SkinnedTextButton({ state.openExternalUrl(url) }) { Text(t("Source"), fontSize = 10.sp) }
                }
            }
            LazyColumn(
                state = listState,
                modifier = Modifier.fillMaxSize().fadingEdges(top = 40.dp, bottom = 72.dp),
                contentPadding = PaddingValues(top = endPadding, bottom = endPadding),
                horizontalAlignment = if (look.alignment == LyricsAlignment.START) Alignment.Start else Alignment.CenterHorizontally,
            ) {
                itemsIndexed(result.lines) { index, line ->
                    val sung = if (index == activeIndex && look.highlight == LyricsHighlight.WORDS) {
                        app.noctorium.lyrics.Karaoke.sung(line, result.lines.getOrNull(index + 1)?.startTimeMs, positionMs)
                    } else -1
                    // A tap on a synced line jumps the song there, and the page follows it again at once.
                    val at = line.startTimeMs.takeIf { result.synced }
                    LyricLine(
                        line.text, active = index == activeIndex, synced = result.synced, look = look, sung = sung, romanised = line.romanised,
                        modifier = if (at == null) Modifier else Modifier.clickable { handHeld = false; state.seekTo(at) },
                    )
                }
                result.attribution?.let { attribution ->
                    item {
                        Spacer(Modifier.height(10.dp))
                        Text(attribution, color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = .6f), fontSize = 9.sp)
                    }
                }
            }
        }
    }
}

/**
 * One line of lyrics, set the way the listener asked: its size, which edge it sits against, and whether
 * the lines not being sung step back.
 *
 * The line being sung grows and brightens into place, and the one before settles back. Drawn at the large
 * size and scaled down when not sung, rather than switching font size: a size change lays the line out
 * again, which made each new line jump, and a scale is only drawn -- it can be eased.
 *
 * With dimming off every line is drawn whole and at full strength, so the words ahead can be read as
 * easily as the one being sung; that one is still marked out, in the accent, so the place is not lost.
 * Shared with the preview in Settings, so what is chosen there is exactly what the lyrics look like.
 */
@Composable
internal fun LyricLine(text: String, active: Boolean, synced: Boolean, look: LyricsLook, modifier: Modifier = Modifier, sung: Int = -1, romanised: String? = null) {
    val dim = look.dimOtherLines
    val colour by animateColorAsState(
        when {
            // Word by word, the line is bright and its words fill with the accent as they are sung.
            active && sung >= 0 -> MaterialTheme.colorScheme.onSurface
            active && !dim -> MaterialTheme.colorScheme.primary
            active -> MaterialTheme.colorScheme.onSurface
            synced && dim -> MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = .55f)
            // On a white accent the line being sung is already the writing's colour, so with nothing dimmed the
            // others take the quieter writing instead: still whole, still at full strength, and the place not lost.
            synced && accentIsWriting() -> MaterialTheme.colorScheme.onSurfaceVariant
            else -> MaterialTheme.colorScheme.onSurface
        },
        motionSpec(MotionTiming.STANDARD),
        label = "lyric-colour",
    )
    val scale by animateFloatAsState(
        (if (active || !synced || !dim) 1f else .8f) * if (!active && look.highlight == LyricsHighlight.LARGER) .86f else 1f,
        motionSpec(MotionTiming.STANDARD),
        label = "lyric-scale",
    )
    val start = look.alignment == LyricsAlignment.START
    val rightToLeft = LocalLayoutDirection.current == LayoutDirection.Rtl
    val accent = MaterialTheme.colorScheme.primary
    Text(
        if (sung < 0) androidx.compose.ui.text.AnnotatedString(text.ifBlank { "♪" }) else androidx.compose.ui.text.buildAnnotatedString {
            pushStyle(androidx.compose.ui.text.SpanStyle(color = accent))
            append(text.take(sung))
            pop()
            append(text.drop(sung))
        },
        color = colour,
        fontSize = 24.sp * look.size.scale,
        fontWeight = if (active) FontWeight.Bold else FontWeight.SemiBold,
        // "As laid out" is centred on a phone, which is how the lyrics here have always been set.
        textAlign = if (start) TextAlign.Start else TextAlign.Center,
        lineHeight = 30.sp * look.size.scale,
        fontFamily = look.font?.let { noctoriumTypography(it).bodyMedium.fontFamily },
        style = if (active && look.glow) LocalTextStyle.current.copy(shadow = Shadow(MaterialTheme.colorScheme.primary.copy(alpha = .75f), Offset.Zero, 24f)) else LocalTextStyle.current,
        modifier = modifier
            .fillMaxWidth()
            .then(if (active && look.highlight == LyricsHighlight.PILL) Modifier.background(MaterialTheme.colorScheme.primary.copy(alpha = .18f), RoundedCornerShape(16.dp)) else Modifier)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
                // A line set against the edge shrinks toward that edge; shrinking toward the middle would
                // pull every line not being sung away from the margin the others are lined up on.
                if (start) transformOrigin = TransformOrigin(if (rightToLeft) 1f else 0f, .5f)
            }
            .padding(vertical = 6.dp * look.spacing.scale * if (look.spacing == LyricsSpacing.WIDE) 1.5f else 1f, horizontal = 4.dp),
    )
    // How the line sounds, right under it.
    romanised?.let { latin ->
        Text(
            latin,
            color = colour.copy(alpha = colour.alpha * .75f),
            fontSize = 14.sp * look.size.scale,
            lineHeight = 19.sp * look.size.scale,
            textAlign = if (start) TextAlign.Start else TextAlign.Center,
            modifier = Modifier.fillMaxWidth().padding(bottom = 6.dp),
        )
    }
}
