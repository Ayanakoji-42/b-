package com.example.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Shader
import android.widget.RemoteViews
import com.example.CadenceApplication
import com.example.MainActivity
import com.example.R
import com.example.data.local.CadenceDatabase
import com.example.data.local.PreferencesRepository
import com.example.data.repository.DateKeyHelper
import kotlin.math.max
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class ConsistencyWidgetProvider : AppWidgetProvider() {

    override fun onUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray,
    ) {
        val pendingResult = goAsync()
        val appContext = context.applicationContext
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val app = appContext as? CadenceApplication
                val dao = app?.database?.cadenceDao() ?: CadenceDatabase.getInstance(appContext).cadenceDao()
                val prefsRepo = app?.preferencesRepository ?: PreferencesRepository(appContext)
                val prefs = prefsRepo.getPreferencesOnce()
                val sessions = dao.getAllFocusSessionsOnce()
                val secondsByDate = sessions.groupBy { it.dateKey }
                    .mapValues { (_, list) -> list.sumOf { it.actualFocusedSeconds } }

                for (appWidgetId in appWidgetIds) {
                    val rangeDays = prefsRepo.getConsistencyWidgetRangeDays(appWidgetId)
                    val views = buildRemoteViews(
                        context = appContext,
                        rangeDays = rangeDays,
                        secondsByDate = secondsByDate,
                        goalMinutes = prefs.dailyGoalMinutes,
                    )
                    appWidgetManager.updateAppWidget(appWidgetId, views)
                }
            } finally {
                pendingResult.finish()
            }
        }
    }

    override fun onDeleted(context: Context, appWidgetIds: IntArray) {
        val pendingResult = goAsync()
        val appContext = context.applicationContext
        CoroutineScope(Dispatchers.IO).launch {
            try {
                PreferencesRepository(appContext).removeWidgetConfigs(appWidgetIds)
            } finally {
                pendingResult.finish()
            }
        }
    }

    companion object {
        fun buildRemoteViews(
            context: Context,
            rangeDays: Int,
            secondsByDate: Map<String, Int>,
            goalMinutes: Int,
        ): RemoteViews {
            val keys = DateKeyHelper.recentDateKeys(rangeDays)
            val dailyMinutes = keys.map { key -> (secondsByDate[key] ?: 0) / 60 }
            val totalMinutes = dailyMinutes.sum()
            val avgMinutes = if (dailyMinutes.isNotEmpty()) totalMinutes / dailyMinutes.size else 0

            val chartBitmap = renderSmoothGreenLineBitmap(
                dailyMinutes = dailyMinutes,
                goalMinutes = goalMinutes,
            )

            val launchIntent = Intent(context, MainActivity::class.java).apply {
                putExtra(MainActivity.EXTRA_OPEN_TAB, MainActivity.TAB_CONSISTENCY)
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            }
            val pendingIntent = PendingIntent.getActivity(
                context,
                5101,
                launchIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )

            return RemoteViews(context.packageName, R.layout.widget_consistency).apply {
                setTextViewText(R.id.widget_consistency_range, "${rangeDays}D")
                setTextViewText(R.id.widget_consistency_avg, "Avg ${avgMinutes}m/d")
                setTextViewText(
                    R.id.widget_consistency_total,
                    "Total ${DateKeyHelper.formatMinutesCompact(totalMinutes)}",
                )
                setImageViewBitmap(R.id.widget_consistency_chart, chartBitmap)
                setOnClickPendingIntent(R.id.widget_consistency_root, pendingIntent)
            }
        }

        private fun renderSmoothGreenLineBitmap(
            dailyMinutes: List<Int>,
            goalMinutes: Int,
        ): Bitmap {
            val width = 480
            val height = 140
            val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(bitmap)

            val topPad = 12f
            val bottomPad = 10f
            val usableH = (height - topPad - bottomPad).coerceAtLeast(1f)
            val baselineY = topPad + usableH
            val maxScale = max(goalMinutes, dailyMinutes.maxOrNull() ?: 0).coerceAtLeast(30).toFloat()

            val points = if (dailyMinutes.isEmpty()) {
                listOf(0f to baselineY, width.toFloat() to baselineY)
            } else {
                val stepX = if (dailyMinutes.size > 1) width.toFloat() / (dailyMinutes.size - 1) else width.toFloat()
                dailyMinutes.mapIndexed { idx, mins ->
                    val x = idx * stepX
                    val ratio = (mins.toFloat() / maxScale).coerceIn(0f, 1f)
                    val y = topPad + usableH * (1f - ratio)
                    x to y
                }
            }

            val linePath = Path().apply {
                moveTo(points.first().first, points.first().second)
                for (i in 1 until points.size) {
                    val prev = points[i - 1]
                    val curr = points[i]
                    val midX = (prev.first + curr.first) / 2f
                    cubicTo(
                        midX,
                        prev.second.coerceAtMost(baselineY),
                        midX,
                        curr.second.coerceAtMost(baselineY),
                        curr.first,
                        curr.second.coerceAtMost(baselineY),
                    )
                }
            }

            val fillPath = Path(linePath).apply {
                lineTo(points.last().first, baselineY)
                lineTo(points.first().first, baselineY)
                close()
            }

            val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.FILL
                shader = LinearGradient(
                    0f,
                    topPad,
                    0f,
                    baselineY,
                    Color.argb(68, 143, 183, 154),
                    Color.argb(4, 143, 183, 154),
                    Shader.TileMode.CLAMP,
                )
            }
            canvas.drawPath(fillPath, fillPaint)

            val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                color = Color.rgb(143, 183, 154)
                strokeWidth = 5f
                strokeCap = Paint.Cap.ROUND
                strokeJoin = Paint.Join.ROUND
            }
            canvas.drawPath(linePath, strokePaint)

            return bitmap
        }
    }
}
