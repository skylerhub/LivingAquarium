package com.example.livingaquarium

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import kotlin.math.*

data class TreatmentRow(val illness:Illness,val needed:Int,val stock:Int,val ids:List<Long>)
data class TreatmentPlan(val rows:List<TreatmentRow>){
    val ids get()=rows.flatMap{it.ids}
    val missing get()=rows.sumOf{it.needed-it.ids.size}
}

/** Debug-only profile selector. Release builds always use the original player save. */
object Profiles {
    fun active(context:Context)=BuildConfig.DEBUG&&context.getSharedPreferences("aquarium_profile",Context.MODE_PRIVATE).getBoolean("master",false)
    fun select(context:Context,master:Boolean){context.getSharedPreferences("aquarium_profile",Context.MODE_PRIVATE).edit().putBoolean("master",BuildConfig.DEBUG&&master).apply()}
}
class GameState(context:Context,private val readOnly:Boolean=false,requestedMaster:Boolean=Profiles.active(context)) {
    val master=BuildConfig.DEBUG&&requestedMaster
    private val prefs=context.getSharedPreferences(if(master)"aquarium_master" else "aquarium",Context.MODE_PRIVATE)
    var level=1;private set
    var xp=0;private set
    var coins=150;private set
    var feeds=30;private set
    var premium=0;private set
    var quality=100f;private set
    val hunger:Float get()=activePets().map{it.hunger}.average().let{if(it.isNaN())0f else it.toFloat()}
    var premiumSelected=false;var fps=60;var lampOn=false;var autoOn=true;var collectorOn=false;var pumpOn=true
    val pets=mutableListOf<Pet>()
    val inventory=mutableMapOf<String,Int>()
    val placements=mutableListOf<Placement>()
    val gear=mutableSetOf<String>()
    val gearPositions=mutableMapOf<String,Placement>()
    val seen=mutableSetOf<String>()
    val seenRarities=mutableSetOf<String>()
    val discovered=mutableSetOf<String>()
    var tutorialStep=-1;private set
    var tutorialReward=false;private set
    var plantMotion=true
    var rarityEffects=true
    var lightEffects=true
    var bubbles=true
    var wallpaperFps=30
    // Per-profile display preferences. Hiding a device never changes its installed status or benefits.
    val hiddenWallpaperGear=mutableSetOf<String>()
    fun gearVisibleOnWallpaper(id:String)=id !in hiddenWallpaperGear
    fun setWallpaperGearVisible(id:String,visible:Boolean){
        if(Catalog.get(id)?.group!="Gear")return
        if(visible)hiddenWallpaperGear.remove(id) else hiddenWallpaperGear.add(id)
        save()
    }
    fun setAllWallpaperGearVisible(visible:Boolean){
        hiddenWallpaperGear.clear()
        if(!visible)hiddenWallpaperGear.addAll(Catalog.other.filter{it.group=="Gear"}.map{it.id})
        save()
    }
    // The v2.3 testing entitlement is deliberately restricted to the isolated
    // Master profile. Normal saves cannot unlock purchases or ad rewards.
    private var masterSupporter=false
    private var testReceipt=false
    private var starterGranted=false
    val supporter:Boolean get()=master&&masterSupporter
    val hasTestReceipt:Boolean get()=master&&testReceipt
    val bonusGranted:Boolean get()=master&&starterGranted
    var aquariumName=""
    var lightingPalette=0
    var ambientMode=0
    var premiumLanternOn=true
    private var rewardedDay=""
    private var rewardedCount=0
    // Visible receipt totals let the tester verify credit even with unlimited
    // Master gold and food. These counters are never read in normal mode.
    var testGiftGold=0;private set
    var testGiftFood=0;private set
    var testGiftPremium=0;private set
    fun allowed(id:String)=!Catalog.isPremium(id)||supporter
    fun freeDiscovered()=discovered.count{it.substringBefore(":").toIntOrNull()?.let{k->k in 0 until Catalog.FREE_SPECIES}==true}
    fun rewardRemaining()=if(rewardedDay==today())(3-rewardedCount).coerceAtLeast(0) else 3
    fun testSupporterPurchase(restore:Boolean=false):String{
        if(!master||readOnly)return "Test feature only"
        if(restore&&!testReceipt)return "No test purchase to restore"
        if(masterSupporter)return "Supporter Pack already active"
        testReceipt=true;masterSupporter=true
        val first=!starterGranted
        if(first){
            starterGranted=true
            testGiftGold+=Economy.SUPPORTER_TEST_GOLD
            coins=(coins+Economy.SUPPORTER_TEST_GOLD).coerceAtMost(100000000)
            ownedBackgrounds.addAll(Catalog.supporterBackgrounds)
            for(id in Catalog.supporterDecor)inventory[id]=max(1,count(id))
        }
        save()
        return if(first)"Test pack unlocked · ${Economy.SUPPORTER_TEST_GOLD} gold bonus recorded" else "Test purchase restored · no duplicate bonus"
    }
    fun testForgetAccess():String{
        if(!master||readOnly||!testReceipt)return "No test receipt"
        // Simulate loss of local access, without deleting owned fish or decorations.
        masterSupporter=false
        for(p in pets)if(Catalog.isPremium(p.kind.toString())&&p.active){p.active=false;p.nextGold=0L}
        for(i in placements.indices.reversed())if(Catalog.isPremium(placements[i].id)){val id=placements.removeAt(i).id;change(id,1)}
        if(Catalog.isPremium(backgroundId))backgroundId=Catalog.DEFAULT_BACKGROUND
        aquariumName="";lightingPalette=0;ambientMode=0;save()
        return "Local test access cleared · restore your test receipt"
    }
    fun testReward(kind:Int,completed:Boolean):String{
        if(!master||readOnly)return "Rewarded ads are not enabled in this build"
        if(!completed)return "Ad skipped · no reward"
        if(kind !in 0..2)return "Unknown reward"
        val day=today()
        if(rewardedDay!=day){rewardedDay=day;rewardedCount=0}
        if(rewardedCount>=3)return "Daily reward limit reached"
        rewardedCount++
        val reward=when(kind){
            0->{testGiftGold+=Economy.AD_TEST_GOLD;coins=(coins+Economy.AD_TEST_GOLD).coerceAtMost(100000000);"${Economy.AD_TEST_GOLD} gold"}
            1->{testGiftPremium+=Economy.AD_TEST_FOOD;premium=(premium+Economy.AD_TEST_FOOD).coerceAtMost(1000000);"${Economy.AD_TEST_FOOD} premium food"}
            else->{testGiftGold+=Economy.AD_TEST_COMBO_GOLD;testGiftFood+=Economy.AD_TEST_FOOD;coins=(coins+Economy.AD_TEST_COMBO_GOLD).coerceAtMost(100000000);feeds=(feeds+Economy.AD_TEST_FOOD).coerceAtMost(1000000);"${Economy.AD_TEST_COMBO_GOLD} gold + ${Economy.AD_TEST_FOOD} food"}
        }
        save();return "Test reward: +$reward · ${3-rewardedCount} left today"
    }
    var rewardAnimations=true
    var rewardSounds=true
    var rewardHaptics=false
    var skipPurchaseAnimation=false
    var musicVolume=40
    var effectsVolume=70
    fun variantKey(kind:Int,rarity:Rarity)="$kind:${rarity.ordinal}"
    fun hasVariant(kind:Int,rarity:Rarity)=variantKey(kind,rarity) in discovered
    fun discoveredCount(kind:Int)=Rarity.values().count{hasVariant(kind,it)}
    fun petName(p:Pet)=p.nickname.ifBlank{Catalog.fish[p.kind].name}
    fun rename(id:Long,name:String):Boolean{val p=pet(id) ?: return false;p.nickname=name.trim().replace(Regex("[\r\n\t]+")," ").take(24);save();return true}
    fun startTutorial(){if(!master){tutorialStep=0;save()}}
    fun skipTutorial(){tutorialStep=10;save()}
    fun nextTutorial():String?{
        if(master||tutorialStep !in 0..9)return null
        tutorialStep++
        val completed=tutorialStep==10&&!tutorialReward
        if(completed){tutorialReward=true;coins+=100;feeds+=10}
        save();return if(completed)"Tutorial complete! +100 gold and +10 food" else if(tutorialStep==10)"Tutorial complete!" else null
    }
    val claimed=mutableSetOf<String>()
    private val earnedAwards=mutableSetOf<String>()
    val drops=mutableListOf<GoldDrop>()
    val ownedBackgrounds=mutableSetOf(Catalog.DEFAULT_BACKGROUND)
    var backgroundId=Catalog.DEFAULT_BACKGROUND;private set
    var eaten=0;private set
    var purchases=0;private set
    var placed=0;private set
    var cleaned=0;private set
    var collected=0;private set
    var lastDaily=""
    private var lastSeenUnlockLevel=1
    var message:String?=null;private set
    private var nextId=1L
    private var simulatedAt=System.currentTimeMillis()
    private var currentJson=""
    init { reload(true) }

    fun activePets()=pets.filter{it.active&&!it.dead}
    fun displayPets()=pets.filter{it.active}
    fun livingPets()=pets.filter{!it.dead}
    fun sickPets()=pets.filter{!it.dead&&it.illness!=null}
    fun deceasedPets()=pets.filter{it.dead}.sortedByDescending{it.deadAt}
    fun needsCare()=pets.filter{!it.dead&&(it.active||it.illness!=null)&&(it.health<60f||it.illness!=null)}
    fun canEmergencyTreat(p:Pet)=!p.dead&&p.illness!=null&&p.treatmentHours<=0f&&!p.emergencyUsed&&count(p.illness!!.medicine)==0&&coins<(Catalog.get(p.illness!!.medicine)?.price ?: 0)
    fun treat(id:Long,emergency:Boolean=false):String{
        advance();val p=pet(id) ?: return "Fish not found"
        if(p.dead)return "This fish has passed away"
        val illness=p.illness ?: return "No illness to treat"
        if(p.treatmentHours>0f)return "Treatment already in progress"
        run{
            if(count(illness.medicine)>0)change(illness.medicine,-1)
            else if(!master&&emergency&&canEmergencyTreat(p))p.emergencyUsed=true
            else return "Obtain ${Catalog.get(illness.medicine)?.name ?: "medicine"} in the Shop"
        }
        p.treatmentHours=Ecosystem.COURSE_HOURS
        Treasury.refreshRate(p,System.currentTimeMillis());save();return "Treatment started · 3 minutes"
    }
    fun treatmentPlan():TreatmentPlan=TreatmentPlan(Illness.values().mapNotNull{illness->
        val waiting=sickPets().filter{it.illness==illness&&it.treatmentHours<=0f}.sortedWith(compareBy<Pet>{it.health}.thenBy{it.id})
        if(waiting.isEmpty())null else TreatmentRow(illness,waiting.size,count(illness.medicine),waiting.take(count(illness.medicine)).map{it.id})
    })
    fun treatAll(approved:Set<Long>):String{
        advance();var started=0
        for(p in sickPets().filter{it.id in approved&&it.treatmentHours<=0f}.sortedWith(compareBy<Pet>{it.health}.thenBy{it.id})){
            val med=p.illness?.medicine ?: continue
            if(count(med)<=0)continue
            change(med,-1);p.treatmentHours=Ecosystem.COURSE_HOURS
            Treasury.refreshRate(p,System.currentTimeMillis());started++
        }
        val waiting=sickPets().count{it.treatmentHours<=0f};save()
        return "$started fish receiving treatment · $waiting still need medicine"
    }
    fun unseenUnlocks()=if(master)emptyList() else Catalog.all.filter{allowed(it.id)&&it.level>lastSeenUnlockLevel&&it.level<=level}
    fun acknowledgeUnlocks(){lastSeenUnlockLevel=level;save()}
    fun removeDeceased(id:Long):String{
        val p=pet(id) ?: return "Fish not found"
        if(!p.dead)return "This fish is alive"
        p.active=false;save();return "Fish removed · discovery kept in Collection Book"
    }
    fun storedPets(kind:Int?=null)=pets.filter{!it.dead&&!it.active&&(kind==null||it.kind==kind)}
    fun pet(id:Long)=pets.firstOrNull{it.id==id}
    fun goldHours()=Treasury.lifetimeHours(placements.count{it.id=="chest"})
    fun goldLimit()=Treasury.limit(level,placements.count{it.id=="chest"})
    fun pendingGold()=drops.sumOf{it.amount}
    fun slotGold(slot:Int)=drops.filter{it.slot==slot}.sumOf{it.amount}
    private fun safeFloat(d:Double,default:Float)=d.toFloat().let{if(it.isFinite())it.coerceIn(0f,100f) else default}
    private fun createPet(kind:Int,rarity:Rarity,active:Boolean,now:Long=System.currentTimeMillis(),oldHunger:Float=55f):Pet{
        // Retain the latest memorials without allowing old records to fill living capacity.
        if(pets.size>=700){val oldest=pets.filter{it.dead&&!it.active}.minByOrNull{it.deadAt};if(oldest!=null)pets.remove(oldest)}
        val id=nextId++;val p=Pet(id,kind,rarity,now,active,oldHunger)
        p.period=Treasury.period(p);p.nextGold=if(active)Treasury.firstDrop(now,id) else 0
        pets.add(p);seen.add(kind.toString());seenRarities.add(rarity.name);discovered.add(variantKey(kind,rarity));return p
    }
    private fun strings(o:JSONObject,key:String,dest:MutableSet<String>){dest.clear();val a=o.optJSONArray(key) ?: JSONArray();for(i in 0 until min(a.length(),150))dest.add(a.optString(i))}
    fun reload(force:Boolean=false):Boolean{
        val latest=prefs.getString("state13","") ?: ""
        val legacy=prefs.getString("state12","") ?: ""
        val marker=if(latest.isNotEmpty())latest else "legacy:$legacy"
        if(!force&&marker==currentJson)return false
        if(latest.isNotEmpty())try{fromJson(JSONObject(latest));currentJson=latest;return true}catch(_:Exception){}
        if(!force&&legacy.isEmpty())return false
        if(master){seedMaster();if(!readOnly)save();return true}
        val now=System.currentTimeMillis()
        if(legacy.isNotEmpty())try{fromJson(JSONObject(legacy));currentJson=marker;if(!readOnly)save();return true}catch(_:Exception){}
        level=(prefs.getInt("xp",0)/100+1).coerceIn(1,50);xp=if(level==50)0 else prefs.getInt("xp",0)%100
        coins=prefs.getInt("coins",150).coerceAtLeast(0);feeds=prefs.getInt("feeds",30).coerceAtLeast(0);quality=prefs.getFloat("quality",100f).coerceIn(0f,100f)
        val r=prefs.getString("roster","0,0,0") ?: "0,0,0";pets.clear();nextId=1
        r.split(',').mapNotNull{it.toIntOrNull()}.filter{it in Catalog.fish.indices}.take(30).forEach{createPet(it,Rarity.COMMON,true,now)}
        if(prefs.getBoolean("filter",false))gear.add("filter")
        ensureGearPositions()
        val old=prefs.getInt("decor",0);if(old in 1..2)placements.add(Placement(if(old==1)"wood" else "cave",prefs.getFloat("decorX",.5f),prefs.getFloat("decorY",.83f)))
        ownedBackgrounds.clear();ownedBackgrounds.add(Catalog.DEFAULT_BACKGROUND);backgroundId=Catalog.DEFAULT_BACKGROUND
        simulatedAt=now;currentJson=marker;if(!readOnly)save();return true
    }
    fun toJson():JSONObject{
        val o=JSONObject().put("schema",29).put("masterProfile",master).put("level",level).put("xp",xp).put("coins",coins).put("feeds",feeds).put("premium",premium).put("quality",quality.toDouble())
            .put("premiumSelected",premiumSelected).put("fps",fps).put("lampOn",lampOn).put("autoOn",autoOn).put("collectorOn",collectorOn).put("pumpOn",pumpOn).put("lastSeenUnlockLevel",lastSeenUnlockLevel)
            .put("nextId",nextId).put("simulatedAt",simulatedAt).put("inventory",JSONObject(inventory as Map<*,*>))
            .put("backgroundId",backgroundId).put("backgrounds",JSONArray(ownedBackgrounds.toList()))
            .put("discovered",JSONArray(discovered.toList())).put("tutorialStep",tutorialStep).put("tutorialReward",tutorialReward)
            .put("plantMotion",plantMotion).put("rarityEffects",rarityEffects).put("lightEffects",lightEffects).put("bubbles",bubbles).put("wallpaperFps",wallpaperFps)
            .put("hiddenWallpaperGear",JSONArray(hiddenWallpaperGear.toList())).put("musicVolume",musicVolume).put("effectsVolume",effectsVolume)
            .put("rewardAnimations",rewardAnimations).put("rewardSounds",rewardSounds).put("rewardHaptics",rewardHaptics).put("skipPurchaseAnimation",skipPurchaseAnimation)
            .put("masterSupporter",masterSupporter&&master).put("testReceipt",testReceipt&&master).put("starterGranted",starterGranted&&master)
            .put("aquariumName",aquariumName).put("lightingPalette",lightingPalette).put("ambientMode",ambientMode).put("premiumLanternOn",premiumLanternOn)
            .put("rewardedDay",rewardedDay).put("rewardedCount",rewardedCount)
            .put("testGiftGold",testGiftGold).put("testGiftFood",testGiftFood).put("testGiftPremium",testGiftPremium)
        val a=JSONArray();for(p in pets)a.put(JSONObject().put("id",p.id).put("kind",p.kind).put("rarity",p.rarity.ordinal).put("born",p.born).put("active",p.active).put("hunger",p.hunger.toDouble()).put("health",p.health.toDouble()).put("happy",p.happiness.toDouble()).put("growth",p.growth.toDouble()).put("nextGold",p.nextGold).put("period",p.period).put("nickname",p.nickname).put("illness",p.illness?.name ?: "").put("sickSince",p.sickSince).put("treatmentHours",p.treatmentHours.toDouble()).put("emergencyUsed",p.emergencyUsed).put("deadAt",p.deadAt).put("immuneUntil",p.immuneUntil))
        val b=JSONArray();for(d in drops)b.put(JSONObject().put("fish",d.fishId).put("made",d.made).put("expires",d.expires).put("amount",d.amount).put("slot",d.slot).put("rarity",d.rarity.ordinal))
        val c=JSONArray();placements.forEach{c.put(JSONObject().put("id",it.id).put("x",it.x.toDouble()).put("y",it.y.toDouble()).put("lit",it.lit))}
        val equipment=JSONArray();gearPositions.values.forEach{equipment.put(JSONObject().put("id",it.id).put("x",it.x.toDouble()).put("y",it.y.toDouble()))}
        o.put("gearPositions",equipment)
        o.put("pets",a).put("drops",b).put("placements",c).put("gear",JSONArray(gear.toList())).put("seen",JSONArray(seen.toList())).put("rarities",JSONArray(seenRarities.toList())).put("claimed",JSONArray(claimed.toList())).put("earnedAwards",JSONArray(earnedAwards.toList()))
        o.put("eaten",eaten).put("purchases",purchases).put("placed",placed).put("cleaned",cleaned).put("collected",collected).put("lastDaily",lastDaily)
        return o
    }
    private fun fromJson(o:JSONObject){
        val now=System.currentTimeMillis()
        level=o.optInt("level",1).coerceIn(1,50);xp=o.optInt("xp").coerceIn(0,Catalog.threshold(level)-1)
        coins=o.optInt("coins",150).coerceIn(0,100000000);feeds=o.optInt("feeds",30).coerceIn(0,1000000);premium=o.optInt("premium").coerceIn(0,1000000)
        quality=safeFloat(o.optDouble("quality",100.0),100f)
        premiumSelected=o.optBoolean("premiumSelected");fps=if(o.optInt("fps",60)==30)30 else 60;lampOn=o.optBoolean("lampOn");autoOn=o.optBoolean("autoOn",true);collectorOn=o.optBoolean("collectorOn");pumpOn=o.optBoolean("pumpOn",true);lastSeenUnlockLevel=o.optInt("lastSeenUnlockLevel",level).coerceIn(1,level)
        tutorialStep=o.optInt("tutorialStep",-1).coerceIn(-1,10);tutorialReward=o.optBoolean("tutorialReward")
        plantMotion=o.optBoolean("plantMotion",true);rarityEffects=o.optBoolean("rarityEffects",true);lightEffects=o.optBoolean("lightEffects",true);bubbles=o.optBoolean("bubbles",true);wallpaperFps=o.optInt("wallpaperFps",30).takeIf{it in listOf(20,30,60)} ?: 30
        masterSupporter=master&&o.optBoolean("masterSupporter");testReceipt=master&&o.optBoolean("testReceipt");starterGranted=master&&o.optBoolean("starterGranted")
        aquariumName=if(supporter)o.optString("aquariumName").take(24) else ""
        lightingPalette=if(supporter)o.optInt("lightingPalette").coerceIn(0,3) else 0
        ambientMode=if(supporter)o.optInt("ambientMode").coerceIn(0,1) else 0
        premiumLanternOn=o.optBoolean("premiumLanternOn",true)
        rewardedDay=if(master)o.optString("rewardedDay") else "";rewardedCount=if(master)o.optInt("rewardedCount").coerceIn(0,3) else 0
        testGiftGold=if(master)o.optInt("testGiftGold").coerceIn(0,100000000) else 0;testGiftFood=if(master)o.optInt("testGiftFood").coerceIn(0,1000000) else 0;testGiftPremium=if(master)o.optInt("testGiftPremium").coerceIn(0,1000000) else 0
        rewardAnimations=o.optBoolean("rewardAnimations",true);rewardSounds=o.optBoolean("rewardSounds",true);rewardHaptics=o.optBoolean("rewardHaptics",false);skipPurchaseAnimation=o.optBoolean("skipPurchaseAnimation",false)
        musicVolume=o.optInt("musicVolume",40).coerceIn(0,100);effectsVolume=o.optInt("effectsVolume",70).coerceIn(0,100)
        strings(o,"hiddenWallpaperGear",hiddenWallpaperGear);hiddenWallpaperGear.retainAll(Catalog.other.filter{it.group=="Gear"}.map{it.id}.toSet())
        strings(o,"discovered",discovered);discovered.retainAll(Catalog.fish.indices.flatMap{k->Rarity.values().map{variantKey(k,it)}}.toSet())
        strings(o,"gear",gear);gear.retainAll(Catalog.other.filter{it.group=="Gear"}.map{it.id}.toSet());gearPositions.clear();strings(o,"seen",seen);strings(o,"rarities",seenRarities);strings(o,"claimed",claimed);strings(o,"earnedAwards",earnedAwards);earnedAwards.addAll(claimed)
        strings(o,"backgrounds",ownedBackgrounds);ownedBackgrounds.retainAll(Catalog.backgrounds.map{it.id}.toSet());ownedBackgrounds.add(Catalog.DEFAULT_BACKGROUND)
        backgroundId=o.optString("backgroundId",Catalog.DEFAULT_BACKGROUND).takeIf{it in ownedBackgrounds&&allowed(it)} ?: Catalog.DEFAULT_BACKGROUND
        pets.clear();inventory.clear();placements.clear();drops.clear();nextId=1
        val inv=o.optJSONObject("inventory") ?: JSONObject()
        val a=o.optJSONArray("pets")
        if(a!=null){
            for(i in 0 until min(a.length(),1000)){
                val j=a.optJSONObject(i) ?: continue;val id=j.optLong("id",-1);val k=j.optInt("kind",-1)
                if(id<1||id>1000000000L||k !in Catalog.fish.indices||pet(id)!=null)continue
                val active=allowed(k.toString())&&j.optBoolean("active")&&(if(j.optLong("deadAt",0L)>0L)displayPets().size<60 else activePets().size<30)
                val p=Pet(id,k,Rarity.from(j.optInt("rarity")),j.optLong("born",now).coerceIn(0L,now),active,safeFloat(j.optDouble("hunger",55.0),55f),safeFloat(j.optDouble("health",100.0),100f),safeFloat(j.optDouble("happy",80.0),80f),safeFloat(j.optDouble("growth",0.0),0f),j.optLong("nextGold",0L),j.optLong("period",0L),j.optString("nickname").take(24),
                    Illness.parse(j.optString("illness")),j.optLong("sickSince",0L).coerceIn(0L,now),
                    safeFloat(j.optDouble("treatmentHours",0.0),0f).coerceAtMost(Ecosystem.COURSE_HOURS),j.optBoolean("emergencyUsed"),j.optLong("deadAt",0L).coerceIn(0L,now),j.optLong("immuneUntil",0L).coerceIn(0L,now+Treasury.HOUR))
                if(p.dead){p.health=0f;p.nextGold=0L;p.treatmentHours=0f}
                else if(o.optInt("schema",0)>=22&&p.health<=0f){p.deadAt=now;p.nextGold=0L}
                else if(o.optInt("schema",0)<22){p.health=p.health.coerceAtLeast(40f);p.illness=null;p.treatmentHours=0f;p.sickSince=0L}
                if(p.period !in Treasury.MINUTE..(2*Treasury.HOUR))p.period=Treasury.period(p)
                if(active&&!p.dead&&(p.nextGold<=0||p.nextGold>now+2*Treasury.HOUR))p.nextGold=Treasury.firstDrop(now,id)
                pets.add(p);seen.add(k.toString());seenRarities.add(p.rarity.name);discovered.add(variantKey(k,p.rarity));nextId=max(nextId,id+1)
            }
            nextId=max(nextId,o.optLong("nextId",nextId).coerceIn(1L,1000000001L))
            val g=o.optJSONArray("drops") ?: JSONArray();val keys=mutableSetOf<String>()
            for(i in 0 until min(g.length(),Treasury.limit(50,2))){
                val j=g.optJSONObject(i) ?: continue
                val made=j.optLong("made");val expires=j.optLong("expires")
                val d=GoldDrop(j.optLong("fish"),made,expires,j.optInt("amount").coerceIn(1,Treasury.MAX_DROP),j.optInt("slot").coerceIn(0,Treasury.SLOTS-1),Rarity.from(j.optInt("rarity")))
                if(made in 1..now&&expires>o.optLong("simulatedAt",now)&&expires<=made+72*Treasury.HOUR&&keys.add(d.key))drops.add(d)
            }
            simulatedAt=o.optLong("simulatedAt",now).coerceIn(0L,now)
        } else {
            // v1.2: assign a unique identity to every existing fish, including stored fish.
            val oldHunger=safeFloat(o.optDouble("hunger",65.0),65f)
            val r=o.optJSONArray("roster") ?: JSONArray()
            for(i in 0 until min(r.length(),30)){val k=r.optInt(i,-1);if(k in Catalog.fish.indices)createPet(k,Rarity.COMMON,true,now,oldHunger)}
            for(k in inv.keys()){val kind=k.toIntOrNull();if(kind!=null&&kind in Catalog.fish.indices){repeat(min(inv.optInt(k).coerceIn(0,500),500-pets.size)){createPet(kind,Rarity.COMMON,false,now,oldHunger)}}}
            simulatedAt=now
        }
        for(k in inv.keys())if(Catalog.get(k)?.group!="Fish"&&Catalog.get(k)!=null)inventory[k]=inv.optInt(k).coerceIn(0,999)
        val p=o.optJSONArray("placements") ?: JSONArray();for(i in 0 until min(p.length(),12)){val j=p.optJSONObject(i) ?: continue;val id=j.optString("id");if(Catalog.get(id)?.group=="Decor"){if(allowed(id))placements.add(readPlacement(j,id,false)) else change(id,1)}}
        // Give existing private test profiles immediate access to newly introduced decorations.
        if(master){for(id in listOf("tunnel","hammock")+SideDecor.ids+Illness.values().map{it.medicine})if(!inventory.containsKey(id))inventory[id]=999}
        val equipment=o.optJSONArray("gearPositions") ?: JSONArray()
        for(i in 0 until min(equipment.length(),10)){val j=equipment.optJSONObject(i) ?: continue;val id=j.optString("id");if(id in gear)gearPositions[id]=readPlacement(j,id,true)}
        ensureGearPositions()

        eaten=o.optInt("eaten").coerceAtLeast(0);purchases=o.optInt("purchases").coerceAtLeast(0);placed=o.optInt("placed").coerceAtLeast(0);cleaned=o.optInt("cleaned").coerceAtLeast(0);collected=o.optInt("collected").coerceAtLeast(0);lastDaily=o.optString("lastDaily")
        if(o.optInt("schema",0)<22){
            // One-time migration: bank prior eligible drops with the old payout;
            // mortality starts now, never retroactively on pre-v2.2 inactivity.
            applyEvents(Treasury.due(pets,now,goldHours(),legacy=true),now)
            simulatedAt=now
            for(p in activePets())Treasury.refreshRate(p,now)
        }
        // Preserve banked gold and already-materialized drops. Rescale the next
        // future wait against the saved simulation clock, before new-rate catch-up.
        if(o.optInt("schema",0) in 22..27)for(p in activePets())Treasury.refreshRate(p,simulatedAt)
        refreshEarnedAwards()
    }
    fun save(){if(readOnly)return;refreshEarnedAwards();val j=toJson().toString();if(j!=currentJson){currentJson=j;prefs.edit().putString("state13",j).apply()}}
    fun import(text:String):Boolean{
        if(readOnly)return false
        return try{val o=JSONObject(text);if(o.optBoolean("masterProfile",false)!=master||!o.has("level")||(!o.has("pets")&&!o.has("roster"))||!o.has("inventory"))false else{fromJson(o);advance(System.currentTimeMillis());save();true}}catch(_:Exception){false}
    }

    /** Called on the game's main thread and on independent read-only wallpaper projections.
        Wall-clock elapsed time, not frames, drives production and expiry. */
    fun advance(now:Long=System.currentTimeMillis()):List<GoldDrop>{
        if(now<simulatedAt)return emptyList()
        if(!readOnly)refreshEarnedAwards()
        val hours=goldHours()
        val start=max(simulatedAt,now-Ecosystem.MAX_ELAPSED)
        var time=start
        val kept=ArrayList<GoldDrop>()
        // Bound long absences. Skip ancient schedules before the simulation window.
        if(start>simulatedAt)for(p in activePets()){
            if(p.nextGold<start)p.nextGold=start+Treasury.period(p)
        }
        val population=pets.filter{!it.dead&&(it.active||it.illness!=null)}
        if(time==now){kept.addAll(applyEvents(Treasury.due(pets,now,hours),now))}
        while(time<now){
            val nextCure=population.filter{!it.dead&&it.treatmentHours>0f}.minOfOrNull{ceil(it.treatmentHours*3600000.0).toLong().coerceAtLeast(1L)} ?: Ecosystem.STEP
            val end=min(now,time+min(Ecosystem.STEP,nextCure))
            val elapsed=(end-time).toFloat()/Treasury.HOUR
            // Produce on the previous living schedule, then advance health. At the
            // first zero-health step the schedule is stopped permanently.
            kept.addAll(applyEvents(Treasury.due(pets,end,hours),end))
            quality=Ecosystem.water(quality,population.count{it.active&&!it.dead},"filter" in gear,"pump" in gear&&pumpOn,elapsed)
            for(p in population){
                val wasDead=p.dead
                Ecosystem.tick(p,quality,elapsed,end)
                if(!wasDead&&p.dead){message="${petName(p)} passed away"}
                if(p.active&&!p.dead)Treasury.refreshRate(p,end)
            }
            time=end
        }
        simulatedAt=now
        if(!readOnly)refreshEarnedAwards()
        drops.removeAll{it.expires<=now}
        val surviving=drops.map{it.key}.toHashSet();return kept.filter{it.expires>now&&it.key in surviving}
    }
    private fun applyEvents(events:List<GoldDrop>,now:Long):List<GoldDrop>{
        val kept=ArrayList<GoldDrop>()
        if("collector" in gear&&collectorOn){
            val total=events.sumOf{it.amount.toLong()}
            coins=(coins.toLong()+total).coerceAtMost(100000000L).toInt()
            collected=(collected.toLong()+events.size).coerceAtMost(100000000L).toInt()
        } else for(d in events){
            drops.removeAll{it.expires<=d.made}
            if(drops.size<goldLimit()){drops.add(d);kept.add(d)}
        }
        drops.removeAll{it.expires<=now};return kept
    }
    fun collectSlot(slot:Int):String{
        advance();val found=drops.filter{it.slot==slot};if(found.isEmpty())return "No gold here yet"
        val amount=found.sumOf{it.amount};drops.removeAll{it.slot==slot};coins=(coins+amount).coerceAtMost(100000000);collected+=found.size;save();return "+$amount gold!"
    }
    fun collectDrop(key:String):String{
        advance();val d=drops.firstOrNull{it.key==key} ?: return "Gold already collected";drops.remove(d);coins=(coins+d.amount).coerceAtMost(100000000);collected++;save();return "+${d.amount} gold!"
    }
    fun collectAll():String{
        advance();if(drops.isEmpty())return "No gold to collect"
        val amount=pendingGold();collected+=drops.size;drops.clear();coins=(coins+amount).coerceAtMost(100000000);save();return "+$amount gold collected!"
    }
    fun count(id:String)=if(Catalog.get(id)?.group=="Fish")storedPets(id.toIntOrNull()).size else inventory[id] ?: 0
    fun active(id:String)=if(Catalog.get(id)?.group=="Fish")pets.count{it.active&&!it.dead&&it.kind.toString()==id} else placements.count{it.id==id}
    private fun change(id:String,n:Int){inventory[id]=(count(id)+n).coerceIn(0,999)}
    fun capacity()=max(if(master)30 else Catalog.capacity(level),activePets().size)
    fun fishPurchaseBlock(item:Item):String?=when{
        readOnly->"Open the game to buy fish"
        item.group!="Fish"||Catalog.get(item.id)!=item->"Invalid fish"
        !allowed(item.id)->"Supporter Pack required"
        level<item.level->"Unlocks at level ${item.level}"
        !master&&coins<item.price->"Not enough gold"
        livingPets().size>=500->"Collection full"
        else->null
    }
    fun purchaseFish(item:Item):Pet?{
        if(readOnly)return null
        advance()
        if(fishPurchaseBlock(item)!=null)return null
        if(!master)coins-=item.price
        val p=createPet(item.id.toInt(),Rarity.roll(),false);purchases++;save();return p
    }
    // Only sell a stored duplicate of the same species AND rarity; keep discoveries.
    fun canSellFish(id:Long):Boolean {
        val p=pet(id) ?: return false
        return !readOnly&&!p.dead&&!p.active&&allowed(p.kind.toString())&&livingPets().any{it.id!=id&&it.kind==p.kind&&it.rarity==p.rarity}
    }
    fun sellFish(id:Long):String{
        if(readOnly)return "Open the game to sell fish"
        advance()
        if(!canSellFish(id))return "Only stored duplicates can be sold"
        val p=pet(id) ?: return "Fish not found"
        val refund=Economy.resale(Catalog.fish[p.kind].price)
        pets.remove(p)
        if(!master)coins=(coins+refund).coerceAtMost(100000000)
        save();return if(master)"Duplicate sold · ${refund} gold test value" else "Duplicate sold · +${refund} gold"
    }
    fun buy(item:Item,aspect:Float=1.5f,wallAspect:Float=0f):String{
        if(readOnly)return "Open the game to shop"
        if(item.group=="Fish"){
            val p=purchaseFish(item) ?: return fishPurchaseBlock(item) ?: "Purchase unavailable"
            return "${p.rarity.label} ${item.name}! Stored as #${p.id}"
        }
        advance();if(!allowed(item.id))return "Supporter Pack required";if(item.id in Catalog.supporterDecor)return "Included in Supporter Pack · open Items";if(level<item.level)return "Unlocks at level ${item.level}";if(!master&&coins<item.price)return "Not enough coins";if(item.group=="Gear"&&item.id in gear)return "Already owned"
        if(item.group=="Backgrounds"&&item.id in ownedBackgrounds)return "Background already owned"
        val gearSpot=if(item.group=="Gear"){DecorGeometry.findGearSpot(defaultGear(item.id),placements+gearPositions.values,aspect,wallAspect) ?: return "No room for equipment · move a decoration first"}else null
        if(!master)coins-=item.price
        when(item.group){
            "Food"->if(item.id=="food")feeds+=20 else premium+=20
            "Gear"->{gear.add(item.id);gearPositions[item.id]=gearSpot!!;if(item.id=="lamp")lampOn=true}
            "Backgrounds"->{ownedBackgrounds.add(item.id);backgroundId=item.id}
            else->change(item.id,1)
        }
        save();return if(item.group=="Backgrounds")"${item.name} purchased and equipped" else "${item.name} added"
    }
    fun equipBackground(id:String):String{
        if(!allowed(id))return "Supporter Pack required"
        if(id !in ownedBackgrounds||Catalog.get(id)?.group!="Backgrounds")return "Purchase this background first"
        backgroundId=id;save();return "${Catalog.get(id)?.name} equipped"
    }
    fun deployFish(id:Long):String{
        advance();val p=pet(id) ?: return "Fish not found";if(p.dead)return "A deceased fish cannot be deployed";if(!allowed(p.kind.toString()))return "Supporter Pack required";if(p.active)return "Already in tank";if(activePets().size>=capacity())return "Tank capacity reached"
        val now=System.currentTimeMillis();p.active=true;p.period=Treasury.period(p);p.nextGold=if(p.nextGold==0L)Treasury.firstDrop(now,p.id) else max(now+p.period,p.nextGold);save();return "Fish #$id added to tank"
    }
    fun storeFish(id:Long):String{
        advance();val p=pet(id) ?: return "Fish not found";if(p.dead)return "Remove the deceased fish from the tank instead";if(!p.active)return "Already stored"
        p.active=false;p.nextGold=max(p.nextGold,System.currentTimeMillis()+p.period);save();return "Fish #$id returned to inventory"
    }
    private fun position(id:String,x:Float,y:Float,isGear:Boolean):Placement{
        val bound=if(isGear).075f else .13f
        val nx=if(x.isFinite())x.coerceIn(bound,1f-bound) else .5f
        val ny=if(y.isFinite())y.coerceIn(.09f,.93f) else .8f
        return Placement(id,if(SideDecor.isSide(id))SideDecor.anchor(nx) else nx,ny)
    }
    private fun readPlacement(j:JSONObject,id:String,isGear:Boolean)=position(id,j.optDouble("x",.5).toFloat(),j.optDouble("y",.8).toFloat(),isGear)
        .copy(lit=j.optBoolean("lit",if(id=="premium_lantern")premiumLanternOn else true))
    // A placed lantern has independent, persistent state; the original
    // global v2.3 switch is used only to migrate older saves.
    fun toggleLantern(index:Int):Boolean?{
        if(readOnly)return null
        val d=placements.getOrNull(index) ?: return null
        if(d.id!="premium_lantern"||!allowed(d.id))return null
        val next=d.copy(lit=!d.lit);placements[index]=next;save();return next.lit
    }
    private fun defaultGear(id:String)=when(id){
        "filter"->Placement(id,.89f,.27f)
        "lamp"->Placement(id,.50f,.09f)
        "pump"->Placement(id,.86f,.82f)
        "auto"->Placement(id,.22f,.09f)
        else->Placement(id,.13f,.85f)
    }
    private fun ensureGearPositions(){gearPositions.keys.retainAll(gear);for(id in gear)if(id !in gearPositions)gearPositions[id]=defaultGear(id)}
    fun place(id:String,x:Float,y:Float,aspect:Float=1.5f,wallAspect:Float=0f):String{
        advance();if(!allowed(id))return "Supporter Pack required";if((!master&&count(id)<1)||Catalog.get(id)?.group!="Decor")return "Not in inventory";if(placements.size>=12)return "Maximum 12 decorations"
        val next=position(id,x,y,false);if(!DecorGeometry.fits(next,placements+gearPositions.values,aspect,wallAspect))return "Not enough space · leave a gap";if(!master)change(id,-1);placements.add(next);placed++;save();return "Decoration placed"
    }
    fun moveDecor(index:Int,x:Float,y:Float,aspect:Float=1.5f,wallAspect:Float=0f):Boolean{
        val d=placements.getOrNull(index) ?: return false
        val next=position(d.id,x,y,false).copy(lit=d.lit);if(!DecorGeometry.fits(next,placements.filterIndexed{i,_->i!=index}+gearPositions.values,aspect,wallAspect))return false
        placements[index]=next;save();return true
    }
    fun moveGear(id:String,x:Float,y:Float,aspect:Float=1.5f,wallAspect:Float=0f):Boolean{
        if(id !in gear)return false
        val next=position(id,x,y,true);if(!DecorGeometry.fits(next,placements+gearPositions.filterKeys{it!=id}.values,aspect,wallAspect))return false
        gearPositions[id]=next;save();return true
    }
    fun storeDecorAt(index:Int):String{
        advance();val d=placements.getOrNull(index) ?: return "Decoration not found"
        placements.removeAt(index);change(d.id,1);save();return "Decoration returned to inventory"
    }
    fun storeDecor(id:String):String=storeDecorAt(placements.indexOfLast{it.id==id})
    fun takeFeed():Boolean?{
        advance();if(master)return premiumSelected
        val usePremium=premiumSelected&&premium>0
        if(usePremium)premium-- else if(feeds>0)feeds-- else if(premium>0){premium--;save();return true}else return null
        save();return usePremium
    }
    fun eat(id:Long,isPremium:Boolean){
        val p=pet(id) ?: return;if(!p.active||p.dead)return
        advance();if(p.dead)return;eaten++;p.hunger=(p.hunger-(if(isPremium)28 else 18)*(if(p.illness==Illness.DIGESTIVE).55f else 1f)).coerceAtLeast(0f);p.happiness=(p.happiness+3).coerceAtMost(100f)
        if(p.illness==null)p.health=(p.health+if(quality>=65)1.5f else .35f).coerceAtMost(100f);p.growth=(p.growth+if(isPremium).8f else .35f).coerceAtMost(100f)
        Treasury.refreshRate(p,System.currentTimeMillis());gainXp(if(isPremium)8 else 5);save()
    }
    fun refreshProduction(){val now=System.currentTimeMillis();for(p in activePets())Treasury.refreshRate(p,now)}
    // Hunger is wall-clock based in Ecosystem.tick; no frame-dependent decline.
    fun waste(){quality=(quality-.65f).coerceAtLeast(0f)}
    fun gainXp(amount:Int){
        if(level>=50)return;xp+=amount
        while(level<50&&xp>=Catalog.threshold(level)){xp-=Catalog.threshold(level);level++;val reward=Catalog.reward(level);coins+=reward;feeds+=5;val unlocks=Catalog.all.filter{it.level==level}.joinToString(", "){it.name};message="Level $level! +$reward gold, +5 food"+if(unlocks.isNotEmpty())" · $unlocks unlocked" else ""}
        if(level==50)xp=0;save()
    }
    fun popMessage():String?{val m=message;message=null;return m}
    fun clean():String{
        advance();val reward=quality<=75f;quality=100f;for(p in activePets()){if(p.illness==null)p.health=(p.health+4).coerceAtMost(100f);p.happiness=(p.happiness+5).coerceAtMost(100f);Treasury.refreshRate(p,System.currentTimeMillis())}
        if(reward){cleaned++;coins+=Economy.CLEAN_GOLD;gainXp(10)};save();return if(reward)"Tank cleaned! +${Economy.CLEAN_GOLD} gold, +10 XP" else "Water is clean"
    }
    fun rescueFood():String{if(feeds+premium>0||coins>=30)return "Buy food from the shop";feeds+=10;save();return "10 emergency servings added"}
    fun canDaily()=lastDaily!=today()
    private fun today()=java.text.SimpleDateFormat("yyyy-MM-dd",java.util.Locale.US).format(java.util.Date())
    fun daily():String{val today=today();if(lastDaily==today)return "Daily gift already claimed";lastDaily=today;coins+=Economy.DAILY_GOLD;feeds+=Economy.DAILY_FOOD;save();return "Daily gift: +${Economy.DAILY_GOLD} gold, +${Economy.DAILY_FOOD} food"}
    private fun seedMaster(){
        if(!master)return
        masterSupporter=false;testReceipt=false;starterGranted=false;aquariumName="";lightingPalette=0;ambientMode=0;premiumLanternOn=true;rewardedDay="";rewardedCount=0;testGiftGold=0;testGiftFood=0;testGiftPremium=0
        level=50;xp=0;coins=100000000;feeds=1000000;premium=1000000;quality=100f
        pets.clear();inventory.clear();placements.clear();gear.clear();gearPositions.clear();seen.clear();seenRarities.clear();discovered.clear();claimed.clear();earnedAwards.clear();drops.clear();ownedBackgrounds.clear();nextId=1
        eaten=0;purchases=0;placed=0;cleaned=0;collected=0;lastDaily="";message=null
        tutorialStep=10;tutorialReward=false;premiumSelected=false;fps=60;wallpaperFps=30;plantMotion=true;rarityEffects=true;lightEffects=true;bubbles=true;hiddenWallpaperGear.clear();rewardAnimations=true;rewardSounds=true;rewardHaptics=false;skipPurchaseAnimation=false;musicVolume=40;effectsVolume=70
        val now=System.currentTimeMillis();simulatedAt=now
        for(k in Catalog.fish.indices.filter{allowed(it.toString())})for(r in Rarity.values())createPet(k,r,k==0,now)
        for(item in Catalog.other.filter{allowed(it.id)})when(item.group){"Decor","Medicine"->inventory[item.id]=999;"Gear"->gear.add(item.id)}
        ensureGearPositions();lampOn=false;autoOn=false;collectorOn=false;pumpOn=true;lastSeenUnlockLevel=50
        ownedBackgrounds.addAll(Catalog.backgrounds.filter{allowed(it.id)}.map{it.id});backgroundId=Catalog.DEFAULT_BACKGROUND
    }
    fun resetMaster():Boolean{if(!master||readOnly)return false;seedMaster();save();return true}
    fun masterSpawn(kind:Int,rarity:Rarity):String{
        if(!master||readOnly)return "Master Mode only"
        if(kind !in Catalog.fish.indices)return "Unknown species"
        if(!allowed(kind.toString()))return "Unlock the test Supporter Pack first"
        if(activePets().size>=capacity())return "Tank full; store some fish first"
        if(livingPets().size>=500)return "Collection full"
        val p=createPet(kind,rarity,true);save();return "${rarity.label} ${Catalog.fish[kind].name} #${p.id} added"
    }
    /** Fill only the private test aquarium. Regular saves and capacity are unchanged. */
    fun masterFillForSwimming(target:Int):String{
        if(!master||readOnly)return "Master Mode only"
        advance()
        val goal=target.coerceIn(1,30);val now=System.currentTimeMillis()
        val counts=IntArray(Catalog.fish.size)
        for(p in activePets())counts[p.kind]++
        while(counts.sum()<goal){
            val order=listOf(4,12)+(Catalog.fish.indices.filter{it!=4&&it!=12&&allowed(it.toString())})
            val kind=order.minByOrNull{counts[it]} ?: break
            val stored=storedPets(kind).firstOrNull{it.health>=60f&&it.illness==null}
            val p=stored ?: if(livingPets().size<500)createPet(kind,Rarity.COMMON,false,now) else break
            p.active=true;p.period=Treasury.period(p);p.nextGold=Treasury.firstDrop(now,p.id)
            counts[kind]++
        }
        save();return "${activePets().size} fish in private test tank"
    }
    fun masterCompare(kind:Int):String{
        if(!master||readOnly||kind !in Catalog.fish.indices)return "Master Mode only"
        if(!allowed(kind.toString()))return "Unlock the test Supporter Pack first"
        advance();for(p in displayPets()){p.active=false;p.nextGold=0}
        for(r in Rarity.values()){val p=pets.firstOrNull{!it.dead&&it.kind==kind&&it.rarity==r} ?: createPet(kind,r,false);p.active=true;p.hunger=55f;p.health=100f;p.illness=null;p.treatmentHours=0f;p.sickSince=0L;p.emergencyUsed=false;p.immuneUntil=0L;p.nextGold=Treasury.firstDrop(System.currentTimeMillis(),p.id)}
        save();return "All five variants of ${Catalog.fish[kind].name} in tank"
    }
    fun masterClearTank(){if(!master||readOnly)return;advance();for(p in displayPets()){p.active=false;p.nextGold=0L};save()}
    fun masterToggleGear(id:String,aspect:Float=1.5f,wallAspect:Float=0f):String{
        if(!master||readOnly||Catalog.get(id)?.group!="Gear")return "Master Mode only"
        advance()
        if(id in gear){gear.remove(id);gearPositions.remove(id);save();return "${Catalog.get(id)?.name} uninstalled"}
        val spot=DecorGeometry.findGearSpot(defaultGear(id),placements+gearPositions.values,aspect,wallAspect) ?: return "No free space for equipment"
        gear.add(id);gearPositions[id]=spot;save();return "${Catalog.get(id)?.name} installed"
    }
    fun masterRestock(aspect:Float=1.5f,wallAspect:Float=0f){if(!master||readOnly)return;for(item in Catalog.other.filter{allowed(it.id)})when(item.group){"Decor","Medicine"->inventory[item.id]=999;"Gear"->if(item.id !in gear){val p=DecorGeometry.findGearSpot(defaultGear(item.id),placements+gearPositions.values,aspect,wallAspect);if(p!=null){gear.add(item.id);gearPositions[item.id]=p}}};ownedBackgrounds.addAll(Catalog.backgrounds.filter{allowed(it.id)}.map{it.id});save()}
    fun masterGold():String{
        if(!master||readOnly)return "Master Mode only";if(activePets().isEmpty())return "Add fish first"
        advance();val now=System.currentTimeMillis()
        for(p in activePets()){if(drops.size>=goldLimit())break;val made=now-p.id%500L;val d=GoldDrop(p.id,made,made+goldHours()*Treasury.HOUR,Treasury.amount(p),Treasury.slot(p.id,made),p.rarity);if(drops.none{it.key==d.key})drops.add(d)}
        save();return "Test gold drops added"
    }
    fun masterLimitedMedicine():String{
        if(!master||readOnly)return "Master Mode only"
        for(illness in Illness.values())inventory[illness.medicine]=1
        save();return "Test stock: one dose of each medicine"
    }
    fun masterHealth(healthy:Boolean){if(!master||readOnly)return;advance();quality=if(healthy)100f else 20f;activePets().forEach{it.health=if(healthy)100f else 35f;it.hunger=if(healthy)5f else 95f;it.happiness=if(healthy)100f else 20f;it.illness=if(healthy)null else Ecosystem.illnessFor(it,quality);it.sickSince=if(healthy)0L else System.currentTimeMillis();it.treatmentHours=0f;it.emergencyUsed=false;it.immuneUntil=0L};refreshProduction();save()}
    fun masterIllness(illness:Illness):String{
        if(!master||readOnly)return "Master Mode only"
        advance();val p=activePets().firstOrNull() ?: return "Add a fish first"
        p.health=35f;p.happiness=30f;p.illness=illness;p.sickSince=System.currentTimeMillis();p.treatmentHours=0f;p.emergencyUsed=false;p.immuneUntil=0L;refreshProduction();save()
        return "${petName(p)} · ${illness.label}"
    }
    fun masterDeath():String{
        if(!master||readOnly)return "Master Mode only"
        advance();val p=activePets().firstOrNull() ?: return "Add a fish first"
        p.health=0f;p.deadAt=System.currentTimeMillis();p.nextGold=0L;p.treatmentHours=0f;save()
        return "${petName(p)} passed away in the test aquarium"
    }
    fun masterAdvance(hours:Int):String{
        if(!master||readOnly)return "Master Mode only"
        val now=System.currentTimeMillis();advance(now);val offset=hours.coerceIn(1,72)*Treasury.HOUR
        simulatedAt=now-offset;for(p in pets)if(p.immuneUntil>0L)p.immuneUntil=(p.immuneUntil-offset).coerceAtLeast(0L);for(p in activePets())p.nextGold=(p.nextGold-offset).coerceAtLeast(1L)
        val older=drops.map{it.copy(made=it.made-offset,expires=it.expires-offset)};drops.clear();drops.addAll(older)
        advance(now);save();return "Simulated $hours hours"
    }
    private fun rawAwards()=listOf(
        Award("first","First Companion","Buy a fish",1,purchases,75),Award("feeder","Master Feeder","Feed 100 individual bites",100,eaten,200),
        Award("collector","Fish Collector","Discover 10 species",10,seen.count{!Catalog.isPremium(it)},400),Award("decorator","Aquascape Artist","Place 10 decorations",10,placed,200),
        Award("clean","Crystal Clear","Clean dirty water 5 times",5,cleaned,250),Award("master","Master Aquarist","Reach level 50",50,level,2000),
        Award("goldhunt","Gold Hunter","Collect 100 gold drops",100,collected,150),
        Award("rare","Lucky Aquarist","Discover a rare, epic or legendary fish",1,if(seenRarities.any{it in listOf("RARE","EPIC","LEGENDARY")})1 else 0,125),
        Award("legend","Legendary Discovery","Discover a legendary fish",1,if("LEGENDARY" in seenRarities)1 else 0,500),
        Award("tiers","Master Collector","Discover all five rarity tiers",5,seenRarities.size,400),
        Award("goldtank","Golden Aquarium","Own 5 legendary fish",5,pets.count{!it.dead&&it.rarity==Rarity.LEGENDARY},1000),
        Award("perfect","Perfect Care","Have an active fish at full health, 90% fullness and 90% happiness",1,if(activePets().any{it.health>=100f&&it.hunger<=10f&&it.happiness>=90f})1 else 0,200),
        Award("scenic","Aquascape Explorer","Own 4 different aquarium backgrounds",4,ownedBackgrounds.count{!Catalog.isPremium(it)},250),
        Award("scenicmaster","Master of Habitats","Own every free aquarium background",Catalog.FREE_BACKGROUNDS,ownedBackgrounds.count{!Catalog.isPremium(it)},1000),
        Award("variantmaster","Living Encyclopedia","Discover all 70 free fish variants",Catalog.FREE_SPECIES*Rarity.values().size,freeDiscovered(),3000)
    )+(0 until Catalog.FREE_SPECIES).map{k->Award("variant_$k","${Catalog.fish[k].name} collection","Discover all 5 rarities of this species",5,discoveredCount(k),150+Catalog.fish[k].level*10)}
    private fun refreshEarnedAwards(){
        earnedAwards.addAll(AwardLedger.earnedIds(rawAwards()))
        earnedAwards.addAll(claimed)
    }
    fun awardGroups():AwardGroups=AwardLedger.groups(rawAwards(),earnedAwards,claimed)
    fun awards():List<Award>{
        val raw=rawAwards()
        return raw.map{if(it.id in earnedAwards||it.id in claimed)it.copy(progress=max(it.progress,it.target)) else it}
    }
    private fun claimAwards(only:String?=null):AwardClaim{
        if(readOnly)return AwardClaim(0,0,0)
        // Latch the currently visible milestones before advancing elapsed care.
        refreshEarnedAwards();advance();refreshEarnedAwards()
        val selected=AwardLedger.toClaim(awardGroups(),only)
        if(selected.isEmpty()){save();return AwardClaim(0,0,0)}
        var amount=0;var count=0
        for(a in selected)if(claimed.add(a.id)){amount+=a.reward;count++}
        val before=coins
        coins=(coins.toLong()+amount).coerceAtMost(100000000L).toInt()
        save()
        return AwardClaim(count,amount,coins-before)
    }
    fun claimAllAwards():AwardClaim=claimAwards()
    fun claimAward(id:String):AwardClaim=claimAwards(id)
    fun claim(a:Award):String=claimAward(a.id).message()
}
