package com.ayush.vallpaper.visualizer
import android.app.PendingIntent
import android.appwidget.*
import android.content.*
import android.widget.RemoteViews
import android.graphics.*
import com.ayush.vallpaper.R
class VisualizerWidget:AppWidgetProvider(){
    override fun onUpdate(context:Context,manager:AppWidgetManager,ids:IntArray){ids.forEach{render(context,it,FloatArray(32),FloatArray(128),Color.WHITE,0f,false)}}
    override fun onDeleted(context:Context,ids:IntArray){ids.forEach{context.deleteSharedPreferences("visualizer_$it")}}
    override fun onDisabled(context:Context){context.stopService(Intent(context,VisualizerService::class.java))}
    companion object{
        fun ids(c:Context)=AppWidgetManager.getInstance(c).getAppWidgetIds(ComponentName(c,VisualizerWidget::class.java))
        fun render(c:Context,id:Int,bands:FloatArray,wave:FloatArray,color:Int,t:Float,active:Boolean){
            val m=AppWidgetManager.getInstance(c);val o=m.getAppWidgetOptions(id)
            val w=o.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH,300).coerceIn(120,420)
            val h=o.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT,120).coerceIn(60,240)
            val b=Bitmap.createBitmap(w,h,Bitmap.Config.ARGB_8888)
            VisualizerRenderer.draw(Canvas(b),w.toFloat(),h.toFloat(),bands,wave,VisualizerPrefs(c,id).read(),color,t)
            val v=RemoteViews(c.packageName,R.layout.visualizer_widget)
            v.setImageViewBitmap(R.id.visualizer_image,b)
            v.setTextViewText(R.id.visualizer_status,if(active) "" else "Tap to start visualizer")
            v.setOnClickPendingIntent(R.id.visualizer_root,PendingIntent.getActivity(c,id,Intent(c,VisualizerConfigActivity::class.java).putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID,id),PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE))
            m.updateAppWidget(id,v)
        }
    }
}
