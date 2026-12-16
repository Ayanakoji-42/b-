package com.example.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.os.SystemClock
import android.widget.RemoteViews
import com.example.MainActivity
import com.example.R
import com.example.time.MidnightScheduler
import com.example.time.TimeLeftCalculator

class TimeLeftWidgetProvider : AppWidgetProvider() {

    override fun onUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray,
    ) {
        val appContext = context.applicationContext
        MidnightScheduler.scheduleNextMidnight(appContext)
        val views = buildRemoteViews(appContext)
        for (appWidgetId in appWidgetIds) {
            appWidgetManager.updateAppWidget(appWidgetId, views)
        }
    }

    companion object {
        fun buildRemoteViews(context: Context): RemoteViews {
            val snapshot = TimeLeftCalculator.calculate()
            val baseElapsed = SystemClock.elapsedRealtime() + snapshot.millisRemaining
            val ringBitmap = renderRemainingRingBitmap(1f - snapshot.fractionElapsed)

            val launchIntent = Intent(context, MainActivity::class.java).apply {
                putExtra(MainActivity.EXTRA_OPEN_TAB, MainActivity.TAB_TODAY)
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            }
            val pendingIntent = PendingIntent.getActivity(
                context,
                5301,
                launchIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )

            return RemoteViews(context.packageName, R.layout.widget_time_left).apply {
                setImageViewBitmap(R.id.widget_time_left_ring, ringBitmap)
                setChronometerCountDown(R.id.widget_time_left_chronometer, true)
                setChronometer(R.id.widget_time_left_chronometer, baseElapsed, "%s", true)
                setTextViewText(R.id.widget_time_left_subtitle, "${snapshot.formattedHm} left until midnight")
                setOnClickPendingIntent(R.id.widget_time_left_root, pendingIntent)
            }
        }

        private fun renderRemainingRingBitmap(remainingFraction: Float): Bitmap {
            val size = 84
            val bitmap = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(bitmap)
            val strokeWidth = 8f
            val pad = strokeWidth / 2f + 2f
            val rect = RectF(pad, pad, size - pad, size - pad)

            val trackPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                color = Color.rgb(43, 50, 46)
                this.strokeWidth = strokeWidth
                strokeCap = Paint.Cap.ROUND
            }
            canvas.drawArc(rect, 0f, 360f, false, trackPaint)

            val sweep = (remainingFraction.coerceIn(0f, 1f)) * 360f
            if (sweep > 0f) {
                val activePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    style = Paint.Style.STROKE
                    color = Color.rgb(143, 183, 154)
                    this.strokeWidth = strokeWidth
                    strokeCap = Paint.Cap.ROUND
                }
                canvas.drawArc(rect, -90f, sweep, false, activePaint)
            }

            return bitmap
        }
    }
}
