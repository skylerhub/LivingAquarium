package com.example.livingaquarium

import kotlin.math.*

/** Per-scene substrate profiles measured from the source artwork. The same split
 * transform is used by Art.illustratedScene for app and wallpaper. */
object TankTerrain {
    fun horizon(theme:String,wallpaper:Boolean):Float {
        val source=when(theme){
            "bg_amazon"->.785f;"bg_abyss"->.805f;"bg_cave"->.810f
            "bg_lagoon"->.810f;"bg_reef"->.810f;"bg_temple"->.795f;"bg_gold"->.805f;"bg_zen"->.755f;"bg_crystal"->.77f;"bg_atlantis"->.71f
            else->.815f
        }
        val split=if(wallpaper).71f else .84f
        return source/.82f*split
    }
    // Free-swimming creatures stay above the sand's visible back edge.
    // Project the whole body, not just the center.
    fun swimBottom(theme:String,wallpaper:Boolean,z:Float,body:AquariumDepth.Body,aspect:Float)=
        (horizon(theme,wallpaper)+.012f*z-body.hy/aspect-.008f).coerceAtLeast(.20f)
    fun contact(theme:String,wallpaper:Boolean,z:Float,kind:Int,body:AquariumDepth.Body,aspect:Float):Float{
        val back=horizon(theme,wallpaper)
        val ground=back+.025f+(if(wallpaper).133f else .105f)*z.coerceIn(0f,1f)
        return (ground-body.hy/aspect*(if(kind==12).88f else .82f)).coerceIn(back+.005f,.96f)
    }
    // Painted side plants/rock banks are part of the scene. Reserve extra space
    // near them without turning the entire lower aquarium into a hard wall.
    fun inset(theme:String,wallpaper:Boolean,y:Float):Float{
        val strength=when(theme){"bg_cave","bg_temple","bg_gold","bg_zen","bg_crystal","bg_atlantis"->.12f;"bg_reef"->.14f;else->.10f}
        val back=horizon(theme,wallpaper)
        return strength*((y-(back-.23f))/.23f).coerceIn(0f,1f)
    }
}
