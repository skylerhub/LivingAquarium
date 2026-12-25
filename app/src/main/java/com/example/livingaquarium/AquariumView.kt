package com.example.livingaquarium

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.view.MotionEvent
import android.view.View
import kotlin.math.sin
import kotlin.random.Random

class AquariumView(context: Context, private val wallpaper: Boolean) : View(context) {
    private data class Fish(var x: Float, var y: Float, var speed: Float, var size: Float, var hue: Int, var phase: Float)
    private data class Bubble(var x: Float, var y: Float, var r: Float, var speed: Float)
    private val p = Paint(Paint.ANTI_ALIAS_FLAG)
    private val fish = mutableListOf<Fish>()
    private val bubbles = mutableListOf<Bubble>()
    private var last = System.currentTimeMillis()
    private var xp = 0
    private var coins = 0

    init {
        val prefs = context.getSharedPreferences("aquarium", Context.MODE_PRIVATE)
        xp = prefs.getInt("xp", 0); coins = prefs.getInt("coins", 0)
        repeat(7) { i -> fish.add(Fish(Random.nextFloat(), .2f + Random.nextFloat()*.6f, .025f+Random.nextFloat()*.035f, .035f+Random.nextFloat()*.025f, intArrayOf(0xFF19D6E8.toInt(),0xFFFFA62B.toInt(),0xFFFF668C.toInt(),0xFFB9A0FF.toInt())[i%4], Random.nextFloat()*6)) }
        repeat(24) { bubbles.add(Bubble(Random.nextFloat(), Random.nextFloat(), .003f+Random.nextFloat()*.006f, .018f+Random.nextFloat()*.025f)) }
    }

    fun feed() {
        xp += 12; coins += 3
        context.getSharedPreferences("aquarium", Context.MODE_PRIVATE).edit().putInt("xp", xp).putInt("coins", coins).apply()
        invalidate()
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        if (event.action == MotionEvent.ACTION_DOWN) { feed(); return true }
        return true
    }

    override fun onDraw(c: Canvas) {
        super.onDraw(c)
        val w = width.toFloat(); val h = height.toFloat()
        val bg = Paint().apply { shader = android.graphics.LinearGradient(0f,0f,0f,h,0xFF087FA8.toInt(),0xFF03152F.toInt(),android.graphics.Shader.TileMode.CLAMP) }
        c.drawRect(0f,0f,w,h,bg)
        val now = System.currentTimeMillis()
        val dt = ((now-last).coerceAtMost(50))/1000f; last=now
        // distant light shafts
        p.color = 0x223DDBF5
        for (i in 0..3) { val x=w*(.12f+i*.25f); val path=Path().apply { moveTo(x,0f); lineTo(x+ w*.10f,0f); lineTo(x+w*.25f,h*.7f); lineTo(x+w*.12f,h*.7f); close() }; c.drawPath(path,p) }
        // sand and plants
        p.color=0xFFB89A5B.toInt(); c.drawRect(0f,h*.91f,w,h,p)
        for (i in 0..8) {
            val x=w*(i/8f)
            p.color=0xFF167D67.toInt()
            val sway=sin(now/900.0+i).toFloat()*w*.018f
            val path=Path().apply { moveTo(x,h*.92f); quadTo(x+sway-w*.03f,h*.78f,x+sway,h*(.62f+(i%3)*.06f)); quadTo(x+sway+w*.02f,h*.79f,x+w*.015f,h*.92f); close() }
            c.drawPath(path,p)
        }
        // bubbles
        bubbles.forEach { b ->
            b.y -= b.speed*dt
            if (b.y < -.02f) { b.y=1.02f; b.x=Random.nextFloat() }
            p.color=0x88D8F8FF.toInt(); p.style=Paint.Style.STROKE; p.strokeWidth=2f
            c.drawCircle(b.x*w,b.y*h,b.r*w,p); p.style=Paint.Style.FILL
        }
        // fish swim naturally; reverse direction at tank edges
        fish.forEach { f ->
            f.x += f.speed*dt
            if (f.x > 1.08f) f.x = -.08f
            f.y += sin(now/1200.0+f.phase).toFloat()*.00035f
            val cx=f.x*w; val cy=f.y*h; val fw=f.size*w; val fh=fw*.53f
            c.save()
            c.translate(cx,cy)
            c.scale(if (f.speed>=0) 1f else -1f,1f)
            p.color=f.hue; c.drawOval(-fw*.5f,-fh*.5f,fw*.5f,fh*.5f,p)
            val tail=Path().apply { moveTo(-fw*.42f,0f); lineTo(-fw*.78f,-fh*.45f); lineTo(-fw*.78f,fh*.45f); close() }
            c.drawPath(tail,p)
            p.color=0xFFFFFFFF.toInt(); c.drawCircle(fw*.28f,-fh*.10f,fh*.12f,p)
            p.color=0xFF10253A.toInt(); c.drawCircle(fw*.31f,-fh*.10f,fh*.055f,p)
            c.restore()
        }
        if (!wallpaper) {
            p.color=0xAAFFFFFF.toInt(); p.textSize=26f
            c.drawText("Tap to feed  •  Level ${xp/100+1}", 18f, 42f, p)
        }
        postInvalidateDelayed(33)
    }
}
