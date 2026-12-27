package com.example.livingaquarium

import kotlin.math.*

/** Lightweight continuous depth model. Depth 0 is distant; 1 is nearest.
 * All collision rectangles use tank-width units (including vertical distance).
 */
object AquariumDepth {
    const val BAND=.14f
    const val MIN=.04f
    const val MAX=.96f
    fun scale(z:Float)= .58f+.48f*z.coerceIn(0f,1f)
    fun haze(z:Float)=1f-z.coerceIn(0f,1f)
    // Movable items keep their authored size. Lower items sit closer to the viewer.
    fun objectZ(y:Float,gear:Boolean=false)=if(gear).43f else .35f+.37f*((y-.22f)/.71f).coerceIn(0f,1f)
    fun floorY(z:Float,wallpaper:Boolean,kind:Int):Float {
        val base=if(wallpaper).765f else .865f
        return base+.092f*z.coerceIn(0f,1f)-(if(kind==7).020f else 0f)
    }
    fun ease(z:Float,goal:Float,dt:Float,rate:Float=.48f):Float =
        (z+(goal-z)*(1f-exp(-dt*rate))).coerceIn(MIN,MAX)
    data class Body(val hx:Float,val hy:Float,val large:Boolean=false)
    // Conservative body envelope, including fins/turning and the horizontal substrate pose.
    fun body(kind:Int,size:Float,z:Float):Body {
        val s=size*scale(z)
        return when(kind){
            12->Body(s*.91f,s*.63f)
            4->Body(s*.92f,s*.72f)
            8->Body(s*.52f,s*.92f,true)
            13->Body(s*.76f,s*.94f,true)
            0,7->Body(s*.92f,s*.52f)
            1->Body(s*.93f,s*.76f)
            2->Body(s*.94f,s*.94f,true)
            9,3,10,15->Body(s*.93f,s*.93f,true)
            11,14->Body(s*.94f,s*.65f,true)
            else->Body(s*.91f,s*.76f,true)
        }
    }
    data class Solid(val index:Int,val z:Float,val box:DecorGeometry.Box,val strict:Boolean=false,val largeOnly:Boolean=false)
    fun overlaps(x:Float,y:Float,b:Body,solid:Solid,pad:Float=.008f):Boolean {
        val a=solid.box
        return x+b.hx+pad>a.left&&x-b.hx-pad<a.right&&y+b.hy+pad>a.top&&y-b.hy-pad<a.bottom
    }
    fun sameDepth(z:Float,solid:Solid)=abs(z-solid.z)<BAND
    fun blocked(x:Float,y:Float,z:Float,b:Body,solids:List<Solid>,exclude:Int=Int.MIN_VALUE):Solid? =
        solids.firstOrNull{it.index!=exclude&&(it.strict||(it.largeOnly&&b.large)||sameDepth(z,it))&&overlaps(x,y,b,it)}
    fun side(z:Float,s:Solid)=if(z<s.z)(s.z-BAND-.035f).coerceAtLeast(MIN) else (s.z+BAND+.035f).coerceAtMost(MAX)
    // Do not cross a solid's depth while the projected fish overlaps its footprint.
    // A fish already in a collision (e.g. after the user moved a decoration) can escape.
    fun safeGoal(x:Float,y:Float,z:Float,goal:Float,b:Body,solids:List<Solid>,exclude:Int=Int.MIN_VALUE):Float {
        var result=goal
        for(s in solids){
            if(s.index==exclude||s.strict||(s.largeOnly&&b.large)||!overlaps(x,y,b,s))continue
            val boundary=side(z,s)
            if(z<s.z&&result>s.z-BAND)result=min(result,boundary)
            else if(z>=s.z&&result<s.z+BAND)result=max(result,boundary)
        }
        return result.coerceIn(MIN,MAX)
    }
}
