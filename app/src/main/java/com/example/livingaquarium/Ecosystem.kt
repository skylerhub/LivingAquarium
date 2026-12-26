package com.example.livingaquarium

import kotlin.math.*

/** Fictional game illnesses. Treatments are game items, not real aquarium medical advice. */
enum class Illness(val label:String,val medicine:String,val symptom:String) {
    WHITE_SPOT("White Spot","med_parasite","White specks and hesitant swimming"),
    FIN_ROT("Fin Rot","med_fin","Weak, uneven fin movements"),
    GILL_STRESS("Gill Stress","med_gill","Weak swimming near the surface"),
    INFECTION("Infection","med_recovery","Faded colors and sluggish motion"),
    DIGESTIVE("Digestive Disorder","med_digestive","Reduced appetite and activity");
    companion object { fun parse(value:String)=values().firstOrNull{it.name==value} }
}

object Ecosystem {
    const val STEP=15L*60000L
    const val MAX_ELAPSED=168L*3600000L
    const val COURSE_HOURS=.05f
    const val COURSE_MS=180000L
    fun remaining(p:Pet):String{
        val seconds=ceil(p.treatmentHours*3600f).toInt().coerceAtLeast(0)
        return "%02d:%02d".format(java.util.Locale.US,seconds/60,seconds%60)
    }
    fun waterStatus(q:Float)=when{q>=80f->"Excellent";q>=60f->"Fair";q>=30f->"Poor";else->"Critical"}
    fun healthStatus(p:Pet)=when{
        p.dead->"Deceased"
        p.health<20f->"Critical"
        p.illness!=null->if(p.treatmentHours>0f)"Under treatment" else "Sick"
        p.health<40f->"Sick"
        p.health<60f->"Weak"
        p.health<80f->"Stressed"
        else->"Healthy"
    }
    fun productionRate(p:Pet):Float {
        if(p.dead)return 0f
        val health=when{p.health>=80f->1f;p.health>=60f->.85f;p.health>=40f->.65f;p.health>=20f->.40f;else->.20f}
        val hunger=when{p.hunger>85f->.65f;p.hunger>65f->.85f;else->1f}
        val happiness=when{p.happiness<25f->.65f;p.happiness<50f->.85f;else->1f}
        val sick=if(p.illness!=null&&p.treatmentHours<=0f).40f else 1f
        return min(min(health,hunger),min(happiness,sick))
    }
    fun activity(p:Pet)=when{p.dead->0f;p.health<20f->.20f;p.illness!=null->.36f;p.health<40f->.48f;p.health<60f->.68f;p.health<80f->.86f;else->1f}
    fun murk(q:Float)=((80f-q)/80f).coerceIn(0f,1f)
    fun illnessFor(p:Pet,quality:Float):Illness {
        if(p.hunger>88f&&quality>=45f)return Illness.DIGESTIVE
        if(quality<30f)return when((p.id%3L).toInt()){0->Illness.GILL_STRESS;1->Illness.WHITE_SPOT;else->Illness.INFECTION}
        return when((p.id%5L).toInt()){0->Illness.WHITE_SPOT;1->Illness.FIN_ROT;2->Illness.GILL_STRESS;3->Illness.INFECTION;else->Illness.DIGESTIVE}
    }
    fun water(q:Float,fish:Int,filter:Boolean,pump:Boolean,hours:Float):Float {
        // Small aquariums deteriorate gradually. Equipment helps, but overcrowding still matters.
        val decay=if(filter)2f-fish*.12f else -(.28f+fish*.28f)
        return (q+hours*decay*(if(pump&&!filter).55f else 1f)).coerceIn(0f,100f)
    }
    /** Wall-time simulation: no random rolls per animation frame. Storage pauses
     * new illness/hunger; an already sick fish still requires treatment. */
    fun tick(p:Pet,quality:Float,hours:Float,now:Long){
        if(p.dead||hours<=0f||(!p.active&&p.illness==null))return
        val q=if(p.active)quality else 85f
        if(p.active)p.hunger=(p.hunger+hours*2f).coerceAtMost(100f)
        val poor=q<60f||p.hunger>85f
        p.happiness=(p.happiness+hours*(when{q<30f->-2.0f;q<60f->-1.0f;p.hunger>85f->-1.1f;p.active->.65f;else->.25f})).coerceIn(0f,100f)
        if(p.illness==null){
            val change=when{q<30f->-1.15f;q<60f->-.55f;p.hunger>90f->-.75f;p.hunger>75f->-.12f;else->.85f}
            p.health=(p.health+hours*change).coerceIn(0f,100f)
            if(p.health<=40f&&now>=p.immuneUntil){
                p.illness=illnessFor(p,q);p.sickSince=now;p.treatmentHours=0f;p.emergencyUsed=false
            }
        }else if(p.treatmentHours>0f){
            // A dose runs in wall time even in storage, hunger or dirty water.
            p.treatmentHours=(p.treatmentHours-hours).coerceAtLeast(0f)
            if(p.treatmentHours<=.0000003f){
                p.treatmentHours=0f;p.illness=null;p.sickSince=0L
                p.health=max(p.health,75f);p.emergencyUsed=false;p.immuneUntil=now+Treasury.HOUR
            }
        }else{
            // Typical untreated progression from 40 health takes about 26–47 hours.
            val loss=if(!p.active).85f else 1.0f+(if(q<30f).35f else if(q<60f).18f else 0f)+(if(p.hunger>90f).15f else 0f)
            p.health=(p.health-hours*loss).coerceAtLeast(0f)
        }
        if(p.health<=0f){p.health=0f;p.deadAt=now;p.nextGold=0L;p.treatmentHours=0f}
        else if(p.active&&!poor&&p.illness==null)p.growth=(p.growth+hours*.65f).coerceAtMost(100f)
    }
}
