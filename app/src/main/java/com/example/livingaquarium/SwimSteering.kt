package com.example.livingaquarium

import kotlin.math.*

/** Predictive 2.5D pair steering. Snapshot coordinates use tank-width units.
 * A pair is evaluated once, ~8–10 times/sec, rather than altering a wander
 * direction every rendered frame. Output is an additive, smoothed influence.
 */
object SwimSteering {
    const val APP_PERIOD=.10f
    const val WALL_PERIOD=.15f
    const val DEPTH_CLEARANCE=.25f
    const val LOOK_AHEAD=.62f
    data class Agent(val id:Long,val kind:Int,val x:Float,val y:Float,val z:Float,
                     val vx:Float,val vy:Float,val hx:Float,val hy:Float,val free:Boolean=true)
    data class Influence(var x:Float=0f,var y:Float=0f,var pressure:Float=0f,var depth:Float=0f)
    fun smooth(value:Float,target:Float,dt:Float,rate:Float)=value+(target-value)*(1f-exp(-dt*rate))
    fun angleDelta(from:Float,to:Float)=atan2(sin(to-from),cos(to-from))
    fun heading(from:Float,to:Float,dt:Float,rate:Float):Float{
        val delta=angleDelta(from,to)
        val maxTurn=(rate*1.1f).coerceIn(.65f,3.4f)*dt
        return from+(delta*(1f-exp(-dt*rate))).coerceIn(-maxTurn,maxTurn)
    }
    fun wrap(a:Float)=atan2(sin(a),cos(a))
    fun visibleFace(current:Float,heading:Float,dt:Float):Float =
        smooth(current,cos(heading),dt,5f).coerceIn(-1f,1f)
    fun plan(agents:List<Agent>):List<Influence>{
        val out=List(agents.size){Influence()}
        for(i in agents.indices){
            val a=agents[i]
            for(j in i+1 until agents.size){
                val b=agents[j]
                if(!a.free&&!b.free)continue
                val dz=b.z-a.z
                val dZ=abs(dz)
                if(dZ>=DEPTH_CLEARANCE)continue
                val sx=(a.hx+b.hx)*.88f+.024f
                val sy=(a.hy+b.hy)*.88f+.024f
                val dx=b.x-a.x;val dy=b.y-a.y
                // Broad-phase; avoid square-root work for distant pairs.
                if(abs(dx)>sx*1.45f+LOOK_AHEAD*.25f||abs(dy)>sy*1.45f+LOOK_AHEAD*.25f)continue
                val ndx=dx/sx;val ndy=dy/sy
                val dvx=(b.vx-a.vx)/sx;val dvy=(b.vy-a.vy)/sy
                val rv=dvx*dvx+dvy*dvy
                val along=ndx*dvx+ndy*dvy
                val t=if(rv>.00001f)(-along/rv).coerceIn(0f,LOOK_AHEAD) else 0f
                val px=ndx+dvx*t;val py=ndy+dvy*t
                val current=sqrt(ndx*ndx+ndy*ndy);val predicted=sqrt(px*px+py*py)
                val distance=min(current,predicted)
                if(distance>=1.28f)continue
                val depthWeight=((DEPTH_CLEARANCE-dZ)/.12f).coerceIn(0f,1f)
                val risk=((1.28f-distance)/.90f).coerceIn(0f,1f)*depthWeight
                if(risk<=.001f)continue
                // A stable pair axis survives perfectly coincident centers.
                val norm=hypot(dx,dy)
                val ux=if(norm>.0005f)dx/norm else if(a.id<b.id)1f else -1f
                val uy=if(norm>.0005f)dy/norm else 0f
                val closing=along<-.015f
                // Both participants favor opposite lateral passing paths.
                val side=1f // pair axis already reverses when the order is reversed
                val radial=if(closing).55f else .85f
                val lateral=if(closing).90f else .36f
                val ax=(-ux*radial-uy*side*lateral)*risk
                val ay=(-uy*radial+ux*side*lateral)*risk
                val zSign=if(abs(dz)>.035f)if(dz>0f)-1f else 1f else if(a.id<b.id)-1f else 1f
                if(a.free){val o=out[i];o.x+=ax;o.y+=ay;o.pressure=max(o.pressure,risk);o.depth+=zSign*risk}
                if(b.free){val o=out[j];o.x-=ax;o.y-=ay;o.pressure=max(o.pressure,risk);o.depth-=zSign*risk}
            }
        }
        for(o in out){
            val magnitude=hypot(o.x,o.y)
            if(magnitude>1.65f){o.x*=1.65f/magnitude;o.y*=1.65f/magnitude}
            o.depth=o.depth.coerceIn(-1f,1f)
        }
        return out
    }
    // Smooth guard band. It nudges only near an edge; there is no force toward
    // the center of the tank. Zone preferences remain weak and optional.
    fun edgePush(value:Float,low:Float,high:Float,margin:Float):Float{
        val left=((low+margin-value)/margin).coerceIn(0f,1f)
        val right=((value-high+margin)/margin).coerceIn(0f,1f)
        return left*left-right*right
    }
    fun zonePush(ratio:Float,zone:CreatureMotion.Zone):Float=
        when{ratio<zone.low->((zone.low-ratio)*1.7f).coerceAtMost(.65f)
             ratio>zone.high->-((ratio-zone.high)*1.7f).coerceAtMost(.65f)
             else->0f}
    fun speedFactor(pressure:Float)=1f-.32f*pressure.coerceIn(0f,1f)
}
