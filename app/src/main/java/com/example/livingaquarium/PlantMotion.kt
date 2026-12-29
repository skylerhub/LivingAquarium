package com.example.livingaquarium

import kotlin.math.*

/** Species-specific, anchored deformation. Only presentation uses this model;
 * placement, fish collision, gold schedules and save positions stay unchanged.
 * Meshes keep the original texture and are reused rather than allocating frames.
 */
object PlantMotion {
    val ids=setOf("plant","ribbon","moss","seafan","anemone","premium_anemone","coral","hammock")
    private fun smooth(x:Float):Float {val t=x.coerceIn(0f,1f);return t*t*(3f-2f*t)}
    fun amplitude(id:String)=when(id){
        "plant"->.054f
        "ribbon"->.067f
        "moss"->.058f
        "seafan"->.036f
        "anemone"->.063f
        "premium_anemone"->.044f
        "coral"->.016f
        "hammock"->.016f
        else->0f
    }
    /** Root zones measured against the original 448x448 textures.
     * Fixed bottom stones, drain anchor, wood mount and metal anchor remain rigid.
     * Leaf tips of different heights and sides receive different influence. */
    fun flex(id:String,u:Float,v:Float):Float=when(id){
        "plant"->smooth((.74f-v)/.56f)*(.76f+.24f*smooth(abs(u-.48f)/.37f))
        "ribbon"->smooth((.77f-v)/.56f)*smooth((u-.07f)/.24f)
        "moss"->smooth((u-.24f)/.49f)*smooth((v-.18f)/.59f)
        "seafan"->smooth((.82f-v)/.62f)*smooth((u-.04f)/.44f)
        "anemone"->smooth((.76f-v)/.49f)*smooth((u-.10f)/.61f)
        // Confine movement to the soft tentacles on the lower right;
        // the rusty metal anchor and substrate under the crown do not bend.
        "premium_anemone"->smooth((u-.38f)/.24f)*smooth((v-.44f)/.15f)*smooth((.88f-v)/.18f)
        "coral"->smooth((.73f-v)/.60f)
        "hammock"->smooth((.66f-v)/.50f)
        else->0f
    }
    private fun frequency(id:String)=when(id){
        "ribbon"->.78f;"moss"->.64f;"seafan"->.55f;"anemone"->.86f
        "premium_anemone"->.82f;"coral"->.47f;"hammock"->.52f;else->.66f
    }
    fun phase(clock:Float,x:Float,y:Float)=clock+x*7.13f+y*4.81f
    fun target(pumpInstalled:Boolean,pumpOn:Boolean)=if(pumpInstalled&&pumpOn)1f else 0f
    /** Exponential easing, so toggling the pump never jolts the leaves. */
    fun ease(current:Float,target:Float,seconds:Float)=
        (current+(target-current)*(1f-exp(-seconds.coerceIn(0f,.1f)*2.3f))).coerceIn(0f,1f)
    // Three tiers: large tank, regular wallpaper and battery mode.
    fun columns(detail:Int)=when(detail){0->4;1->6;else->10}
    fun rows(detail:Int)=when(detail){0->6;1->9;else->14}

    class Rig(val id:String,val cols:Int,val rows:Int){
        private val count=(cols+1)*(rows+1)
        private val us=FloatArray(count)
        private val vs=FloatArray(count)
        private val ax=FloatArray(count)
        private val ay=FloatArray(count)
        private val s1=FloatArray(count)
        private val c1=FloatArray(count)
        private val s2=FloatArray(count)
        private val c2=FloatArray(count)
        private val speed=frequency(id)
        /** Also shared by the draw call, never allocated per frame. */
        val vertices=FloatArray(count*2)
        init {
            val amp=amplitude(id)
            for(i in 0 until count){
                val u=(i%(cols+1)).toFloat()/cols;val v=(i/(cols+1)).toFloat()/rows
                us[i]=u;vs[i]=v
                val weight=flex(id,u,v)
                // Taper at the texture edges: no stretched pixels outside the
                // placement envelope and no change to hard collision geometry.
                ax[i]=amp*weight*smooth(min(u,1f-u)/.12f)
                ay[i]=amp*.28f*weight*smooth(min(v,1f-v)/.12f)
                val p1=when(id){
                    "moss"->u*3.7f+v*4.5f
                    "anemone","premium_anemone"->u*5.1f+v*5.2f
                    else->u*2.8f+v*4.3f
                }
                val p2=u*8.1f-v*4.4f
                s1[i]=sin(p1);c1[i]=cos(p1);s2[i]=sin(p2);c2[i]=cos(p2)
            }
        }
        /** Coordinates local to the same original sprite rectangle. Four trig
         * calls per object, not per vertex. The two traveling waves bend
         * neighbouring leaves and branches differently without cutting seams. */
        fun write(radius:Float,seconds:Float,current:Float):FloatArray{
            val gain=.69f+.62f*current.coerceIn(0f,1f)
            val t=seconds*speed
            val sa=sin(t);val ca=cos(t)
            val sb=sin(t*1.37f+.86f);val cb=cos(t*1.37f+.86f)
            for(i in 0 until count){
                val wave1=sa*c1[i]+ca*s1[i]
                val wave2=sb*c2[i]+cb*s2[i]
                val rise=ca*c1[i]-sa*s1[i]
                val u=(us[i]+gain*ax[i]*(.72f*wave1+.28f*wave2)).coerceIn(0f,1f)
                val v=(vs[i]+gain*ay[i]*(.72f*rise+.28f*wave2)).coerceIn(0f,1f)
                vertices[2*i]=(2f*u-1f)*radius
                vertices[2*i+1]=(2f*v-1f)*radius
            }
            return vertices
        }
    }
}
