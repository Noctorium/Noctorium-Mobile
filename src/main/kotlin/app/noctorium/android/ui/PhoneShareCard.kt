package app.noctorium.android.ui

import app.noctorium.language.t
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import androidx.core.content.FileProvider
import androidx.core.graphics.drawable.toBitmap
import app.noctorium.android.artworkColour
import app.noctorium.core.AppState
import app.noctorium.domain.Track
import app.noctorium.share.ShareCard
import coil.imageLoader
import coil.request.ImageRequest
import coil.request.SuccessResult
import com.google.zxing.BarcodeFormat
import com.google.zxing.EncodeHintType
import com.google.zxing.qrcode.QRCodeWriter
import com.google.zxing.qrcode.decoder.ErrorCorrectionLevel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

/**
 * The share card for [track] -- with the line being sung, if it is the song playing -- drawn from core's [ShareCard]
 * and handed to the share sheet, for a story on Instagram or wherever.
 */
internal suspend fun shareCard(context: Context, state: AppState, track: Track) {
    val playing = state.playback.value.track?.queueKey == track.queueKey
    val lyric = if (playing) ShareCard.lyricAt(state.lyrics.value, state.playback.value.positionMs) else null
    val cover = track.artworkUrl?.let { url ->
        val request = ImageRequest.Builder(context).data(url).size(ShareCard.COVER).allowHardware(false).build()
        (context.imageLoader.execute(request) as? SuccessResult)?.drawable?.toBitmap()
    }
    val colour = track.artworkUrl?.let { artworkColour(context, it) }
    val file = withContext(Dispatchers.Default) {
        val png = drawShareCard(ShareCard.layout(track, lyric, colour), cover)
        File(context.cacheDir, "shared-pictures").apply { mkdirs() }.resolve("noctorium-song.png").also { file ->
            file.outputStream().use { png.compress(Bitmap.CompressFormat.PNG, 100, it) }
        }
    }
    runCatching {
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.files", file)
        val share = Intent(Intent.ACTION_SEND).setType("image/png").putExtra(Intent.EXTRA_STREAM, uri)
            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        context.startActivity(Intent.createChooser(share, t("Share this song")))
    }
}

/** [layout] drawn on a bitmap of the card's size. */
internal fun drawShareCard(layout: ShareCard.Layout, cover: Bitmap?): Bitmap {
    val bitmap = Bitmap.createBitmap(ShareCard.WIDTH, ShareCard.HEIGHT, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(bitmap)
    val w = ShareCard.WIDTH.toFloat()
    val h = ShareCard.HEIGHT.toFloat()
    canvas.drawRect(0f, 0f, w, h, Paint().apply {
        shader = LinearGradient(0f, 0f, 0f, h, layout.top.toInt(), layout.bottom.toInt(), Shader.TileMode.CLAMP)
    })
    val box = layout.cover
    val coverRect = RectF(box.x.toFloat(), box.y.toFloat(), (box.x + box.width).toFloat(), (box.y + box.height).toFloat())
    canvas.save()
    canvas.clipPath(Path().apply { addRoundRect(coverRect, 36f, 36f, Path.Direction.CW) })
    if (cover != null) {
        // A video's picture is wider than a cover: its middle square, rather than squashed.
        val side = minOf(cover.width, cover.height)
        val middle = Rect((cover.width - side) / 2, (cover.height - side) / 2, (cover.width + side) / 2, (cover.height + side) / 2)
        canvas.drawBitmap(cover, middle, coverRect, Paint(Paint.FILTER_BITMAP_FLAG))
    } else {
        canvas.drawRect(coverRect, Paint().apply { color = layout.quiet.toInt() and 0x33FFFFFF })
    }
    canvas.restore()

    fun words(words: ShareCard.Words, colour: Long) {
        val style = when {
            words.bold -> Typeface.BOLD
            words.italic -> Typeface.ITALIC
            else -> Typeface.NORMAL
        }
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = colour.toInt()
            textSize = words.size.toFloat()
            typeface = Typeface.create(Typeface.SANS_SERIF, style)
        }
        words.lines.forEachIndexed { n, line -> canvas.drawText(line, ShareCard.MARGIN.toFloat(), words.baseline(n).toFloat(), paint) }
    }
    words(layout.title, layout.ink)
    words(layout.artist, layout.quiet)
    words(layout.lyric, layout.ink)
    words(layout.brand, layout.ink)
    words(layout.qrSays, layout.quiet)

    // Dark on a light square, as a phone's camera reads best.
    val qr = layout.qr
    val matrix = QRCodeWriter().encode(layout.link, BarcodeFormat.QR_CODE, 0, 0, mapOf(EncodeHintType.MARGIN to 2, EncodeHintType.ERROR_CORRECTION to ErrorCorrectionLevel.M))
    val cell = qr.width.toFloat() / matrix.width
    canvas.drawRoundRect(RectF(qr.x.toFloat(), qr.y.toFloat(), (qr.x + qr.width).toFloat(), (qr.y + qr.height).toFloat()), 18f, 18f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFFFFFFFF.toInt() })
    val dark = Paint().apply { color = 0xFF000000.toInt() }
    for (y in 0 until matrix.height) for (x in 0 until matrix.width) {
        if (matrix.get(x, y)) canvas.drawRect(qr.x + x * cell, qr.y + y * cell, qr.x + (x + 1) * cell + .5f, qr.y + (y + 1) * cell + .5f, dark)
    }
    return bitmap
}
