package com.example.livingaquarium

import kotlin.math.*
 
data class Placement(val id:String,val x:Float,val y:Float,val lit:Boolean=true)

/** Conservative, art-specific placement footprints, in units of tank width.
 * A small gap is reserved even between irregular silhouettes. No old save is moved.
 */
object DecorGeometry {
    const val GAP=.012f
    data class Box(val left:Float,val top:Float,val right:Float,val bottom:Float){
        fun overlaps(other:Box,gap:Float=GAP)=
            left<other.right+gap&&right+gap>other.left&&top<other.bottom+gap&&bottom+gap>other.top
    }
    fun size(id:String)=if(SideDecor.isSide(id))SideDecor.SIZE else if(Catalog.get(id)?.group=="Gear").145f else .235f
    private fun imageBox(id:String):Box=when(id){
        "plant"->Box(-.46f,-.47f,.49f,.48f)
        "wood"->Box(-.48f,-.49f,.49f,.48f)
        "cave"->Box(-.48f,-.39f,.49f,.41f)
        "coral"->Box(-.49f,-.48f,.49f,.48f)
        "ruins"->Box(-.48f,-.40f,.48f,.44f)
        "chest"->Box(-.48f,-.29f,.47f,.42f)
        "tunnel"->Box(-.49f,-.35f,.49f,.35f)
        "hammock"->Box(-.47f,-.36f,.47f,.40f)
        else->Box(-.5f,-.5f,.5f,.5f)
    }
    fun offsets(id:String):Box{
        if(DecorHabitat.sprite(id)){
            val b=if(SideDecor.isSide(id))Box(-.55f,-.53f,.55f,.53f) else imageBox(id);val s=size(id)*DecorHabitat.scale(id)
            return Box(b.left*s,b.top*s,b.right*s,b.bottom*s)
        }
        // Equipment's procedural art is drawn in 100-unit coordinates.
        val b=when(id){
            "filter"->Box(-.28f,-.70f,.55f,.52f)
            "lamp"->Box(-.73f,-.26f,.76f,.28f)
            "pump"->Box(-.52f,-.67f,.60f,.45f)
            "auto"->Box(-.37f,-.59f,.47f,.47f)
            "collector"->Box(-.49f,-.52f,.49f,.51f)
            else->Box(-.65f,-.65f,.65f,.65f)
        }
        val s=size(id);return Box(b.left*s,b.top*s,b.right*s,b.bottom*s)
    }
    fun bounds(p:Placement,aspect:Float):Box{
        val b=offsets(p.id);val y=p.y*aspect
        return Box(p.x+b.left,y+b.top,p.x+b.right,y+b.bottom)
    }
    fun wallpaperY(y:Float)=y-.12f*((y-.25f)/.65f).coerceIn(0f,1f)
    fun fits(p:Placement,others:Iterable<Placement>,aspect:Float,wallAspect:Float=0f):Boolean{
        val r=bounds(p,aspect)
        if(r.left<-.0001f||r.right>1.0001f||r.top<-.0001f||r.bottom>aspect+.0001f)return false
        if(others.any{r.overlaps(bounds(it,aspect))})return false
        if(wallAspect>0f){
            val wb=bounds(p.copy(y=wallpaperY(p.y)),wallAspect)
            if(others.any{wb.overlaps(bounds(it.copy(y=wallpaperY(it.y)),wallAspect))})return false
        }
        return true
    }
    fun clamp(id:String,x:Float,y:Float,aspect:Float):Placement{
        val b=offsets(id);val edge=if(Catalog.get(id)?.group=="Gear").075f else .13f
        val left=max(edge,-b.left+.004f);val right=min(1f-edge,1f-b.right-.004f)
        val a=aspect.coerceAtLeast(.5f)
        val top=max(.09f,(-b.top+.004f)/a);val bottom=min(.93f,1f-(b.bottom+.004f)/a)
        return Placement(id,if(SideDecor.isSide(id))SideDecor.anchor(x) else x.coerceIn(left,right.coerceAtLeast(left)),y.coerceIn(top,bottom.coerceAtLeast(top)))
    }
    fun findGearSpot(preferred:Placement,others:List<Placement>,aspect:Float,wallAspect:Float):Placement?{
        val first=clamp(preferred.id,preferred.x,preferred.y,aspect)
        if(fits(first,others,aspect,wallAspect))return first
        // Search nearby slots without displacing anything already owned.
        val candidates=mutableListOf<Placement>()
        for(y in 1..18)for(x in 1..18)candidates.add(clamp(preferred.id,x/19f,y/19f,aspect))
        return candidates.sortedBy{(it.x-first.x).pow(2)+(it.y-first.y).pow(2)*aspect*aspect}
            .firstOrNull{fits(it,others,aspect,wallAspect)}
    }
}
