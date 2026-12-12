package com.ayush.vallpaper.widget
import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.*
import android.os.Bundle
import android.widget.RemoteViews
import com.ayush.vallpaper.R
import com.ayush.vallpaper.VallpaperApplication
import kotlinx.coroutines.*
class LyricsWidgetReceiver : AppWidgetProvider() {
    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context,intent)
        val repo = (context.applicationContext as VallpaperApplication).trackRepository
        when(intent.action) {
            "com.ayush.vallpaper.PREV" -> repo.skipToPrevious()
            "com.ayush.vallpaper.PLAY" -> repo.togglePlayPause()
            "com.ayush.vallpaper.NEXT" -> repo.skipToNext()
        }
    }
    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) {
        (context.applicationContext as VallpaperApplication).startLyricsWidgetSync()
        refreshAppearance(context)
    }
    override fun onAppWidgetOptionsChanged(context: Context, manager: AppWidgetManager, id: Int, options: Bundle) { refreshAppearance(context) }
    override fun onDeleted(context: Context, ids: IntArray) { ids.forEach { context.deleteSharedPreferences("lyrics_widget_settings_$it"); buffers.remove(it) } }
    override fun onDisabled(context: Context) { (context.applicationContext as VallpaperApplication).stopLyricsWidgetSync() }
    companion object {
        private val buffers = java.util.concurrent.ConcurrentHashMap<Int,Int>()
        private val lines = java.util.concurrent.ConcurrentHashMap<Int,String>()
        private val scope = CoroutineScope(SupervisorJob()+Dispatchers.Main)
        fun refreshAppearance(context: Context) { scope.launch { updateFull(context,LyricsWidgetStore.read(context)) } }
        fun updateFull(context: Context,state: LyricsWidgetState) = render(context,state,true)
        fun updateLyrics(context: Context,state: LyricsWidgetState) = render(context,state,false)
        @Synchronized private fun render(context: Context,state: LyricsWidgetState,full: Boolean) {
            val manager=AppWidgetManager.getInstance(context)
            val repo=(context.applicationContext as VallpaperApplication).trackRepository
            val track=repo.currentTrack.value
            val title=track?.title ?: state.title
            val artist=track?.artist ?: state.artist
            val art=track?.artworkUrl ?: state.artworkUrl
            val bitmap=runCatching { if(art.isBlank()) null else context.contentResolver.openInputStream(android.net.Uri.parse(art))?.use { android.graphics.BitmapFactory.decodeStream(it) }?.let { android.graphics.Bitmap.createScaledBitmap(it,96,96,true) } }.getOrNull()
            for(id in manager.getAppWidgetIds(ComponentName(context,LyricsWidgetReceiver::class.java))) {
                val options=manager.getAppWidgetOptions(id)
                val height=options.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT,180)
                val small=height<120
                val large=height>=260
                val settings=LyricsWidgetSettingsRepository(context,id).read()
                val layout=when {
                    small -> R.layout.widget_small
                    large -> when(settings.transition) { LyricsWidgetSettings.TRANSITION_FADE -> R.layout.widget_large_fade; LyricsWidgetSettings.TRANSITION_SLIDE -> R.layout.widget_large_slide; else -> R.layout.widget_large }
                    else -> when(settings.transition) { LyricsWidgetSettings.TRANSITION_FADE -> R.layout.widget_medium_fade; LyricsWidgetSettings.TRANSITION_SLIDE -> R.layout.widget_medium_slide; else -> R.layout.widget_medium }
                }
                val views=RemoteViews(context.packageName,layout)
                val color=parseColor(settings.lyricColorHex,android.graphics.Color.WHITE)
                if(small) {
                    val bg=when(settings.backgroundMode){ LyricsWidgetSettings.BACKGROUND_BLUR -> parseColor(settings.blurColorHex,0xB3000000.toInt()); LyricsWidgetSettings.BACKGROUND_OPAQUE -> parseColor(settings.opaqueColorHex,android.graphics.Color.BLACK); else -> android.graphics.Color.TRANSPARENT }
                    applyWidgetBackground(views,bg)
                } else {
                    applyCommonAppearance(views,settings)
                    val line=state.currentLine.ifBlank { if(title.isBlank()) "Play music to show lyrics" else "Lyrics unavailable" }
                    if(settings.transition==LyricsWidgetSettings.TRANSITION_NONE) { setStaticCurrentText(views,line); applyWidgetSettings(views,settings) }
                    else {
                        val changed=lines.put(id,line)!=line
                        val buffer=if(full) 0 else if(changed) 1-(buffers[id]?:0) else buffers[id]?:0
                        if(full) { setAnimatedBufferText(views,0,line); setAnimatedBufferText(views,1,line) } else setAnimatedBufferText(views,buffer,line)
                        applyAnimatedWidgetSettings(views,settings)
                        if(full||changed) views.setDisplayedChild(R.id.lyrics_widget_current_flipper,buffer)
                        buffers[id]=buffer
                    }
                    if(large) { views.setTextViewText(R.id.widget_previous_line,state.previousLine); views.setTextColor(R.id.widget_previous_line,color) }
                }
                views.setTextViewText(R.id.widget_title,title.ifBlank { "Not playing" })
                views.setTextViewText(R.id.widget_artist,artist)
                views.setTextColor(R.id.widget_title,color); views.setTextColor(R.id.widget_artist,color)
                if(bitmap!=null) views.setImageViewBitmap(R.id.widget_art,bitmap) else views.setImageViewResource(R.id.widget_art,android.R.drawable.ic_media_play)
                val playing=repo.currentPlaybackState()==android.media.session.PlaybackState.STATE_PLAYING
                views.setImageViewResource(R.id.widget_play,if(playing) R.drawable.ic_widget_pause else R.drawable.ic_widget_play)
                val duration=track?.durationMs ?: state.durationMs
                val position=repo.currentPlaybackPositionMs() ?: state.positionMs
                views.setProgressBar(R.id.widget_progress,1000,if(duration>0) (position.toDouble()/duration*1000).toInt().coerceIn(0,1000) else 0,false)
                for((view,action) in listOf(R.id.widget_previous to "PREV",R.id.widget_play to "PLAY",R.id.widget_next to "NEXT")) {
                    views.setOnClickPendingIntent(view,PendingIntent.getBroadcast(context,view,Intent(context,LyricsWidgetReceiver::class.java).setAction("com.ayush.vallpaper."+action),PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT))
                }
                views.setOnClickPendingIntent(R.id.widget_config,PendingIntent.getActivity(context,id,Intent(context,WidgetConfigActivity::class.java).putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID,id),PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT))
                if(full) manager.updateAppWidget(id,views) else manager.partiallyUpdateAppWidget(id,views)
            }
        }
        private fun applyCommonAppearance(
            views: RemoteViews,
            settings: LyricsWidgetSettings
        ) {
            val lyricColor = parseColor(
                settings.lyricColorHex,
                android.graphics.Color.WHITE
            )

            val backgroundColor = when (settings.backgroundMode) {
                LyricsWidgetSettings.BACKGROUND_BLUR ->
                    parseColor(settings.blurColorHex, 0xB3000000.toInt())
                LyricsWidgetSettings.BACKGROUND_OPAQUE ->
                    parseColor(settings.opaqueColorHex, android.graphics.Color.BLACK)
                else ->
                    android.graphics.Color.TRANSPARENT
            }
            applyWidgetBackground(views, backgroundColor)
            val currentIds = if (settings.transition == LyricsWidgetSettings.TRANSITION_NONE) {
                intArrayOf(
                    R.id.lyrics_widget_current_sans,
                    R.id.lyrics_widget_current_serif,
                    R.id.lyrics_widget_current_mono
                )
            } else {
                intArrayOf(
                    R.id.lyrics_widget_current_a_sans,
                    R.id.lyrics_widget_current_a_serif,
                    R.id.lyrics_widget_current_a_mono,
                    R.id.lyrics_widget_current_b_sans,
                    R.id.lyrics_widget_current_b_serif,
                    R.id.lyrics_widget_current_b_mono
                )
            }

            currentIds.forEach { views.setTextColor(it, lyricColor) }
        }

        private fun applyWidgetBackground(
            views: RemoteViews,
            color: Int
        ) {
            if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.S) {
                views.setColorStateList(
                    R.id.lyrics_widget_root,
                    "setBackgroundTintList",
                    android.content.res.ColorStateList.valueOf(color)
                )
            } else {
                views.setInt(
                    R.id.lyrics_widget_root,
                    "setBackgroundColor",
                    color
                )
            }
        }

        private fun parseColor(hex: String, fallback: Int): Int =
            try {
                android.graphics.Color.parseColor(hex)
            } catch (_: IllegalArgumentException) {
                fallback
            }



        private fun setStaticCurrentText(
            views: RemoteViews,
            text: String
        ) {
            views.setTextViewText(R.id.lyrics_widget_current_sans, text)
            views.setTextViewText(R.id.lyrics_widget_current_serif, text)
            views.setTextViewText(R.id.lyrics_widget_current_mono, text)
        }

        private fun setAnimatedBufferText(
            views: RemoteViews,
            buffer: Int,
            text: String
        ) {
            val ids = if (buffer == 0) {
                intArrayOf(
                    R.id.lyrics_widget_current_a_sans,
                    R.id.lyrics_widget_current_a_serif,
                    R.id.lyrics_widget_current_a_mono
                )
            } else {
                intArrayOf(
                    R.id.lyrics_widget_current_b_sans,
                    R.id.lyrics_widget_current_b_serif,
                    R.id.lyrics_widget_current_b_mono
                )
            }

            ids.forEach { views.setTextViewText(it, text) }
        }

        private fun applyWidgetSettings(
            views: RemoteViews,
            settings: LyricsWidgetSettings
        ) {
            val currentIds = intArrayOf(
                R.id.lyrics_widget_current_sans,
                R.id.lyrics_widget_current_serif,
                R.id.lyrics_widget_current_mono
            )
            currentIds.forEach {
                views.setViewVisibility(it, android.view.View.GONE)
                views.setTextViewTextSize(
                    it,
                    android.util.TypedValue.COMPLEX_UNIT_SP,
                    settings.fontSizeSp
                )
            }
            val currentIndex = fontIndex(settings)
            views.setViewVisibility(
                currentIds[currentIndex],
                android.view.View.VISIBLE
            )
        }


        private fun applyAnimatedWidgetSettings(
            views: RemoteViews,
            settings: LyricsWidgetSettings
        ) {
            val currentIds = arrayOf(
                intArrayOf(
                    R.id.lyrics_widget_current_a_sans,
                    R.id.lyrics_widget_current_a_serif,
                    R.id.lyrics_widget_current_a_mono
                ),
                intArrayOf(
                    R.id.lyrics_widget_current_b_sans,
                    R.id.lyrics_widget_current_b_serif,
                    R.id.lyrics_widget_current_b_mono
                )
            )
            currentIds.forEach { buffer ->
                buffer.forEach {
                    views.setViewVisibility(it, android.view.View.GONE)
                    views.setTextViewTextSize(
                        it,
                        android.util.TypedValue.COMPLEX_UNIT_SP,
                        settings.fontSizeSp
                    )
                }
                views.setViewVisibility(
                    buffer[fontIndex(settings)],
                    android.view.View.VISIBLE
                )
            }

        }


        private fun fontIndex(settings: LyricsWidgetSettings): Int =
            when (settings.fontFamily) {
                LyricsWidgetSettings.FONT_SERIF -> 1
                LyricsWidgetSettings.FONT_MONOSPACE -> 2
                else -> 0
            }


    }
}
