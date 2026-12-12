package com.ayush.vallpaper.visualizer
import android.content.Context
class VisualizerPrefs(context:Context,id:Int){
    private val p=context.getSharedPreferences("visualizer_$id",Context.MODE_PRIVATE)
    fun read()=VizSettings(p.getInt("style",0),p.getInt("mode",0),p.getInt("color",android.graphics.Color.CYAN),p.getFloat("sensitivity",1f),p.getFloat("glow",.5f),p.getFloat("speed",.7f),p.getBoolean("background",false))
    fun save(s:VizSettings){p.edit().putInt("style",s.style).putInt("mode",s.colorMode).putInt("color",s.color).putFloat("sensitivity",s.sensitivity).putFloat("glow",s.glow).putFloat("speed",s.speed).putBoolean("background",s.background).apply()}
}
