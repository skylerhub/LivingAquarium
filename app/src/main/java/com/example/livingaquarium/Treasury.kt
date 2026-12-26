package com.example.livingaquarium

import kotlin.math.*
import kotlin.random.Random

enum class Rarity(val label:String,val minutes:Int,val gold:Int,val tint:Int) {
    COMMON("Common",15,5,0xffb3c8ca.toInt()),
    UNCOMMON("Uncommon",12,8,0xff79e3a2.toInt()),
    RARE("Rare",10,12,0xff7fc9ff.toInt()),
    EPIC("Epic",8,20,0xffd3a4ff.toInt()),
    LEGENDARY("Legendary",5,35,0xffffd580.toInt());
    companion object {
        fun roll(n:Int=Random.nextInt(100))=when(n){in 0..59->COMMON;in 60..84->UNCOMMON;in 85..94->RARE;in 95..98->EPIC;else->LEGENDARY}
        fun from(n:Int)=values()[n.coerceIn(0,values().lastIndex)]
    }
}
data class Pet(val id:Long,val kind:Int,val rarity:Rarity,val born:Long,var active:Boolean,
               var hunger:Float=55f,var health:Float=100f,var happiness:Float=80f,var growth:Float=0f,
               var nextGold:Long=0L,var period:Long=0L,var nickname:String="")
data class GoldDrop(val fishId:Long,val made:Long,val expires:Long,val amount:Int,val slot:Int,val rarity:Rarity) {
    val key:String get()="$fishId:$made"
}
object Treasury {
    const val HOUR=3600000L
    const val MINUTE=60000L
    const val SLOTS=12
    fun lifetimeHours(chests:Int)=when{chests>=2->72;chests==1->48;else->24}
    fun limit(level:Int)=120+level.coerceIn(1,50)*12
    fun period(p:Pet):Long {
        val wellness=when{p.health<45||p.hunger>85->1.65f;p.health<75||p.hunger>65->1.25f;else->1f}
        return (p.rarity.minutes*MINUTE*wellness).toLong()
    }
    fun slot(id:Long,made:Long):Int = (((id*31L+made/MINUTE)%SLOTS+SLOTS)%SLOTS).toInt()
    fun firstDrop(now:Long,id:Long)=now+25000L+((id*731L)%20000L+20000L)%20000L
    fun refreshRate(p:Pet,now:Long){
        val old=p.period.coerceAtLeast(MINUTE)
        val fresh=period(p)
        // Adjust only the remaining future wait; never generate or delete a past reward.
        if(p.nextGold>now&&p.period>0L&&fresh!=p.period){
            val remaining=p.nextGold-now
            p.nextGold=now+(remaining.toDouble()*fresh/old).toLong().coerceAtLeast(3000L)
        }
        p.period=fresh
    }
    /** Candidate events are ordered globally, with a hard elapsed-time bound.
        No callbacks or writes occur here; a wallpaper instance can project the same ledger safely. */
    fun due(pets:List<Pet>,now:Long,windowHours:Int):List<GoldDrop>{
        val life=windowHours.coerceIn(24,72)*HOUR
        val events=ArrayList<GoldDrop>()
        for(p in pets){
            if(!p.active)continue
            val period=p.period.takeIf{it in MINUTE..(HOUR*2)} ?: period(p)
            var due=p.nextGold.takeIf{it>0} ?: firstDrop(now,p.id)
            val earliest=now-life
            if(due<=earliest)due+=((earliest-due)/period+1)*period
            while(due<=now){
                events.add(GoldDrop(p.id,due,due+life,p.rarity.gold,slot(p.id,due),p.rarity))
                due+=period
            }
            p.nextGold=due;p.period=period
        }
        return events.sortedWith(compareBy<GoldDrop>{it.made}.thenBy{it.fishId})
    }
}
