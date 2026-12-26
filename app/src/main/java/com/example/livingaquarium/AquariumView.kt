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
    private data class Swimmer(val id:Long,val kind:Int,var x:Float,var y:Float,var heading:Float,var goal:Float,var timer:Float,var speed:Float,var phase:Float,var face:Float,var rest:Float=0f,var visit:Visit?=null,var habitatCooldown:Float=2f+Random.nextFloat()*6f,var depth:Float=Random.nextFloat(),var burst:Float=0f,var depthGoal:Float=depth,var depthTimer:Float=3f+Random.nextFloat()*5f,var deathPose:Float=0f)
    // Visits are visual simulation state, not save data or a second source of rewards.
    private data class Visit(val index:Int,val id:String,val x:Float,val y:Float,val route:DecorHabitat.Route,val points:List<DecorHabitat.Point>,val approach:List<DecorHabitat.Point>,val test:Boolean=false,
                             var approachIndex:Int=0,var stage:Int=0,var restLeft:Float=route.seconds,var elapsed:Float=0f,var conceal:Float=0f,var progress:Float=0f,var segmentStartX:Float=0f,var segmentStartY:Float=0f)
    private data class DepthNode(val z:Float,val swimmer:Swimmer?=null,val item:Placement?=null)
    private val renderNodes=ArrayList<DepthNode>(60)
    private var solidAspect=-1f
    private var solidPlacements=emptyList<Placement>()
    private var solidGear=emptyMap<String,Placement>()
    private var solidHidden=emptySet<String>()
    private var solids=emptyList<AquariumDepth.Solid>()
    private fun updateSolids(aspect:Float):List<AquariumDepth.Solid>{
        if(aspect!=solidAspect||solidPlacements!=state.placements||solidGear!=state.gearPositions||solidHidden!=state.hiddenWallpaperGear){
            solidAspect=aspect;solidPlacements=state.placements.toList();solidGear=state.gearPositions.toMap()
            solidHidden=state.hiddenWallpaperGear.toSet()
            solids=state.placements.flatMapIndexed{i,d->
                val box=DecorGeometry.bounds(d.copy(y=displayY(d.y)),aspect)
                val z=AquariumDepth.objectZ(d.y)
                if(SideDecor.isSide(d.id)){
                    val root=if(d.x<.5f)DecorGeometry.Box(box.left,box.top,box.left+(box.right-box.left)*.23f,box.bottom) else DecorGeometry.Box(box.right-(box.right-box.left)*.23f,box.top,box.right,box.bottom)
                    listOf(AquariumDepth.Solid(i,z,box,largeOnly=true),AquariumDepth.Solid(i,z,root,strict=true))
                }else if(d.id in listOf("plant","coral","wood","hammock")){
                    // Projected root and solid rock cannot be crossed at ANY depth.
                    // Tiny fish may pass amongst leaves only via their authored route.
                    val root=DecorGeometry.Box(box.left,box.top+(box.bottom-box.top)*.70f,box.right,box.bottom)
                    listOf(AquariumDepth.Solid(i,z,box,largeOnly=true),AquariumDepth.Solid(i,z,root,strict=true))
                }else listOf(AquariumDepth.Solid(i,z,box,strict=true))
            }+state.gearPositions.entries.mapIndexedNotNull{i,e->
                if(wallpaper&&!state.gearVisibleOnWallpaper(e.key))null else AquariumDepth.Solid(-1-i,AquariumDepth.objectZ(e.value.y,true),DecorGeometry.bounds(e.value.copy(y=displayY(e.value.y)),aspect),strict=true)
            }
        }
        return solids
    }
    private fun body(f:Swimmer,pet:Pet)=AquariumDepth.body(f.kind,Catalog.fish[f.kind].size*(1.08f+pet.growth*.002f),f.depth)
    private fun ground(f:Swimmer,pet:Pet,aspect:Float)=TankTerrain.contact(state.backgroundId,wallpaper,f.depth,f.kind,body(f,pet),aspect)
    private fun swimBottom(f:Swimmer,pet:Pet,aspect:Float)=TankTerrain.swimBottom(state.backgroundId,wallpaper,f.depth,body(f,pet),aspect)
    private fun updateDepth(f:Swimmer,pet:Pet,dt:Float,aspect:Float,blockers:List<AquariumDepth.Solid>,feeding:Boolean){
        val visit=f.visit
        f.depthTimer-=dt
        if(f.depthTimer<=0f){
            f.depthGoal=.08f+Random.nextFloat()*.84f
            f.depthTimer=5f+Random.nextFloat()*8f
        }
        val goal=when{
            visit!=null->{
                val z=AquariumDepth.objectZ(visit.y)
                when(visit.route.behavior){
                    DecorHabitat.Behavior.TUNNEL,DecorHabitat.Behavior.SHELTER->if(visit.stage==0||visit.stage==4)z+.19f else z
                    DecorHabitat.Behavior.PASS->z-.17f
                    DecorHabitat.Behavior.PERCH->z+.16f
                }
            }
            feeding&&f.kind!=12->.64f
            else->f.depthGoal
        }
        val safe=AquariumDepth.safeGoal(f.x,f.y*aspect,f.depth,goal,body(f,pet),blockers,visit?.index ?: Int.MIN_VALUE)
        f.depth=AquariumDepth.ease(f.depth,safe,dt,if(visit!=null).95f else if(f.kind==12).22f else .50f)
    }
    /** Block movement into a solid on the same depth plane. Heading and depth
     * both change smoothly; existing collisions can resolve without teleporting. */
    private fun moveFree(f:Swimmer,pet:Pet,nx:Float,ny:Float,aspect:Float,blockers:List<AquariumDepth.Solid>,dt:Float,exclude:Int=Int.MIN_VALUE){
        val b=body(f,pet)
        val floorLimit=if(f.kind==7||f.kind==12)ground(f,pet,aspect)+.025f else swimBottom(f,pet,aspect)
        if(f.y>floorLimit)f.y=floorLimit
        val hit=AquariumDepth.blocked(nx,ny*aspect,f.depth,b,blockers,exclude)
        if(hit==null){f.x=nx;f.y=ny;return}
        if(!hit.strict&&!(hit.largeOnly&&b.large)){f.depthGoal=AquariumDepth.side(f.depth,hit);f.depthTimer=5f}
        val cx=(hit.box.left+hit.box.right)*.5f
        val cy=(hit.box.top+hit.box.bottom)*.5f
        val away=atan2(f.y*aspect-cy,f.x-cx)
        f.goal=away;f.rest=0f
        // If decoration was placed over a fish, let it swim outward.
        if(AquariumDepth.overlaps(f.x,f.y*aspect,b,hit)&&
            hypot(nx-cx,ny*aspect-cy)>hypot(f.x-cx,f.y*aspect-cy)){
            f.x=nx;f.y=ny
        }else f.speed*=exp(-dt*5f)
    }
    private data class Pellet(var x:Float,var y:Float,val premium:Boolean,var age:Float=0f)
    private data class Spark(val x:Float,val y:Float,var life:Float=1f)
    private data class Falling(val drop:GoldDrop,val x:Float,val y:Float,var age:Float=0f)
    private val fish=mutableListOf<Swimmer>()
    private val pellets=mutableListOf<Pellet>()
    private val sparks=mutableListOf<Spark>()
    private val falling=mutableListOf<Falling>()
    private data class Suction(val startX:Float,val startY:Float,val targetX:Float,val targetY:Float,val rarity:Rarity,val delay:Float,var age:Float=0f)
    private val suction=mutableListOf<Suction>()
    private var gearTouch:String?=null
    private var gearDown=0L
    private var gearMoved=false
    private var oldScene:Bitmap?=null
    private var sceneFade=0f
    var gearSettings:(String)->Unit={}

    private var knownGold=emptySet<String>()
    private var piles=emptyMap<Int,List<GoldDrop>>()
    private var last=SystemClock.elapsedRealtime()
    private var clock=0f;private var saveClock=0f;private var autoClock=0f;private var nextHabitatAttempt=0f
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
    private fun objectSize(id:String,w:Float)=w*DecorGeometry.size(id)
    private fun objectRadius(id:String,w:Float)=objectSize(id,w)*(if(DecorHabitat.sprite(id))DecorHabitat.scale(id)*.5f else .65f)
    private fun displayY(y:Float)=if(wallpaper)y-.12f*((y-.25f)/.65f).coerceIn(0f,1f) else y
    fun tankAspect()=if(width>0&&height>0)height.toFloat()/width else 1.5f
    fun wallpaperAspect()=resources.displayMetrics.let{it.heightPixels.toFloat()/it.widthPixels.coerceAtLeast(1)}
    private fun clamped(id:String,x:Float,y:Float)=DecorGeometry.clamp(id,x,y,tankAspect())
    private fun placementFits(d:Placement):Boolean{
        val current=if(placementId==null)selected else null
        val others=state.placements.filterIndexed{i,_->current==null||current.index!=i||current.gearId!=null}+
            state.gearPositions.filterKeys{it!=current?.gearId}.values
        return DecorGeometry.fits(d,others,tankAspect(),wallpaperAspect())
    }
    var inspect:(Long)->Unit={}
    var feedback:(String)->Unit={}
    var sound:(String)->Unit={}
    var changed:()->Unit={}
    var running=true
        set(v){field=v;last=SystemClock.elapsedRealtime();if(v&&!wallpaper)invalidate()}
    init{state.advance();if(!wallpaper){state.refreshProduction();state.save()};syncFish();refreshPiles(false)}
    private fun syncFish(){
        refreshPetIndex();val pets=state.displayPets();val key=pets.joinToString(","){it.id.toString()};if(key==rosterKey)return;rosterKey=key
        val pool=fish.toMutableList();fish.clear()
        for(pet in pets){val match=pool.indexOfFirst{it.id==pet.id&&it.kind==pet.kind};if(match>=0)fish.add(pool.removeAt(match))else{
            val k=pet.kind;val a=Random.nextFloat()*6.283f;val z=.08f+Random.nextFloat()*.84f;fish.add(Swimmer(pet.id,k,.17f+Random.nextFloat()*.66f,if(k==7||k==12)AquariumDepth.floorY(z,wallpaper,k) else .19f+Random.nextFloat()*.57f,a,a,1f,Catalog.fish[k].speed*.8f,Random.nextFloat()*6.283f,if(cos(a)>0)1f else -1f,depth=z))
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
    fun resetFromSave(){fish.clear();rosterKey="__reset__";pellets.clear();sparks.clear();falling.clear();suction.clear();oldScene=null;sceneFade=0f;knownGold=emptySet();goldFloorKey="";goldFloor=null;autoClock=0f;cancelPlacement();sync()}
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
                    fun hits(ref:Target):Boolean{val d=item(ref) ?: return false;val b=DecorGeometry.bounds(d,h/w);return x in b.left..b.right&&(y*h/w) in b.top..b.bottom}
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
                    if(!placementFits(d)){
                        feedback("Too close to another item · leave a clear gap")
                    }else if(newId!=null){
                        val before=state.placements.size
                        feedback(state.place(newId,d.x,d.y,tankAspect(),wallpaperAspect()))
                        if(state.placements.size>before){placementId=null;selected=Target(state.placements.lastIndex)}
                    }else selected?.let{ref->
                        val ok=if(ref.gearId!=null)state.moveGear(ref.gearId,d.x,d.y,tankAspect(),wallpaperAspect()) else state.moveDecor(ref.index,d.x,d.y,tankAspect(),wallpaperAspect())
                        if(!ok)feedback("Position blocked · previous placement kept")
                    }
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
        if(state.activePets().isEmpty()){if(!quiet)feedback("Add a fish from inventory first");return}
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
    fun gearAction(id:String){
        if(wallpaper||inspectMode||decorateMode||id !in state.gear)return
        state.advance()
        when(id){
            "lamp"->{state.lampOn=!state.lampOn;sound("tap");feedback(if(state.lampOn)"Moonlight on" else "Daylight on")}
            "pump"->{state.pumpOn=!state.pumpOn;sound("tap");feedback(if(state.pumpOn)"Air pump on" else "Air pump off")}
            "filter"->{sound("tap");feedback("Water filter active · Water ${state.quality.toInt()}% · ${Ecosystem.waterStatus(state.quality)}")}
            "auto"->{val d=state.gearPositions[id] ?: return;feed(d.x,(d.y+.05f).coerceAtMost(.78f));autoClock=0f}
            "collector"->{
                val d=state.gearPositions[id] ?: return
                refreshPiles(true)
                val flying=falling.map{it.drop.key}.toSet()
                val candidates=mutableListOf<Suction>()
                for((slot,group) in piles){
                    val settled=group.filter{it.key !in flying}
                    repeat(min(3,settled.size)){i->candidates.add(Suction(pileX(slot)+i*.009f,pileY(slot),d.x,(d.y-.055f).coerceAtLeast(.05f),settled[i].rarity,i*.11f))}
                }
                for(f in falling.take(30)){val pos=fallPosition(f);candidates.add(Suction(pos.first,pos.second,d.x,(d.y-.055f).coerceAtLeast(.05f),f.drop.rarity,.08f))}
                // Atomic credit and removal; the particles are presentation only.
                val result=state.collectAll()
                if(result.startsWith("+")){suction.addAll(candidates.take(36));sound("gold")}
                feedback(result);refreshPiles(false)
            }
        }
        state.save();changed();invalidate()
    }
    override fun onTouchEvent(e:MotionEvent):Boolean{
        if(wallpaper)return false
        if(decorateMode&&width>0&&height>0){gearTouch=null;return handleDecorationTouch(e)}
        if(gearTouch!=null&&e.action!=MotionEvent.ACTION_DOWN){
            if(e.action==MotionEvent.ACTION_MOVE&&hypot(e.x-downX,e.y-downY)>width*.045f)gearMoved=true
            if(e.action==MotionEvent.ACTION_UP){val id=gearTouch!!;gearTouch=null
                if(!gearMoved&&!inspectMode){if(SystemClock.elapsedRealtime()-gearDown>=500L)gearSettings(id) else gearAction(id)}
            }else if(e.action==MotionEvent.ACTION_CANCEL)gearTouch=null
            return true
        }
        if(e.action==MotionEvent.ACTION_DOWN&&width>0&&height>0){
            val x=e.x/width;val y=e.y/height;val w=width.toFloat();val h=height.toFloat()
            if(inspectMode){
                val f=fish.filter{hypot((it.x-x)*w,(it.y-y)*h)<w*max(.04f,Catalog.fish[it.kind].size*AquariumDepth.scale(it.depth)*.72f)}
                    .maxByOrNull{it.depth}
                if(f!=null){inspect(f.id)}else feedback("Tap directly on a fish")
                return true
            }
            val gearHit=state.gearPositions.values.firstOrNull{d->
                val b=DecorGeometry.bounds(d,h/w);x in b.left..b.right&&y*h/w in b.top..b.bottom
            }
            if(gearHit!=null){gearTouch=gearHit.id;gearDown=SystemClock.elapsedRealtime();gearMoved=false;downX=e.x;downY=e.y;return true}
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
        f.visit?.let{f.depthGoal=(AquariumDepth.objectZ(it.y)+if(it.route.behavior==DecorHabitat.Behavior.PASS)-.20f else .20f).coerceIn(AquariumDepth.MIN,AquariumDepth.MAX);f.depthTimer=4f};f.visit=null;f.habitatCooldown=6f+Random.nextFloat()*9f;f.timer=.4f
    }
    // Use a small visibility graph to reach the entrance without crossing OTHER
    // accessories. The route inside the reserved habitat is explicitly authored.
    private fun approachPath(f:Swimmer,pet:Pet,target:DecorHabitat.Point,index:Int,aspect:Float):List<DecorHabitat.Point>?{
        val blockers=updateSolids(aspect).filter{it.index!=index}
        val envelope=body(f,pet)
        val start=DecorHabitat.Point(f.x,f.y)
        val nodes=mutableListOf(start,target)
        fun pointClear(p:DecorHabitat.Point)=p.x in .06f.. .94f&&p.y in .065f.. .96f&&AquariumDepth.blocked(p.x,p.y*aspect,f.depth,envelope,blockers)==null
        fun distance(a:DecorHabitat.Point,b:DecorHabitat.Point)=hypot(a.x-b.x,(a.y-b.y)*aspect)
        fun clear(a:DecorHabitat.Point,b:DecorHabitat.Point):Boolean{
            val count=ceil(distance(a,b)/.022f).toInt().coerceAtLeast(1)
            for(i in 1..count){val t=i.toFloat()/count;if(!pointClear(DecorHabitat.Point(a.x+(b.x-a.x)*t,a.y+(b.y-a.y)*t)))return false}
            return true
        }
        if(clear(start,target))return listOf(target)
        for(s in blockers.sortedBy{b->min(hypot((b.box.left+b.box.right)*.5f-f.x,(b.box.top+b.box.bottom)*.5f-f.y*aspect),hypot((b.box.left+b.box.right)*.5f-target.x,(b.box.top+b.box.bottom)*.5f-target.y*aspect))}.take(if(wallpaper)4 else 7)){
            val b=s.box
            for(x in listOf(b.left-envelope.hx-.018f,b.right+envelope.hx+.018f))for(y in listOf((b.top-envelope.hy-.018f)/aspect,(b.bottom+envelope.hy+.018f)/aspect)){
                val n=DecorHabitat.Point(x,y);if(pointClear(n))nodes.add(n)
            }
        }
        if(wallpaper){
            val bend=nodes.drop(2).sortedBy{distance(start,it)+distance(it,target)}.firstOrNull{clear(start,it)&&clear(it,target)}
            return bend?.let{listOf(it,target)}
        }
        val dist=FloatArray(nodes.size){Float.POSITIVE_INFINITY};dist[0]=0f
        val previous=IntArray(nodes.size){-1};val used=BooleanArray(nodes.size)
        repeat(nodes.size){
            val i=nodes.indices.filter{!used[it]}.minByOrNull{dist[it]} ?: return@repeat
            if(!dist[i].isFinite())return@repeat
            used[i]=true
            if(i==1){val path=mutableListOf<DecorHabitat.Point>();var at=1;while(at>0){path.add(nodes[at]);at=previous[at]};return path.reversed()}
            for(j in nodes.indices)if(!used[j]){
                val cost=dist[i]+distance(nodes[i],nodes[j])
                if(cost<dist[j]&&clear(nodes[i],nodes[j])){dist[j]=cost;previous[j]=i}
            }
        }
        return null
    }
    private fun startVisit(f:Swimmer,w:Float,h:Float,only:String?=null,test:Boolean=false):Boolean{
        if(fish.count{it.visit!=null}>=3)return false
        val occupied=fish.mapNotNull{it.visit?.index}.toSet()
        val pet=fishById[f.id] ?: return false
        val aspect=h/w
        val choices=state.placements.indices.filter{it !in occupied&&(only==null||state.placements[it].id==only)}
            .shuffled().sortedBy{if(state.placements[it].id=="tunnel")0 else if(state.placements[it].id=="cave")1 else 2}
        for(i in choices){
            val d=state.placements[i]
            val left=if(SideDecor.isSide(d.id))d.x<.5f else f.x<d.x
            val r=DecorHabitat.route(d.id,f.kind,left,Catalog.fish[f.kind].size*(1.08f+pet.growth*.002f)) ?: continue
            val span=DecorGeometry.size(d.id)*DecorHabitat.scale(d.id)
            val cy=displayY(d.y)
            val enclosed=r.behavior==DecorHabitat.Behavior.TUNNEL||r.behavior==DecorHabitat.Behavior.SHELTER
            val pts=r.points.map{pt->DecorHabitat.Point(d.x+pt.x*span,cy+pt.y*span/aspect)}.toMutableList()
            val box=DecorGeometry.bounds(d.copy(y=cy),aspect)
            if(enclosed){
                // Bottom habitats can project onto the sand. Their actual aperture
                // remains valid. Approach from above in front, not through the sand.
                for(k in listOf(0,pts.lastIndex)){
                    val portal=pts[if(k==0)1 else pts.lastIndex-1]
                    val bb=body(f,pet)
                    val y=min(swimBottom(f,pet,aspect),(box.top-bb.hy-.016f)/aspect).coerceAtLeast(.08f)
                    pts[k]=DecorHabitat.Point(portal.x.coerceIn(.08f,.92f),y)
                }
                if(pts.drop(1).dropLast(1).any{it.x !in .04f.. .96f||it.y !in .07f.. .98f})continue
            }else{
                for(k in pts.indices)pts[k]=DecorHabitat.Point(pts[k].x.coerceIn(.065f,.935f),pts[k].y.coerceIn(.065f,.94f))
                if(pts[pts.size/2].y>swimBottom(f,pet,aspect)&&f.kind!=7)continue
            }
            val path=approachPath(f,pet,pts.first(),i,aspect) ?: continue
            // Reserve only routes whose projected entrance/exit aren't obstructed.
            val blockers=updateSolids(aspect)
            if(pts.any{AquariumDepth.blocked(it.x,it.y*aspect,f.depth,body(f,pet),blockers,i)!=null})continue
            f.visit=Visit(i,d.id,d.x,d.y,r,pts,path,test,segmentStartX=f.x,segmentStartY=f.y)
            f.rest=0f
            return true
        }
        return false
    }
    fun testHabitat(id:String):String{
        if(!state.master||wallpaper)return "Master Mode only"
        if(state.placements.none{it.id==id})return "Place ${Catalog.get(id)?.name} first"
        if(width<=0||height<=0)return "Open the tank and retry"
        inspectMode=false;endDecorating(false);fish.forEach{if(it.visit!=null)endVisit(it)}
        val w=width.toFloat();val h=height.toFloat()
        fun suitable()=fish.filter{f->fishById[f.id]?.let{!it.dead&&it.health>=45f&&it.illness==null&&DecorHabitat.route(id,f.kind,true)!=null}==true}.sortedBy{f->state.placements.filter{it.id==id}.minOf{d->hypot(f.x-d.x,(f.y-d.y)*h/w)}}
        var candidates=suitable()
        if(candidates.isEmpty()&&state.activePets().size<state.capacity()){state.masterSpawn(0,Rarity.COMMON);syncFish();candidates=suitable()}
        val f=candidates.firstOrNull{startVisit(it,w,h,id,true)} ?: return "No clear route. Add a healthy small fish or move nearby equipment."
        return "Testing ${Catalog.get(id)?.name} with ${Catalog.fish[f.kind].name} #${f.id}"
    }
    private fun advanceVisit(f:Swimmer,pet:Pet,dt:Float,w:Float,h:Float,feeding:Boolean,blockers:List<AquariumDepth.Solid>):Boolean{
        val v=f.visit ?: return false
        if(!visitValid(v)||decorateMode||inspectMode){endVisit(f);return false}
        v.elapsed+=dt
        if(v.elapsed>65f){endVisit(f);return false}
        if(feeding&&!v.test){
            if(v.stage==0){endVisit(f);return false}
            // Finish the connected route rather than teleporting through solid walls.
            v.restLeft=0f
        }
        val route=v.route
        val pt=if(v.stage==0)v.approach[v.approachIndex] else v.points[v.stage]
        val tx=pt.x
        val ty=pt.y
        val dx=tx-f.x;val dy=(ty-f.y)*h/w
        val distance=hypot(dx,dy)
        val total=hypot(tx-v.segmentStartX,(ty-v.segmentStartY)*h/w).coerceAtLeast(.008f)
        v.progress=(1f-distance/total).coerceIn(0f,1f)
        val arrived=distance<.006f
        val approachZ=AquariumDepth.objectZ(v.y)+if(route.behavior==DecorHabitat.Behavior.PASS)-.17f else .19f
        val liningUp=v.stage==0&&v.approachIndex==v.approach.lastIndex&&abs(f.depth-approachZ.coerceIn(AquariumDepth.MIN,AquariumDepth.MAX))>.055f
        val resting=v.stage==route.restIndex&&arrived&&v.restLeft>0f
        if(resting){
            f.speed*=exp(-dt*6f);v.restLeft=(v.restLeft-dt).coerceAtLeast(0f)
            f.phase+=dt*(if(f.kind==8)4f else 1.8f)
        }else if(!arrived){
            f.goal=atan2(dy,dx)
            val da=atan2(sin(f.goal-f.heading),cos(f.goal-f.heading))
            f.heading+=da*(1f-exp(-dt*3.6f))
            val desired=Catalog.fish[f.kind].speed.coerceIn(.047f,.13f)*(if(feeding)1.35f else if(v.stage==0)1f else .73f)
            f.speed+=(desired-f.speed)*(1f-exp(-dt*4f))
            val travel=min(distance,f.speed*dt)
            val nx=f.x+dx/distance*travel;val ny=f.y+dy/distance*travel*w/h
            // The reserved route may intersect only its own habitat, never other solids.
            val hit=AquariumDepth.blocked(nx,ny*h/w,f.depth,body(f,pet),blockers,v.index)
            if(hit!=null){endVisit(f);f.depthGoal=AquariumDepth.side(f.depth,hit);return false}
            f.x=nx;f.y=ny
            f.phase+=dt*CreatureMotion.phaseRate(f.kind,f.speed)
        }
        val wanted=cos(f.heading).coerceIn(-1f,1f)
        f.face+=(wanted-f.face)*(1f-exp(-dt*5f))
        // Enter through the actual mouth, move through a distinct interior, emerge
        // through the other mouth (or the same mouth for a cave). Perspective
        // shrinks the fish as it turns into the opening; the solid wall hides it.
        if(route.behavior==DecorHabitat.Behavior.TUNNEL||route.behavior==DecorHabitat.Behavior.SHELTER){
            val t=v.progress*v.progress*(3f-2f*v.progress)
            v.conceal=when(v.stage){0->0f;1->.45f*t;2->.45f+.55f*t;3->1f-.55f*t;else->.45f*(1f-t)}
        }
        if(arrived&&!resting&&!liningUp){
            if(v.stage==0&&v.approachIndex<v.approach.lastIndex){v.approachIndex++;v.segmentStartX=f.x;v.segmentStartY=f.y;return true}
            if(v.stage>=route.points.lastIndex){endVisit(f);return true}
            v.stage++;v.segmentStartX=f.x;v.segmentStartY=f.y;v.progress=0f
        }
        return true
    }
    /** Starfish stay on the sand plane, moving slowly with fivefold body symmetry.
     * Their heading rotates only in that plane and they never flip on two arms. */
    private fun crawlStarfish(f:Swimmer,pet:Pet,dt:Float,w:Float,h:Float,target:Pellet?,blockers:List<AquariumDepth.Solid>){
        val aspect=h/w;val floor=ground(f,pet,aspect)
        f.timer-=dt;f.rest=(f.rest-dt).coerceAtLeast(0f)
        if(f.timer<=0f){
            f.goal+=Random.nextFloat()*1.2f-.6f;f.timer=4f+Random.nextFloat()*6f
            if(Random.nextFloat()<.38f)f.rest=2f+Random.nextFloat()*4f
        }
        if(target!=null){
            f.goal=atan2((target.y.coerceIn(floor-.035f,floor+.035f)-f.y)*aspect,target.x-f.x)
            if(hypot(target.x-f.x,(target.y-f.y)*aspect)<.044f){pellets.remove(target);state.eat(f.id,target.premium);sparks.add(Spark(f.x,f.y));changed()}
        }else if(f.x<.12f||f.x>.88f||f.y<floor-.035f||f.y>floor+.035f){
            f.goal=atan2((floor-f.y)*aspect,.5f-f.x)
        }
        // Stay on substrate, and steer around the footprints of bottom ornaments.
        val delta=atan2(sin(f.goal-f.heading),cos(f.goal-f.heading))
        f.heading+=delta*(1f-exp(-dt*.85f))
        val speed=(if(target!=null).017f else if(f.rest>0f)0f else .009f+.002f*sin(clock*.8f+f.phase))*Ecosystem.activity(pet)
        f.speed+=(speed-f.speed)*(1f-exp(-dt*2f));f.speed=min(f.speed,.019f)
        val nx=(f.x+cos(f.heading)*f.speed*dt).coerceIn(.075f,.925f)
        val ny=(f.y+(floor-f.y)*(1f-exp(-dt*.9f))+sin(f.heading)*f.speed*dt*.16f/aspect).coerceIn(floor-.022f,floor+.022f)
        moveFree(f,pet,nx,ny,aspect,blockers,dt)
        f.phase+=dt*CreatureMotion.phaseRate(12,f.speed)*Ecosystem.activity(pet);f.face=1f
    }
    private fun step(dt:Float,w:Float,h:Float){
        clock+=dt;saveClock+=dt
        if(saveClock>=2f){
            saveClock=0f
            if(wallpaper){val active=Profiles.active(context);if(active!=state.master)switchProfile(active) else if(state.reload(false))syncFish()}
            state.advance();syncFish();if(!wallpaper)state.refreshProduction();refreshPiles(true)
            if(!wallpaper){state.save();changed()}
        }
        falling.forEach{it.age+=dt};falling.removeAll{it.age>=2.7f};suction.forEach{it.age+=dt};suction.removeAll{it.age>=1.35f+it.delay}
        // Freeze already-dropped pellets and the auto-feeder during inspection.
        // Existing food is preserved and resumes after exiting inspection.
        if(!wallpaper&&!inspectMode&&!decorateMode){
            val iter=pellets.iterator();while(iter.hasNext()){val a=iter.next();a.age+=dt;a.y+=dt*(if(a.premium).035f else .028f);if(a.y>.91f||a.age>25f){iter.remove();state.waste()}}
            if("auto" in state.gear&&state.autoOn){autoClock+=dt;if(autoClock>35f){autoClock=0f;if(state.activePets().any{it.hunger>35}){val d=state.gearPositions["auto"];feed(d?.x ?: .5f,((d?.y ?: .09f)+.05f).coerceAtMost(.78f),true)}}}
        }
        // Build the floor obstacles once per frame, not once per starfish.
        val blockers=updateSolids(h/w)
        for(f in fish){
            val pet=fishById[f.id] ?: continue
            val s=Catalog.fish[f.kind];val bottom=f.kind==7||f.kind==12;val aspect=h/w
            if(pet.dead){
                f.visit=null;f.speed=0f;f.deathPose=(f.deathPose+dt*.55f).coerceAtMost(1f)
                val targetY=if(bottom)ground(f,pet,aspect) else max(.055f,body(f,pet).hy/aspect+.012f)
                val nextY=f.y+(targetY-f.y)*(1f-exp(-dt*.16f))
                val hit=AquariumDepth.blocked(f.x,nextY*aspect,f.depth,body(f,pet),blockers)
                if(hit==null)f.y=nextY else {
                    val side=if(f.x<(hit.box.left+hit.box.right)*.5f)-1f else 1f
                    val edge=body(f,pet).hx.coerceIn(.075f,.25f)
                    f.x=(f.x+side*dt*.055f).coerceIn(edge,1f-edge)
                }
                continue
            }
            val motion=CreatureMotion.profile(f.kind)
            val floor=if(bottom)ground(f,pet,aspect) else swimBottom(f,pet,aspect)
            if(f.kind!=12){f.timer-=dt;f.rest=(f.rest-dt).coerceAtLeast(0f)}
            f.burst=(f.burst-dt).coerceAtLeast(0f)
            val target=if(!wallpaper&&!inspectMode&&!decorateMode&&pet.hunger>12&&!(pet.illness==Illness.DIGESTIVE&&pet.hunger<65f))pellets.filter{
                if(bottom)it.y>=TankTerrain.horizon(state.backgroundId,wallpaper)-.07f
                else it.y<=floor+(body(f,pet).hy/h*w)*.65f
            }.minByOrNull{hypot((it.x-f.x)*w,(it.y-f.y)*h)}else null
            updateDepth(f,pet,dt,h/w,blockers,target!=null)
            if(f.kind==12){crawlStarfish(f,pet,dt,w,h,target,blockers);continue}
            f.habitatCooldown-=dt
            if(f.visit==null&&pet.health>=45f&&(pet.illness==null||pet.treatmentHours>0f)&&f.habitatCooldown<=0f&&clock>=nextHabitatAttempt&&target==null&&!inspectMode&&!decorateMode){
                f.habitatCooldown=4f+Random.nextFloat()*5f;nextHabitatAttempt=clock+.4f
                startVisit(f,w,h)
            }
            if(pet.illness!=null&&pet.treatmentHours<=0f&&f.visit?.stage==0)endVisit(f)
            if(pet.illness!=null&&pet.treatmentHours<=0f)f.visit?.restLeft=0f
            if(advanceVisit(f,pet,dt,w,h,target!=null,blockers))continue
            if(target!=null){
                f.goal=atan2((target.y-f.y)*h,(target.x-f.x)*w)
                if(hypot((target.x-f.x)*w,(target.y-f.y)*h)<w*.056f){
                    pellets.remove(target);state.eat(f.id,target.premium);sparks.add(Spark(f.x,f.y));state.popMessage()?.let{feedback(it)};changed()
                }
            }else if(f.timer<=0){
                f.goal+=(Random.nextFloat()*2f-1f)*motion.wander;f.timer=motion.period*(.7f+Random.nextFloat()*.65f)
                if(f.kind==8)f.goal=atan2(sin(f.goal)*1.35f,cos(f.goal)*.72f)
                if(f.kind==13)f.goal=atan2(sin(f.goal)*1.6f,cos(f.goal)*.4f)
                if(f.kind==7&&Random.nextFloat()<.18f)f.burst=1.1f
                if(Random.nextFloat()<motion.pauseChance+(if(pet.illness!=null).45f else 0f))f.rest=motion.pauseMin+Random.nextFloat()*(motion.pauseMax-motion.pauseMin)
                // Loose schooling for social species; nearby neighbors align while retaining space.
                if(motion.schooling>0f){
                    val school=fish.filter{it!==f&&fishById[it.id]?.dead!=true&&it.visit==null&&it.kind==f.kind&&abs(it.depth-f.depth)<.27f&&hypot(it.x-f.x,(it.y-f.y)*h/w)<.31f}
                    if(school.isNotEmpty()){
                        val vx=school.map{cos(it.heading)}.average().toFloat();val vy=school.map{sin(it.heading)}.average().toFloat()
                        val cx=school.map{it.x}.average().toFloat();val cy=school.map{it.y}.average().toFloat()
                        val toward=atan2((cy-f.y)*h,(cx-f.x)*w)
                        val align=motion.schooling*.70f;val cohesion=motion.schooling*.25f;val own=1f-align-cohesion
                        f.goal=atan2(vy*align+sin(f.goal)*own+sin(toward)*cohesion,vx*align+cos(f.goal)*own+cos(toward)*cohesion)
                    }
                }
            }
            if(target==null){
                val radius=s.size*AquariumDepth.scale(f.depth)*.83f
                val aspect=h/w
                val near=fish.firstOrNull{
                    val dx=it.x-f.x;val dy=(it.y-f.y)*aspect
                    it!==f&&fishById[it.id]?.dead!=true&&abs(it.depth-f.depth)<.20f&&run{val r=max(radius,Catalog.fish[it.kind].size*AquariumDepth.scale(it.depth)*.65f);dx*dx+dy*dy<r*r}
                }
                if(near!=null){
                    val away=atan2((f.y-near.y)*h,(f.x-near.x)*w)
                    f.depthGoal=(f.depth+if(f.depth>=near.depth).24f else -.24f).coerceIn(AquariumDepth.MIN,AquariumDepth.MAX)
                    f.depthTimer=4f
                    val avoid=if(Catalog.fish[near.kind].size>s.size*1.3f).38f else .24f
                    f.goal=atan2(sin(f.goal)*(1f-avoid)+sin(away)*avoid,cos(f.goal)*(1f-avoid)+cos(away)*avoid)
                }
            }
            if(f.x<max(.12f,body(f,pet).hx+TankTerrain.inset(state.backgroundId,wallpaper,f.y)+.015f)||f.x>1f-max(.12f,body(f,pet).hx+TankTerrain.inset(state.backgroundId,wallpaper,f.y)+.015f)||(!bottom&&(f.y<.11f||f.y>=floor-.012f)))f.goal=atan2(((if(bottom)floor else .46f)-f.y)*h,(.5f-f.x)*w)
            if(bottom&&f.burst<=0f&&(f.y<floor-.035f||f.y>floor+.035f))f.goal=atan2((floor-f.y)*h,cos(f.heading)*w*.18f)
            if(pet.illness==Illness.GILL_STRESS&&!bottom&&target==null&&f.y>.24f)f.goal=atan2(-.18f,cos(f.heading)*.12f)
            val delta=atan2(sin(f.goal-f.heading),cos(f.goal-f.heading));f.heading+=delta*(1f-exp(-dt*motion.turn))
            val goalSpeed=s.speed*(if(target!=null)1.45f else if(f.burst>0f)1.7f else if(f.rest>0f).13f else motion.cruise*CreatureMotion.thrust(f.kind,f.phase,clock))*Ecosystem.activity(pet)*(1f+pet.rarity.ordinal*.025f)
            f.speed+=(goalSpeed-f.speed)*(1f-exp(-dt*2.6f))
            val edge=(body(f,pet).hx+TankTerrain.inset(state.backgroundId,wallpaper,f.y)).coerceIn(.075f,.38f)
            val nx=(f.x+cos(f.heading)*f.speed*dt).coerceIn(edge,1f-edge)
            val top=max(.06f,body(f,pet).hy/aspect+.008f)
            val limit=if(bottom)ground(f,pet,aspect) else swimBottom(f,pet,aspect)
            val ny=(f.y+sin(f.heading)*f.speed*dt*w/h).coerceIn(if(bottom)(limit-.14f).coerceAtLeast(top) else top,limit.coerceAtLeast(top))
            moveFree(f,pet,nx,ny,h/w,blockers,dt)
            f.phase+=dt*CreatureMotion.phaseRate(f.kind,f.speed)*(1f+pet.rarity.ordinal*.045f)*Ecosystem.activity(pet);val wanted=if(f.kind==13)1f else cos(f.heading).coerceIn(-1f,1f);f.face+=(wanted-f.face)*(1f-exp(-dt*5f))
        }
        sparks.forEach{it.life-=dt};sparks.removeAll{it.life<=0f}
    }
    override fun onSizeChanged(w:Int,h:Int,oldw:Int,oldh:Int){super.onSizeChanged(w,h,oldw,oldh);sceneCache=null;oldScene=null;sceneFade=0f;goldFloor=null;goldFloorKey=""}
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
        val v=f.visit
        val perched=v!=null&&v.route.behavior==DecorHabitat.Behavior.PERCH&&v.stage==v.route.restIndex&&f.speed<.012f
        val tilt=when{
            pet.dead->if(f.kind==7||f.kind==12)0f else 180f*f.deathPose
            f.kind==12->f.heading*180f/PI.toFloat()
            f.kind==13->sin(f.heading)*-5f
            perched->0f
            f.kind==8->sin(f.heading)*5f
            f.kind==7->if(f.burst>0f)(sin(f.heading)*fSign*18f) else 0f
            else->(sin(f.heading)*fSign*28f+(if(pet.illness==Illness.FIN_ROT)sin(clock*2.1f+f.phase)*4f else 0f)).coerceIn(-32f,32f)
        }
        val inside=v!=null&&(v.route.behavior==DecorHabitat.Behavior.TUNNEL||v.route.behavior==DecorHabitat.Behavior.SHELTER)&&!inspectMode&&!decorateMode
        val conceal=if(inside)v!!.conceal else 0f
        if(inside&&conceal>.995f)return
        val baseSize=s.size*w*(1.08f+pet.growth*.002f)*AquariumDepth.scale(f.depth)
        val size=baseSize*(1f-.50f*conceal)
        val face=if(f.kind==12||f.kind==13)1f else fSign*(.56f+.44f*abs(f.face))*(1f-.72f*conceal)
        if(f.kind==12){
            color(0x55061125);c.drawOval(f.x*w-size*.49f,f.y*h-size*.13f,f.x*w+size*.49f,f.y*h+size*.21f,p)
        }
        // Only the near-mouth part of an underground visit is drawn in the
        // aperture, not the whole fish behind a transparent PNG.
        val clip=if(inside&&v!=null&&(v.stage==2||v.stage==3||conceal>.30f)){
            val portal=v.route.points[if(v.stage<=2)1 else 3]
            val span=objectSize(v.id,w)*DecorHabitat.scale(v.id)
            val cx=v.x*w;val cy=displayY(v.y)*h
            val token=c.save();val path=Path()
            for((i,pt) in DecorHabitat.opening(v.id,portal).withIndex()){
                val px=cx+pt.x*span;val py=cy+pt.y*span
                if(i==0)path.moveTo(px,py)else path.lineTo(px,py)
            }
            path.close();c.clipPath(path);token
        }else -1
        val layer=if(conceal>.04f)c.saveLayerAlpha(f.x*w-baseSize,f.y*h-baseSize,f.x*w+baseSize,f.y*h+baseSize,((1f-conceal)*255).toInt().coerceIn(0,255))else -1
        art.fish(c,f.kind,f.x*w,f.y*h,size,f.phase,face,tilt,pet.rarity,state.rarityEffects&&!pet.dead&&pet.illness==null&&(!wallpaper||state.wallpaperFps!=20),wallpaper,AquariumDepth.haze(f.depth),if(pet.dead)1f else (1f-Ecosystem.activity(pet)),if(pet.dead)null else pet.illness)
        if(layer>=0)c.restoreToCount(layer)
        if(clip>=0)c.restoreToCount(clip)
        if(inspectMode&&!wallpaper){color(pet.rarity.tint);p.style=Paint.Style.STROKE;p.strokeWidth=max(1f,w*.0025f);c.drawCircle(f.x*w,f.y*h,baseSize*.65f,p);p.style=Paint.Style.FILL}
    }
    override fun onDraw(c:Canvas){
        super.onDraw(c);val w=width.toFloat();val h=height.toFloat();if(w<1f||h<1f)return
        val now=SystemClock.elapsedRealtime();val dt=((now-last).coerceIn(0,100))/1000f;last=now
        if(running)step(dt,w,h)
        val lamp=state.lampOn&&"lamp" in state.gear
        val chosen=state.backgroundId
        if(sceneCache==null||night!=lamp||renderedTheme!=chosen||renderedLights!=state.lightEffects){
            if(sceneCache!=null&&night!=lamp&&renderedTheme==chosen){oldScene=sceneCache;sceneFade=1f}else{oldScene=null;sceneFade=0f}
            night=lamp;renderedTheme=chosen;renderedLights=state.lightEffects
            val bw=min(width,720);val bh=(height.toFloat()*bw/width).roundToInt().coerceAtLeast(1)
            sceneCache=art.sceneBitmap(bw,bh,lamp,wallpaper,chosen,state.lightEffects)
        }
        sceneCache?.let{color(Color.WHITE);c.drawBitmap(it,null,RectF(0f,0f,w,h),p)}
        oldScene?.let{old->
            sceneFade=(sceneFade-dt/0.65f).coerceAtLeast(0f)
            if(sceneFade>0f){color(Color.WHITE);p.alpha=(sceneFade*255).toInt();c.drawBitmap(old,null,RectF(0f,0f,w,h),p);p.alpha=255}else oldScene=null
        }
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
        // One unified far-to-near queue. A foreground fish is never cut by
        // a nearer-looking rock simply because of a fixed background flag.
        renderNodes.clear()
        for((i,d) in state.placements.withIndex()){
            val draw=if(selected==Target(i)&&draft!=null)draft!! else d
            renderNodes.add(DepthNode(AquariumDepth.objectZ(draw.y),item=draw))
        }
        for((id,d) in state.gearPositions){
            if(wallpaper&&!state.gearVisibleOnWallpaper(id))continue
            val draw=if(selected==Target(gearId=id)&&draft!=null)draft!! else d
            renderNodes.add(DepthNode(AquariumDepth.objectZ(draw.y,true),item=draw))
        }
        for(f in fish){
            val v=f.visit
            val z=if(v!=null&&visitValid(v)){
                val plane=AquariumDepth.objectZ(v.y)
                when(v.route.behavior){
                    DecorHabitat.Behavior.TUNNEL,DecorHabitat.Behavior.SHELTER->if(v.stage==0)max(f.depth,plane+.012f) else plane+.012f
                    DecorHabitat.Behavior.PASS->plane-.012f
                    DecorHabitat.Behavior.PERCH->plane+.018f
                }
            }else f.depth
            renderNodes.add(DepthNode(z,swimmer=f))
        }
        renderNodes.sortBy{it.z}
        for(node in renderNodes){
            val d=node.item
            if(d!=null)art.decor(c,d.id,d.x*w,displayY(d.y)*h,objectSize(d.id,w),clock,if(SideDecor.isSide(d.id))wallpaper&&state.wallpaperFps==20 else wallpaper,d.x>.5f, d.id!="lamp"||state.lampOn)
            else node.swimmer?.let{drawSwimmer(c,it,w,h)}
        }
        if(placementId!=null)draft?.let{d->art.decor(c,d.id,d.x*w,d.y*h,objectSize(d.id,w),clock,false,d.x>.5f,d.id!="lamp"||state.lampOn)}
        if(state.bubbles)for(i in 0 until (if(wallpaper&&state.wallpaperFps==20)8 else 19)){val x=((i*37)%97)/97f*w+sin(clock+i)*w*.009f;val y=h*(1f-((clock*(.024f+i%4*.01f)+i*.137f)%1f));val r=w*(.003f+i%3*.002f);color(0x6695efff);p.style=Paint.Style.STROKE;p.strokeWidth=max(1f,w*.0018f);c.drawCircle(x,y,r,p);p.style=Paint.Style.FILL}
        // The air stream follows its installed pump, including when moved.
        val pump=if(selected==Target(gearId="pump")&&draft!=null)draft else state.gearPositions["pump"]
        if(pump!=null&&state.bubbles&&state.pumpOn){for(i in 0..(if(wallpaper&&state.wallpaperFps==20)5 else 12)){
            val t=(clock*(.15f+i%3*.01f)+i/13f)%1f
            val y=(displayY(pump.y)-t*.9f)*h;val x=pump.x*w+sin(t*12+i)*w*.012f
            if(y>0){val r=w*(.0045f+i%4*.0018f);color(0x88b1f4ff.toInt());p.style=Paint.Style.STROKE;p.strokeWidth=max(1f,w*.002f);c.drawCircle(x,y,r,p);p.style=Paint.Style.FILL;color(0xaaccffff.toInt());c.drawCircle(x-r*.35f,y-r*.4f,r*.2f,p)}
        }}
        if(!inspectMode&&!decorateMode)for(a in pellets){val r=w*(if(a.premium).009f else .006f);color(if(a.premium)0xffe8b365.toInt() else 0xffcfae79.toInt());c.drawCircle(a.x*w,a.y*h,r,p);color(0xfff8dfa1.toInt());c.drawCircle(a.x*w-r*.25f,a.y*h-r*.25f,r*.3f,p)}
        val murk=Ecosystem.murk(state.quality)
        if(murk>0f){
            // Dense green-brown suspended haze and particulate drift, not transparent fish.
            color(Color.argb((murk*150f).toInt(),101,112,57));c.drawRect(0f,0f,w,h,p)
            color(Color.argb((murk*75f).toInt(),155,143,84))
            for(i in 0 until (if(wallpaper)18 else 30)){
                val xx=((i*73%97)/97f+sin(clock*.12f+i)*.015f).coerceIn(0f,1f)*w
                val yy=((i*.137f+clock*.008f)%1f)*h
                c.drawCircle(xx,yy,w*(.0025f+i%3*.0015f)*murk,p)
            }
        }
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
        for(a in suction){
            val t=((a.age-a.delay)/1.35f).coerceIn(0f,1f)
            if(a.age<a.delay)continue
            val eased=t*t*(3f-2f*t)
            val x=a.startX+(a.targetX-a.startX)*eased+sin(t*PI.toFloat())*.09f
            val y=a.startY+(a.targetY-a.startY)*eased-sin(t*PI.toFloat())*.035f
            coin(c,x*w,y*h,w*.024f*(1f-.65f*t),a.rarity)
        }
        for(s in sparks){color(Color.argb((s.life*230).toInt().coerceIn(0,255),246,215,126));p.textSize=w*.034f;p.textAlign=Paint.Align.CENTER;p.typeface=Typeface.DEFAULT_BOLD;c.drawText("+XP",s.x*w,s.y*h-(1-s.life)*w*.09f,p);p.textAlign=Paint.Align.LEFT}
        if(!wallpaper&&decorateMode){
            val d=draft ?: selectedItem()
            if(d!=null){
                val b=DecorGeometry.bounds(d,h/w);val cx=(b.left+b.right)*w*.5f
                val l=b.left*w;val t=b.top*w;val r=b.right*w;val bottom=b.bottom*w
                val valid=placementFits(d)
                color(if(valid)0xffadffcf.toInt() else 0xffff727a.toInt());p.style=Paint.Style.STROKE;p.strokeWidth=max(2f,w*.004f);c.drawRoundRect(l,t,r,bottom,w*.024f,w*.024f,p);p.style=Paint.Style.FILL
                val labelY=(t-w*.055f).coerceAtLeast(0f);color(if(valid)0xe508263b.toInt() else 0xf08a303d.toInt())
                c.drawRoundRect(l,labelY,r,labelY+w*.05f,w*.012f,w*.012f,p)
                color(Color.WHITE);p.textAlign=Paint.Align.CENTER;p.textSize=w*.023f;p.typeface=Typeface.DEFAULT_BOLD;c.drawText(if(valid)"FITS" else "BLOCKED",cx,labelY+w*.035f,p);p.textAlign=Paint.Align.LEFT
            }
        }
        if(!wallpaper&&inspectMode){color(0xd508263b.toInt());c.drawRoundRect(w*.06f,h*.05f,w*.94f,h*.13f,12f,12f,p);color(0xffe8f7f3.toInt());p.textSize=w*.035f;p.textAlign=Paint.Align.CENTER;c.drawText("Inspect mode · feeding paused",w*.50f,h*.1f,p);p.textAlign=Paint.Align.LEFT}
        if(wallpaper&&state.master){color(0xffe6ca89.toInt());p.textSize=w*.024f;p.textAlign=Paint.Align.CENTER;p.typeface=Typeface.DEFAULT_BOLD;c.drawText("MASTER TEST AQUARIUM",w*.5f,h*.12f,p);p.textAlign=Paint.Align.LEFT}
        if(!wallpaper&&running){if(state.fps==60)postInvalidateOnAnimation()else postInvalidateDelayed(33)}
    }
}
