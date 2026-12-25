package app.noctorium.android.ui

import app.noctorium.language.t
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.graphics.Color
import app.noctorium.account.AccountStats
import app.noctorium.account.StatsRange
import app.noctorium.core.AppState
import app.noctorium.domain.ProviderType
import app.noctorium.domain.Track
import app.noctorium.history.HistoryEntry

/** The spans the stats count over, as the Stats app's chips have them. */
internal enum class StatsSpan(label: String, val days: Int?, val range: StatsRange) {
    WEEK("7 days", 7, StatsRange.WEEK),
    MONTH("30 days", 30, StatsRange.MONTH),
    YEAR("Year", 365, StatsRange.YEAR),
    ALL("All time", null, StatsRange.ALL),
    ;

    private val labelInEnglish = label
    val label: String get() = t(labelInEnglish)
}

/** What the history adds up to over one span. */
internal data class ListeningStats(
    val listens: Int,
    /** Listened time, from each song's length: a song skipped halfway counts whole, as the history cannot tell. */
    val listenedMs: Long,
    val songs: Int,
    val artists: Int,
    val topSongs: List<Pair<Track, Int>>,
    val topArtists: List<Pair<String, Int>>,
    val services: List<Pair<ProviderType, Int>>,
)

/** The history's listens since [span] began, before [now], counted up. Pure, so it is tested without a screen. */
internal fun listeningStats(entries: List<HistoryEntry>, span: StatsSpan, now: Long = System.currentTimeMillis()): ListeningStats {
    val since = span.days?.let { now - it * 86_400_000L } ?: Long.MIN_VALUE
    val counted = entries.filter { it.playedAt in since..now }
    val bySong = counted.groupBy { it.track.queueKey }
    // Each artist of a song made by several counts once for it, under the name as written.
    val byArtist = counted.flatMap { entry -> entry.track.artists.map { it.name.trim() }.filter(String::isNotEmpty).distinct() }
        .groupingBy { it }.eachCount()
    return ListeningStats(
        listens = counted.size,
        listenedMs = counted.sumOf { it.track.durationMs ?: 0L },
        songs = bySong.size,
        artists = byArtist.size,
        // The newest listen's track, so a title edited since is shown as edited.
        topSongs = bySong.values.map { it.first().track to it.size }.sortedByDescending { it.second }.take(10),
        topArtists = byArtist.entries.map { it.key to it.value }.sortedByDescending { it.second }.take(10),
        services = counted.groupingBy { it.track.provider }.eachCount().entries.map { it.key to it.value }.sortedByDescending { it.second },
    )
}

/** Hours and minutes, or minutes alone under an hour. */
internal fun listenedTime(ms: Long): String {
    val minutes = ms / 60_000
    return if (minutes < 60) t("{0} min", minutes) else t("{0} h {1} min", minutes / 60, minutes % 60)
}

/**
 * Noctorium Stats inside Noctorium, over a week, a month, a year or all of it.
 *
 * Signed in to a Noctorium account, the account's own statistics: every device's listens, with the streaks and the
 * charts Noctorium Stats has. Signed out, or with the service out of reach, what this phone's history adds up to,
 * which needs no account and sends nothing anywhere.
 */
@Composable
internal fun StatsScreen(
    state: AppState,
    /** Where the account's statistics come from; the account itself unless a screenshot hands them in. */
    load: (suspend (StatsRange) -> AccountStats?)? = null,
    close: () -> Unit,
) {
    BackHandler(onBack = close)
    val history by state.history.collectAsStateWithLifecycle()
    val settings by state.settings.collectAsStateWithLifecycle()
    var span by rememberSaveable { mutableStateOf(StatsSpan.MONTH) }
    val stats = remember(history, span) { listeningStats(history, span) }
    val signedIn = load != null || state.account.collectAsStateWithLifecycle().value.user != null
    // The account's figures for the span, once they come; null while they load and when there are none to have.
    var remote by remember { mutableStateOf<AccountStats?>(null) }
    var asked by remember { mutableStateOf(false) }
    LaunchedEffect(signedIn, span) {
        remote = null
        asked = false
        if (signedIn) remote = (load ?: state::accountStats)(span.range)
        asked = true
    }

    ScreenScaffold {
        Row(Modifier.fillMaxWidth().padding(start = 8.dp, end = 16.dp, top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(close) { Icon(Glyph.ARROW_BACK.image, t("Back")) }
            Text(t("Stats"), fontSize = 22.sp, fontWeight = FontWeight.Bold)
        }
        LazyColumn(contentPadding = chromePadding(24.dp)) {
            item {
                Row(
                    Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    StatsSpan.entries.forEach { option ->
                        SkinnedFilterChip(selected = span == option, onClick = { span = option }, label = { Text(option.label) })
                    }
                }
            }
            remote?.let { full ->
                accountItems(full)
                return@LazyColumn
            }
            if (signedIn && !asked) {
                item { StatsNote(t("Loading your stats…")) }
                return@LazyColumn
            }
            item {
                StatsNote(
                    if (signedIn) t("Your account's stats could not be reached, so this is what was played on this phone.")
                    else t("This is what was played on this phone. Sign in to your Noctorium account for your streaks, the day-by-day chart and every device's listens."),
                )
            }
            if (!settings.preferences.keepHistory) {
                item { StatsNote(t("The history is switched off, so nothing new is being counted. It is in Settings, under History.")) }
            }
            if (stats.listens == 0) {
                item { StatsNote(t("Nothing played on this phone in this span yet. Play something and it adds up here.")) }
                return@LazyColumn
            }
            item {
                Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    StatTile(t("Listens"), stats.listens.toString(), Modifier.weight(1f))
                    StatTile(t("Listened"), listenedTime(stats.listenedMs), Modifier.weight(1f))
                }
                Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    StatTile(t("Songs"), stats.songs.toString(), Modifier.weight(1f))
                    StatTile(t("Artists"), stats.artists.toString(), Modifier.weight(1f))
                }
            }
            item { StatsHeading(t("Top songs")) }
            stats.topSongs.forEachIndexed { i, (track, count) ->
                item(key = "song:${track.queueKey}") {
                    Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text("${i + 1}", Modifier.width(24.dp), color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 13.sp)
                        Artwork(track.artworkUrl, 40.dp, corner = 6.dp)
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            Text(track.title, fontSize = 14.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(track.artistLine, color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                        Text(plays(count), color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 12.sp)
                    }
                }
            }
            item { StatsHeading(t("Top artists")) }
            val most = stats.topArtists.firstOrNull()?.second ?: 1
            stats.topArtists.forEachIndexed { i, (artist, count) ->
                item(key = "artist:$artist") { StatBar("${i + 1}. $artist", plays(count), count.toFloat() / most) }
            }
            item { StatsHeading(t("By service")) }
            stats.services.forEach { (provider, count) ->
                item(key = "service:$provider") {
                    StatBar(provider.displayName, "${count * 100 / stats.listens}%", count.toFloat() / stats.listens, provider.badgeColour())
                }
            }
        }
    }
}

private fun plays(count: Int) = if (count == 1) t("1 play") else t("{0} plays", count)

private fun days(count: Int) = if (count == 1) t("1 day") else t("{0} days", count)

private val WEEKDAYS get() = listOf(t("Mon"), t("Tue"), t("Wed"), t("Thu"), t("Fri"), t("Sat"), t("Sun"))

private val PLAYED_AT get() = app.noctorium.language.dateFormat("d MMM, HH:mm")

/** The colour a service is drawn in, from the code the account records it by. */
@Composable
private fun serviceColour(code: String): Color =
    runCatching { ProviderType.valueOf(code) }.getOrNull()?.badgeColour() ?: MaterialTheme.colorScheme.primary

/** The account's statistics: the figures, the streaks, the charts, the tops, the split by service and the latest. */
private fun LazyListScope.accountItems(full: AccountStats) {
    item {
        Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            StatTile(t("Listens"), full.streams.toString(), Modifier.weight(1f))
            StatTile(t("Listened"), listenedTime(full.msPlayed), Modifier.weight(1f))
        }
        Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            StatTile(t("Songs"), full.uniqueTracks.toString(), Modifier.weight(1f))
            StatTile(t("Artists"), full.artists.toString(), Modifier.weight(1f))
        }
        Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            StatTile(t("Current streak"), days(full.streak.current), Modifier.weight(1f))
            StatTile(t("Longest streak"), days(full.streak.longest), Modifier.weight(1f))
        }
    }
    if (full.streams == 0) {
        item { StatsNote(t("Nothing played in this span yet. Play something on any device signed in to your account and it adds up here.")) }
        return
    }
    item {
        StatsHeading(if (full.timeline.bucket == "month") t("Month by month") else t("Day by day"))
        StatBars(full.timeline.points.map { it.minutes }, full.timeline.points.map { "" }, height = 110.dp)
    }
    item {
        StatsHeading(t("Hour of the day"))
        StatBars(full.hourly.map { it.minutes }, full.hourly.map { if (it.hour % 6 == 0) "${it.hour}" else "" })
    }
    item {
        StatsHeading(t("Day of the week"))
        StatBars(full.weekdays.map { it.minutes }, full.weekdays.map { WEEKDAYS.getOrElse(it.day - 1) { "" } })
    }
    item { StatsHeading(t("Top songs")) }
    full.topTracks.forEachIndexed { i, song ->
        item(key = "account-song:$i") {
            Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                Text("${i + 1}", Modifier.width(24.dp), color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 13.sp)
                Column(Modifier.weight(1f)) {
                    Text(song.title, fontSize = 14.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(song.artist, color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                Text(plays(song.streams), color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 12.sp)
            }
        }
    }
    item { StatsHeading(t("Top artists")) }
    val most = full.topArtists.firstOrNull()?.streams ?: 1
    full.topArtists.forEachIndexed { i, artist ->
        item(key = "account-artist:$i") { StatBar("${i + 1}. ${artist.artist}", plays(artist.streams), artist.streams.toFloat() / most) }
    }
    item { StatsHeading(t("By service")) }
    full.byProvider.groupBy { AccountStats.providerName(it.provider) }.entries
        .map { (name, shares) -> Triple(name, shares.first().provider, shares.sumOf { it.streams }) }
        .sortedByDescending { it.third }
        .forEach { (name, code, count) ->
            item(key = "account-service:$name") {
                StatBar(name, "${count * 100 / full.streams}%", count.toFloat() / full.streams, serviceColour(code))
            }
        }
    if (full.recent.isNotEmpty()) item { StatsHeading(t("Recently played")) }
    full.recent.forEachIndexed { i, play ->
        item(key = "account-recent:$i") {
            val at = runCatching { java.time.Instant.parse(play.playedAt).atZone(java.time.ZoneId.systemDefault()).format(PLAYED_AT) }.getOrDefault("")
            Row(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(play.title, fontSize = 14.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(
                        "${play.artist} · ${AccountStats.providerName(play.provider)}",
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        fontSize = 12.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Text(at, color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 12.sp)
            }
        }
    }
}

/** Bars as tall as their share of the tallest, side by side, with a label under each. */
@Composable
private fun StatBars(values: List<Int>, labels: List<String>, height: androidx.compose.ui.unit.Dp = 80.dp) {
    val most = (values.maxOrNull() ?: 0).coerceAtLeast(1)
    Column(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 4.dp)) {
        Row(Modifier.fillMaxWidth().height(height), horizontalArrangement = Arrangement.spacedBy(2.dp), verticalAlignment = Alignment.Bottom) {
            values.forEach { value ->
                Box(
                    Modifier
                        .weight(1f)
                        .fillMaxHeight((value.toFloat() / most).coerceIn(0.02f, 1f))
                        .clip(RoundedCornerShape(topStart = 3.dp, topEnd = 3.dp))
                        .background(MaterialTheme.colorScheme.primary),
                )
            }
        }
        if (labels.any(String::isNotEmpty)) {
            Row(Modifier.fillMaxWidth().padding(top = 4.dp), horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                labels.forEach { label ->
                    Text(label, Modifier.weight(1f), color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 10.sp, maxLines = 1, softWrap = false)
                }
            }
        }
    }
}

@Composable
private fun StatsNote(text: String) {
    Text(text, Modifier.padding(horizontal = 20.dp, vertical = 12.dp), color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 13.sp)
}

@Composable
private fun StatsHeading(text: String) {
    Text(text, Modifier.padding(start = 20.dp, end = 20.dp, top = 20.dp, bottom = 6.dp), fontSize = 18.sp, fontWeight = FontWeight.Bold)
}

@Composable
private fun StatTile(label: String, value: String, modifier: Modifier = Modifier) {
    Column(
        modifier
            .padding(vertical = 4.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(MaterialTheme.colorScheme.surfaceContainerHigh)
            .padding(14.dp),
    ) {
        Text(value, fontSize = 22.sp, fontWeight = FontWeight.Bold, maxLines = 1)
        Text(label, color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 12.sp)
    }
}

/** A line with a bar under it as long as its share of the most. */
@Composable
private fun StatBar(label: String, value: String, share: Float, colour: androidx.compose.ui.graphics.Color = MaterialTheme.colorScheme.primary) {
    Column(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 6.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(label, Modifier.weight(1f), fontSize = 14.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(value, color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 12.sp)
        }
        Spacer(Modifier.height(4.dp))
        Box(Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(3.dp)).background(MaterialTheme.colorScheme.surfaceContainerHighest)) {
            Box(Modifier.fillMaxWidth(share.coerceIn(0.02f, 1f)).fillMaxHeight().background(colour))
        }
    }
}
