package com.example.livingaquarium

import android.content.Context
import android.graphics.*
import android.os.SystemClock
import android.view.*
import kotlin.math.*
import kotlin.random.Random

class AquariumView(context:Context,private val wallpaper:Boolean):View(context) {
    var state=GameState(context,wallpaper)
        private set
    fun switchProfile(master:Boolean){
        if(state.master==master)return
        if(!wallpaper){state.advance();state.save();Profiles.select(context,master)}
        state=GameState(context,wallpaper,master);sceneCache=null
        inspectMode=false;resetFromSave();modeChanged()
    }
    private val art=Art(context)
    private val p=Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
    private data class Swimmer(val id:Long,val kind:Int,var x:Float,var y:Float,var heading:Float,var goal:Float,var timer:Float,var speed:Float,var phase:Float,var face:Float,var rest:Float=0f,var visit:Visit?=null,var habitatCooldown:Float=2f+Random.nextFloat()*6f)
    // Visits are visual simulation state, not save data or a second source of rewards.
    private data class Visit(val index:Int,val id:String,val x:Float,val y:Float,val route:DecorHabitat.Route,
                             var stage:Int=0,var restLeft:Float=route.seconds,var elapsed:Float=0f,var conceal:Float=0f)
    private data class Pellet(var x:Float,var y:Float,val premium:Boolean,var age:Float=0f)
    private data class Spark(val x:Float,val y:Float,var life:Float=1f)
    private data class Falling(val drop:GoldDrop,val x:Float,val y:Float,var age:Float=0f)
    private val fish=mutableListOf<Swimmer>()
    private val pellets=mutableListOf<Pellet>()
    private val sparks=mutableListOf<Spark>()
    private val falling=mutableListOf<Falling>()
    private var knownGold=emptySet<String>()
    private var piles=emptyMap<Int,List<GoldDrop>>()
    private var last=SystemClock.elapsedRealtime()
    private var clock=0f;private var saveClock=0f;private var autoClock=0f
    private var sceneCache:Bitmap?=null;private var night=false;private var renderedTheme="";private var renderedLights=true
    private var rosterKey=""
    private val fishById=mutableMapOf<Long,Pet>()
    private val floorPaint=Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
    private var goldFloor:Bitmap?=null
    private var goldFloorKey=""
    private var pileRevision=0
    private fun refreshPetIndex(){fishById.clear();for(pet in state.pets)if(pet.active)fishById[pet.id]=pet}
    private var placementId:String?=null
    private data class Target(val index:Int=-1,val gearId:String?=null)
    private var selected:Target?=null
    private var draft:Placement?=null
    private var dragOffsetX=0f;private var dragOffsetY=0f
    private var dragging=false
    private var moved=false
    private var downX=0f;private var downY=0f
    var decorateMode=false
        private set
    val selectedName:String? get()=Catalog.get(placementId ?: selectedItem()?.id ?: "")?.name
    val canStoreSelection:Boolean get()=decorateMode&&placementId==null&&selected?.let{it.gearId==null&&it.index in state.placements.indices}==true
    val placingNew:Boolean get()=placementId!=null
    var modeChanged:()->Unit={}
    var inspectMode=false
        set(v){field=v;if(v){endDecorating(false);fish.forEach{if(it.visit!=null)endVisit(it)}};invalidate()}
    private fun item(ref:Target)=if(ref.gearId!=null)state.gearPositions[ref.gearId] else state.placements.getOrNull(ref.index)
    private fun selectedItem()=selected?.let{item(it)}
    private fun objectSize(id:String,w:Float)=w*(if(Catalog.get(id)?.group=="Gear") .145f else .235f)
    private fun objectRadius(id:String,w:Float)=objectSize(id,w)*(if(DecorHabitat.sprite(id))DecorHabitat.scale(id)*.5f else .65f)
    private fun displayY(y:Float)=if(wallpaper)y-.12f*((y-.25f)/.65f).coerceIn(0f,1f) else y
    private fun clamped(id:String,x:Float,y:Float):Placement{
        val edge=if(Catalog.get(id)?.group=="Gear") .075f else .13f
        val half=objectRadius(id,width.toFloat())/height.coerceAtLeast(1)
        val margin=half.coerceIn(.09f,.35f)
        return Placement(id,x.coerceIn(edge,1f-edge),y.coerceIn(margin,1f-margin).coerceAtMost(.93f))
    }
    var inspect:(Long)->Unit={}
    var feedback:(String)->Unit={}
    var sound:(String)->Unit={}
    var changed:()->Unit={}
    var running=true
        set(v){field=v;last=SystemClock.elapsedRealtime();if(v&&!wallpaper)invalidate()}
    init{state.advance();if(!wallpaper){state.refreshProduction();state.save()};syncFish();refreshPiles(false)}
    private fun syncFish(){
        refreshPetIndex();val pets=state.activePets();val key=pets.joinToString(","){it.id.toString()};if(key==rosterKey)return;rosterKey=key
        val pool=fish.toMutableList();fish.clear()
        for(pet in pets){val match=pool.indexOfFirst{it.id==pet.id&&it.kind==pet.kind};if(match>=0)fish.add(pool.removeAt(match))else{
            val k=pet.kind;val a=Random.nextFloat()*6.283f;fish.add(Swimmer(pet.id,k,.17f+Random.nextFloat()*.66f,if(k==7||k==12)(if(wallpaper).74f else .83f) else .19f+Random.nextFloat()*.57f,a,a,1f,Catalog.fish[k].speed*.8f,Random.nextFloat()*6.283f,if(cos(a)>0)1f else -1f))
        }}
    }
    private fun refreshPiles(animate:Boolean){
        val now=System.currentTimeMillis();val keys=state.drops.map{it.key}.toSet()
        falling.removeAll{it.drop.key !in keys}
        if(animate)for(d in state.drops)if(d.key !in knownGold&&now-d.made in 0L..5500L){
            val f=fish.firstOrNull{it.id==d.fishId}
            if(f!=null)falling.add(Falling(d,(f.x-cos(f.heading)*.05f).coerceIn(.07f,.93f),f.y))
        }
        if(knownGold!=keys){pileRevision++};knownGold=keys;piles=state.drops.groupBy{it.slot}
    }
    fun refreshWallpaper(){
        if(!wallpaper)return
        val active=Profiles.active(context)
        if(active!=state.master)switchProfile(active)
        else{state.reload(false);state.advance();syncFish();refreshPiles(true)}
        last=SystemClock.elapsedRealtime();saveClock=0f
    }
    fun sync(){state.advance();syncFish();refreshPiles(true);if(!wallpaper)state.save();invalidate();changed()}
    fun resetFromSave(){fish.clear();rosterKey="__reset__";pellets.clear();sparks.clear();falling.clear();knownGold=emptySet();goldFloorKey="";goldFloor=null;autoClock=0f;cancelPlacement();sync()}
    fun startDecorating(){
        inspectMode=false;decorateMode=true;fish.forEach{if(it.visit!=null)endVisit(it)};selected=null;placementId=null;draft=null;dragging=false
        modeChanged();invalidate()
    }
    fun beginPlacement(id:String){
        if(state.count(id)<1||state.placements.size>=12){feedback(if(state.placements.size>=12)"Maximum 12 decorations" else "Not in inventory");return}
        startDecorating();placementId=id
        feedback("Tap or drag in the tank to place ${Catalog.get(id)?.name}");modeChanged();invalidate()
    }
    fun selectGear(id:String){startDecorating();if(id in state.gear)selected=Target(gearId=id);modeChanged();invalidate()}
    fun selectDecor(id:String){startDecorating();val index=state.placements.indexOfLast{it.id==id};if(index>=0)selected=Target(index);modeChanged();invalidate()}
    private fun endDecorating(notify:Boolean=true){decorateMode=false;placementId=null;selected=null;draft=null;dragging=false;if(notify)modeChanged();invalidate()}
    fun cancelPlacement(){endDecorating()}
    fun storeSelection(){
        val index=selected?.index ?: -1
        if(!canStoreSelection)return
        feedback(state.storeDecorAt(index));selected=null;draft=null;dragging=false;sync();modeChanged()
    }
    private fun handleDecorationTouch(e:MotionEvent):Boolean{
        val x=e.x/width;val y=e.y/height;val w=width.toFloat();val h=height.toFloat()
        when(e.actionMasked){
            MotionEvent.ACTION_DOWN->{
                moved=false;downX=x;downY=y
                val id=placementId
                if(id!=null){draft=clamped(id,x,y);dragOffsetX=0f;dragOffsetY=0f;dragging=true}
                else{
                    // Prefer the currently selected item when overlapping; otherwise take the frontmost object.
                    val refs=state.gearPositions.keys.toList().asReversed().map{Target(gearId=it)}+state.placements.indices.reversed().map{Target(it)}
                    fun hits(ref:Target):Boolean{val d=item(ref) ?: return false;val r=objectRadius(d.id,w);return abs((d.x-x)*w)<=r&&abs((d.y-y)*h)<=r}
                    selected=selected?.takeIf{hits(it)} ?: refs.firstOrNull{hits(it)}
                    val d=selectedItem()
                    if(d!=null){dragOffsetX=d.x-x;dragOffsetY=d.y-y;draft=d;dragging=true}
                    else{draft=null;dragging=false;feedback("Tap an owned decoration or gear to select it")}
                }
                parent?.requestDisallowInterceptTouchEvent(true);modeChanged();invalidate()
            }
            MotionEvent.ACTION_MOVE->if(dragging){
                if(hypot((x-downX)*w,(y-downY)*h)>w*.009f)moved=true
                if(moved||placementId!=null){draft?.let{draft=clamped(it.id,x+dragOffsetX,y+dragOffsetY)};invalidate()}
            }
            MotionEvent.ACTION_UP->{
                val newId=placementId
                if(hypot((x-downX)*w,(y-downY)*h)>w*.009f)moved=true
                val d=draft?.let{if(moved||newId!=null)clamped(it.id,x+dragOffsetX,y+dragOffsetY)else it}
                if(dragging&&d!=null&&(moved||newId!=null)){
                    if(newId!=null){
                        val before=state.placements.size
                        feedback(state.place(newId,d.x,d.y));placementId=null
                        if(state.placements.size>before)selected=Target(state.placements.lastIndex)
                    }else selected?.let{ref->if(ref.gearId!=null)state.moveGear(ref.gearId,d.x,d.y) else state.moveDecor(ref.index,d.x,d.y)}
                }
                dragging=false;draft=null;parent?.requestDisallowInterceptTouchEvent(false);sync();modeChanged()
            }
            MotionEvent.ACTION_CANCEL->{dragging=false;draft=null;parent?.requestDisallowInterceptTouchEvent(false);invalidate();modeChanged()}
        }
        return true
    }
    fun feed(x:Float=.5f,y:Float=.15f,quiet:Boolean=false){
        if(wallpaper)return
        // Inspect is an exclusive mode: no taps, buttons or auto-feeder may create food.
        if(inspectMode||decorateMode){if(!quiet)feedback("Finish inspecting or placing first");return}
        if(pellets.size>36){if(!quiet)feedback("Wait for the fish to finish eating");return}
        if(fish.isEmpty()){if(!quiet)feedback("Add a fish from inventory first");return}
        val premium=state.takeFeed() ?: run{if(!quiet)feedback("Out of food · visit Shop or Care");return}
        repeat(4){pellets.add(Pellet((x+(Random.nextFloat()-.5f)*.09f).coerceIn(.04f,.96f),(y+Random.nextFloat()*.025f).coerceIn(.03f,.86f),premium))}
        if(!quiet)sound("feed");changed();invalidate()
    }
    private fun pileX(slot:Int)=.095f+(slot%6)*.162f
    private fun pileY(slot:Int)=if(wallpaper){if(slot<6).795f else .847f}else{if(slot<6).914f else .967f}
    private fun fallPosition(d:Falling):Pair<Float,Float>{
        val t=(d.age/2.7f).coerceIn(0f,1f);val eased=t*t*(3-2*t)
        return Pair(d.x+(pileX(d.drop.slot)-d.x)*eased,d.y+(pileY(d.drop.slot)-d.y)*t)
    }
    override fun onTouchEvent(e:MotionEvent):Boolean{
        if(wallpaper)return false
        if(decorateMode&&width>0&&height>0)return handleDecorationTouch(e)
        if(e.action==MotionEvent.ACTION_DOWN&&width>0&&height>0){
            val x=e.x/width;val y=e.y/height;val w=width.toFloat();val h=height.toFloat()
            if(inspectMode){
                val f=fish.minByOrNull{hypot((it.x-x)*w,(it.y-y)*h)}
                if(f!=null&&hypot((f.x-x)*w,(f.y-y)*h)<w*.14f){inspect(f.id)}else feedback("Tap directly on a fish")
                return true
            }
            val drop=falling.minByOrNull{val pos=fallPosition(it);hypot((pos.first-x)*w,(pos.second-y)*h)}
            if(drop!=null){val pos=fallPosition(drop);if(hypot((pos.first-x)*w,(pos.second-y)*h)<w*.065f){val result=state.collectDrop(drop.drop.key);if(result.startsWith("+"))sound("gold");feedback(result);refreshPiles(false);changed();invalidate();return true}}
            val slot=piles.keys.minByOrNull{hypot((pileX(it)-x)*w,(pileY(it)-y)*h)}
            if(slot!=null&&hypot((pileX(slot)-x)*w,(pileY(slot)-y)*h)<w*.105f){val result=state.collectSlot(slot);if(result.startsWith("+"))sound("gold");feedback(result);refreshPiles(false);changed();invalidate();return true}
            feed(x,y);return true
        }
        return true
    }
    fun save(){if(!wallpaper){state.advance();state.save()}}
    private fun color(c:Int){p.shader=null;p.color=c;p.style=Paint.Style.FILL}
    private fun visitValid(v:Visit):Boolean{
        val p=state.placements.getOrNull(v.index) ?: return false
        return p.id==v.id&&DecorHabitat.samePosition(p.x,v.x)&&DecorHabitat.samePosition(p.y,v.y)
    }
    private fun endVisit(f:Swimmer){
        f.visit=null;f.habitatCooldown=8f+Random.nextFloat()*12f;f.timer=.4f
    }
    private fun startVisit(f:Swimmer,w:Float,h:Float){
        // One visitor per object, and at most three total, including on the wallpaper.
        if(fish.count{it.visit!=null}>=3)return
        val occupied=fish.mapNotNull{it.visit?.index}.toSet()
        val choices=state.placements.indices.filter{it !in occupied}.shuffled()
        for(i in choices){
            val d=state.placements[i]
            val r=DecorHabitat.route(d.id,f.kind,f.x<d.x) ?: continue
            val side=objectSize(d.id,w)*DecorHabitat.scale(d.id)/w
            val cy=displayY(d.y)
            // Do not visit an object if its usable center is outside the water.
            val midY=cy+r.middle.y*side*w/h
            if(midY !in .08f..(if(wallpaper).86f else .93f))continue
            if((d.x+r.middle.x*side) !in .07f..0.93f)continue
            f.visit=Visit(i,d.id,d.x,d.y,r)
            f.rest=0f
            return
        }
    }
    private fun advanceVisit(f:Swimmer,dt:Float,w:Float,h:Float,feeding:Boolean):Boolean{
        val v=f.visit ?: return false
        if(!visitValid(v)||decorateMode||inspectMode){endVisit(f);return false}
        v.elapsed+=dt
        if(v.elapsed>35f){endVisit(f);return false}
        if(feeding){
            if(v.stage==0){endVisit(f);return false}
            // A hidden fish emerges naturally before swimming to its next meal.
            v.stage=2;v.restLeft=0f
        }
        val route=v.route
        val pt=when(v.stage){0->route.entry;1->route.middle;else->route.exit}
        val span=objectSize(v.id,w)*DecorHabitat.scale(v.id)
        val tx=(v.x+pt.x*span/w).coerceIn(.055f,.945f)
        val ty=(displayY(v.y)+pt.y*span/h).coerceIn(.07f,if(wallpaper).87f else .94f)
        val dx=tx-f.x;val dy=(ty-f.y)*h/w
        val distance=hypot(dx,dy)
        val arrived=distance<.008f
        val resting=v.stage==1&&arrived&&v.restLeft>0f
        if(resting){
            f.speed*=exp(-dt*5f);v.restLeft=(v.restLeft-dt).coerceAtLeast(0f)
            f.phase+=dt*(if(f.kind==8)4f else 2.2f)
        }else if(!arrived){
            f.goal=atan2(dy,dx)
            val da=atan2(sin(f.goal-f.heading),cos(f.goal-f.heading))
            f.heading+=da*(1f-exp(-dt*4f))
            val desired=Catalog.fish[f.kind].speed.coerceIn(.055f,.13f)*(if(feeding)1.3f else if(v.stage==0)1f else .78f)
            f.speed+=(desired-f.speed)*(1f-exp(-dt*4f))
            val travel=min(distance,f.speed*dt)
            f.x+=dx/distance*travel;f.y+=dy/distance*travel*w/h
            f.phase+=dt*(3.4f+30f*f.speed)
        }
        val wanted=cos(f.heading).coerceIn(-1f,1f);f.face+=(wanted-f.face)*(1f-exp(-dt*5f))
        if(route.behavior==DecorHabitat.Behavior.SHELTER){
            val mx=v.x+route.middle.x*span/w;val my=displayY(v.y)+route.middle.y*span/h
            val depth=hypot(f.x-mx,(f.y-my)*h/w)
            val desired=if(v.stage==0)0f else (1f-depth/(span/w*.34f)).coerceIn(0f,1f)
            v.conceal+=(desired-v.conceal)*(1f-exp(-dt*5f))
        }
        if(arrived&&!resting){
            if(v.stage>=2){endVisit(f);return true}
            v.stage++
        }
        return true
    }
    private fun step(dt:Float,w:Float,h:Float){
        clock+=dt;saveClock+=dt
        if(saveClock>=2f){
            saveClock=0f
            if(wallpaper){val active=Profiles.active(context);if(active!=state.master)switchProfile(active) else if(state.reload(false))syncFish()}
            state.advance();if(!wallpaper)state.refreshProduction();refreshPiles(true)
            if(!wallpaper){state.save();changed()}
        }
        falling.forEach{it.age+=dt};falling.removeAll{it.age>=2.7f}
        if(!wallpaper){
            state.activeHunger(dt)
        }
        // Freeze already-dropped pellets and the auto-feeder during inspection.
        // Existing food is preserved and resumes after exiting inspection.
        if(!wallpaper&&!inspectMode&&!decorateMode){
            val iter=pellets.iterator();while(iter.hasNext()){val a=iter.next();a.age+=dt;a.y+=dt*(if(a.premium).035f else .028f);if(a.y>.91f||a.age>25f){iter.remove();state.waste()}}
            if("auto" in state.gear&&state.autoOn){autoClock+=dt;if(autoClock>35f){autoClock=0f;if(state.activePets().any{it.hunger>35}){val d=state.gearPositions["auto"];feed(d?.x ?: .5f,((d?.y ?: .09f)+.05f).coerceAtMost(.78f),true)}}}
        }
        for(f in fish){
            val pet=fishById[f.id] ?: continue
            val s=Catalog.fish[f.kind];val bottom=f.kind==7||f.kind==12;val floor=if(wallpaper).75f else .84f
            f.timer-=dt;f.rest=(f.rest-dt).coerceAtLeast(0f)
            val target=if(!wallpaper&&!inspectMode&&!decorateMode&&pet.hunger>12)pellets.filter{!bottom||it.y>.73f}.minByOrNull{hypot((it.x-f.x)*w,(it.y-f.y)*h)}else null
            f.habitatCooldown-=dt
            if(f.visit==null&&f.habitatCooldown<=0f&&target==null&&!inspectMode&&!decorateMode){
                f.habitatCooldown=4f+Random.nextFloat()*5f
                startVisit(f,w,h)
            }
            if(advanceVisit(f,dt,w,h,target!=null))continue
            if(target!=null){
                f.goal=atan2((target.y-f.y)*h,(target.x-f.x)*w)
                if(hypot((target.x-f.x)*w,(target.y-f.y)*h)<w*.056f){
                    pellets.remove(target);state.eat(f.id,target.premium);sparks.add(Spark(f.x,f.y));state.popMessage()?.let{feedback(it)};changed()
                }
            }else if(f.timer<=0){
                f.goal+=Random.nextFloat()*2.4f-1.2f;f.timer=1.6f+Random.nextFloat()*3.8f
                if(f.kind==8){f.goal=atan2(sin(f.goal)*1.35f,cos(f.goal)*.72f);if(Random.nextFloat()<.35f)f.rest=1.2f+Random.nextFloat()*2.1f}
                if(Random.nextFloat()<.16f&&!bottom){f.rest=.6f+Random.nextFloat()*1.3f}
                // Loose schooling for social species; nearby neighbors align while retaining space.
                if(f.kind==0||f.kind==1||f.kind==3||f.kind==4||f.kind==5||f.kind==6||f.kind==9||f.kind==11){
                    val school=fish.filter{it!==f&&it.kind==f.kind&&hypot(it.x-f.x,(it.y-f.y)*h/w)<.31f}
                    if(school.isNotEmpty()){
                        val vx=school.map{cos(it.heading)}.average().toFloat();val vy=school.map{sin(it.heading)}.average().toFloat()
                        val cx=school.map{it.x}.average().toFloat();val cy=school.map{it.y}.average().toFloat()
                        val toward=atan2((cy-f.y)*h,(cx-f.x)*w)
                        f.goal=atan2(vy*.52f+sin(f.goal)*.28f+sin(toward)*.20f,vx*.52f+cos(f.goal)*.28f+cos(toward)*.20f)
                    }
                }
            }
            if(target==null){
                val radius=s.size*.43f
                val aspect=h/w
                val near=fish.firstOrNull{
                    val dx=it.x-f.x;val dy=(it.y-f.y)*aspect
                    it!==f&&dx*dx+dy*dy<radius*radius
                }
                if(near!=null){
                    val away=atan2((f.y-near.y)*h,(f.x-near.x)*w)
                    f.goal=atan2(sin(f.goal)*.85f+sin(away)*.15f,cos(f.goal)*.85f+cos(away)*.15f)
                }
            }
            if(f.x<.12f||f.x>.88f||(!bottom&&(f.y<.11f||f.y>floor)))f.goal=atan2(((if(bottom)floor else .46f)-f.y)*h,(.5f-f.x)*w)
            if(bottom&&(f.y<floor-.05f||f.y>floor+.05f))f.goal=atan2((floor-f.y)*h,cos(f.heading)*w*.18f)
            val delta=atan2(sin(f.goal-f.heading),cos(f.goal-f.heading));f.heading+=delta*(1f-exp(-dt*2.1f))
            val goalSpeed=s.speed*(if(target!=null)1.5f else if(f.rest>0f).32f else .79f+.15f*sin(clock*.65f+f.phase))*(if(pet.health<45f).6f else 1f)*(1f+pet.rarity.ordinal*.025f)
            f.speed+=(goalSpeed-f.speed)*(1f-exp(-dt*2.6f));f.x=(f.x+cos(f.heading)*f.speed*dt).coerceIn(.075f,.925f);f.y=(f.y+sin(f.heading)*f.speed*dt*w/h).coerceIn(if(bottom)floor-.07f else .07f,if(wallpaper)floor+.055f else .90f)
            f.phase+=dt*(4.2f+36f*f.speed)*(1f+pet.rarity.ordinal*.045f);val wanted=cos(f.heading).coerceIn(-1f,1f);f.face+=(wanted-f.face)*(1f-exp(-dt*5f))
        }
        sparks.forEach{it.life-=dt};sparks.removeAll{it.life<=0f}
    }
    override fun onSizeChanged(w:Int,h:Int,oldw:Int,oldh:Int){super.onSizeChanged(w,h,oldw,oldh);sceneCache=null;goldFloor=null;goldFloorKey=""}
    private fun coin(c:Canvas,x:Float,y:Float,r:Float,rarity:Rarity,flat:Boolean=false){
        val hh=if(flat)r*.48f else r*.84f
        color(0xff8e5a1d.toInt());c.drawOval(x-r,y-hh+r*.18f,x+r,y+hh+r*.18f,p)
        color(Color.WHITE);p.shader=LinearGradient(x,y-hh,x,y+hh,intArrayOf(0xfffff6b0.toInt(),0xffeab34a.toInt(),0xffb87520.toInt()),null,Shader.TileMode.CLAMP);c.drawOval(x-r,y-hh,x+r,y+hh,p);p.shader=null
        color(if(rarity.ordinal>=3)rarity.tint else 0xfffddd83.toInt());p.style=Paint.Style.STROKE;p.strokeWidth=max(1f,r*.16f);c.drawOval(x-r*.73f,y-hh*.73f,x+r*.73f,y+hh*.73f,p);p.style=Paint.Style.FILL
        if(!flat){color(0xff9c641f.toInt());c.drawCircle(x,y,r*.24f,p)}
    }
    private fun drawPiles(c:Canvas,w:Float,h:Float,flying:Set<String>,labels:Boolean){
        for((slot,all) in piles){
            val ds=all.filter{it.key !in flying};if(ds.isEmpty())continue;val total=ds.sumOf{it.amount};val px=pileX(slot)*w;val py=pileY(slot)*h
            val rarity=ds.maxByOrNull{it.rarity.ordinal}?.rarity ?: Rarity.COMMON
            val count=(1+sqrt(ds.size.toFloat())*2).toInt().coerceAtMost(14);val r=w*.017f
            for(i in 0 until count){val cx=px+(i%3-1)*r*.95f;val cy=py-(i/3)*r*.65f;coin(c,cx,cy,r,rarity,true)}
            if(labels){color(0xfff8de91.toInt());p.textSize=w*.026f;p.textAlign=Paint.Align.CENTER;p.typeface=Typeface.DEFAULT_BOLD;c.drawText(total.toString(),px,py-r*(count/3+1),p);p.textAlign=Paint.Align.LEFT}
        }
    }
    private fun drawSwimmer(c:Canvas,f:Swimmer,w:Float,h:Float){
        val pet=fishById[f.id] ?: return
        val s=Catalog.fish[f.kind];val fSign=if(f.face>=0)1f else -1f
        val face=fSign*(.56f+.44f*abs(f.face))
        val v=f.visit
        val perched=v!=null&&v.route.behavior==DecorHabitat.Behavior.PERCH&&v.stage==1&&f.speed<.012f
        val tilt=if(perched)0f else if(f.kind==8)sin(f.heading)*5f else if(f.kind==7||f.kind==12||f.kind==13)0f else (sin(f.heading)*fSign*32f).coerceIn(-36f,36f)
        val size=s.size*w*(1.08f+pet.growth*.002f)
        val conceal=if(!inspectMode&&!decorateMode)v?.conceal ?: 0f else 0f
        // A single cave visitor fades with interior depth. A tiny bounded layer avoids
        // allocating a full-screen compositing surface for this effect.
        val layer=if(conceal>.04f)c.saveLayerAlpha(f.x*w-size,f.y*h-size,f.x*w+size,f.y*h+size,((1f-conceal)*255).toInt().coerceIn(0,255))else -1
        art.fish(c,f.kind,f.x*w,f.y*h,size,f.phase,face,tilt,pet.rarity,state.rarityEffects&&(!wallpaper||state.wallpaperFps!=20),wallpaper)
        if(layer>=0)c.restoreToCount(layer)
        if(inspectMode&&!wallpaper){color(pet.rarity.tint);p.style=Paint.Style.STROKE;p.strokeWidth=max(1f,w*.0025f);c.drawCircle(f.x*w,f.y*h,s.size*w*.65f,p);p.style=Paint.Style.FILL}
    }
    override fun onDraw(c:Canvas){
        super.onDraw(c);val w=width.toFloat();val h=height.toFloat();if(w<1f||h<1f)return
        val now=SystemClock.elapsedRealtime();val dt=((now-last).coerceIn(0,100))/1000f;last=now
        if(running)step(dt,w,h)
        val lamp=state.lampOn&&"lamp" in state.gear
        val chosen=state.backgroundId
        if(sceneCache==null||night!=lamp||renderedTheme!=chosen||renderedLights!=state.lightEffects){
            night=lamp;renderedTheme=chosen;renderedLights=state.lightEffects
            val bw=min(width,720);val bh=(height.toFloat()*bw/width).roundToInt().coerceAtLeast(1)
            sceneCache=art.sceneBitmap(bw,bh,lamp,wallpaper,chosen,state.lightEffects)
        }
        sceneCache?.let{color(Color.WHITE);c.drawBitmap(it,null,RectF(0f,0f,w,h),p)}
        // Varied plants and natural rock silhouettes instead of a row of identical plants.
        val shift=if(wallpaper).12f else 0f
        val still=wallpaper
        if(chosen==Catalog.DEFAULT_BACKGROUND&&!art.hasClassicArtwork()){
        art.decor(c,"plant",w*.045f,h*(.84f-shift),w*.26f,clock*.5f,still)
        art.decor(c,"wood",w*.19f,h*(.89f-shift),w*.25f,clock)
        art.decor(c,"plant",w*.35f,h*(.89f-shift),w*.17f,clock*.5f+2,still)
        art.decor(c,"cave",w*.70f,h*(.91f-shift),w*.18f)
        art.decor(c,"plant",w*.93f,h*(.83f-shift),w*.29f,clock*.5f+4,still)
        }
        // A localized glow follows the installed moonlight lamp, while its existing
        // ambient night palette remains a tank-wide effect.
        if(lamp&&state.lightEffects){
            val d=if(selected==Target(gearId="lamp")&&draft!=null)draft else state.gearPositions["lamp"]
            if(d!=null){
                val lx=d.x*w;val ly=displayY(d.y)*h+w*.055f
                color(Color.WHITE);p.shader=RadialGradient(lx,ly,w*.46f,intArrayOf(0x55b6a8ff,0x18b3bbff,0x00ffffff),null,Shader.TileMode.CLAMP)
                c.drawCircle(lx,ly,w*.46f,p);p.shader=null
            }
        }
        val behindDecor=mutableSetOf<Long>()
        for((i,d) in state.placements.withIndex()){
            // A swimmer passes BEHIND the solid columns/log body and remains visible
            // through their actual transparent openings. It is never drawn twice.
            if(!inspectMode&&!decorateMode)for(f in fish){
                val visit=f.visit ?: continue
                if(visit.index==i&&visit.stage>0&&visit.route.behavior==DecorHabitat.Behavior.PASS&&visitValid(visit)){
                    drawSwimmer(c,f,w,h);behindDecor.add(f.id)
                }
            }
            val draw=if(selected==Target(i)&&draft!=null)draft!! else d
            art.decor(c,draw.id,draw.x*w,displayY(draw.y)*h,objectSize(draw.id,w),clock,still)
        }
        for((id,d) in state.gearPositions){
            if(wallpaper&&!state.gearVisibleOnWallpaper(id))continue
            val draw=if(selected==Target(gearId=id)&&draft!=null)draft!! else d
            art.decor(c,draw.id,draw.x*w,displayY(draw.y)*h,objectSize(draw.id,w),clock,still)
        }
        if(placementId!=null)draft?.let{d->art.decor(c,d.id,d.x*w,d.y*h,objectSize(d.id,w),clock)}
        if(state.bubbles)for(i in 0 until (if(wallpaper&&state.wallpaperFps==20)8 else 19)){val x=((i*37)%97)/97f*w+sin(clock+i)*w*.009f;val y=h*(1f-((clock*(.024f+i%4*.01f)+i*.137f)%1f));val r=w*(.003f+i%3*.002f);color(0x6695efff);p.style=Paint.Style.STROKE;p.strokeWidth=max(1f,w*.0018f);c.drawCircle(x,y,r,p);p.style=Paint.Style.FILL}
        // The air stream follows its installed pump, including when moved.
        val pump=if(selected==Target(gearId="pump")&&draft!=null)draft else state.gearPositions["pump"]
        if(pump!=null&&state.bubbles){for(i in 0..(if(wallpaper&&state.wallpaperFps==20)5 else 12)){
            val t=(clock*(.15f+i%3*.01f)+i/13f)%1f
            val y=(displayY(pump.y)-t*.9f)*h;val x=pump.x*w+sin(t*12+i)*w*.012f
            if(y>0){val r=w*(.0045f+i%4*.0018f);color(0x88b1f4ff.toInt());p.style=Paint.Style.STROKE;p.strokeWidth=max(1f,w*.002f);c.drawCircle(x,y,r,p);p.style=Paint.Style.FILL;color(0xaaccffff.toInt());c.drawCircle(x-r*.35f,y-r*.4f,r*.2f,p)}
        }}
        for(f in fish){
            if(f.id !in behindDecor)drawSwimmer(c,f,w,h)
        }
        if(!inspectMode&&!decorateMode)for(a in pellets){val r=w*(if(a.premium).009f else .006f);color(if(a.premium)0xffe8b365.toInt() else 0xffcfae79.toInt());c.drawCircle(a.x*w,a.y*h,r,p);color(0xfff8dfa1.toInt());c.drawCircle(a.x*w-r*.25f,a.y*h-r*.25f,r*.3f,p)}
        if(state.quality<70f){color(Color.argb(((70f-state.quality)*.8f).toInt(),109,133,78));c.drawRect(0f,0f,w,h,p)}
        val flying=falling.map{it.drop.key}.toHashSet()
        if(wallpaper){
            val key="$pileRevision:"+flying.joinToString(",")
            if(goldFloor==null||goldFloorKey!=key){
                goldFloorKey=key
                val bw=min(width,720);val bh=(height.toFloat()*bw/width).roundToInt().coerceAtLeast(1)
                val b=goldFloor?.takeIf{it.width==bw&&it.height==bh} ?: Bitmap.createBitmap(bw,bh,Bitmap.Config.ARGB_8888)
                b.eraseColor(Color.TRANSPARENT);val layer=Canvas(b);layer.scale(bw/w,bh/h)
                drawPiles(layer,w,h,flying,false);goldFloor=b
            }
            goldFloor?.let{c.drawBitmap(it,null,RectF(0f,0f,w,h),floorPaint)}
        }else drawPiles(c,w,h,flying,true)
        for(f in falling){val pos=fallPosition(f);coin(c,pos.first*w,pos.second*h,w*.024f,f.drop.rarity)}
        for(s in sparks){color(Color.argb((s.life*230).toInt().coerceIn(0,255),246,215,126));p.textSize=w*.034f;p.textAlign=Paint.Align.CENTER;p.typeface=Typeface.DEFAULT_BOLD;c.drawText("+XP",s.x*w,s.y*h-(1-s.life)*w*.09f,p);p.textAlign=Paint.Align.LEFT}
        if(!wallpaper&&decorateMode){
            val d=draft ?: selectedItem()
            if(d!=null){
                val cx=d.x*w;val cy=d.y*h;val r=objectRadius(d.id,w)
                color(0xffc1f8dc.toInt());p.style=Paint.Style.STROKE;p.strokeWidth=max(2f,w*.004f);c.drawRoundRect(cx-r,cy-r,cx+r,cy+r,w*.024f,w*.024f,p);p.style=Paint.Style.FILL
                color(0xe508263b.toInt());c.drawRoundRect(cx-r,cy-r-w*.052f,cx+r,cy-r,w*.012f,w*.012f,p)
                color(0xffe8f7f3.toInt());p.textAlign=Paint.Align.CENTER;p.textSize=w*.026f;p.typeface=Typeface.DEFAULT_BOLD;c.drawText(if(Catalog.get(d.id)?.group=="Gear")"GEAR" else "DECOR",cx,cy-r-w*.014f,p);p.textAlign=Paint.Align.LEFT
            }
        }
        if(!wallpaper&&inspectMode){color(0xd508263b.toInt());c.drawRoundRect(w*.06f,h*.05f,w*.94f,h*.13f,12f,12f,p);color(0xffe8f7f3.toInt());p.textSize=w*.035f;p.textAlign=Paint.Align.CENTER;c.drawText("Inspect mode · feeding paused",w*.50f,h*.1f,p);p.textAlign=Paint.Align.LEFT}
        if(wallpaper&&state.master){color(0xffe6ca89.toInt());p.textSize=w*.024f;p.textAlign=Paint.Align.CENTER;p.typeface=Typeface.DEFAULT_BOLD;c.drawText("MASTER TEST AQUARIUM",w*.5f,h*.12f,p);p.textAlign=Paint.Align.LEFT}
        if(!wallpaper&&running){if(state.fps==60)postInvalidateOnAnimation()else postInvalidateDelayed(33)}
    }
}
