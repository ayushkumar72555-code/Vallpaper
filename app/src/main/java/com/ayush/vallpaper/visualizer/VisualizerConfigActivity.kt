package com.ayush.vallpaper.visualizer
import android.Manifest
import android.appwidget.AppWidgetManager
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.Canvas
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import kotlin.math.*
class VisualizerConfigActivity:ComponentActivity(){
    private val permission=registerForActivityResult(ActivityResultContracts.RequestPermission()){if(it)startCapture()}
    private fun startCapture(){startForegroundService(Intent(this,VisualizerService::class.java))}
    override fun onCreate(savedInstanceState:Bundle?){
        super.onCreate(savedInstanceState);setResult(RESULT_CANCELED)
        val id=intent.getIntExtra(AppWidgetManager.EXTRA_APPWIDGET_ID,-1)
        if(id !in VisualizerWidget.ids(this)){finish();return}
        val prefs=VisualizerPrefs(this,id)
        setContent{MaterialTheme{
            var s by remember{mutableStateOf(prefs.read())};var t by remember{mutableStateOf(0f)}
            LaunchedEffect(Unit){while(true){delay(80);t+=.08f}}
            val preview=remember(s,t){Bitmap.createBitmap(320,140,Bitmap.Config.ARGB_8888).also{VisualizerRenderer.draw(Canvas(it),320f,140f,FloatArray(32){i->abs(sin(i*.4f+t)*cos(i*.12f-t))},FloatArray(128){i->sin(i*.18f+t*3)*.7f},s,android.graphics.Color.CYAN,t*s.speed)}}
            Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),verticalArrangement=Arrangement.spacedBy(8.dp)){
                Text("Audio visualizer",style=MaterialTheme.typography.headlineSmall)
                Image(preview.asImageBitmap(),null,Modifier.fillMaxWidth().height(150.dp))
                Text("Simulated preview")
                VisualizerRenderer.styles.forEachIndexed{i,name->Row{RadioButton(s.style==i,{s=s.copy(style=i)});Text(name,Modifier.padding(top=12.dp))}}
                Text("Color mode")
                listOf("Album cover (default)","Manual","Rainbow RGB").forEachIndexed{i,name->Row{RadioButton(s.colorMode==i,{s=s.copy(colorMode=i)});Text(name,Modifier.padding(top=12.dp))}}
                if(s.colorMode==1)listOf("White" to android.graphics.Color.WHITE,"Cyan" to android.graphics.Color.CYAN,"Purple" to 0xffa78bfa.toInt(),"Pink" to 0xffec4899.toInt(),"Green" to android.graphics.Color.GREEN).forEach{(name,color)->Row{RadioButton(s.color==color,{s=s.copy(color=color)});Text(name,Modifier.padding(top=12.dp))}}
                Text("Sensitivity");Slider(s.sensitivity,{s=s.copy(sensitivity=it)},valueRange=.1f..2f)
                Text("Glow");Slider(s.glow,{s=s.copy(glow=it)})
                Text("Effect speed");Slider(s.speed,{s=s.copy(speed=it)},valueRange=.1f..1f)
                Row{Checkbox(s.background,{s=s.copy(background=it)});Text("Black background",Modifier.padding(top=12.dp))}
                Button(onClick={prefs.save(s);VisualizerWidget.render(this@VisualizerConfigActivity,id,FloatArray(32),FloatArray(128),android.graphics.Color.WHITE,0f,false);setResult(RESULT_OK,Intent().putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID,id));if(checkSelfPermission(Manifest.permission.RECORD_AUDIO)==PackageManager.PERMISSION_GRANTED)startCapture()else permission.launch(Manifest.permission.RECORD_AUDIO)}){Text("Save and start")}
                TextButton(onClick={finish()}){Text("Done")}
            }
        }}
    }
}
