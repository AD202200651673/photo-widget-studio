package com.photowidget.studio.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.BroadcastReceiver
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.view.View
import android.widget.RemoteViews
import com.photowidget.studio.MainActivity
import com.photowidget.studio.R
import com.photowidget.studio.data.Repository
import java.util.concurrent.Executors
import kotlin.math.sqrt

enum class WidgetSize(val label: String, val cols: Int, val rows: Int, val provider: Class<out AppWidgetProvider>) {
    SMALL("1×1", 1, 1, SmallPhotoWidget::class.java),
    MEDIUM("2×2", 2, 2, MediumPhotoWidget::class.java),
    LARGE("3×3", 3, 3, LargePhotoWidget::class.java),
    WIDE("4×2", 4, 2, WidePhotoWidget::class.java),
}

object WidgetUpdater {
    private val executor = Executors.newSingleThreadExecutor()

    /** Pixel budget per bitmap; keeps RemoteViews well inside the system memory limit. */
    private const val MAX_PIXELS = 600_000f

    fun allIds(context: Context): IntArray {
        val manager = AppWidgetManager.getInstance(context)
        return WidgetSize.values()
            .flatMap { manager.getAppWidgetIds(ComponentName(context, it.provider)).toList() }
            .toIntArray()
    }

    fun updateAsync(context: Context, ids: IntArray, done: () -> Unit = {}) {
        val app = context.applicationContext
        executor.execute {
            try {
                ids.forEach { update(app, it) }
            } finally {
                done()
            }
        }
    }

    fun updateDesign(context: Context, designId: String) {
        val repo = Repository.get(context)
        updateAsync(context, allIds(context).filter { repo.designIdFor(it) == designId }.toIntArray())
    }

    private fun update(context: Context, widgetId: Int) {
        try {
            val manager = AppWidgetManager.getInstance(context)
            val options = manager.getAppWidgetOptions(widgetId)
            fun dp(key: String) = options.getInt(key, 0).takeIf { it > 0 } ?: 150

            // Launchers report portrait as minWidth x maxHeight and landscape as maxWidth x minHeight.
            val portrait = views(
                context, widgetId,
                dp(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH), dp(AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT),
            )
            val landscape = views(
                context, widgetId,
                dp(AppWidgetManager.OPTION_APPWIDGET_MAX_WIDTH), dp(AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT),
            )
            manager.updateAppWidget(widgetId, RemoteViews(landscape, portrait))
        } catch (e: Exception) {
            android.util.Log.e("PhotoWidget", "Could not update widget $widgetId", e)
        }
    }

    private fun views(context: Context, widgetId: Int, widthDp: Int, heightDp: Int): RemoteViews {
        val repo = Repository.get(context)
        val views = RemoteViews(context.packageName, R.layout.widget_photo)
        val design = repo.designIdFor(widgetId)?.let { repo.design(it) }
        val flags = PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE

        val intent: Intent
        if (design == null) {
            views.setViewVisibility(R.id.widget_image, View.GONE)
            views.setViewVisibility(R.id.widget_empty, View.VISIBLE)
            intent = Intent(context, WidgetConfigActivity::class.java)
                .putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, widgetId)
        } else {
            val density = context.resources.displayMetrics.density
            var w = widthDp * density
            var h = heightDp * density
            if (w * h > MAX_PIXELS) {
                val f = sqrt(MAX_PIXELS / (w * h))
                w *= f
                h *= f
            }
            views.setImageViewBitmap(R.id.widget_image, repo.renderer.render(design, w.toInt(), h.toInt()))
            views.setViewVisibility(R.id.widget_image, View.VISIBLE)
            views.setViewVisibility(R.id.widget_empty, View.GONE)
            intent = Intent(context, MainActivity::class.java)
                .putExtra(MainActivity.EXTRA_DESIGN_ID, design.id)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
        }
        intent.data = Uri.parse("photowidget://widget/$widgetId")
        views.setOnClickPendingIntent(R.id.widget_root, PendingIntent.getActivity(context, widgetId, intent, flags))
        return views
    }

    /** Asks the launcher to add a widget already linked to this design. False if unsupported. */
    fun requestPin(context: Context, designId: String, size: WidgetSize): Boolean {
        val manager = AppWidgetManager.getInstance(context)
        if (!manager.isRequestPinAppWidgetSupported) return false
        val callback = Intent(context, PinReceiver::class.java)
            .putExtra(MainActivity.EXTRA_DESIGN_ID, designId)
        callback.data = Uri.parse("photowidget://pin/$designId/${size.name}/${System.nanoTime()}")
        // Must be mutable: the system adds the new widget id to this intent.
        var flags = PendingIntent.FLAG_UPDATE_CURRENT
        if (Build.VERSION.SDK_INT >= 31) flags = flags or PendingIntent.FLAG_MUTABLE
        val success = PendingIntent.getBroadcast(context, 0, callback, flags)
        return manager.requestPinAppWidget(ComponentName(context, size.provider), null, success)
    }
}

class PinReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val id = intent.getIntExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, AppWidgetManager.INVALID_APPWIDGET_ID)
        val designId = intent.getStringExtra(MainActivity.EXTRA_DESIGN_ID) ?: return
        if (id == AppWidgetManager.INVALID_APPWIDGET_ID) return
        Repository.get(context).bind(id, designId)
        val pending = goAsync()
        WidgetUpdater.updateAsync(context, intArrayOf(id)) { pending.finish() }
    }
}

abstract class BasePhotoWidget : AppWidgetProvider() {
    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) {
        val pending = goAsync()
        WidgetUpdater.updateAsync(context, ids) { pending.finish() }
    }

    override fun onAppWidgetOptionsChanged(context: Context, manager: AppWidgetManager, id: Int, options: Bundle) {
        val pending = goAsync()
        WidgetUpdater.updateAsync(context, intArrayOf(id)) { pending.finish() }
    }

    override fun onDeleted(context: Context, ids: IntArray) {
        val repo = Repository.get(context)
        ids.forEach { repo.unbind(it) }
    }
}

class SmallPhotoWidget : BasePhotoWidget()
class MediumPhotoWidget : BasePhotoWidget()
class LargePhotoWidget : BasePhotoWidget()
class WidePhotoWidget : BasePhotoWidget()
