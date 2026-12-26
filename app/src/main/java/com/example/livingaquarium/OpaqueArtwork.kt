package com.example.livingaquarium

import android.graphics.Bitmap
import kotlin.math.*

/** Correct alpha only in dense interiors; leave true cutouts, fine fin fringes,
 * translucent jellyfish and antialiased edges intact. Applied once on decode. */
object OpaqueArtwork {
    fun strengthen(source:Bitmap,kind:Int?=null):Bitmap{
        if(kind==13)return source // jellyfish are intentionally translucent
        val w=source.width;val h=source.height
        val pixels=IntArray(w*h);source.getPixels(pixels,0,w,0,0,w,h)
        val original=pixels.copyOf()
        for(y in 2 until h-2)for(x in 2 until w-2){
            val i=y*w+x;val a=original[i] ushr 24
            if(a<104||a==255)continue
            val dense=minOf(original[i-2] ushr 24,original[i+2] ushr 24,original[i-2*w] ushr 24,original[i+2*w] ushr 24)
            val body=kind==null||kind!=2|| (x>w*.45f&&y in (h*.36f).toInt()..(h*.62f).toInt())
            // Betta: keep the long fin rays and their transparent gaps unchanged.
            if(body&&dense>=160&&a>=160)pixels[i]=(pixels[i] and 0x00ffffff) or (255 shl 24)
        }
        val b=Bitmap.createBitmap(w,h,Bitmap.Config.ARGB_8888);b.setPixels(pixels,0,w,0,0,w,h);return b
    }
}
