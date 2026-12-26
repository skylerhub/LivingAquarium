package com.example.livingaquarium

import kotlin.math.abs

/** Geometry in fractions of the sprite width, with (0,0) at the draggable item's center.
 * Sprite proportions, waypoint coordinates, and renderer masks share these dimensions.
 */
object DecorHabitat {
    enum class Behavior { PASS, SHELTER, PERCH }
    data class Point(val x:Float,val y:Float)
    data class Route(val behavior:Behavior,val entry:Point,val middle:Point,val exit:Point,val seconds:Float)
    fun scale(id:String)=when(id){
        "ruins","tunnel","cave"->1.48f
        "wood","hammock"->1.32f
        else->1.15f
    }
    fun sprite(id:String)=when(id){"plant","wood","cave","coral","ruins","chest","tunnel","hammock"->true;else->false}
    fun route(id:String,kind:Int,fromLeft:Boolean):Route? {
        val dir=if(fromLeft)1f else -1f
        fun pass(y:Float)=Route(Behavior.PASS,Point(-dir*.64f,y),Point(0f,y),Point(dir*.64f,y),0f)
        return when(id){
            "ruins"->if(kind in listOf(0,1,5))pass(.04f) else null
            "tunnel"->if(kind in listOf(0,1))pass(.13f) else null
            "plant","coral"->if(kind==0||kind==1)pass(-.05f) else null
            "cave"->if(kind in listOf(0,1,5,7)){
                val entry=Point(dir*-.53f,.23f)
                Route(Behavior.SHELTER,entry,Point(.02f,.15f),entry,4.5f)
            }else null
            "wood"->if(kind==8)Route(Behavior.PERCH,Point(-.52f,-.23f),Point(-.17f,-.08f),Point(-.52f,-.23f),7f)else null
            "hammock"->if(kind==2||kind==1)Route(Behavior.PERCH,Point(-dir*.56f,-.36f),Point(0f,-.34f),Point(dir*.56f,-.36f),7f)else null
            else->null
        }
    }
    fun samePosition(a:Float,b:Float)=abs(a-b)<.001f
}
