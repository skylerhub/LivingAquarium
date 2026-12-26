package com.example.livingaquarium

import kotlin.math.abs

/** Coordinates measured on the 448px sprite artwork: origin is item center. */
object DecorHabitat {
    enum class Behavior { PASS, TUNNEL, SHELTER, PERCH }
    data class Point(val x:Float,val y:Float)
    data class Route(val behavior:Behavior,val points:List<Point>,val restIndex:Int=-1,val seconds:Float=0f)
    fun scale(id:String)=when(id){
        "ruins","tunnel","cave"->1.48f
        "wood","hammock"->1.32f
        else->1.15f
    }
    fun sprite(id:String)=when(id){"plant","wood","cave","coral","ruins","chest","tunnel","hammock"->true;else->false}
    fun route(id:String,kind:Int,fromLeft:Boolean,size:Float=0f):Route? {
        val dir=if(fromLeft)1f else -1f
        fun p(x:Float,y:Float)=Point(x,y)
        fun foliage()=Route(Behavior.PASS,listOf(p(-dir*.65f,-.06f),p(-dir*.37f,-.06f),p(0f,-.06f),p(dir*.34f,-.06f),p(dir*.65f,-.06f)))
        return when(id){
            // Enter the open lower end, pass under the arch, exit above/behind it.
            "ruins"->if(kind in listOf(0,1,5)&&size<=.20f)
                Route(Behavior.PASS,listOf(p(-dir*.53f,.43f),p(0f,.32f),p(0f,.03f),p(0f,-.36f),p(dir*.48f,-.58f))) else null
            // Two different mouths, not a straight horizontal path. Left opening
            // center is ~90,268; right opening is ~371,250 in the 448px sprite.
            "tunnel"->if(kind in listOf(0,1)&&size<=.18f){
                val left=p(-.29f,.10f);val right=p(.33f,.06f)
                val points=listOf(p(-.64f,.27f),left,p(.03f,.08f),right,p(.65f,.24f))
                Route(Behavior.TUNNEL,if(fromLeft)points else points.reversed())
            }else null
            "plant","coral"->if(kind in 0..1)foliage() else null
            "cave"->if(kind in listOf(0,1,5,7)&&size<=.21f){
                val approach=p(-dir*.52f,.34f);val mouth=p(.025f,.16f)
                Route(Behavior.SHELTER,listOf(approach,mouth,p(.02f,.04f),mouth,approach),2,5f)
            }else null
            // The tail curl settles near a visible branch; the body remains upright.
            "wood"->if(kind==8)Route(Behavior.PERCH,listOf(p(-.54f,-.28f),p(-.19f,-.24f),p(-.59f,-.32f)),1,8f)else null
            "hammock"->if(kind==2||kind==1)Route(Behavior.PERCH,listOf(p(-dir*.56f,-.45f),p(0f,-.37f),p(dir*.56f,-.43f)),1,8f)else null
            else->null
        }
    }
    fun samePosition(a:Float,b:Float)=abs(a-b)<.001f
}
