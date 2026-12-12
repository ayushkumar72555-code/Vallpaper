package com.ayush.vallpaper.visualizer

import android.graphics.*
import kotlin.math.*

data class VizSettings(val style: Int=0,val colorMode: Int=0,val color: Int=Color.CYAN,val sensitivity: Float=1f,val glow: Float=.5f,val speed: Float=.7f,val background: Boolean=false)
object VisualizerRenderer {
    val styles=listOf("Spectrum bars","Mirrored spectrum","Circular spectrum","Waveform","Radial pulse","Particle field","Dot matrix","Mountain spectrum","Neon rings","Edge lighting")
    fun draw(c: Canvas,w: Float,h: Float,bands: FloatArray,wave: FloatArray,s: VizSettings,album: Int,t: Float) {
        if(s.background)c.drawColor(Color.BLACK)
        val p=Paint(Paint.ANTI_ALIAS_FLAG)
        val n=bands.size.coerceAtLeast(1)
        val energy=(bands.average().takeIf { it.isFinite() }?:0.0).toFloat().coerceIn(0f,1f)
        fun a(i:Int)=(bands.getOrElse(i%n){0f}*s.sensitivity).coerceIn(0f,1f)
        fun paint(i:Int,stroke:Float=2f) {
            p.color=when(s.colorMode){1->s.color;2->Color.HSVToColor(floatArrayOf((i*7+t*45)%360, .85f,1f));else->album}
            p.alpha=255;p.strokeWidth=stroke;p.strokeCap=Paint.Cap.ROUND;p.style=Paint.Style.FILL
            p.clearShadowLayer()
            if(s.glow>0)p.setShadowLayer(1f+s.glow*7,0f,0f,p.color)
        }
        val cx=w/2;val cy=h/2;val r=min(w,h)*.22f
        when(s.style){
            0,1,6 -> {val d=w/(n+2);for(i in 0 until n){paint(i);val v=a(i)*h*.85f;val x=(i+1)*d
                if(s.style==6){for(k in 0 until (v/8).toInt())c.drawCircle(x,h-6-k*8, min(2.5f,d*.3f),p)}
                else {val y=if(s.style==1)cy-v/2 else h-5-v;c.drawRoundRect(x,y,x+d*.65f,y+max(1f,v),2f,2f,p)}
            }}
            2 -> for(i in 0 until n){paint(i,2.5f);val q=i*2*PI/n;val rr=r+a(i)*r; c.drawLine(cx+r*cos(q).toFloat(),cy+r*sin(q).toFloat(),cx+rr*cos(q).toFloat(),cy+rr*sin(q).toFloat(),p)}
            3,7 -> {paint(0,2.5f);p.style=Paint.Style.STROKE;val path=Path();val count=if(s.style==3)wave.size else n
                for(i in 0 until count){val x=i*w/max(1,count-1);val y=if(s.style==3)cy+wave[i]*s.sensitivity*h*.42f else h-5-a(i)*h*.85f;if(i==0)path.moveTo(x,y)else path.lineTo(x,y)};c.drawPath(path,p)}
            4,8 -> for(i in 0..4){paint(i*12,2f);p.style=Paint.Style.STROKE;val rr=r*(.45f+i*.22f+a(i)*.4f);c.save();c.rotate(if(s.style==8)t*25+i*35 else 0f,cx,cy);c.drawOval(cx-rr,cy-rr*(if(s.style==8).65f else 1f),cx+rr,cy+rr*(if(s.style==8).65f else 1f),p);c.restore()}
            5 -> for(i in 0..79){paint(i);val q=i*2.4f+t*.3f;val rr=(i*17%100)/100f*(.3f+a(i)*.7f);c.drawCircle(cx+cos(q)*rr*w*.45f,cy+sin(q)*rr*h*.45f,1f+a(i)*3,p)}
            9 -> {for(i in 0..3){paint(i*15,2f+energy*8);p.style=Paint.Style.STROKE;p.alpha=70+i*45;val inset=5f+i*3;c.drawRoundRect(inset,inset,w-inset,h-inset,18f,18f,p)}}
        }
    }
    fun albumColor(bitmap: Bitmap): Int {
        val sample=Bitmap.createScaledBitmap(bitmap,32,32,true)
        val counts=IntArray(4096);val hsv=FloatArray(3)
        for(y in 0 until 32)for(x in 0 until 32){val c=sample.getPixel(x,y);Color.colorToHSV(c,hsv);if(Color.alpha(c)>128&&hsv[2]>.15f){val k=(Color.red(c)/16)*256+(Color.green(c)/16)*16+Color.blue(c)/16;counts[k]+=if(hsv[1]>.25f)3 else 1}}
        val k=counts.indices.maxByOrNull{counts[it]}?:0
        if(sample!==bitmap)sample.recycle()
        if(counts[k]==0)return Color.WHITE
        val c=Color.rgb((k/256)*16+8,(k/16%16)*16+8,(k%16)*16+8);Color.colorToHSV(c,hsv);hsv[2]=hsv[2].coerceAtLeast(.55f);return Color.HSVToColor(hsv)
    }
}
