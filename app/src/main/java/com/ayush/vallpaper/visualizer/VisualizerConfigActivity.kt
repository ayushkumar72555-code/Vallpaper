package com.ayush.vallpaper.visualizer
import android.Manifest
import android.appwidget.AppWidgetManager
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.unit.dp
import com.ayush.vallpaper.ui.theme.VallpaperTheme
import com.ayush.vallpaper.VallpaperApplication
import com.ayush.vallpaper.wallpaper.ArtworkLoader
import kotlin.math.*

class VisualizerConfigActivity:ComponentActivity(){
    private val permission=registerForActivityResult(ActivityResultContracts.RequestPermission()){ granted ->
        if(granted) startCapture()
        finish()
    }
    private fun startCapture(){startForegroundService(Intent(this,VisualizerService::class.java))}
    override fun onCreate(savedInstanceState:Bundle?){
        super.onCreate(savedInstanceState);setResult(RESULT_CANCELED)
        val id=intent.getIntExtra(AppWidgetManager.EXTRA_APPWIDGET_ID,-1)
        if(id !in VisualizerWidget.ids(this)){finish();return}
        val prefs=VisualizerPrefs(this,id)
        setContent{VallpaperTheme{
            val colors=MaterialTheme.colorScheme
            var s by remember{mutableStateOf(prefs.read())}
            var t by remember{mutableStateOf(0f)}
            var album by remember{mutableStateOf(android.graphics.Color.WHITE)}
            val repo=(application as VallpaperApplication).trackRepository
            val track by repo.currentTrack.collectAsState()
            LaunchedEffect(track?.artworkUrl){album=runCatching{ArtworkLoader(applicationContext).load(track?.artworkUrl.orEmpty())?.let{VisualizerRenderer.albumColor(it)}}.getOrNull()?:android.graphics.Color.WHITE}
            LaunchedEffect(Unit){var start=0L;while(true){withFrameNanos{now->if(start==0L)start=now;t=(now-start)/1e9f}}}
            Surface(Modifier.fillMaxSize(),color=colors.background,contentColor=colors.onBackground){
                Column(Modifier.fillMaxSize().padding(16.dp)){
                    Text("AUDIO VISUALIZER",style=MaterialTheme.typography.labelLarge,color=colors.primary)
                    Spacer(Modifier.height(12.dp))
                    Column(Modifier.weight(1f).verticalScroll(rememberScrollState()),verticalArrangement=Arrangement.spacedBy(12.dp)){
                        Card(shape=RoundedCornerShape(3.dp),colors=CardDefaults.cardColors(containerColor=Color(0xFF151515))){
                            Canvas(Modifier.fillMaxWidth().height(160.dp)){
                                val frame=Bitmap.createBitmap(320,140,Bitmap.Config.ARGB_8888)
                                VisualizerRenderer.draw(android.graphics.Canvas(frame),320f,140f,FloatArray(32){i->abs(sin(i*.4f+t)*cos(i*.12f-t))},FloatArray(128){i->sin(i*.18f+t*3)*.7f},s,album,t*s.speed)
                                drawImage(frame.asImageBitmap(),dstSize=androidx.compose.ui.unit.IntSize(size.width.toInt(),size.height.toInt()))
                            }
                        }
                        Text("Simulated preview",style=MaterialTheme.typography.bodySmall,color=colors.onSurfaceVariant)
                        VizLabel("VISUALIZER STYLE")
                        VisualizerRenderer.styles.chunked(2).forEachIndexed{row,items->Row(horizontalArrangement=Arrangement.spacedBy(6.dp)){items.forEachIndexed{col,name->val i=row*2+col;VizChoice(name,s.style==i,Modifier.weight(1f)){s=s.copy(style=i)}}}}
                        VizLabel("COLOR MODE")
                        Row(horizontalArrangement=Arrangement.spacedBy(6.dp)){listOf("Album cover","Manual","RGB").forEachIndexed{i,name->VizChoice(name,s.colorMode==i,Modifier.weight(1f)){s=s.copy(colorMode=i)}}}
                        if(s.colorMode==1)Row(horizontalArrangement=Arrangement.spacedBy(8.dp)){listOf(android.graphics.Color.WHITE,android.graphics.Color.CYAN,0xffa78bfa.toInt(),0xffec4899.toInt(),android.graphics.Color.GREEN).forEach{c->Card(Modifier.size(36.dp).clickable{s=s.copy(color=c)},shape=RoundedCornerShape(50),border=BorderStroke(if(s.color==c)3.dp else 1.dp,colors.primary),colors=CardDefaults.cardColors(containerColor=Color(c))) {}}}
                        VizLabel("SENSITIVITY");Slider(s.sensitivity,{s=s.copy(sensitivity=it)},valueRange=.1f..2f)
                        VizLabel("GLOW");Slider(s.glow,{s=s.copy(glow=it)})
                        VizLabel("EFFECT SPEED");Slider(s.speed,{s=s.copy(speed=it)},valueRange=.1f..1f)
                        VizLabel("BACKGROUND")
                        Row(horizontalArrangement=Arrangement.spacedBy(6.dp)){VizChoice("Transparent",!s.background,Modifier.weight(1f)){s=s.copy(background=false)};VizChoice("Black",s.background,Modifier.weight(1f)){s=s.copy(background=true)}}
                    }
                    Spacer(Modifier.height(12.dp))
                    Button(onClick={
                        prefs.save(s)
                        VisualizerWidget.render(this@VisualizerConfigActivity,id,FloatArray(32),FloatArray(128),album,0f,false)
                        setResult(RESULT_OK,Intent().putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID,id))
                        if(checkSelfPermission(Manifest.permission.RECORD_AUDIO)==PackageManager.PERMISSION_GRANTED){startCapture();finish()}else permission.launch(Manifest.permission.RECORD_AUDIO)
                    },modifier=Modifier.fillMaxWidth(),shape=RoundedCornerShape(3.dp)){Text("Save & Exit")}
                }
            }
        }}
    }
}
@Composable private fun VizLabel(text:String){Text(text,style=MaterialTheme.typography.labelLarge,color=MaterialTheme.colorScheme.primary)}
@Composable private fun VizChoice(text:String,selected:Boolean,modifier:Modifier,onClick:()->Unit){
    val c=MaterialTheme.colorScheme
    Card(modifier.clickable(onClick=onClick),shape=RoundedCornerShape(3.dp),border=BorderStroke(1.dp,if(selected)c.primary else c.primary.copy(alpha=.35f)),colors=CardDefaults.cardColors(containerColor=if(selected)c.primary else Color.Transparent,contentColor=if(selected)c.onPrimary else c.onSurface)){
        Box(Modifier.fillMaxWidth().padding(vertical=10.dp,horizontal=4.dp),contentAlignment=Alignment.Center){Text(text,style=MaterialTheme.typography.labelMedium)}
    }
}
