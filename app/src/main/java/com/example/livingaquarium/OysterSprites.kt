package com.example.livingaquarium

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.RectF

/** One original 3D model rendered into 29 fully transparent, consistently
 * anchored 2D frames. One shared bitmap (9.5 MiB decoded) is used by the
 * app and wallpaper; no per-frame bitmap creation or crossfade. */
object OysterSprites {
    const val FRAME_COUNT=29
    const val TILE=288
    const val COLUMNS=5
    const val ROWS=6
    private val rects=Array(FRAME_COUNT){i->
        val l=(i%COLUMNS)*TILE
        val t=(i/COLUMNS)*TILE
        Rect(l,t,l+TILE,t+TILE)
    }
    @Volatile private var atlas:Bitmap?=null
    @Volatile private var failed=false
    fun bitmap(context:Context):Bitmap? {
        atlas?.let{return it}
        if(failed)return null
        return synchronized(this){
            atlas?.let{return@synchronized it}
            if(failed)return@synchronized null
            val b=try{
                BitmapFactory.decodeResource(context.resources,R.drawable.decor_premium_oyster_atlas,
                    BitmapFactory.Options().apply{inScaled=false;inPreferredConfig=Bitmap.Config.ARGB_8888})
            } catch(_:Exception){null}
            if(b!=null&&b.width==TILE*COLUMNS&&b.height==TILE*ROWS){atlas=b;b}
            else {failed=true;null}
        }
    }
    fun source(frame:Int):Rect=rects[frame.coerceIn(0,FRAME_COUNT-1)]
}

/** The renderers have their own Paint and destination RectF; the shared
 * immutable atlas can safely be used from either drawing surface. */
class OysterSpriteArt(private val context:Context?) {
    private val paint=Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
    private val destination=RectF()
    fun draw(c:Canvas,x:Float,y:Float,r:Float,t:Float):Boolean{
        val ctx=context ?: return false
        val atlas=OysterSprites.bitmap(ctx) ?: return false
        val frame=PremiumDecorMotion.oysterFrame(t)
        destination.set(x-r,y-r,x+r,y+r)
        c.drawBitmap(atlas,OysterSprites.source(frame),destination,paint)
        return true
    }
}
