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
    private data class Swimmer(val id:Long,val kind:Int,var x:Float,var y:Float,var heading:Float,var goal:Float,var timer:Float,var speed:Float,var phase:Float,var face:Float,var rest:Float=0f,var visit:Visit?=null,var habitatCooldown:Float=2f+Random.nextFloat()*6f,var depth:Float=Random.nextFloat(),var burst:Float=0f,var depthGoal:Float=depth,var depthTimer:Float=3f+Random.nextFloat()*5f,var deathPose:Float=0f,
        var faceGoal:Float=face,var avoidX:Float=0f,var avoidY:Float=0f,var avoidPressure:Float=0f,
        var steerTargetX:Float=0f,var steerTargetY:Float=0f,var pressureTarget:Float=0f,
        var yieldDepth:Float=depth,var yieldTime:Float=0f,var escapeX:Float=0f,var escapeY:Float=0f,var escapeTime:Float=0f,var boundaryTime:Float=0f)
    // Visits are visual simulation state, not save data or a second source of rewards.
    private data class Visit(val index:Int,val id:String,val x:Float,val y:Float,val route:DecorHabitat.Route,val points:List<DecorHabitat.Point>,val approach:List<DecorHabitat.Point>,var test:Boolean=false,val gate:HabitatCollision.Gate?=null,
                             var approachIndex:Int=0,var stage:Int=0,var restLeft:Float=route.seconds,var elapsed:Float=0f,var conceal:Float=0f,var progress:Float=0f,var segmentStartX:Float=0f,var segmentStartY:Float=0f)
    private data class DepthNode(val z:Float,val swimmer:Swimmer?=null,val item:Placement?=null)
    private val renderNodes=ArrayList<DepthNode>(60)
    private var solidAspect=-1f
    private var solidPlacements=emptyList<Placement>()
    private var solidGear=emptyMap<String,Placement>()
    private var solidHidden=emptySet<String>()
    private var solidLidSignature=-1
    private var solids=emptyList<AquariumDepth.Solid>()
    private fun updateSolids(aspect:Float):List<AquariumDepth.Solid>{
        // A moving oyster only invalidates the shape cache when it crosses a
        // coarse hinge-pose boundary, not every frame.
        var lidSignature=1
        for(d in state.placements)if(d.id=="premium_oyster")
            lidSignature=31*lidSignature+PremiumDecorMotion.lidBucket(PremiumDecorMotion.phase(clock,d.x,d.y))
        if(aspect!=solidAspect||solidPlacements!=state.placements||solidGear!=state.gearPositions||solidHidden!=state.hiddenWallpaperGear||solidLidSignature!=lidSignature){
            solidLidSignature=lidSignature
            solidAspect=aspect;solidPlacements=state.placements.toList();solidGear=state.gearPositions.toMap()
            solidHidden=state.hiddenWallpaperGear.toSet()
            solids=state.placements.flatMapIndexed{i,d->
                val box=DecorGeometry.bounds(d.copy(y=displayY(d.y)),aspect)
                val z=AquariumDepth.objectZ(d.y)
                if(PremiumDecorCollision.shaped(d.id)){
                    PremiumDecorCollision.solids(i,d.copy(y=displayY(d.y)),aspect,z,
                        if(d.id=="premium_oyster")PremiumDecorMotion.lidBucket(PremiumDecorMotion.phase(clock,d.x,d.y)) else 0)
                }else if(SideDecor.isSide(d.id)){
                    val root=if(d.x<.5f)DecorGeometry.Box(box.left,box.top,box.left+(box.right-box.left)*.23f,box.bottom) else DecorGeometry.Box(box.right-(box.right-box.left)*.23f,box.top,box.right,box.bottom)
                    listOf(AquariumDepth.Solid(i,z,box,largeOnly=true),AquariumDepth.Solid(i,z,root,strict=true))
                }else if(d.id in listOf("plant","coral","wood","hammock")){
                    // Projected root and solid rock cannot be crossed at ANY depth.
                    // Tiny fish may pass amongst leaves only via their authored route.
                    val root=DecorGeometry.Box(box.left,box.top+(box.bottom-box.top)*.70f,box.right,box.bottom)
                    listOf(AquariumDepth.Solid(i,z,box,largeOnly=true),AquariumDepth.Solid(i,z,root,strict=true))
                }else if(HabitatCollision.shaped(d.id)){
                    HabitatCollision.solids(i,d.copy(y=displayY(d.y)),aspect,z)
                }else listOf(AquariumDepth.Solid(i,z,box,strict=true))
            }+state.gearPositions.entries.mapIndexedNotNull{i,e->
                if(wallpaper&&!state.gearVisibleOnWallpaper(e.key))null else AquariumDepth.Solid(-1-i,AquariumDepth.objectZ(e.value.y,true),DecorGeometry.bounds(e.value.copy(y=displayY(e.value.y)),aspect),strict=true)
            }
        }
        return solids
    }
    private fun body(f:Swimmer,pet:Pet)=AquariumDepth.body(f.kind,CreatureMotion.visualSize(f.kind,pet.growth),f.depth)
    private fun ground(f:Swimmer,pet:Pet,aspect:Float)=TankTerrain.contact(state.backgroundId,wallpaper,f.depth,f.kind,body(f,pet),aspect)
    private fun swimBottom(f:Swimmer,pet:Pet,aspect:Float)=TankTerrain.swimBottom(state.backgroundId,wallpaper,f.depth,body(f,pet),aspect)
    private fun preferredFloor(f:Swimmer,pet:Pet,aspect:Float)=
        if(CreatureMotion.bottom(f.kind))ground(f,pet,aspect)-(if(f.kind==12).022f else 0f) else swimBottom(f,pet,aspect)
    private var steerClock=0f
    // Evaluate pairs from a simultaneous snapshot once per steering tick.
    // Rendered motion and the face turn interpolate independently every frame.
    private fun refreshSteering(aspect:Float,blockers:List<AquariumDepth.Solid>){
        val swimmers=ArrayList<Swimmer>(fish.size)
        val agents=ArrayList<SwimSteering.Agent>(fish.size)
        for(f in fish){
            val pet=fishById[f.id] ?: continue
            if(pet.dead||f.visit?.conceal?.let{it>.4f}==true)continue
            val b=body(f,pet)
            swimmers.add(f);agents.add(SwimSteering.Agent(f.id,f.kind,f.x,f.y*aspect,f.depth,cos(f.heading)*f.speed,sin(f.heading)*f.speed,b.hx,b.hy,f.visit==null))
        }
        val plans=SwimSteering.plan(agents)
        for(i in swimmers.indices){
            val f=swimmers[i];val a=agents[i];val plan=plans[i]
            if(f.visit!=null){f.steerTargetX=0f;f.steerTargetY=0f;f.pressureTarget=0f;continue}
            var ox=0f;var oy=0f;var near=0f
            val influences=mutableMapOf<Int,Triple<Float,Float,Float>>()
            val large=body(f,fishById[f.id]!!).large
            // Steer before the body hits placed equipment/decor. Strict
            // collision footprints from v2.2.1 remain the final safety check.
            for(solid in blockers){
                if(!solid.strict&&!(solid.largeOnly&&large)&&!AquariumDepth.sameDepth(f.depth,solid))continue
                val r=solid.box;val l=r.left-a.hx-.012f;val rr=r.right+a.hx+.012f
                val top=r.top-a.hy-.012f;val bottom=r.bottom+a.hy+.012f
                val aheadX=a.x+a.vx*.50f;val aheadY=a.y+a.vy*.50f
                val qx=aheadX.coerceIn(l,rr);val qy=aheadY.coerceIn(top,bottom)
                val distance=hypot(aheadX-qx,aheadY-qy)
                val isSupporter=solid.index>=0&&state.placements.getOrNull(solid.index)?.let{PremiumDecorCollision.shaped(it.id)}==true
                val margin=if(isSupporter).036f else if(solid.strict||solid.largeOnly).105f else .061f
                if(distance>=margin)continue
                val strength=((margin-distance)/margin).coerceIn(0f,1f)
                // Nearest side of expanded footprint from current position.
                var dx=a.x-a.x.coerceIn(l,rr);var dy=a.y-a.y.coerceIn(top,bottom)
                var norm=hypot(dx,dy)
                if(norm<.0001f){
                    val left=abs(a.x-l);val right=abs(rr-a.x);val up=abs(a.y-top);val down=abs(bottom-a.y)
                    val nearest=minOf(left,right,up,down)
                    dx=when(nearest){left->-1f;right->1f;else->0f};dy=when(nearest){up->-1f;down->1f;else->0f};norm=hypot(dx,dy).coerceAtLeast(.001f)
                }
                val ux=dx/norm;val uy=dy/norm
                val side=if(abs(a.vx*uy-a.vy*ux)>.025f){if(a.vx*uy-a.vy*ux>=0f)1f else -1f}else if(f.id%2L==0L)1f else -1f
                val old=influences[solid.index]
                if(old==null||strength>old.third){
                    influences[solid.index]=Triple((ux*.90f-uy*side*.55f)*strength,(uy*.90f+ux*side*.55f)*strength,strength)
                }
            }
            for(value in influences.values){
                ox+=value.first;oy+=value.second;near=max(near,value.third*.75f)
            }
            f.steerTargetX=(plan.x+ox).coerceIn(-2f,2f);f.steerTargetY=(plan.y+oy).coerceIn(-2f,2f)
            f.pressureTarget=max(plan.pressure,near)
            // Hold a selected passing depth for long enough to complete the pass.
            if(f.yieldTime<=0f&&abs(plan.depth)>.24f){
                f.yieldDepth=(f.depth+sign(plan.depth)*.26f).coerceIn(AquariumDepth.MIN,AquariumDepth.MAX)
                f.yieldTime=2.25f;f.depthTimer=max(f.depthTimer,3f)
            }
        }
    }
    private fun turnFace(f:Swimmer,dt:Float){
        if(f.kind==13){f.face=1f;return}
        val direction=cos(f.heading)
        // Hysteresis: nearly vertical swimming does not alternate mirror states.
        if(direction>.24f)f.faceGoal=1f else if(direction<-.24f)f.faceGoal=-1f
        f.face=SwimSteering.smooth(f.face,f.faceGoal,dt,5f)
    }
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
                    DecorHabitat.Behavior.ARCH->if(visit.stage<=1)visit.gate!!.entryZ else visit.gate!!.exitZ
                    DecorHabitat.Behavior.TUNNEL,DecorHabitat.Behavior.SHELTER->if(visit.stage<=1||visit.stage>=3)z+.21f else z
                    DecorHabitat.Behavior.PASS->z-.17f
                    DecorHabitat.Behavior.PERCH->if(visit.stage==0)z+.21f else z+.16f
                }
            }
            f.yieldTime>0f->f.yieldDepth
            // Feeding is still attractive, but not every fish is pulled to one depth.
            feeding&&!CreatureMotion.bottom(f.kind)->(.32f+CreatureMotion.spread(f.id,.27)*.48f)
            else->f.depthGoal
        }
        val safe=AquariumDepth.safeGoal(f.x,f.y*aspect,f.depth,goal,body(f,pet),blockers,visit?.index ?: Int.MIN_VALUE)
        f.depth=AquariumDepth.ease(f.depth,safe,dt,if(visit?.route?.behavior==DecorHabitat.Behavior.ARCH)1.55f else if(visit!=null)1.15f else if(f.yieldTime>0f).85f else if(CreatureMotion.bottom(f.kind)).32f else .47f)
    }
    /** Block movement into a solid on the same depth plane. Heading and depth
     * both change smoothly; existing collisions can resolve without teleporting. */
    private fun moveFree(f:Swimmer,pet:Pet,nx:Float,ny:Float,aspect:Float,blockers:List<AquariumDepth.Solid>,dt:Float,exclude:Int=Int.MIN_VALUE){
        val b=body(f,pet)
        val floorLimit=if(f.kind==7||f.kind==12)ground(f,pet,aspect)+.025f else swimBottom(f,pet,aspect)
        if(f.y>floorLimit)f.y=floorLimit
        val safeY=ny.coerceAtMost(floorLimit)
        val hit=AquariumDepth.blocked(nx,safeY*aspect,f.depth,b,blockers,exclude)
        if(hit==null){f.x=nx;f.y=safeY;return}
        if(!hit.strict&&!(hit.largeOnly&&b.large)&&f.yieldTime<=0f){
            f.yieldDepth=AquariumDepth.side(f.depth,hit);f.yieldTime=2.2f
        }
        val cx=(hit.box.left+hit.box.right)*.5f;val cy=(hit.box.top+hit.box.bottom)*.5f
        // If an item was moved over a fish, permit outward travel.
        if(AquariumDepth.overlaps(f.x,f.y*aspect,b,hit)&&hypot(nx-cx,safeY*aspect-cy)>hypot(f.x-cx,f.y*aspect-cy)){
            f.x=nx;f.y=safeY;return
        }
        // Slide along a free axis instead of stopping and reversing on every frame.
        val canX=AquariumDepth.blocked(nx,f.y*aspect,f.depth,b,blockers,exclude)==null
        val canY=AquariumDepth.blocked(f.x,safeY*aspect,f.depth,b,blockers,exclude)==null
        if(canX&&abs(nx-f.x)>.00001f)f.x=nx
        else if(canY&&abs(safeY-f.y)>.00001f)f.y=safeY
        else f.speed*=exp(-dt*1.8f)
        if(f.escapeTime<=0f){
            val dx=f.x-cx;val dy=f.y*aspect-cy;val mag=hypot(dx,dy).coerceAtLeast(.001f)
            // Short, stable escape influence, not a rewrite of the wander heading.
            f.escapeX=dx/mag;f.escapeY=dy/mag
            if(abs(dx)+abs(dy)<.001f){f.escapeX=if(f.id%2L==0L)1f else -1f}
            f.escapeTime=.95f;f.rest=0f
        }
    }
    private data class Pellet(val x:Float,var y:Float,val premium:Boolean,val funFeed:Boolean,var settled:Float=0f)
    var funFeedMode=false
        private set
    fun selectFeedMode(funFeed:Boolean){funFeedMode=funFeed;modeChanged();invalidate()}
    private fun feedFloor()=FeedMotion.floor(TankTerrain.horizon(state.backgroundId,wallpaper))
    private fun waterTap(y:Float)=FeedMotion.waterTap(y,TankTerrain.horizon(state.backgroundId,wallpaper))
    private data class Spark(val x:Float,val y:Float,var life:Float=1f)
    private data class PlayBite(val x:Float,val y:Float,var life:Float=.42f)
    private val playBites=mutableListOf<PlayBite>()
    private data class Falling(val drop:GoldDrop,val x:Float,val y:Float,var age:Float=0f)
    private val fish=mutableListOf<Swimmer>()
    private val pellets=mutableListOf<Pellet>()
    private val sparks=mutableListOf<Spark>()
    private val falling=mutableListOf<Falling>()
    private data class Suction(val startX:Float,val startY:Float,val targetX:Float,val targetY:Float,val rarity:Rarity,val delay:Float,var age:Float=0f)
    private val suction=mutableListOf<Suction>()
    private var gearTouch:String?=null
    private var lanternTouch:Int?=null
    private var gearDown=0L
    private var gearMoved=false
    private var oldScene:Bitmap?=null
    private var sceneFade=0f
    var gearSettings:(String)->Unit={}

    private var knownGold=emptySet<String>()
    private var piles=emptyMap<Int,List<GoldDrop>>()
    private var last=SystemClock.elapsedRealtime()
    private var plantCurrent=0f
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
    var relaxMode=false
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
    var collectedAt:(Float,Float)->Unit={_,_->}
    var changed:()->Unit={}
    var running=true
        set(v){field=v;last=SystemClock.elapsedRealtime();if(v&&!wallpaper)invalidate()}
    init{state.advance();if(!wallpaper){state.refreshProduction();state.save()};syncFish();refreshPiles(false)}
    private fun syncFish(){
        refreshPetIndex();val pets=state.displayPets();val key=pets.joinToString(","){"${it.id}:${it.kind}"};if(key==rosterKey)return;rosterKey=key
        val pool=fish.toMutableList();fish.clear()
        for(pet in pets){val match=pool.indexOfFirst{it.id==pet.id&&it.kind==pet.kind};if(match>=0)fish.add(pool.removeAt(match))else{
            val k=pet.kind;val a=Random.nextFloat()*6.283f
            val z=.08f+CreatureMotion.spread(pet.id,.13)*.84f
            val zone=CreatureMotion.zone(k);val ratio=zone.low+(zone.high-zone.low)*CreatureMotion.spread(pet.id,.43)
            val y=if(CreatureMotion.bottom(k))AquariumDepth.floorY(z,wallpaper,k)-.022f else .12f+ratio*(if(wallpaper).54f else .66f)
            fish.add(Swimmer(pet.id,k,.17f+CreatureMotion.spread(pet.id,.69)*.66f,y,a,a,.6f+Random.nextFloat()*3f,Catalog.fish[k].speed*.8f,Random.nextFloat()*6.283f,if(cos(a)>0)1f else -1f,depth=z))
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
    fun resetFromSave(){fish.clear();rosterKey="__reset__";pellets.clear();sparks.clear();playBites.clear();falling.clear();suction.clear();oldScene=null;sceneFade=0f;knownGold=emptySet();goldFloorKey="";goldFloor=null;autoClock=0f;steerClock=0f;cancelPlacement();sync()}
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
                if(moved||placementId!=null){draft?.let{draft=clamped(it.id,x+dragOffsetX,y+dragOffsetY).copy(lit=it.lit)};invalidate()}
            }
            MotionEvent.ACTION_UP->{
                val newId=placementId
                if(hypot((x-downX)*w,(y-downY)*h)>w*.009f)moved=true
                val d=draft?.let{if(moved||newId!=null)clamped(it.id,x+dragOffsetX,y+dragOffsetY).copy(lit=it.lit)else it}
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
    fun feed(x:Float=.5f,y:Float=.15f,quiet:Boolean=false,funFeed:Boolean=funFeedMode){
        if(wallpaper||relaxMode)return
        // Inspect/decorate are exclusive: no taps, buttons or auto-feeder create food.
        if(inspectMode||decorateMode){if(!quiet)feedback("Finish inspecting or placing first");return}
        if(!waterTap(y))return
        if(state.activePets().isEmpty()){if(!quiet)feedback("Add a living fish from inventory first");return}
        // Unlimited recreational servings, bounded *visible* particles. Oldest
        // play pellets may be replaced, never real food or inventory.
        if(funFeed){
            while(pellets.count{it.funFeed}>FeedMotion.MAX_FUN-4){
                val index=pellets.indexOfFirst{it.funFeed};if(index<0)break;pellets.removeAt(index)
            }
        }else if(pellets.count{!it.funFeed}>FeedMotion.MAX_NORMAL-4){
            if(!quiet)feedback("Wait for the fish to finish eating");return
        }
        val premium=if(funFeed)false else state.takeFeed() ?: run{if(!quiet)feedback("Out of food · visit Shop or Care");return}
        val surface=TankTerrain.horizon(state.backgroundId,wallpaper)
        repeat(4){pellets.add(Pellet((x+(Random.nextFloat()-.5f)*.09f).coerceIn(.04f,.96f),FeedMotion.spawnY(y+Random.nextFloat()*.025f,surface),premium,funFeed))}
        if(!quiet)sound("feed")
        if(!funFeed)changed()
        invalidate()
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
            "auto"->{val d=state.gearPositions[id] ?: return;feed(d.x,(d.y+.05f).coerceAtMost(TankTerrain.horizon(state.backgroundId,wallpaper)-.03f),funFeed=false);autoClock=0f}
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
                if(result.startsWith("+")){suction.addAll(candidates.take(36));sound("gold");collectedAt(d.x,d.y)}
                feedback(result);refreshPiles(false)
            }
        }
        state.save();changed();invalidate()
    }
    override fun onTouchEvent(e:MotionEvent):Boolean{
        if(wallpaper)return false
        if(relaxMode)return true
        if(decorateMode&&width>0&&height>0){gearTouch=null;lanternTouch=null;return handleDecorationTouch(e)}
        if(lanternTouch!=null&&e.action!=MotionEvent.ACTION_DOWN){
            if(e.action==MotionEvent.ACTION_MOVE&&hypot(e.x-downX,e.y-downY)>width*.045f)gearMoved=true
            if(e.action==MotionEvent.ACTION_UP){
                val index=lanternTouch!!;lanternTouch=null
                if(!gearMoved&&!inspectMode&&!relaxMode){
                    state.toggleLantern(index)?.let{on->sound("tap");feedback(if(on)"Zen Lantern lit" else "Zen Lantern extinguished");changed();invalidate()}
                }
            }else if(e.action==MotionEvent.ACTION_CANCEL)lanternTouch=null
            return true
        }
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
                val f=fish.filter{(it.visit?.conceal ?: 0f)<.30f&&hypot((it.x-x)*w,(it.y-y)*h)<w*max(.04f,CreatureMotion.visualSize(it.kind,fishById[it.id]?.growth ?: 0f)*AquariumDepth.scale(it.depth)*.85f)}
                    .maxByOrNull{it.depth}
                if(f!=null){inspect(f.id)}else feedback("Tap directly on a fish")
                return true
            }
            val gearHit=state.gearPositions.values.firstOrNull{d->
                val b=DecorGeometry.bounds(d,h/w);x in b.left..b.right&&y*h/w in b.top..b.bottom
            }
            if(gearHit!=null){gearTouch=gearHit.id;gearDown=SystemClock.elapsedRealtime();gearMoved=false;downX=e.x;downY=e.y;return true}
            lanternTouch=null
            // Tap the actual stone or glass; the empty arch is water, not
            // a giant invisible button. Completing a tap changes just this
            // lantern, and consumes the gesture without dropping food.
            val lanternIndex=state.placements.indices.reversed().firstOrNull{i->
                val d=state.placements[i]
                if(d.id!="premium_lantern")false else {
                    val span=PremiumDecorCollision.solids(i,d,h/w,AquariumDepth.objectZ(d.y))
                    span.any{b->x in b.box.left..b.box.right&&y*h/w in b.box.top..b.box.bottom}
                }
            }
            if(lanternIndex!=null){lanternTouch=lanternIndex;downX=e.x;downY=e.y;gearMoved=false;return true}
            val drop=falling.minByOrNull{val pos=fallPosition(it);hypot((pos.first-x)*w,(pos.second-y)*h)}
            if(drop!=null){val pos=fallPosition(drop);if(hypot((pos.first-x)*w,(pos.second-y)*h)<w*.065f){val result=state.collectDrop(drop.drop.key);if(result.startsWith("+")){sound("gold");collectedAt(x,y)};feedback(result);refreshPiles(false);changed();invalidate();return true}}
            val slot=piles.keys.minByOrNull{hypot((pileX(it)-x)*w,(pileY(it)-y)*h)}
            if(slot!=null&&hypot((pileX(slot)-x)*w,(pileY(slot)-y)*h)<w*.105f){val result=state.collectSlot(slot);if(result.startsWith("+")){sound("gold");collectedAt(x,y)};feedback(result);refreshPiles(false);changed();invalidate();return true}
            if(waterTap(y))feed(x,y);return true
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
        f.visit?.let{
            val plane=AquariumDepth.objectZ(it.y)
            f.depthGoal=if(it.gate!=null){if(it.stage>=2)it.gate.exitZ else it.gate.entryZ}
                else (plane+if(it.route.behavior==DecorHabitat.Behavior.PASS)-.20f else .21f).coerceIn(AquariumDepth.MIN,AquariumDepth.MAX)
            f.depthTimer=5f
        };f.visit=null;f.habitatCooldown=5f+Random.nextFloat()*8f;f.timer=.4f
    }
    // Use a small visibility graph to reach the entrance without crossing OTHER
    // accessories. The route inside the reserved habitat is explicitly authored.
    private fun approachPath(f:Swimmer,pet:Pet,target:DecorHabitat.Point,index:Int,aspect:Float,entryZ:Float=f.depth):List<DecorHabitat.Point>?{
        val blockers=updateSolids(aspect).filter{it.index!=index}
        val envelope=AquariumDepth.body(f.kind,CreatureMotion.visualSize(f.kind,pet.growth),max(f.depth,entryZ))
        val start=DecorHabitat.Point(f.x,f.y)
        val nodes=mutableListOf(start,target)
        fun pointClear(p:DecorHabitat.Point)=p.x in .06f.. .94f&&p.y in .065f.. .96f&&AquariumDepth.blocked(p.x,p.y*aspect,entryZ,envelope,blockers)==null
        fun distance(a:DecorHabitat.Point,b:DecorHabitat.Point)=hypot(a.x-b.x,(a.y-b.y)*aspect)
        fun clear(a:DecorHabitat.Point,b:DecorHabitat.Point):Boolean{
            val count=ceil(distance(a,b)/.022f).toInt().coerceAtLeast(1)
            for(i in 1..count){val t=i.toFloat()/count;if(!pointClear(DecorHabitat.Point(a.x+(b.x-a.x)*t,a.y+(b.y-a.y)*t)))return false}
            return true
        }
        if(clear(start,target))return listOf(target)
        val ownerBounds=blockers.groupBy{it.index}.values.map{parts->
            DecorGeometry.Box(parts.minOf{it.box.left},parts.minOf{it.box.top},parts.maxOf{it.box.right},parts.maxOf{it.box.bottom})
        }
        for(b in ownerBounds.sortedBy{b->min(hypot((b.left+b.right)*.5f-f.x,(b.top+b.bottom)*.5f-f.y*aspect),hypot((b.left+b.right)*.5f-target.x,(b.top+b.bottom)*.5f-target.y*aspect))}.take(if(wallpaper)4 else 7)){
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
        // Favor available apertures, with random order inside the same class.
        val choices=state.placements.indices.filter{it !in occupied&&(only==null||state.placements[it].id==only)}
            .shuffled().sortedBy{if(HabitatCollision.shaped(state.placements[it].id))0 else 1}
        val size=CreatureMotion.visualSize(f.kind,pet.growth)
        for(i in choices){
            val d=state.placements[i]
            val left=if(SideDecor.isSide(d.id))d.x<.5f else f.x<d.x
            val r=DecorHabitat.route(d.id,f.kind,left,size) ?: continue
            val span=DecorGeometry.size(d.id)*DecorHabitat.scale(d.id)
            val cy=displayY(d.y)
            val plane=AquariumDepth.objectZ(d.y)
            val enclosed=r.behavior==DecorHabitat.Behavior.TUNNEL||r.behavior==DecorHabitat.Behavior.SHELTER
            val arch=r.behavior==DecorHabitat.Behavior.ARCH
            val gate=if(arch){HabitatCollision.archGate(d.copy(y=cy),aspect,plane,f.depth,f.kind,size,state.backgroundId,wallpaper) ?: continue} else null
            val entryZ=gate?.entryZ ?: (plane+if(r.behavior==DecorHabitat.Behavior.PASS)-.17f else .21f).coerceIn(AquariumDepth.MIN,AquariumDepth.MAX)
            val env=AquariumDepth.body(f.kind,size,max(f.depth,entryZ))
            val pts=r.points.map{pt->DecorHabitat.Point(d.x+pt.x*span,cy+pt.y*span/aspect)}.toMutableList()
            val box=DecorGeometry.bounds(d.copy(y=cy),aspect)
            val blockers=updateSolids(aspect)
            if(gate!=null){
                val approachY=(min(swimBottom(f,pet,aspect),(box.top-env.hy-.025f)/aspect)).coerceAtLeast(.08f)
                val start=DecorHabitat.Point(gate.x,approachY)
                val middle=DecorHabitat.Point(gate.x,gate.y)
                // Ascend on the opposite side after traversing depth; do not
                // continue vertically through the crown of the arch at its plane.
                val exit=DecorHabitat.Point((gate.x+(if(left)1f else -1f)*.11f).coerceIn(.09f,.91f),approachY)
                pts.clear();pts.addAll(listOf(start,middle,middle,start,exit))
                val near=max(gate.entryZ,gate.exitZ)
                val entryBody=AquariumDepth.body(f.kind,size,near)
                if(pts.any{AquariumDepth.blocked(it.x,it.y*aspect,gate.entryZ,entryBody,blockers,i)!=null||
                            AquariumDepth.blocked(it.x,it.y*aspect,gate.exitZ,entryBody,blockers,i)!=null})continue
                if((0..10).any{k->
                    val z=gate.entryZ+(gate.exitZ-gate.entryZ)*k/10f
                    AquariumDepth.blocked(gate.x,gate.y*aspect,z,HabitatCollision.portalBody(f.kind,size,z),blockers,i)!=null
                })continue
            }else if(enclosed){
                if(!HabitatCollision.enclosedFits(d.id,f.kind,size,plane,r))continue
                // Approach in front of the habitat from above. The fish physically
                // turns at the real mouth; its visible interior is aperture-clipped.
                for(k in listOf(0,pts.lastIndex)){
                    val portal=pts[if(k==0)1 else pts.lastIndex-1]
                    val y=min(swimBottom(f,pet,aspect),(box.top-env.hy-.016f)/aspect).coerceAtLeast(.08f)
                    pts[k]=DecorHabitat.Point(portal.x.coerceIn(.08f,.92f),y)
                }
                if(pts.drop(1).dropLast(1).any{it.x !in .04f.. .96f||it.y !in .07f.. .98f})continue
            }else{
                for(k in pts.indices)pts[k]=DecorHabitat.Point(pts[k].x.coerceIn(.065f,.935f),pts[k].y.coerceIn(.065f,.94f))
                // A reserved decor visit may enter the water in front of the
                // painted sand horizon, but the entire body stays above the
                // actual projected substrate at the route's depth.
                if(PremiumDecorCollision.shaped(d.id)){
                    val floor=TankTerrain.contact(state.backgroundId,wallpaper,entryZ,f.kind,AquariumDepth.body(f.kind,size,entryZ),aspect)-.008f
                    for(k in pts.indices)pts[k]=pts[k].copy(y=pts[k].y.coerceAtMost(floor))
                }else if(pts[pts.size/2].y>swimBottom(f,pet,aspect)&&!CreatureMotion.bottom(f.kind))continue
            }
            val path=approachPath(f,pet,pts.first(),i,aspect,entryZ) ?: continue
            if(pts.any{AquariumDepth.blocked(it.x,it.y*aspect,entryZ,env,blockers,i)!=null})continue
            // Check continuous route segments at both sides of arch; other items
            // can never be bypassed by the reserved passage.
            fun safeSegment(a:DecorHabitat.Point,b:DecorHabitat.Point,z:Float):Boolean{
                val count=max(1,ceil(hypot(a.x-b.x,(a.y-b.y)*aspect)/.018f).toInt())
                val body=AquariumDepth.body(f.kind,size,z)
                return (0..count).all{k->
                    val t=k.toFloat()/count
                    AquariumDepth.blocked(a.x+(b.x-a.x)*t,(a.y+(b.y-a.y)*t)*aspect,z,body,blockers,i)==null
                }
            }
            if(pts.zipWithNext().any{(a,b)->!safeSegment(a,b,entryZ)||(gate!=null&&!safeSegment(a,b,gate.exitZ))})continue
            f.visit=Visit(i,d.id,d.x,d.y,r,pts,path,test,gate,segmentStartX=f.x,segmentStartY=f.y)
            f.rest=0f;f.escapeTime=0f
            return true
        }
        return false
    }
    fun testHabitat(id:String):String{
        if(!state.master||wallpaper)return "Master Mode only"
        if(state.placements.none{it.id==id})return "Place ${Catalog.get(id)?.name} first"
        if(width<=0||height<=0)return "Open the tank and retry"
        inspectMode=false;endDecorating(false)
        val existing=fish.firstOrNull{it.visit?.let{v->v.id==id&&visitValid(v)}==true}
        if(existing!=null){
            existing.visit!!.test=true
            return "Watching ${Catalog.fish[existing.kind].name} #${existing.id} explore ${Catalog.get(id)?.name}"
        }
        fish.forEach{if(it.visit?.stage==0)endVisit(it)}
        val w=width.toFloat();val h=height.toFloat()
        fun suitable()=fish.filter{f->fishById[f.id]?.let{!it.dead&&it.health>=45f&&it.illness==null&&DecorHabitat.route(id,f.kind,true)!=null}==true}.sortedBy{f->state.placements.filter{it.id==id}.minOf{d->hypot(f.x-d.x,(f.y-d.y)*h/w)}}
        var candidates=suitable()
        if(candidates.isEmpty()&&state.activePets().size<state.capacity()){state.masterSpawn(0,Rarity.COMMON);syncFish();candidates=suitable()}
        var f=candidates.firstOrNull{startVisit(it,w,h,id,true)}
        if(f==null&&state.activePets().size<state.capacity()&&candidates.none{it.kind==0&&(fishById[it.id]?.growth ?: 100f)<5f}){
            state.masterSpawn(0,Rarity.COMMON);syncFish()
            f=suitable().firstOrNull{startVisit(it,w,h,id,true)}
        }
        if(f==null)return if(id=="premium_lantern") "No clear route. Move the lantern higher, leave room above it and use a healthy small Neon Tetra." else "No clear route. Add a healthy small Neon Tetra or move nearby equipment."
        return "Testing ${Catalog.get(id)?.name} with ${Catalog.fish[f.kind].name} #${f.id}"
    }
    private fun advanceVisit(f:Swimmer,pet:Pet,dt:Float,w:Float,h:Float,feeding:Boolean,blockers:List<AquariumDepth.Solid>):Boolean{
        val v=f.visit ?: return false
        if(!visitValid(v)||((decorateMode||inspectMode)&&v.stage==0)){endVisit(f);return false}
        v.elapsed+=dt
        if(v.elapsed>65f){if(v.test&&!wallpaper)feedback("Passage interrupted · try a clearer approach");endVisit(f);return false}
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
        val arrived=distance<(if(v.gate!=null).0015f else .006f)
        val plane=AquariumDepth.objectZ(v.y)
        val approachZ=v.gate?.entryZ ?: (plane+if(route.behavior==DecorHabitat.Behavior.PASS)-.17f else .21f).coerceIn(AquariumDepth.MIN,AquariumDepth.MAX)
        val liningUp=v.stage==0&&v.approachIndex==v.approach.lastIndex&&abs(f.depth-approachZ)>.035f
        if(v.gate!=null&&v.stage==2){
            // Turn toward/away from the viewer and actually traverse depth at
            // the aperture. Keep the body at the verified gate, without
            // teleporting through a pillar or drawing through its surface.
            val b=HabitatCollision.portalBody(f.kind,CreatureMotion.visualSize(f.kind,pet.growth),f.depth)
            if(AquariumDepth.blocked(f.x,f.y*h/w,f.depth,b,blockers,v.index)!=null){if(v.test&&!wallpaper)feedback("Passage blocked · move nearby equipment");endVisit(f);return false}
            f.speed=SwimSteering.smooth(f.speed,.018f,dt,3f)
            f.phase+=dt*CreatureMotion.phaseRate(f.kind,f.speed)
            v.progress=(1f-abs(v.gate.exitZ-f.depth)/abs(v.gate.exitZ-v.gate.entryZ).coerceAtLeast(.01f)).coerceIn(0f,1f)
            if(abs(f.depth-v.gate.exitZ)<.022f){v.stage++;v.progress=0f;v.segmentStartX=f.x;v.segmentStartY=f.y}
            return true
        }
        if(v.stage==0&&v.approachIndex==0&&v.elapsed<3.5f&&abs(f.depth-approachZ)>.065f){
            f.speed=SwimSteering.smooth(f.speed,0f,dt,4f);f.phase+=dt*CreatureMotion.phaseRate(f.kind,f.speed);return true
        }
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
            if(hit!=null){if(v.test&&!wallpaper)feedback("Passage blocked · move nearby equipment");endVisit(f);f.depthGoal=AquariumDepth.side(f.depth,hit);return false}
            f.x=nx;f.y=ny
            f.phase+=dt*CreatureMotion.phaseRate(f.kind,f.speed)
        }
        turnFace(f,dt)
        // Enter through the actual mouth, move through a distinct interior, emerge
        // through the other mouth (or the same mouth for a cave). Perspective
        // shrinks the fish as it turns into the opening; the solid wall hides it.
        if(route.behavior==DecorHabitat.Behavior.TUNNEL||route.behavior==DecorHabitat.Behavior.SHELTER){
            val t=v.progress*v.progress*(3f-2f*v.progress)
            v.conceal=when(v.stage){0->0f;1->.32f*((t-.60f)/.40f).coerceIn(0f,1f);2->.32f+.68f*t;3->1f-.68f*t;else->.32f*(1f-t)}
        }
        if(arrived&&!resting&&!liningUp){
            if(v.stage==0&&v.approachIndex<v.approach.lastIndex){v.approachIndex++;v.segmentStartX=f.x;v.segmentStartY=f.y;return true}
            if(v.stage>=route.points.lastIndex){if(v.test&&!wallpaper)feedback("Passage complete · ${Catalog.get(v.id)?.name}");endVisit(f);return true}
            if(v.gate!=null&&v.stage==1){f.x=v.gate.x;f.y=v.gate.y}
            v.stage++;v.segmentStartX=f.x;v.segmentStartY=f.y;v.progress=0f
        }
        return true
    }
    private fun step(dt:Float,w:Float,h:Float){
        clock+=dt;saveClock+=dt
        plantCurrent=PlantMotion.ease(plantCurrent,PlantMotion.target("pump" in state.gear,state.pumpOn),dt)
        if(saveClock>=2f){
            saveClock=0f
            if(wallpaper){val active=Profiles.active(context);if(active!=state.master)switchProfile(active) else if(state.reload(false))syncFish()}
            state.advance();syncFish();if(!wallpaper)state.refreshProduction();refreshPiles(true)
            if(!wallpaper){state.save();changed()}
        }
        falling.forEach{it.age+=dt};falling.removeAll{it.age>=2.7f};suction.forEach{it.age+=dt};suction.removeAll{it.age>=1.35f+it.delay}
        // Freeze already-dropped pellets and the auto-feeder during inspection.
        // Existing food is preserved and resumes after exiting inspection.
        if(!wallpaper&&!inspectMode&&!decorateMode&&!relaxMode){
            val floorY=feedFloor()
            val iter=pellets.iterator()
            while(iter.hasNext()){
                val a=iter.next()
                val tick=FeedMotion.advance(a.y,a.settled,dt,floorY,a.premium)
                a.y=tick.y;a.settled=tick.settled
                if(FeedMotion.expired(a.settled)){iter.remove();if(!a.funFeed)state.waste()}
            }
            if("auto" in state.gear&&state.autoOn){autoClock+=dt;if(autoClock>35f){autoClock=0f;if(state.activePets().any{it.hunger>35}){val d=state.gearPositions["auto"];feed(d?.x ?: .5f,((d?.y ?: .09f)+.05f).coerceAtMost(TankTerrain.horizon(state.backgroundId,wallpaper)-.03f),quiet=true,funFeed=false)}}}
        }
        // Physical obstacles use cached footprints. Pair planning has its own
        // fixed lower-frequency clock; animation doesn't wait for planning ticks.
        val blockers=updateSolids(h/w)
        steerClock-=dt
        if(steerClock<=0f){refreshSteering(h/w,blockers);steerClock=if(wallpaper)SwimSteering.WALL_PERIOD else SwimSteering.APP_PERIOD}
        for(f in fish){
            val pet=fishById[f.id] ?: continue
            val s=Catalog.fish[f.kind];val bottom=CreatureMotion.bottom(f.kind);val aspect=h/w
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
            val floor=preferredFloor(f,pet,aspect)
            f.timer-=dt;f.rest=(f.rest-dt).coerceAtLeast(0f)
            f.yieldTime=(f.yieldTime-dt).coerceAtLeast(0f);f.escapeTime=(f.escapeTime-dt).coerceAtLeast(0f);f.boundaryTime=(f.boundaryTime-dt).coerceAtLeast(0f)
            f.avoidX=SwimSteering.smooth(f.avoidX,f.steerTargetX,dt,4.5f)
            f.avoidY=SwimSteering.smooth(f.avoidY,f.steerTargetY,dt,4.5f)
            f.avoidPressure=SwimSteering.smooth(f.avoidPressure,f.pressureTarget,dt,4f)
            f.burst=(f.burst-dt).coerceAtLeast(0f)
            val hungry=pet.hunger>12&&!(pet.illness==Illness.DIGESTIVE&&pet.hunger<65f)
            val envelopeForFood=body(f,pet)
            val back=TankTerrain.horizon(state.backgroundId,wallpaper)
            // Prefer real food when hungry; full fish still chase play food.
            // Compare against the reachable projected center at the sand edge.
            var target:Pellet?=null
            var bestScore=Float.POSITIVE_INFINITY
            if(!wallpaper&&!inspectMode&&!decorateMode&&!relaxMode){
                for(a in pellets){
                    if(!a.funFeed&&!hungry)continue
                    if(bottom&&a.y<back-.07f)continue
                    val goalY=if(bottom)a.y.coerceIn((floor-.10f).coerceAtLeast(.04f),floor) else min(a.y,floor)
                    val cost=hypot(a.x-f.x,(goalY-f.y)*aspect)+(if(a.funFeed&&hungry).15f else 0f)
                    if(cost<bestScore){target=a;bestScore=cost}
                }
            }
            updateDepth(f,pet,dt,h/w,blockers,target!=null)
            f.habitatCooldown-=dt
            if(f.visit==null&&pet.health>=45f&&(pet.illness==null||pet.treatmentHours>0f)&&f.habitatCooldown<=0f&&clock>=nextHabitatAttempt&&target==null&&!inspectMode&&!decorateMode){
                f.habitatCooldown=3.5f+Random.nextFloat()*5f;nextHabitatAttempt=clock+.4f
                startVisit(f,w,h)
            }
            if(pet.illness!=null&&pet.treatmentHours<=0f&&f.visit?.stage==0)endVisit(f)
            if(pet.illness!=null&&pet.treatmentHours<=0f)f.visit?.restLeft=0f
            if(advanceVisit(f,pet,dt,w,h,target!=null,blockers))continue
            var baseAngle=f.goal
            target?.let{a->
                val goalY=if(bottom)a.y.coerceIn((floor-.10f).coerceAtLeast(.04f),floor) else min(a.y,floor)
                baseAngle=atan2((goalY-f.y)*aspect,a.x-f.x)
                // Feed stays on the visible substrate; the body never has to
                // cross its collision floor to reach it. Account for body size
                // when reaching dropped food, without teleporting the fish.
                val reach=(envelopeForFood.hx*.62f+.022f).coerceIn(.042f,.105f)
                val near=hypot(a.x-f.x,(goalY-f.y)*aspect)<reach
                if(near&&pellets.remove(a)){
                    if(!a.funFeed){
                        state.eat(f.id,a.premium);sparks.add(Spark(f.x,f.y))
                        state.popMessage()?.let{feedback(it)};changed()
                    }else playBites.add(PlayBite(a.x,a.y))
                }
            }
            if(target==null&&f.timer<=0f){
                f.goal=SwimSteering.wrap(f.goal+(Random.nextFloat()*2f-1f)*motion.wander)
                f.timer=motion.period*(.7f+Random.nextFloat()*.65f)
                if(f.kind==8)f.goal=atan2(sin(f.goal)*1.2f,cos(f.goal)*.85f)
                if(f.kind==13)f.goal=atan2(sin(f.goal)*1.4f,cos(f.goal)*.68f)
                if(bottom)f.goal=atan2(sin(f.goal)*.30f,cos(f.goal))
                if(f.kind==7&&Random.nextFloat()<.18f)f.burst=1.1f
                if(Random.nextFloat()<motion.pauseChance+(if(pet.illness!=null).35f else 0f))f.rest=motion.pauseMin+Random.nextFloat()*(motion.pauseMax-motion.pauseMin)
                // Social fish align only with nearby members of their own species.
                // No pull toward the school center when already in comfortable range.
                if(motion.schooling>0f){
                    var vx=0f;var vy=0f;var cx=0f;var cy=0f;var n=0
                    for(other in fish){
                        if(other===f||other.kind!=f.kind||other.visit!=null||fishById[other.id]?.dead==true||abs(other.depth-f.depth)>.24f)continue
                        val distance=hypot(other.x-f.x,(other.y-f.y)*aspect)
                        if(distance<.12f||distance>.33f)continue
                        vx+=cos(other.heading);vy+=sin(other.heading);cx+=other.x;cy+=other.y;n++
                    }
                    if(n>0){
                        val tx=cx/n-f.x;val ty=(cy/n-f.y)*aspect
                        val dist=hypot(tx,ty)
                        val cohesion=if(dist>.23f)motion.schooling*.16f else 0f
                        val align=motion.schooling*.47f
                        val hx=cos(f.goal)*(1f-align-cohesion)+vx/n*align+tx/dist.coerceAtLeast(.001f)*cohesion
                        val hy=sin(f.goal)*(1f-align-cohesion)+vy/n*align+ty/dist.coerceAtLeast(.001f)*cohesion
                        f.goal=atan2(hy,hx)
                    }
                }
                baseAngle=f.goal
            }
            val envelope=body(f,pet)
            val edge=(envelope.hx+TankTerrain.inset(state.backgroundId,wallpaper,f.y)).coerceIn(.075f,.38f)
            val top=max(.06f,envelope.hy/aspect+.008f)
            val lower=preferredFloor(f,pet,aspect).coerceAtLeast(top+.01f)
            val upper=if(bottom)(lower-(if(f.kind==12).10f else .14f)).coerceAtLeast(top) else top
            val marginY=if(bottom).049f else .12f
            val edgeX=SwimSteering.edgePush(f.x,edge,1f-edge,.13f)
            val edgeY=SwimSteering.edgePush(f.y*aspect,upper*aspect,lower*aspect,marginY)
            // Reflect the persistent wander goal once at a strong boundary,
            // preventing a repeated approach-and-retreat at the same wall.
            if(target==null&&f.boundaryTime<=0f){
                val gx=cos(baseAngle);val gy=sin(baseAngle)
                val reflectX=abs(edgeX)>.65f&&edgeX*gx<0f
                val reflectY=abs(edgeY)>.65f&&edgeY*gy<0f
                if(reflectX||reflectY){
                    f.goal=atan2(if(reflectY)-gy else gy,if(reflectX)-gx else gx)
                    baseAngle=f.goal;f.boundaryTime=1.4f
                }
            }
            val zone=if(!bottom&&target==null)SwimSteering.zonePush((f.y-top)/(lower-top).coerceAtLeast(.01f),CreatureMotion.zone(f.kind)) else 0f
            // Blend the forces without mutating the persistent wander direction.
            // Feed has priority but fish still gently spread around a pellet.
            val avoidWeight=if(target==null)1.0f else .65f
            val escaping=(f.escapeTime/.95f).coerceIn(0f,1f)*1.4f
            var vx=cos(baseAngle)+f.avoidX*avoidWeight+edgeX*(if(target==null)1.75f else .28f)+f.escapeX*escaping
            var vy=sin(baseAngle)*(if(bottom&&target==null).38f else 1f)+f.avoidY*avoidWeight+edgeY*(if(target==null)1.65f else .20f)+zone+f.escapeY*escaping
            // Near-floor dragonet uses a gentle hover, not the old starfish crawl.
            if(f.kind==12&&target==null){
                val hover=lower-.035f+.012f*sin(clock*.72f+CreatureMotion.spread(f.id)*6.28f)
                vy+=((hover-f.y)*aspect*5f).coerceIn(-.75f,.75f)
            }
            if(pet.illness==Illness.GILL_STRESS&&!bottom&&target==null&&f.y>.24f)vy-=.80f
            // A pure head-on force cancellation must not create a new random angle.
            val desiredHeading=if(abs(vx)+abs(vy)>.035f)atan2(vy,vx) else f.heading
            f.heading=SwimSteering.heading(f.heading,desiredHeading,dt,motion.turn)
            val pace=if(target!=null)1.42f else if(f.burst>0f)1.55f else if(f.rest>0f){
                if(f.avoidPressure>.25f||f.escapeTime>0f||abs(edgeX)>.45f||abs(edgeY)>.45f).46f else if(f.kind==12).16f else .13f
            }else motion.cruise*CreatureMotion.thrust(f.kind,f.phase,clock)
            val goalSpeed=s.speed*pace*SwimSteering.speedFactor(f.avoidPressure)*Ecosystem.activity(pet)*(1f+pet.rarity.ordinal*.025f)
            f.speed=SwimSteering.smooth(f.speed,goalSpeed,dt,2.4f)
            val nx=(f.x+cos(f.heading)*f.speed*dt).coerceIn(edge,1f-edge)
            val ny=(f.y+sin(f.heading)*f.speed*dt/aspect).coerceIn(min(upper,f.y),max(lower,f.y))
            moveFree(f,pet,nx,ny,h/w,blockers,dt)
            f.phase+=dt*CreatureMotion.phaseRate(f.kind,f.speed)*(1f+pet.rarity.ordinal*.045f)*Ecosystem.activity(pet)
            turnFace(f,dt)
        }
        sparks.forEach{it.life-=dt};sparks.removeAll{it.life<=0f};playBites.forEach{it.life-=dt};playBites.removeAll{it.life<=0f}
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
        val fSign=if(f.face>=0)1f else -1f
        val v=f.visit
        val perched=v!=null&&v.route.behavior==DecorHabitat.Behavior.PERCH&&v.stage==v.route.restIndex&&f.speed<.012f
        val tiltBase=when{
            pet.dead->if(f.kind==7||f.kind==12)0f else 180f*f.deathPose
            f.kind==12->sin(f.heading)*f.face*9f
            f.kind==4->sin(f.heading)*f.face*19f
            f.kind==13->sin(f.heading)*-5f
            perched->0f
            f.kind==8->sin(f.heading)*5f
            f.kind==7->if(f.burst>0f)(sin(f.heading)*fSign*18f) else 0f
            else->(sin(f.heading)*f.face*25f+(if(pet.illness==Illness.FIN_ROT)sin(clock*2.1f+f.phase)*4f else 0f)).coerceIn(-32f,32f)
        }
        val passage=if(v==null)1f else if(v.gate!=null){
            val t=v.progress*v.progress*(3f-2f*v.progress)
            when(v.stage){1->1f-(1f-HabitatCollision.ARCH_FACE)*t;2->HabitatCollision.ARCH_FACE;3->HabitatCollision.ARCH_FACE+(1f-HabitatCollision.ARCH_FACE)*t;else->1f}
        }else if(v.route.behavior==DecorHabitat.Behavior.TUNNEL||v.route.behavior==DecorHabitat.Behavior.SHELTER){
            val t=v.progress*v.progress*(3f-2f*v.progress)
            when(v.stage){1->1f-(1f-HabitatCollision.ARCH_FACE)*t;2,3->HabitatCollision.ARCH_FACE;4->HabitatCollision.ARCH_FACE+(1f-HabitatCollision.ARCH_FACE)*t;else->1f}
        }else 1f
        val tilt=tiltBase*((passage-HabitatCollision.ARCH_FACE)/(1f-HabitatCollision.ARCH_FACE)).coerceIn(0f,1f)
        val inside=v!=null&&(v.route.behavior==DecorHabitat.Behavior.TUNNEL||v.route.behavior==DecorHabitat.Behavior.SHELTER)
        val conceal=if(inside)v!!.conceal else 0f
        if(inside&&conceal>.995f)return
        val baseSize=CreatureMotion.visualSize(f.kind,pet.growth)*w*AquariumDepth.scale(f.depth)
        val size=baseSize*(1f-.50f*conceal)
        val face=if(f.kind==13)1f else fSign*max(.10f,abs(f.face))*passage*(1f-.72f*conceal)
        if(f.kind==12&&f.visit==null&&!pet.dead){
            // Subtle substrate shadow appears beneath the hovering fish.
            val yy=ground(f,pet,h/w)*h+size*.46f
            color(0x23061125);c.drawOval(f.x*w-size*.52f,yy-size*.08f,f.x*w+size*.52f,yy+size*.08f,p)
        }
        // Only the near-mouth part of an underground visit is drawn in the
        // aperture, not the whole fish behind a transparent PNG.
        val clip=if(inside&&v!=null&&(v.stage==2||v.stage==3||(v.stage==1&&v.progress>.90f)||(v.stage==4&&v.progress<.12f))){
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
        art.fish(c,f.kind,f.x*w,f.y*h,size,f.phase,face,tilt,pet.rarity,state.rarityEffects&&!pet.dead&&pet.illness==null,wallpaper,AquariumDepth.haze(f.depth),if(pet.dead)1f else (1f-Ecosystem.activity(pet)),if(pet.dead)null else pet.illness,wallpaper&&state.wallpaperFps==20,clock+CreatureMotion.spread(f.id)*6.28f)
        if(layer>=0)c.restoreToCount(layer)
        if(clip>=0)c.restoreToCount(clip)
        if(!wallpaper&&conceal<.30f&&(inspectMode||v?.test==true)){color(if(v?.test==true&&!inspectMode)0xffeec876.toInt() else pet.rarity.tint);p.style=Paint.Style.STROKE;p.strokeWidth=max(1f,w*.0025f);c.drawCircle(f.x*w,f.y*h,baseSize*.65f,p);p.style=Paint.Style.FILL}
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
        val plantDetail=if(!wallpaper)2 else if(state.wallpaperFps==20)0 else 1
        if(chosen==Catalog.DEFAULT_BACKGROUND&&!art.hasClassicArtwork()){
        art.decor(c,"plant",w*.045f,h*(.84f-shift),w*.26f,clock*.5f,still,current=plantCurrent,animatePlants=state.plantMotion,plantDetail=plantDetail)
        art.decor(c,"wood",w*.19f,h*(.89f-shift),w*.25f,clock)
        art.decor(c,"plant",w*.35f,h*(.89f-shift),w*.17f,clock*.5f+2,still,current=plantCurrent,animatePlants=state.plantMotion,plantDetail=plantDetail)
        art.decor(c,"cave",w*.70f,h*(.91f-shift),w*.18f)
        art.decor(c,"plant",w*.93f,h*(.83f-shift),w*.29f,clock*.5f+4,still,current=plantCurrent,animatePlants=state.plantMotion,plantDetail=plantDetail)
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
                    DecorHabitat.Behavior.TUNNEL,DecorHabitat.Behavior.SHELTER->if(v.stage<=1||v.stage==4)f.depth else plane+.012f
                    DecorHabitat.Behavior.ARCH->f.depth
                    DecorHabitat.Behavior.PASS->if(PremiumDecorCollision.shaped(v.id))f.depth else plane-.012f
                    DecorHabitat.Behavior.PERCH->if(PremiumDecorCollision.shaped(v.id))f.depth else plane+.018f
                }
            }else f.depth
            renderNodes.add(DepthNode(z,swimmer=f))
        }
        renderNodes.sortBy{it.z}
        for(node in renderNodes){
            val d=node.item
            if(d!=null){
                val phase=if(d.id in PlantMotion.ids)PlantMotion.phase(clock,d.x,d.y) else if(PremiumDecorCollision.shaped(d.id))PremiumDecorMotion.phase(clock,d.x,d.y) else clock
                art.decor(c,d.id,d.x*w,displayY(d.y)*h,objectSize(d.id,w),phase,if(SideDecor.isSide(d.id))wallpaper&&state.wallpaperFps==20 else wallpaper,d.x>.5f,
                    when(d.id){"lamp"->state.lampOn;"premium_lantern"->d.lit;else->true},state.lightEffects,plantCurrent,state.plantMotion,plantDetail)
            }
            else node.swimmer?.let{drawSwimmer(c,it,w,h)}
        }
        if(placementId!=null)draft?.let{d->art.decor(c,d.id,d.x*w,d.y*h,objectSize(d.id,w),if(d.id in PlantMotion.ids)PlantMotion.phase(clock,d.x,d.y) else if(PremiumDecorCollision.shaped(d.id))PremiumDecorMotion.phase(clock,d.x,d.y) else clock,false,d.x>.5f,when(d.id){"lamp"->state.lampOn;"premium_lantern"->d.lit;else->true},state.lightEffects,plantCurrent,state.plantMotion,plantDetail)}
        if(state.supporter&&state.lightEffects&&state.lightingPalette!=0){
            val tint=when(state.lightingPalette){1->0x2441efec;2->0x2cbb86fc;3->0x2ceeb34a;else->0}
            color(Color.WHITE);p.shader=LinearGradient(0f,0f,0f,h,intArrayOf(tint,tint and 0x00ffffff),null,Shader.TileMode.CLAMP)
            c.drawRect(0f,0f,w,h,p);p.shader=null
        }
        if(state.bubbles)for(i in 0 until (if(wallpaper&&state.wallpaperFps==20)8 else 19)){val x=((i*37)%97)/97f*w+sin(clock+i)*w*.009f;val y=h*(1f-((clock*(.024f+i%4*.01f)+i*.137f)%1f));val r=w*(.003f+i%3*.002f);color(0x6695efff);p.style=Paint.Style.STROKE;p.strokeWidth=max(1f,w*.0018f);c.drawCircle(x,y,r,p);p.style=Paint.Style.FILL}
        // The air stream follows its installed pump, including when moved.
        val pump=if(selected==Target(gearId="pump")&&draft!=null)draft else state.gearPositions["pump"]
        if(pump!=null&&state.bubbles&&state.pumpOn){for(i in 0..(if(wallpaper&&state.wallpaperFps==20)5 else 12)){
            val t=(clock*(.15f+i%3*.01f)+i/13f)%1f
            val y=(displayY(pump.y)-t*.9f)*h;val x=pump.x*w+sin(t*12+i)*w*.012f
            if(y>0){val r=w*(.0045f+i%4*.0018f);color(0x88b1f4ff.toInt());p.style=Paint.Style.STROKE;p.strokeWidth=max(1f,w*.002f);c.drawCircle(x,y,r,p);p.style=Paint.Style.FILL;color(0xaaccffff.toInt());c.drawCircle(x-r*.35f,y-r*.4f,r*.2f,p)}
        }}
        if(!inspectMode&&!decorateMode){
            for(a in pellets){
                val r=w*(if(a.premium).009f else .006f)
                val fade=FeedMotion.opacity(a.settled)
                color(when{a.funFeed->0xffa3ecd9.toInt();a.premium->0xffe8b365.toInt();else->0xffcfae79.toInt()})
                p.alpha=(255*fade).toInt();c.drawCircle(a.x*w,a.y*h,r,p)
                color(if(a.funFeed)0xffe3fff6.toInt() else 0xfff8dfa1.toInt())
                p.alpha=(255*fade).toInt();c.drawCircle(a.x*w-r*.25f,a.y*h-r*.25f,r*.3f,p)
            }
            for(b in playBites){
                val t=(b.life/.42f).coerceIn(0f,1f)
                color(Color.argb((t*145).toInt(),172,255,227));p.style=Paint.Style.STROKE;p.strokeWidth=max(1f,w*.002f)
                c.drawCircle(b.x*w,b.y*h,w*(.008f+.017f*(1f-t)),p);p.style=Paint.Style.FILL
            }
        }
        p.alpha=255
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
