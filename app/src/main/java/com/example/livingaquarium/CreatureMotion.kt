package com.example.livingaquarium

import kotlin.math.*

/** Species-specific swimming parameters. Speeds use tank-width units per second. */
object CreatureMotion {
    data class Profile(val turn:Float,val wander:Float,val cruise:Float,val pauseChance:Float,val pauseMin:Float,val pauseMax:Float,val period:Float,val schooling:Float=0f)
    private val profiles=listOf(
        Profile(3.7f,1.2f,.9f,.04f,.3f,.7f,2.0f,.85f), // tetra
        Profile(3.0f,1.7f,.87f,.11f,.5f,1.5f,2.2f,.38f), // guppy
        Profile(1.65f,1.3f,.65f,.47f,1.8f,4f,3.1f), // betta
        Profile(1.8f,1.25f,.72f,.24f,1f,2.5f,3.5f,.15f), // angel
        Profile(1.95f,1.15f,.71f,.24f,.8f,2.6f,3.8f), // pearl gourami
        Profile(4.0f,1.8f,.9f,.2f,.6f,1.5f,1.7f), // clown
        Profile(2.9f,1.2f,.92f,.04f,.5f,1f,2.5f,.3f), // tang
        Profile(3.7f,1.8f,.68f,.34f,.9f,2.5f,2.5f), // shrimp
        Profile(1.65f,1.3f,.58f,.39f,1.7f,4f,3.2f), // seahorse
        Profile(1.6f,1.1f,.67f,.22f,1.2f,3f,4f,.12f), // golden discus
        Profile(1.4f,1.0f,.62f,.35f,1.5f,4.0f,4.5f), // lionfish
        Profile(1.6f,.95f,.88f,.08f,.5f,1.5f,4.2f,.25f), // koi
        Profile(2.1f,1.15f,.72f,.30f,1.2f,3.2f,3.4f), // mandarin dragonet
        Profile(.85f,.65f,.7f,.06f,.5f,1f,4.6f), // jelly
        Profile(1.6f,.95f,.88f,.08f,.5f,1.5f,4.2f,.25f), // butterfly koi
        Profile(2.2f,1.15f,.80f,.12f,.8f,2.2f,3.2f,.15f) // emperor
    )
    fun profile(kind:Int)=profiles[kind.coerceIn(0,profiles.lastIndex)]
    // A render-only scale; original growth values, earnings and IDs are untouched.
    private val visualScales=floatArrayOf(1f,.95f,.80f,.85f,.90f,.90f,.90f,1f,.90f,.75f,.75f,.80f,1f,.75f,.80f,.90f)
    fun visualSize(kind:Int,growth:Float=0f)=Catalog.fish[kind].size*visualScales[kind]*(1.08f+growth*.002f)
    data class Zone(val low:Float,val high:Float)
    // Heights as fractions of the available water column, not fixed tracks.
    private val zones=listOf(
        Zone(.18f,.65f),Zone(.14f,.69f),Zone(.31f,.84f),Zone(.28f,.78f),
        Zone(.13f,.63f),Zone(.20f,.78f),Zone(.22f,.73f),Zone(.81f,1f),
        Zone(.48f,.91f),Zone(.32f,.80f),Zone(.48f,.94f),Zone(.18f,.76f),
        Zone(.83f,1f),Zone(.12f,.86f),Zone(.18f,.76f),Zone(.22f,.73f)
    )
    fun zone(kind:Int)=zones[kind.coerceIn(0,zones.lastIndex)]
    fun bottom(kind:Int)=kind==7||kind==12
    // Golden-ratio distributed start lanes prevent a large collection spawning in a pile.
    fun spread(id:Long,offset:Double=0.0):Float{
        val v=id.toDouble()*.61803398875+offset
        return (v-kotlin.math.floor(v)).toFloat()
    }
    fun thrust(kind:Int,phase:Float,clock:Float)=when(kind){
        0->.91f+.12f*sin(phase*.48f)
        1->.78f+.26f*sin(clock*1.4f+phase*.3f)
        5->.78f+.29f*sin(phase*.36f)
        4->.92f+.08f*sin(phase*.55f)
        12->.82f+.18f*sin(phase*.72f)
        7->.84f+.17f*sin(phase*1.8f)
        8->.88f+.09f*sin(phase*.9f)
        13->.45f+.65f*(.5f+.5f*cos(phase))
        else->.89f+.11f*sin(clock*.65f+phase)
    }
    fun phaseRate(kind:Int,speed:Float)=when(kind){
        0,6->4.4f+42f*speed
        1,5->3.8f+38f*speed
        2,3,9,10,11,14,15->2.5f+25f*speed
        4->3.6f+27f*speed
        7->5.0f+38f*speed
        8->3.8f+35f*speed
        12->5.2f+31f*speed
        13->1.8f
        else->3.8f+32f*speed
    }
    fun floor(kind:Int,wallpaper:Boolean)=when(kind){
        12->if(wallpaper).79f else .89f
        7->if(wallpaper).79f else .89f
        else->if(wallpaper).75f else .84f
    }
}
