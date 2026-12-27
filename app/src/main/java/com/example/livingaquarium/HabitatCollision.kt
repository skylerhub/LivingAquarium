package com.example.livingaquarium

import kotlin.math.*

/** Art-measured collision regions in sprite-pixel coordinates (448 x 448).
 * Placement still reserves the complete footprint, but fish collide only
 * with these sections at the object's depth, not with its empty space.
 * Cave/tunnel interiors are reserved for explicit mouth-to-mouth visits.
 */
object HabitatCollision {
    private fun box(l:Int,t:Int,r:Int,b:Int)=DecorGeometry.Box(l/448f-.5f,t/448f-.5f,r/448f-.5f,b/448f-.5f)
    private val arch=listOf(
        box(125,49,340,115), box(72,77,374,129),
        box(56,115,194,149),box(258,115,423,149),
        box(42,149,174,181),box(288,149,416,181),
        box(35,181,164,220),box(297,181,421,220),
        box(46,220,153,330),box(306,220,407,330),
        box(16,330,169,367),box(296,330,428,367),
        box(12,367,209,413),box(262,367,435,413)
    )
    // Shell outlines avoid treating transparent corners as stone or wood.
    // A normal fish cannot enter the dark volume of an enclosed habitat;
    // its reserved visit is clipped to the measured aperture instead.
    private val cave=listOf(
        box(147,54,322,105),box(103,105,356,157),box(62,157,402,220),
        box(28,220,432,290),box(10,290,440,386),box(128,386,309,402)
    )
    private val tunnel=listOf(
        box(48,160,235,225),box(18,225,205,346),
        box(48,332,237,376),box(169,147,343,354),
        box(260,113,408,203),box(302,190,437,325),
        box(218,305,350,366)
    )
    fun shaped(id:String)=id=="ruins"||id=="cave"||id=="tunnel"||PremiumDecorCollision.shaped(id)
    fun span(id:String)=DecorGeometry.size(id)*DecorHabitat.scale(id)
    fun solids(index:Int,p:Placement,aspect:Float,z:Float):List<AquariumDepth.Solid>{
        if(PremiumDecorCollision.shaped(p.id))return PremiumDecorCollision.solids(index,p,aspect,z)
        val local=when(p.id){"ruins"->arch;"cave"->cave;"tunnel"->tunnel;else->return emptyList()}
        val s=span(p.id);val y=p.y*aspect
        return local.map{b->AquariumDepth.Solid(index,z,DecorGeometry.Box(p.x+b.left*s,y+b.top*s,p.x+b.right*s,y+b.bottom*s))}
    }
    const val ARCH_FACE=.38f
    // The normal swimming envelope includes tilt and tail clearance. For a
    // depth-facing fish use the measured maximum atlas silhouette plus fin
    // motion clearance; do not reduce its height or permanently shrink it.
    fun portalBody(kind:Int,size:Float,z:Float):AquariumDepth.Body{
        val s=size*AquariumDepth.scale(z)
        val (hx,hy)=when(kind){
            0->.75f to .36f;1->.80f to .49f;5->.79f to .46f
            7->.84f to .48f;12->.88f to .46f
            else->1f to 1f
        }
        return AquariumDepth.Body(s*hx*ARCH_FACE,s*hy)
    }
    fun enclosedFits(id:String,kind:Int,size:Float,z:Float,route:DecorHabitat.Route):Boolean{
        if(kind !in listOf(0,1,5,7,12))return false
        val s=span(id);val b=portalBody(kind,size,z)
        val portals=listOf(route.points[1],route.points[route.points.lastIndex-1])
        return portals.all{p->
            val aperture=DecorHabitat.opening(id,p)
            val width=(aperture.maxOf{it.x}-aperture.minOf{it.x})*s
            val height=(aperture.maxOf{it.y}-aperture.minOf{it.y})*s
            b.hx*2f+.002f<width*.97f&&b.hy*2f+.002f<height*.97f
        }
    }
    data class Gate(val x:Float,val y:Float,val entryZ:Float,val exitZ:Float)
    /** Select an actual empty part of the arch with the whole depth-facing
     * body inside it. No forced shrink to fit and no arbitrary size bypass.
     * Check worst projected size within the collision depth band. */
    fun archGate(p:Placement,aspect:Float,z:Float,fishZ:Float,kind:Int,size:Float,theme:String,wallpaper:Boolean):Gate?{
        if(kind !in listOf(0,1,5,7,12))return null
        val colliders=solids(0,p,aspect,z)
        val nearZ=(z+AquariumDepth.BAND).coerceAtMost(AquariumDepth.MAX)
        val b=portalBody(kind,size,nearZ)
        val s=span(p.id)
        val front=(z+.21f).coerceAtMost(AquariumDepth.MAX)
        val back=(z-.21f).coerceAtLeast(AquariumDepth.MIN)
        val entry=if(fishZ>=z)front else back
        val exit=if(entry==front)back else front
        // The approach and departure take place in water in front of/behind
        // the stone. In perspective the sand horizon is not a solid wall.
        val sand=TankTerrain.contact(theme,wallpaper,nearZ,kind,b,aspect)
        val lantern=p.id=="premium_lantern"
        val gateRows=if(lantern)listOf(365,360,370,355,375,350,380) else listOf(260,250,270,240,280,230,290)
        val px=if(lantern)226f else 230f
        for(py in gateRows){
            // Reserve true empty volume, not the full placement box.
            if(lantern&&!PremiumDecorCollision.lanternAperture(px,py.toFloat(),(b.hx+.004f)/s*448f,(b.hy+.004f)/s*448f))continue
            val x=p.x+(px/448f-.5f)*s
            val y=p.y+(py/448f-.5f)*s/aspect
            if(y>sand-.006f||y<.06f||x-b.hx<.04f||x+b.hx>.96f)continue
            if(colliders.none{AquariumDepth.overlaps(x,y*aspect,b,it,.004f)})return Gate(x,y,entry,exit)
        }
        return null
    }
}
