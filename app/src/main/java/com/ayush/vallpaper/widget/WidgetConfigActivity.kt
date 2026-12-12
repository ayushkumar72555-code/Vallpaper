package com.ayush.vallpaper.widget
import android.appwidget.AppWidgetManager
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.ayush.vallpaper.ui.screens.LyricsWidgetSettingsPanel
class WidgetConfigActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setResult(RESULT_CANCELED)
        val id=intent.getIntExtra(AppWidgetManager.EXTRA_APPWIDGET_ID,AppWidgetManager.INVALID_APPWIDGET_ID)
        if(id==AppWidgetManager.INVALID_APPWIDGET_ID || AppWidgetManager.getInstance(this).getAppWidgetInfo(id)?.provider?.packageName != packageName){ finish(); return }
        val repo=LyricsWidgetSettingsRepository(this,id)
        setContent {
            MaterialTheme {
                var settings by remember { mutableStateOf(repo.read()) }
                Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp)) {
                    LyricsWidgetSettingsPanel(settings,MaterialTheme.colorScheme.primary){ settings=it }
                    Button(onClick={
                        repo.setFontSize(settings.fontSizeSp); repo.setFontFamily(settings.fontFamily); repo.setTransition(settings.transition); repo.setLyricColor(settings.lyricColorHex); repo.setBackgroundMode(settings.backgroundMode); repo.setBlurColor(settings.blurColorHex); repo.setOpaqueColor(settings.opaqueColorHex)
                        LyricsWidgetReceiver.refreshAppearance(applicationContext)
                        setResult(RESULT_OK,Intent().putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID,id)); finish()
                    }) { Text("Save widget") }
                }
            }
        }
    }
}
