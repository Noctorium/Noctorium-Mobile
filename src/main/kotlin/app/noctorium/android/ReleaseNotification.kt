package app.noctorium.android

import android.annotation.SuppressLint
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationChannelCompat
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import app.noctorium.language.t
import app.noctorium.radio.FoundRelease
import app.noctorium.radio.releaseNewsText
import app.noctorium.radio.releaseNewsTitle

/** Says that an artist the listener follows has something new, when they asked to be told. Quiet, and gone once tapped. */
internal object ReleaseNotification {
    private const val ID = 7_302
    private const val CHANNEL = "new-releases"

    @SuppressLint("MissingPermission")
    fun show(context: Context, new: List<FoundRelease>) {
        if (!BackgroundPlayback.notificationsAllowed(context)) return
        val manager = NotificationManagerCompat.from(context)
        manager.createNotificationChannel(
            NotificationChannelCompat.Builder(CHANNEL, NotificationManagerCompat.IMPORTANCE_LOW).setName(t("New releases")).build(),
        )
        val open = context.packageManager.getLaunchIntentForPackage(context.packageName) ?: Intent(context, MainActivity::class.java)
        runCatching {
            manager.notify(
                ID,
                NotificationCompat.Builder(context, CHANNEL)
                    .setSmallIcon(R.drawable.ic_notification)
                    .setContentTitle(releaseNewsTitle(new))
                    .setContentText(releaseNewsText(new))
                    .setContentIntent(PendingIntent.getActivity(context, 0, open, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT))
                    .setAutoCancel(true)
                    .build(),
            )
        }
    }
}
