package com.example.features.najm

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.example.MainActivity
import com.example.R
import com.example.data.NajmReport
import com.example.i18n.NajmStrings

/** The system notification for a newly issued Najm report. Tapping it opens the report. */
object NajmNotifier {
  const val CHANNEL = "najm_reports"
  const val EXTRA_ACCIDENT = "najmAccidentId"

  fun notify(context: Context, report: NajmReport, s: NajmStrings) {
    if (Build.VERSION.SDK_INT >= 33 &&
      ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
    ) return
    if (Build.VERSION.SDK_INT >= 26) {
      val nm = context.getSystemService(NotificationManager::class.java)
      if (nm?.getNotificationChannel(CHANNEL) == null) {
        nm?.createNotificationChannel(NotificationChannel(CHANNEL, s.channelName, NotificationManager.IMPORTANCE_HIGH))
      }
    }
    val open =
      Intent(context, MainActivity::class.java)
        .putExtra(EXTRA_ACCIDENT, report.accidentId)
        .addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP)
    val pending =
      PendingIntent.getActivity(
        context, report.accidentId.hashCode(), open,
        PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
      )
    val body =
      listOfNotNull(report.najmRef, report.address.ifBlank { null }, report.me?.liabilityPct?.let { "${s.notifBody} $it%" })
        .joinToString(" · ")
    val n =
      NotificationCompat.Builder(context, CHANNEL)
        .setSmallIcon(R.drawable.ic_launcher_foreground)
        .setContentTitle(s.notifTitle)
        .setContentText(body)
        .setStyle(NotificationCompat.BigTextStyle().bigText(body))
        .setPriority(NotificationCompat.PRIORITY_HIGH)
        .setAutoCancel(true)
        .setContentIntent(pending)
        .build()
    runCatching { NotificationManagerCompat.from(context).notify(report.accidentId.hashCode(), n) }
  }
}
