package com.example.livingaquarium

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.util.LruCache

/** Sixteen original RGBA atlases, with five separately illustrated rarity
 * tiles in each (common -> legendary). Individual tiles are cached by DetailedArt.
 * Grouping variants keeps the browser upload small enough to remain a single folder upload.
 */
object FishSprites {
    const val TILE=320
    private val resources=intArrayOf(
        R.drawable.fish_atlas_00,
        R.drawable.fish_atlas_01,
        R.drawable.fish_atlas_02,
        R.drawable.fish_atlas_03,
        R.drawable.fish_atlas_04,
        R.drawable.fish_atlas_05,
        R.drawable.fish_atlas_06,
        R.drawable.fish_atlas_07,
        R.drawable.fish_atlas_08,
        R.drawable.fish_atlas_09,
        R.drawable.fish_atlas_10,
        R.drawable.fish_atlas_11,
        R.drawable.fish_atlas_12,
        R.drawable.fish_atlas_13,
        R.drawable.fish_atlas_14,
        R.drawable.fish_atlas_15
    )
    private val atlases=object:LruCache<Int,Bitmap>(10*1024*1024){
        override fun sizeOf(key:Int,value:Bitmap)=value.byteCount
    }
    fun load(context:Context?,kind:Int,rarity:Rarity):Bitmap?{
        val ctx=context ?: return null
        val id=resources.getOrNull(kind) ?: return null
        return try{
            val atlas=atlases.get(id) ?: BitmapFactory.decodeResource(ctx.resources,id,BitmapFactory.Options().apply{
                inScaled=false;inPreferredConfig=Bitmap.Config.ARGB_8888
            })?.also{atlases.put(id,it)} ?: return null
            if(atlas.width!=TILE*5||atlas.height!=TILE)return null
            OpaqueArtwork.strengthen(Bitmap.createBitmap(atlas,rarity.ordinal*TILE,0,TILE,TILE),kind)
        }catch(_:Exception){null}
    }
}
