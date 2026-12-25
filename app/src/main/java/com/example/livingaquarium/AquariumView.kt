package com.example.livingaquarium

import android.content.Context
import android.graphics.*
import android.view.*
import kotlin.math.*
import kotlin.random.Random

class AquariumView(context: Context, private val wallpaper: Boolean): View(context) {
    data class Species(val name:String,val price:Int,val color:Int,val shape:Int,val speed:Float)
    val species=listOf(Species("Neon tetra",50,0xff22c8ed.toInt(),0,.13f),Species("Guppy",100,0xffffb341.toInt(),1,.11f),Species("Betta",250,0xffb84cf0.toInt(),2,.065f),Species("Angelfish",450,0xffe3e8d8.toInt(),3,.075f),Species("Discus",750,0xfff87942.toInt(),4,.06f),Species("Clownfish",500,0xffff7825.toInt(),5,.09f),Species("Blue tang",800,0xff3869f5.toInt(),6,.14f),Species("Shrimp",150,0xffed5a67.toInt(),7,.04f))
    private data class Fish(val kind:Int,var x:Float,var y:Float,var angle:Float,var goal:Float,var timer:Float,var hunger:Float=65f)
    private data class Food(var x:Float,var y:Float,var age:Float=0f)
    private val prefs=context.getSharedPreferences("aquarium",Context.MODE_PRIVATE)
    private val p=Paint(3); private val fish=mutableListOf<Fish>(); private val food=mutableListOf<Food>()
    var changed:()->Unit={}; private var last=android.os.SystemClock.elapsedRealtime(); private var elapsed=0f; private var saveClock=0f
    var xp=prefs.getInt("xp",0); private set
    var coins=prefs.getInt("coins",150); private set
    var feeds=prefs.getInt("feeds",30); private set
    var quality=prefs.getFloat("quality",100f); private set
    var decor=prefs.getInt("decor",0); private set
    var filter=prefs.getBoolean("filter",false); private set
    var placing=false
    private var dx=prefs.getFloat("decorX",.5f); private var dy=prefs.getFloat("decorY",.83f)
    private var roster=""
    init { reload() }
    private fun reload(){ val r=prefs.getString("roster","0,0,0,1,1,2,3") ?: "0,0,0"; if(r!=roster){roster=r;fish.clear();r.split(',').mapNotNull{it.toIntOrNull()}.filter{it in species.indices}.take(24).forEach{add(it)}}; if(wallpaper){decor=prefs.getInt("decor",0);dx=prefs.getFloat("decorX",.5f);dy=prefs.getFloat("decorY",.83f)} }
    private fun add(k:Int){fish.add(Fish(k,.15f+Random.nextFloat()*.7f,.15f+Random.nextFloat()*.65f,Random.nextFloat()*6.28f,Random.nextFloat()*6.28f,1f))}
    fun save(){if(!wallpaper)prefs.edit().putInt("xp",xp).putInt("coins",coins).putInt("feeds",feeds).putFloat("quality",quality).putInt("decor",decor).putBoolean("filter",filter).putFloat("decorX",dx).putFloat("decorY",dy).putString("roster",fish.joinToString(","){it.kind.toString()}).apply()}
    fun buyFish(k:Int):String {if(fish.size>=24)return "Tank full (24 creatures)";if(coins<species[k].price)return "Not enough coins";coins-=species[k].price;add(k);save();changed();return "Added ${species[k].name}"}
    fun buyFood():String {if(coins<30)return "Not enough coins";coins-=30;feeds+=20;save();changed();return "20 feeds added"}
    fun buyDecor(k:Int):String {val price=if(k==1)100 else 150;if(coins<price)return "Not enough coins";coins-=price;decor=k;placing=true;save();changed();return "Tap tank to place decoration"}
    fun buyFilter():String {if(filter)return "Already owned";if(coins<300)return "Not enough coins";coins-=300;filter=true;save();changed();return "Filter installed"}
    fun clean(){quality=100f;save();changed()}
    fun careText()="Water quality: ${quality.toInt()}%\nAverage hunger: ${fish.map{it.hunger}.average().toInt()}%\nCreatures: ${fish.size}/24\nFilter: ${if(filter) "Installed" else "None"}\nUneaten food lowers water quality. Clean the tank to restore it."
    fun feed(x:Float=.5f,y:Float=.12f){if(wallpaper||feeds<=0||food.size>=40)return;feeds--;repeat(4){food.add(Food((x+(Random.nextFloat()-.5f)*.05f).coerceIn(.03f,.97f),y.coerceIn(.03f,.85f)))};save();changed()}
    override fun onTouchEvent(e:MotionEvent):Boolean {if(e.action==MotionEvent.ACTION_DOWN){if(placing){dx=(e.x/width).coerceIn(.1f,.9f);dy=(e.y/height).coerceIn(.25f,.89f);placing=false;save();changed()}else feed(e.x/width,e.y/height);return true};return true}
    private fun color(v:Int){p.shader=null;p.color=v;p.style=Paint.Style.FILL}
    override fun onDraw(c:Canvas){super.onDraw(c);val w=width.toFloat();val h=height.toFloat();if(w<=0||h<=0)return
        val now=android.os.SystemClock.elapsedRealtime();val dt=((now-last).coerceIn(0,50))/1000f;last=now;elapsed+=dt;saveClock+=dt
        if(saveClock>3){saveClock=0f;if(wallpaper)reload() else {save();changed()}}
        p.shader=LinearGradient(0f,0f,w*.2f,h,intArrayOf(0xff1596ad.toInt(),0xff12546d.toInt(),0xff071e32.toInt()),null,Shader.TileMode.CLAMP);c.drawRect(0f,0f,w,h,p);p.shader=null
        color(0xffa28c64.toInt());c.drawRect(0f,h*.91f,w,h,p)
        for(i in 0..45){color(if(i%2==0)0xffbba57b.toInt() else 0xff75674f.toInt());val x=((i*73)%101)/101f*w;val y=h*(.92f+((i*19)%70)/1000f);c.drawOval(x,y,x+w*.045f,y+h*.012f,p)}
        for(i in 0..10){val x=w*i/10f;for(j in 0..3){val tip=x+sin(elapsed*.8f+i+j)*w*.035f+(j-1.5f)*w*.035f;color(if(j%2==0)0xff267e59.toInt() else 0xff459d68.toInt());c.drawPath(Path().apply{moveTo(x,h*.93f);quadTo(x-w*.035f,h*.78f,tip,h*(.63f+(i%3)*.05f+j*.035f));quadTo(x+w*.04f,h*.79f,x,h*.93f)},p)}}
        if(decor>0){val x=dx*w;val y=dy*h;color(if(decor==1)0xff79523b.toInt() else 0xff7d8891.toInt());c.drawOval(x-w*.14f,y-h*.045f,x+w*.14f,y+h*.045f,p);color(0xff243b42.toInt());c.drawOval(x-w*.065f,y-h*.015f,x+w*.065f,y+h*.045f,p)}
        for(i in 0..18){val x=((i*37)%97)/97f*w;val y=h*(1f-((elapsed*.035f+i*.137f)%1f));color(0x77c7faff);p.style=Paint.Style.STROKE;p.strokeWidth=1.5f;c.drawCircle(x,y,w*(.004f+i%3*.002f),p);p.style=Paint.Style.FILL}
        if(!wallpaper){quality=(quality+dt*(if(filter).025f else -.012f)*fish.size).coerceIn(0f,100f);val iter=food.iterator();while(iter.hasNext()){val f=iter.next();f.age+=dt;f.y+=dt*.045f;if(f.y>.91f||f.age>22){iter.remove();quality=(quality-2).coerceAtLeast(0f)}else{color(0xffe6ba75.toInt());c.drawCircle(f.x*w,f.y*h,w*.006f,p)}}}
        for(f in fish){val s=species[f.kind];f.timer-=dt;f.hunger=(f.hunger+dt*.22f).coerceAtMost(100f);val target=if(!wallpaper&&f.hunger>12)food.minByOrNull{hypot((it.x-f.x)*w,(it.y-f.y)*h)}else null
            if(target!=null){f.goal=atan2((target.y-f.y)*h,(target.x-f.x)*w);if(hypot((target.x-f.x)*w,(target.y-f.y)*h)<w*.045f){food.remove(target);f.hunger=(f.hunger-18).coerceAtLeast(0f);xp+=5;coins+=2;save();changed()}}else if(f.timer<=0){f.goal+=Random.nextFloat()*2.8f-1.4f;f.timer=1f+Random.nextFloat()*3f}
            if(f.x<.10f||f.x>.90f||f.y<.08f||f.y>.87f)f.goal=atan2((.48f-f.y)*h,(.5f-f.x)*w)
            val delta=atan2(sin(f.goal-f.angle),cos(f.goal-f.angle));f.angle+=delta.coerceIn(-dt*2.5f,dt*2.5f);val speed=s.speed*(if(target!=null)1.65f else 1f)*(if(quality<30).65f else 1f);f.x=(f.x+cos(f.angle)*speed*dt).coerceIn(.06f,.94f);f.y=(f.y+sin(f.angle)*speed*dt*w/h).coerceIn(.05f,.90f);if(f.kind==7)f.y=f.y.coerceIn(.78f,.90f)
            drawFish(c,f,s,w,h)
        };if(!wallpaper)postInvalidateDelayed(33)
    }
    private fun drawFish(c:Canvas,f:Fish,s:Species,w:Float,h:Float){val a=w*(if(s.shape==3||s.shape==4||s.shape==6).14f else .105f);val b=a*(if(s.shape==3||s.shape==4).85f else .48f);c.save();c.translate(f.x*w,f.y*h);val left=cos(f.angle)<0;c.rotate((atan2(sin(f.angle),abs(cos(f.angle)))*180/PI).toFloat()*(if(left)-1 else 1));if(left)c.scale(-1f,1f)
        val wave=sin(elapsed*10+f.x*20)*a*.12f;color(s.color);c.drawPath(Path().apply{moveTo(-a*.35f,0f);lineTo(-a*(if(s.shape==1||s.shape==2)1.05f else .76f),-b*.65f+wave);lineTo(-a*.72f,b*.65f+wave);close()},p)
        p.shader=LinearGradient(0f,-b/2,0f,b/2,s.color,0xff193e55.toInt(),Shader.TileMode.CLAMP);c.drawOval(-a*.5f,-b*.5f,a*.5f,b*.5f,p);p.shader=null
        color(s.color);c.drawPath(Path().apply{moveTo(-a*.3f,-b*.3f);lineTo(-a*.08f,-b*(if(s.shape==3)1.2f else .75f));lineTo(a*.24f,-b*.3f);close()},p)
        if(s.shape==5||s.shape==3){color(0xffe8eee8.toInt());for(i in 0..1)c.drawOval(-a*.28f+i*a*.28f,-b*.44f,-a*.16f+i*a*.28f,b*.44f,p)}
        if(s.shape==0){color(0xfff35a65.toInt());c.drawRect(-a*.36f,b*.05f,a*.22f,b*.20f,p)}
        color(0xfff4f7ef.toInt());c.drawCircle(a*.29f,-b*.12f,b*.13f,p);color(0xff10202c.toInt());c.drawCircle(a*.32f,-b*.12f,b*.075f,p);c.restore()
    }
}
