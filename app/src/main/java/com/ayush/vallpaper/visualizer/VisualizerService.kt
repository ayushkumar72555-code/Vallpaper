package com.ayush.vallpaper.visualizer
import android.app.*
import android.content.Intent
import android.graphics.Color
import android.media.audiofx.Visualizer
import android.os.IBinder
import android.os.PowerManager
import com.ayush.vallpaper.VallpaperApplication
import com.ayush.vallpaper.wallpaper.ArtworkLoader
import kotlinx.coroutines.*
import kotlin.math.*
class VisualizerService:Service(){
    private val scope=CoroutineScope(SupervisorJob()+Dispatchers.Default)
    private var capture:Visualizer?=null
    private var job:Job?=null
    override fun onBind(intent:Intent?):IBinder?=null
    override fun onStartCommand(intent:Intent?,flags:Int,startId:Int):Int{
        if(intent?.action=="STOP"){stopSelf();return START_NOT_STICKY}
        val nm=getSystemService(NotificationManager::class.java)
        nm.createNotificationChannel(NotificationChannel("visualizer","Audio visualizer",NotificationManager.IMPORTANCE_LOW))
        val stop=PendingIntent.getService(this,0,Intent(this,VisualizerService::class.java).setAction("STOP"),PendingIntent.FLAG_IMMUTABLE)
        startForeground(42,Notification.Builder(this,"visualizer").setSmallIcon(android.R.drawable.ic_media_play).setContentTitle("Vallpaper visualizer").setContentText("Audio visualization active").addAction(Notification.Action.Builder(null,"Stop",stop).build()).build())
        if(job?.isActive==true)return START_NOT_STICKY
        job=scope.launch{
            val v=runCatching{Visualizer(0).apply{captureSize=Visualizer.getCaptureSizeRange()[1];enabled=true}}.getOrNull()
            capture=v
            if(v==null){stopSelf();return@launch}
            val fft=ByteArray(v.captureSize);val raw=ByteArray(v.captureSize);val bands=FloatArray(32);val wave=FloatArray(128)
            val repo=(application as VallpaperApplication).trackRepository
            val loader=ArtworkLoader(applicationContext)
            var art="";var color=Color.WHITE;var t=0f
            while(isActive){
                val frameStart=android.os.SystemClock.elapsedRealtime()
                val ids=VisualizerWidget.ids(applicationContext);if(ids.isEmpty()){stopSelf();break}
                if(!getSystemService(PowerManager::class.java).isInteractive){delay(1000);continue}
                val url=repo.currentTrack.value?.artworkUrl.orEmpty()
                if(url!=art){art=url;color=runCatching{loader.load(url)?.let{VisualizerRenderer.albumColor(it)}}.getOrNull()?:Color.WHITE}
                val ok=v.getFft(fft)==Visualizer.SUCCESS
                val waveOk=v.getWaveForm(raw)==Visualizer.SUCCESS
                for(i in bands.indices){val k=2+((fft.size/2-2)* (i/32.0).pow(2)).toInt()*2;val j=k.coerceIn(2,fft.size-2);val value=if(ok)hypot(fft[j].toDouble(),fft[j+1].toDouble()).toFloat()/128f else 0f;bands[i]=bands[i]*.72f+value.coerceIn(0f,1f)*.28f}
                for(i in wave.indices)wave[i]=if(waveOk)((raw[i*raw.size/wave.size].toInt() and 255)-128)/128f else 0f
                for(id in ids){val s=VisualizerPrefs(applicationContext,id).read();VisualizerWidget.render(applicationContext,id,bands,wave,color,t*s.speed,ok)}
                t+=.0167f;delay((17L-(android.os.SystemClock.elapsedRealtime()-frameStart)).coerceAtLeast(1L))
            }
        }
        return START_NOT_STICKY
    }
    override fun onDestroy(){job?.cancel();capture?.let{runCatching{it.enabled=false;it.release()}};scope.cancel();super.onDestroy()}
}
