package com.example.livingaquarium

import kotlin.math.*

/** Species-specific swimming parameters. Speeds use tank-width units per second. */
object CreatureMotion {
    data class Profile(val turn:Float,val wander:Float,val cruise:Float,val pauseChance:Float,val pauseMin:Float,val pauseMax:Float,val period:Float,val schooling:Float=0f)
    private val profiles=listOf(
        Profile(3.7f,1.2f,.9f,.04f,.3f,.7f,2.0f,.85f), // tetra
        Profile(3.0f,1.7f,.87f,.11f,.5f,1.5f,2.2f,.38f), // guppy
        Profile(1.65f,1.3f,.65f,.47f,1.8f,4f,3.1f), // betta
        Profile(1.8f,1.25f,.72f,.24f,1f,2.5f,3.5f,.35f), // angel
        Profile(1.65f,1.1f,.71f,.22f,1.2f,3f,4f,.42f), // discus
        Profile(4.0f,1.8f,.9f,.2f,.6f,1.5f,1.7f), // clown
        Profile(2.9f,1.2f,.92f,.04f,.5f,1f,2.5f,.3f), // tang
        Profile(3.7f,1.8f,.68f,.34f,.9f,2.5f,2.5f), // shrimp
        Profile(1.65f,1.3f,.58f,.39f,1.7f,4f,3.2f), // seahorse
        Profile(1.6f,1.1f,.67f,.22f,1.2f,3f,4f,.42f), // golden discus
        Profile(1.4f,1.0f,.62f,.35f,1.5f,4.0f,4.5f), // lionfish
        Profile(1.6f,.95f,.88f,.08f,.5f,1.5f,4.2f,.25f), // koi
        Profile(.9f,.8f,.3f,.4f,1.5f,5.5f,6f), // starfish
        Profile(.85f,.65f,.7f,.06f,.5f,1f,4.6f) // jelly
    )
    fun profile(kind:Int)=profiles[kind.coerceIn(0,profiles.lastIndex)]
    fun thrust(kind:Int,phase:Float,clock:Float)=when(kind){
        0->.91f+.12f*sin(phase*.48f)
        1->.78f+.26f*sin(clock*1.4f+phase*.3f)
        5->.78f+.29f*sin(phase*.36f)
        7->.84f+.17f*sin(phase*1.8f)
        8->.88f+.09f*sin(phase*.9f)
        13->.45f+.65f*(.5f+.5f*cos(phase))
        else->.89f+.11f*sin(clock*.65f+phase)
    }
    fun phaseRate(kind:Int,speed:Float)=when(kind){
        0,6->4.4f+42f*speed
        1,5->3.8f+38f*speed
        2,3,4,9,10,11->2.5f+25f*speed
        7->5.0f+38f*speed
        8->3.8f+35f*speed
        12->.65f+15f*speed
        13->1.8f
        else->3.8f+32f*speed
    }
    fun floor(kind:Int,wallpaper:Boolean)=when(kind){
        12->if(wallpaper).815f else .915f
        7->if(wallpaper).79f else .89f
        else->if(wallpaper).75f else .84f
    }
}
