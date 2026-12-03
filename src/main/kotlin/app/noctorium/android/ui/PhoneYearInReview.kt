package app.noctorium.android.ui

import android.content.Intent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.FileProvider
import app.noctorium.account.YearInReview
import app.noctorium.core.AppState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

/** Whether Home offers the year in review: through December, as the year ends. */
internal fun yearInReviewSeason(): Boolean = java.time.LocalDate.now().monthValue == 12

/** The year in review, page by page, ending on a card to share as a picture. Made from the account's stats. */
@Composable
internal fun YearInReviewDialog(state: AppState, close: () -> Unit) {
    var review by remember { mutableStateOf<YearInReview?>(null) }
    var problem by remember { mutableStateOf<String?>(null) }
    var page by remember { mutableIntStateOf(0) }
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    val card = rememberGraphicsLayer()
    LaunchedEffect(Unit) {
        review = state.yearInReview()
        if (review == null) problem = state.yearInReviewProblem()
    }
    val pages = review?.let(::reviewPages).orEmpty()
    val last = page >= pages.size
    AlertDialog(
        onDismissRequest = close,
        title = { Text(review?.span ?: "Your year") },
        text = {
            Box(Modifier.fillMaxWidth().heightIn(min = 260.dp), contentAlignment = Alignment.Center) {
                when {
                    problem != null -> Text(problem!!, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    review == null -> CircularProgressIndicator()
                    else -> Column(
                        Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp))
                            .drawWithContent { card.record { this@drawWithContent.drawContent() }; drawLayer(card) }
                            .background(Brush.linearGradient(listOf(MaterialTheme.colorScheme.primaryContainer, MaterialTheme.colorScheme.surface)))
                            .padding(20.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        val r = review!!
                        if (last) {
                            Text("${r.span} in Noctorium", fontSize = 13.sp, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
                            Text("${r.hours} hours · ${r.streams} plays", fontSize = 24.sp, fontWeight = FontWeight.Bold)
                            r.topTracks.firstOrNull()?.let { Text("Top song: ${it.title} — ${it.artist}") }
                            r.topArtists.firstOrNull()?.let { Text("Top artist: ${it.artist}") }
                            r.topService?.let { Text("Mostly on ${it.first}") }
                            Text("Longest streak: ${r.longestStreak} days")
                        } else {
                            val (big, about, list) = pages[page]
                            Text(big, fontSize = 30.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                            Text(about)
                            list.forEach { Text(it, fontSize = 13.sp) }
                        }
                    }
                }
            }
        },
        confirmButton = {
            Row {
                if (review != null && page > 0) TextButton({ page-- }) { Text("Back") }
                if (review != null && !last) TextButton({ page++ }) { Text(if (page == pages.size - 1) "Your card" else "Next") }
                if (review != null && last) TextButton({
                    scope.launch {
                        val bitmap = card.toImageBitmap().asAndroidBitmap()
                        val file = withContext(Dispatchers.IO) {
                            File(context.cacheDir, "shared-pictures").apply { mkdirs() }.resolve("noctorium-year.png").also { file ->
                                file.outputStream().use { bitmap.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, it) }
                            }
                        }
                        runCatching {
                            val uri = FileProvider.getUriForFile(context, "${context.packageName}.files", file)
                            val share = Intent(Intent.ACTION_SEND).setType("image/png").putExtra(Intent.EXTRA_STREAM, uri)
                                .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                            context.startActivity(Intent.createChooser(share, "Share your year"))
                        }
                    }
                }) { Text("Share") }
                TextButton(close) { Text("Close") }
            }
        },
    )
}

/** Each page: a big line, what it is about, and a list under it. */
private fun reviewPages(review: YearInReview): List<Triple<String, String, List<String>>> = listOfNotNull(
    Triple("${review.hours} hours", "${review.span}: ${review.streams} plays of ${review.songs} songs.", emptyList()),
    review.topTracks.takeIf { it.isNotEmpty() }?.let { tracks ->
        Triple("Your top songs", "Played most", tracks.mapIndexed { i, t -> "${i + 1}. ${t.title} — ${t.artist}" })
    },
    review.topArtists.takeIf { it.isNotEmpty() }?.let { artists ->
        Triple("Your top artists", "Heard most", artists.mapIndexed { i, a -> "${i + 1}. ${a.artist} · ${a.streams} plays" })
    },
    review.topService?.let { (name, share) -> Triple(name, "$share% of your plays were on $name.", emptyList()) },
    Triple("${review.longestStreak} days", "Your longest streak: days in a row with something playing.", emptyList()),
    review.busiestHour?.let { hour ->
        Triple(YearInReview.hourName(hour), "Your busiest hour" + (review.busiestDay?.let { ", and ${YearInReview.dayName(it)} your busiest day." } ?: "."), emptyList())
    },
)
