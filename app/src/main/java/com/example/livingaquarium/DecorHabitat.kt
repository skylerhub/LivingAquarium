package com.example.livingaquarium

import kotlin.math.abs

/** Coordinates measured on the 448px sprite artwork: origin is item center. */
object DecorHabitat {
    enum class Behavior { PASS, ARCH, TUNNEL, SHELTER, PERCH }
    data class Point(val x:Float,val y:Float)
    data class Route(val behavior:Behavior,val points:List<Point>,val restIndex:Int=-1,val seconds:Float=0f)
    fun scale(id:String)=when(id){
        in SideDecor.ids->1f
        "ruins","tunnel","cave"->1.48f
        "wood","hammock"->1.32f
        else->1.15f
    }
    fun sprite(id:String)=when(id){in SideDecor.ids->true;"plant","wood","cave","coral","ruins","chest","tunnel","hammock","premium_crystal","premium_oyster","premium_lantern","premium_anemone"->true;else->false}
    fun route(id:String,kind:Int,fromLeft:Boolean,size:Float=0f):Route? {
        val dir=if(fromLeft)1f else -1f
        fun p(x:Float,y:Float)=Point(x,y)
        fun foliage()=Route(Behavior.PASS,listOf(p(-dir*.65f,-.06f),p(-dir*.37f,-.06f),p(0f,-.06f),p(dir*.34f,-.06f),p(dir*.65f,-.06f)))
        return when(id){
            // The real gate is selected from the stone geometry in world units.
            // Its entry/exit are at distinct depths, not a path through the arch crown.
            "ruins"->if(kind in listOf(0,1,5,7,12))
                Route(Behavior.ARCH,listOf(p(0f,-.55f),p(0f,.08f),p(0f,.08f),p(0f,-.55f),p(dir*.42f,-.60f))) else null
            // Two different mouths, not a straight horizontal path. Left opening
            // center is ~90,268; right opening is ~371,250 in the 448px sprite.
            "premium_lantern"->if(kind in listOf(0,1,5,7,12))
                Route(Behavior.ARCH,listOf(p(0f,-.55f),p(0f,.31f),p(0f,.31f),p(0f,-.55f),p(dir*.42f,-.60f))) else null
            // Explore the water just in front of the oyster. Never enter the
            // closing jaws; a fish cannot be trapped by the lid.
            "premium_oyster"->if(kind in listOf(0,1,7,12))
                Route(Behavior.PERCH,listOf(p(-dir*.65f,-.19f),p(0f,-.21f),p(dir*.65f,-.19f)),1,2.5f)else null
            "premium_crystal"->if(kind in listOf(0,1,5,7,12))
                Route(Behavior.PASS,listOf(p(-dir*.65f,-.10f),p(-dir*.25f,-.14f),p(dir*.28f,-.10f),p(dir*.65f,-.09f)))else null
            "premium_anemone"->if(kind in listOf(0,1,5,7,12))
                Route(Behavior.PASS,listOf(p(-dir*.65f,.02f),p(-dir*.22f,.04f),p(dir*.24f,.03f),p(dir*.65f,-.04f)))else null
            "tunnel"->if(kind in listOf(0,1,5,7,12)&&size<=.18f){
                val left=p(-.29f,.10f);val right=p(.33f,.06f)
                val points=listOf(p(-.64f,.27f),left,p(.03f,.08f),right,p(.65f,.24f))
                Route(Behavior.TUNNEL,if(fromLeft)points else points.reversed())
            }else null
            in SideDecor.ids->if(kind in 0..1||kind==4)Route(Behavior.PERCH,listOf(p(dir*.62f,-.12f),p(dir*.25f,-.10f),p(dir*.62f,-.12f)),1,4f)else null
            "plant","coral"->if(kind in 0..1)foliage() else null
            "cave"->if(kind in listOf(0,1,5,7,12)&&size<=.18f){
                val approach=p(-dir*.52f,.34f);val mouth=p(.025f,.16f)
                Route(Behavior.SHELTER,listOf(approach,mouth,p(.02f,.04f),mouth,approach),2,5f)
            }else null
            // The tail curl settles near a visible branch; the body remains upright.
            "wood"->if(kind==8)Route(Behavior.PERCH,listOf(p(-.54f,-.28f),p(-.19f,-.24f),p(-.59f,-.32f)),1,8f)else null
            "hammock"->if(kind==2||kind==1||kind==4)Route(Behavior.PERCH,listOf(p(-dir*.56f,-.45f),p(0f,-.37f),p(dir*.56f,-.43f)),1,8f)else null
            else->null
        }
    }
    // Interior mouth polygons measured directly from the cave and log sprites.
    // Pixel coordinates (448x448) avoid drawing through rock or bark at the rim.
    private fun polygon(vararg coords:Int)=coords.toList().chunked(2).map{Point(it[0]/448f-.5f,it[1]/448f-.5f)}
    private val caveMouth=polygon(151,321,161,286,186,257,205,225,232,202,264,208,291,222,306,253,316,293,322,330,298,348,279,363,202,360,171,345)
    private val leftMouth=polygon(45,267,54,231,76,218,100,213,120,232,139,258,141,288,130,319,110,338,84,342,60,326,48,305)
    private val rightMouth=polygon(326,255,337,218,360,201,385,200,408,220,419,246,416,275,404,299,382,311,360,304,339,282)
    fun opening(id:String,portal:Point)=if(id=="cave")caveMouth else if(portal.x<0f)leftMouth else rightMouth
    fun samePosition(a:Float,b:Float)=abs(a-b)<.001f
}
