package com.example.livingaquarium

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import kotlin.math.*

data class Placement(val id:String,val x:Float,val y:Float)
data class Award(val id:String,val name:String,val description:String,val target:Int,val progress:Int,val reward:Int)

class GameState(context:Context,private val readOnly:Boolean=false) {
    private val prefs=context.getSharedPreferences("aquarium",Context.MODE_PRIVATE)
    var level=1;private set
    var xp=0;private set
    var coins=150;private set
    var feeds=30;private set
    var premium=0;private set
    var quality=100f
    var hunger=65f
    var premiumSelected=false
    var fps=60
    var lampOn=false
    var autoOn=true
    val roster=mutableListOf<Int>()
    val inventory=mutableMapOf<String,Int>()
    val placements=mutableListOf<Placement>()
    val gear=mutableSetOf<String>()
    val seen=mutableSetOf<String>()
    val claimed=mutableSetOf<String>()
    var eaten=0;private set
    var purchases=0;private set
    var placed=0;private set
    var cleaned=0;private set
    var lastDaily=""
    var message:String?=null;private set
    private var currentJson=""
    init { reload(true) }
    fun reload(force:Boolean=false):Boolean {
        val json=prefs.getString("state12","") ?: ""
        if(!force&&json==currentJson)return false
        if(json.isNotEmpty()) {
            try { fromJson(JSONObject(json));currentJson=json;return true } catch(_:Exception) {}
        }
        if(!force)return false
        level=(prefs.getInt("xp",0)/100+1).coerceIn(1,50)
        xp=if(level==50)0 else prefs.getInt("xp",0)%100
        coins=prefs.getInt("coins",150).coerceAtLeast(0)
        feeds=prefs.getInt("feeds",30).coerceAtLeast(0)
        quality=prefs.getFloat("quality",100f).coerceIn(0f,100f)
        roster.clear()
        val starter=if(prefs.contains("roster"))prefs.getString("roster","0,0,0") ?: "0,0,0" else "0,0,0"
        roster.addAll(starter.split(',').mapNotNull{it.toIntOrNull()}.filter{it in Catalog.fish.indices}.take(30))
        seen.addAll(roster.map{it.toString()})
        if(prefs.getBoolean("filter",false))gear.add("filter")
        val oldDecor=prefs.getInt("decor",0)
        if(oldDecor in 1..2)placements.add(Placement(if(oldDecor==1)"wood" else "cave",prefs.getFloat("decorX",.5f),prefs.getFloat("decorY",.83f)))
        if(!readOnly)save()
        return true
    }
    fun toJson():JSONObject {
        val obj=JSONObject()
        obj.put("level",level).put("xp",xp).put("coins",coins).put("feeds",feeds).put("premium",premium).put("quality",quality.toDouble()).put("hunger",hunger.toDouble())
        obj.put("premiumSelected",premiumSelected).put("fps",fps).put("lampOn",lampOn).put("autoOn",autoOn)
        obj.put("roster",JSONArray(roster)).put("inventory",JSONObject(inventory as Map<*,*>))
        val arr=JSONArray();placements.forEach{arr.put(JSONObject().put("id",it.id).put("x",it.x.toDouble()).put("y",it.y.toDouble()))}
        obj.put("placements",arr).put("gear",JSONArray(gear.toList())).put("seen",JSONArray(seen.toList())).put("claimed",JSONArray(claimed.toList()))
        obj.put("eaten",eaten).put("purchases",purchases).put("placed",placed).put("cleaned",cleaned).put("lastDaily",lastDaily)
        return obj
    }
    private fun fromJson(o:JSONObject) {
        level=o.optInt("level",1).coerceIn(1,50);xp=o.optInt("xp").coerceIn(0,Catalog.threshold(level)-1)
        coins=o.optInt("coins",150).coerceIn(0,100000000);feeds=o.optInt("feeds",30).coerceIn(0,1000000);premium=o.optInt("premium").coerceIn(0,1000000)
        quality=o.optDouble("quality",100.0).toFloat().let{if(it.isFinite())it.coerceIn(0f,100f) else 100f}
        hunger=o.optDouble("hunger",65.0).toFloat().let{if(it.isFinite())it.coerceIn(0f,100f) else 65f}
        premiumSelected=o.optBoolean("premiumSelected");fps=if(o.optInt("fps",60)==30)30 else 60;lampOn=o.optBoolean("lampOn");autoOn=o.optBoolean("autoOn",true)
        roster.clear();val a=o.optJSONArray("roster") ?: JSONArray();for(i in 0 until min(a.length(),30)){val k=a.optInt(i,-1);if(k in Catalog.fish.indices)roster.add(k)}
        inventory.clear();val inv=o.optJSONObject("inventory") ?: JSONObject();for(k in inv.keys()){if(Catalog.get(k)!=null)inventory[k]=inv.optInt(k).coerceIn(0,999)}
        placements.clear();val p=o.optJSONArray("placements") ?: JSONArray();for(i in 0 until min(p.length(),12)){val d=p.optJSONObject(i) ?: continue;val id=d.optString("id");if(Catalog.get(id)?.group=="Decor")placements.add(Placement(id,d.optDouble("x",.5).toFloat().coerceIn(.1f,.9f),d.optDouble("y",.8).toFloat().coerceIn(.35f,.9f)))}
        fun strings(key:String,dest:MutableSet<String>) {dest.clear();val ar=o.optJSONArray(key) ?: JSONArray();for(i in 0 until min(ar.length(),100))dest.add(ar.optString(i))}
        strings("gear",gear);strings("seen",seen);strings("claimed",claimed)
        eaten=o.optInt("eaten").coerceAtLeast(0);purchases=o.optInt("purchases").coerceAtLeast(0);placed=o.optInt("placed").coerceAtLeast(0);cleaned=o.optInt("cleaned").coerceAtLeast(0);lastDaily=o.optString("lastDaily")
    }
    fun save(){if(readOnly)return;val j=toJson().toString();if(j!=currentJson){currentJson=j;prefs.edit().putString("state12",j).apply()}}
    fun import(text:String):Boolean {if(readOnly)return false;return try {val o=JSONObject(text);if(!o.has("level")||!o.has("roster")||!o.has("inventory"))false else {fromJson(o);save();true}}catch(_:Exception){false}}
    fun count(id:String)=inventory[id] ?: 0
    fun active(id:String)=if(Catalog.get(id)?.group=="Fish")roster.count{it.toString()==id} else placements.count{it.id==id}
    private fun change(id:String,n:Int){inventory[id]=(count(id)+n).coerceAtLeast(0)}
    fun capacity()=max(Catalog.capacity(level),roster.size)
    fun buy(item:Item):String {
        if(level<item.level)return "Unlocks at level ${item.level}"
        if(coins<item.price)return "Not enough coins"
        if(item.group=="Gear"&&item.id in gear)return "Already owned"
        coins-=item.price
        when(item.group){
            "Food"->if(item.id=="food")feeds+=20 else premium+=20
            "Gear"->{gear.add(item.id);if(item.id=="lamp")lampOn=true}
            else->{change(item.id,1);if(item.group=="Fish"){seen.add(item.id);purchases++}}
        }
        save();return "${item.name} added"
    }
    fun deployFish(id:String):String {
        val k=id.toIntOrNull() ?: return "Invalid item"
        if(k !in Catalog.fish.indices||count(id)<1)return "Not in inventory"
        if(roster.size>=Catalog.capacity(level))return "Tank capacity reached"
        change(id,-1);roster.add(k);seen.add(id);save();return "Fish added to tank"
    }
    fun storeFish(id:String):String {val k=id.toIntOrNull() ?: return "Invalid item";if(!roster.remove(k))return "No fish in tank";change(id,1);save();return "Fish returned to inventory"}
    fun place(id:String,x:Float,y:Float):String {
        if(count(id)<1||Catalog.get(id)?.group!="Decor")return "Not in inventory"
        if(placements.size>=12)return "Maximum 12 decorations"
        change(id,-1);placements.add(Placement(id,x.coerceIn(.1f,.9f),y.coerceIn(.35f,.9f)));placed++;save();return "Decoration placed"
    }
    fun storeDecor(id:String):String {val i=placements.indexOfLast{it.id==id};if(i<0)return "No decoration placed";placements.removeAt(i);change(id,1);save();return "Decoration returned"}
    fun takeFeed():Boolean? {val usePremium=premiumSelected&&premium>0
        if(usePremium)premium-- else if(feeds>0)feeds-- else if(premium>0){premium--;save();return true}else return null
        save();return usePremium
    }
    fun eat(isPremium:Boolean){eaten++;coins+=if(isPremium)5 else 3;gainXp(if(isPremium)8 else 5)}
    fun gainXp(amount:Int){if(level>=50)return;xp+=amount;while(level<50&&xp>=Catalog.threshold(level)){xp-=Catalog.threshold(level);level++;val reward=Catalog.reward(level);coins+=reward;feeds+=5;val unlocks=Catalog.all.filter{it.level==level}.joinToString(", "){it.name};message="Level $level! +$reward coins, +5 food"+if(unlocks.isNotEmpty())" · $unlocks unlocked" else ""};if(level==50)xp=0;save()}
    fun popMessage():String? {val m=message;message=null;return m}
    fun clean():String {val reward=quality<=75f;quality=100f;if(reward){cleaned++;coins+=15;gainXp(10)};save();return if(reward)"Tank cleaned! +15 coins, +10 XP" else "Water is clean"}
    fun rescueFood():String {if(feeds+premium>0||coins>=30)return "Buy food from the shop";feeds+=10;save();return "10 emergency servings added"}
    fun daily():String {val today=java.text.SimpleDateFormat("yyyy-MM-dd",java.util.Locale.US).format(java.util.Date());if(lastDaily==today)return "Daily gift already claimed";lastDaily=today;coins+=100;feeds+=20;save();return "Daily gift: +100 coins, +20 food"}
    fun awards()=listOf(
        Award("first","First Companion","Buy a fish",1,purchases,100),
        Award("feeder","Master Feeder","Feed 100 individual bites",100,eaten,300),
        Award("collector","Fish Collector","Discover 10 species",10,seen.size,1000),
        Award("decorator","Aquascape Artist","Place 10 decorations",10,placed,500),
        Award("clean","Crystal Clear","Clean dirty water 5 times",5,cleaned,750),
        Award("master","Master Aquarist","Reach level 50",50,level,10000)
    )
    fun claim(a:Award):String {val now=awards().firstOrNull{it.id==a.id} ?: return "Not found";if(now.id in claimed||now.progress<now.target)return "Not available";claimed.add(now.id);coins+=now.reward;save();return "+${now.reward} coins!"}
}
