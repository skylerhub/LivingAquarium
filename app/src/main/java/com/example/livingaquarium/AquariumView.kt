package com.example.livingaquarium

import android.content.Context
import android.graphics.*
import android.os.SystemClock
import android.view.*
import kotlin.math.*
import kotlin.random.Random

class AquariumView(context:Context,private val wallpaper:Boolean):View(context) {
    val state=GameState(context,wallpaper)
    private val art=Art()
    private val p=Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
    private data class Swimmer(val kind:Int,var x:Float,var y:Float,var heading:Float,var goal:Float,var timer:Float,var speed:Float,var phase:Float,var face:Float,var hunger:Float)
    private data class Pellet(var x:Float,var y:Float,val premium:Boolean,var age:Float=0f)
    private data class Spark(val x:Float,val y:Float,var life:Float=1f)
    private val fish=mutableListOf<Swimmer>()
    private val pellets=mutableListOf<Pellet>()
    private val sparks=mutableListOf<Spark>()
    private var last=SystemClock.elapsedRealtime()
    private var clock=0f;private var saveClock=0f;private var autoClock=0f
    private var background:Bitmap?=null;private var night=false
    private var rosterKey=""
    private var placementId:String?=null
    var feedback:(String)->Unit={}
    var changed:()->Unit={}
    var running=true
        set(v){field=v;last=SystemClock.elapsedRealtime();if(v&&!wallpaper)invalidate()}
    init {syncFish()}
    private fun syncFish(){
        val key=state.roster.joinToString(",");if(key==rosterKey)return;rosterKey=key
        val pool=fish.toMutableList();fish.clear()
        for(k in state.roster){val found=pool.indexOfFirst{it.kind==k};if(found>=0)fish.add(pool.removeAt(found))else {
            val a=Random.nextFloat()*6.283f;fish.add(Swimmer(k,.17f+Random.nextFloat()*.66f,if(k==7||k==12).83f else .19f+Random.nextFloat()*.57f,a,a,1f,Catalog.fish[k].speed*.8f,Random.nextFloat()*6.283f,if(cos(a)>0)1f else -1f,state.hunger))
        }}
    }
    fun sync(){syncFish();invalidate();changed()}
    fun resetFromSave(){fish.clear();rosterKey="__reset__";pellets.clear();sparks.clear();autoClock=0f;cancelPlacement();sync()}
    fun beginPlacement(id:String){placementId=id;feedback("Tap the tank to place ${Catalog.get(id)?.name}");invalidate()}
    fun cancelPlacement(){placementId=null;invalidate()}
    fun feed(x:Float=.5f,y:Float=.15f,quiet:Boolean=false){
        if(wallpaper)return
        if(pellets.size>36){if(!quiet)feedback("Wait for the fish to finish eating");return}
        if(fish.isEmpty()){if(!quiet)feedback("Add a fish from inventory first");return}
        val premium=state.takeFeed() ?: run {if(!quiet)feedback("Out of food · visit Shop or Care");return}
        repeat(4){pellets.add(Pellet((x+(Random.nextFloat()-.5f)*.09f).coerceIn(.04f,.96f),(y+Random.nextFloat()*.025f).coerceIn(.03f,.86f),premium))}
        changed();invalidate()
    }
    override fun onTouchEvent(e:MotionEvent):Boolean{
        if(wallpaper)return false
        if(e.action==MotionEvent.ACTION_DOWN){
            if(width<=0||height<=0)return true
            val x=e.x/width;val y=e.y/height;val id=placementId
            if(id!=null){placementId=null;feedback(state.place(id,x,y));changed();invalidate()}else feed(x,y)
            return true
        };return true
    }
    fun save(){if(!wallpaper){state.hunger=if(fish.isEmpty())65f else fish.map{it.hunger}.average().toFloat();state.save()}}
    private fun color(c:Int){p.shader=null;p.color=c;p.style=Paint.Style.FILL}
    private fun step(dt:Float,w:Float,h:Float){
        clock+=dt;saveClock+=dt
        if(saveClock>=3f){saveClock=0f;if(wallpaper){if(state.reload())syncFish()}else{save();changed()}}
        if(!wallpaper){
            val gear=state.gear
            val decay=if("filter" in gear).035f else -.020f
            state.quality=(state.quality+dt*decay*fish.size*(if("pump" in gear&&decay<0).5f else 1f)).coerceIn(0f,100f)
            val iter=pellets.iterator();while(iter.hasNext()){val a=iter.next();a.age+=dt;a.y+=dt*(if(a.premium).035f else .028f);if(a.y>.91f||a.age>25f){iter.remove();state.quality=(state.quality-2f).coerceAtLeast(0f)}}
            if("auto" in gear&&state.autoOn){autoClock+=dt;if(autoClock>35f){autoClock=0f;if(fish.any{it.hunger>35})feed(.5f,.13f,true)}}
        }
        for(f in fish){
            val s=Catalog.fish[f.kind];val bottom=f.kind==7||f.kind==12
            f.timer-=dt
            if(!wallpaper)f.hunger=(f.hunger+dt*.35f).coerceAtMost(100f)
            val target=if(!wallpaper&&f.hunger>12)pellets.filter{!bottom||it.y>.73f}.minByOrNull{hypot((it.x-f.x)*w,(it.y-f.y)*h)}else null
            if(target!=null){
                f.goal=atan2((target.y-f.y)*h,(target.x-f.x)*w)
                if(hypot((target.x-f.x)*w,(target.y-f.y)*h)<w*.056f){
                    pellets.remove(target);f.hunger=(f.hunger-18).coerceAtLeast(0f);state.eat(target.premium);sparks.add(Spark(f.x,f.y));state.popMessage()?.let{feedback(it)};changed()
                }
            }else if(f.timer<=0){
                f.goal+=Random.nextFloat()*2.9f-1.45f;f.timer=.9f+Random.nextFloat()*3f
                // Tetras loosely align with nearby members of their school.
                if(f.kind==0){val school=fish.filter{it!==f&&it.kind==0&&hypot(it.x-f.x,(it.y-f.y)*h/w)<.27f};if(school.isNotEmpty()){val a=school.first();f.goal=atan2(sin(a.heading)*.8f+sin(f.goal)*.2f,cos(a.heading)*.8f+cos(f.goal)*.2f)}}
            }
            if(f.x<.12f||f.x>.88f||(!bottom&&(f.y<.11f||f.y>.84f)))f.goal=atan2(((if(bottom).84f else .46f)-f.y)*h,(.5f-f.x)*w)
            if(bottom&&(f.y<.79f||f.y>.89f))f.goal=atan2((.84f-f.y)*h,cos(f.heading)*w*.18f)
            val delta=atan2(sin(f.goal-f.heading),cos(f.goal-f.heading))
            f.heading+=delta*(1f-exp(-dt*2.4f))
            val goalSpeed=s.speed*(if(target!=null)1.65f else .87f+.17f*sin(clock*.8f+f.phase))*(if(!wallpaper&&state.quality<30f).65f else 1f)
            f.speed+=(goalSpeed-f.speed)*(1f-exp(-dt*3f))
            f.x=(f.x+cos(f.heading)*f.speed*dt).coerceIn(.075f,.925f)
            f.y=(f.y+sin(f.heading)*f.speed*dt*w/h).coerceIn(if(bottom).77f else .07f,if(bottom).90f else .9f)
            f.phase+=dt*(5f+38f*f.speed)
            val wanted=if(cos(f.heading)>0)1f else -1f
            f.face+=(wanted-f.face)*(1f-exp(-dt*8f))
        }
        sparks.forEach{it.life-=dt};sparks.removeAll{it.life<=0f}
    }
    override fun onSizeChanged(w:Int,h:Int,oldw:Int,oldh:Int){super.onSizeChanged(w,h,oldw,oldh);background=null}
    override fun onDraw(c:Canvas){
        super.onDraw(c);val w=width.toFloat();val h=height.toFloat();if(w<1f||h<1f)return
        val now=SystemClock.elapsedRealtime();val dt=((now-last).coerceIn(0,50))/1000f;last=now
        if(running)step(dt,w,h)
        val lamp=state.lampOn&&"lamp" in state.gear
        if(background==null||night!=lamp){night=lamp;val bw=min(width,720);val bh=(height.toFloat()*bw/width).roundToInt().coerceAtLeast(1);background=art.background(bw,bh,lamp)}
        background?.let{color(Color.WHITE);c.drawBitmap(it,null,RectF(0f,0f,w,h),p)}
        // Plants stay on the substrate; extra decorations are placed by the player.
        for(i in 0..4){val x=w*(.03f+i*.24f);art.decor(c,"plant",x,h*(.85f+(i%2)*.035f),w*(.25f+(i%3)*.035f),clock*.6f+i)}
        for(d in state.placements)art.decor(c,d.id,d.x*w,d.y*h,w*.24f,clock)
        val n=if("pump" in state.gear)32 else 16
        for(i in 0 until n){val x=((i*37)%97)/97f*w+sin(clock+i)*w*.009f;val y=h*(1f-((clock*(.024f+i%4*.01f)+i*.137f)%1f));val r=w*(.003f+i%3*.002f);color(0x6695efff);p.style=Paint.Style.STROKE;p.strokeWidth=max(1f,w*.0018f);c.drawCircle(x,y,r,p);p.style=Paint.Style.FILL}
        for(f in fish){
            val s=Catalog.fish[f.kind];val fSign=if(f.face>=0)1f else -1f;val face=fSign*max(.16f,abs(f.face));val tilt=if(f.kind in listOf(7,8,12,13))0f else (sin(f.heading)*fSign*37f).coerceIn(-40f,40f)
            art.fish(c,f.kind,f.x*w,f.y*h,s.size*w,f.phase,face,tilt)
        }
        for(a in pellets){val r=w*(if(a.premium).009f else .006f);color(if(a.premium)0xffe8b365.toInt() else 0xffcfae79.toInt());c.drawCircle(a.x*w,a.y*h,r,p);color(0xfff8dfa1.toInt());c.drawCircle(a.x*w-r*.25f,a.y*h-r*.25f,r*.3f,p)}
        for(s in sparks){color(Color.argb((s.life*230).toInt().coerceIn(0,255),246,215,126));p.textSize=w*.034f;p.textAlign=Paint.Align.CENTER;p.typeface=Typeface.DEFAULT_BOLD;c.drawText("+XP",s.x*w,s.y*h-(1-s.life)*w*.09f,p);p.textAlign=Paint.Align.LEFT}
        if(!wallpaper&&placementId!=null){color(0xd508263b.toInt());c.drawRoundRect(w*.06f,h*.05f,w*.94f,h*.13f,12f,12f,p);color(0xffe8f7f3.toInt());p.textSize=w*.035f;p.textAlign=Paint.Align.CENTER;c.drawText("Tap to place decoration",w*.50f,h*.1f,p);p.textAlign=Paint.Align.LEFT}
        if(!wallpaper&&running){if(state.fps==60)postInvalidateOnAnimation()else postInvalidateDelayed(33)}
    }
}
