package com.example.livingaquarium

import android.app.Activity
import android.app.AlertDialog
import android.app.WallpaperManager
import android.content.*
import android.graphics.*
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.RippleDrawable
import android.graphics.drawable.BitmapDrawable
import android.graphics.drawable.LayerDrawable
import android.graphics.drawable.Drawable
import android.content.res.ColorStateList
import android.os.Bundle
import android.view.*
import android.widget.*

class MainActivity:Activity(){
    private val navy=0xff0d293b.toInt()
    private val panel=0xe9183f50.toInt()
    private val tile=0xf01a4858.toInt()
    private val mint=0xff80dad0.toInt()
    private val white=0xffddf4ee.toInt()
    private val muted=0xffb0cdd1.toInt()
    private val gold=0xffeec876.toInt()
    private lateinit var audio:GameAudio
    private lateinit var titleLabel:TextView
    private var relaxation=false
    private val relaxVisibility=mutableMapOf<View,Int>()
    private var relaxExit:View?=null
    private fun enterRelaxation(){
        show("Tank");if(relaxation)return
        relaxation=true;tank.inspectMode=false;tank.cancelPlacement();tank.relaxMode=true
        relaxVisibility.clear()
        for(i in 0 until root.childCount){val child=root.getChildAt(i);if(child!=body){relaxVisibility[child]=child.visibility;child.visibility=View.GONE}}
        val controls=tankPanel.getChildAt(1);relaxVisibility[controls]=controls.visibility;controls.visibility=View.GONE
        val exit=action("Exit relaxation"){exitRelaxation()}.apply{alpha=.82f}
        relaxExit=exit;body.addView(exit,FrameLayout.LayoutParams(-2,-2,Gravity.TOP or Gravity.END).apply{setMargins(0,dp(8),dp(10),0)})
        toast("Relaxation mode · use Exit or Android Back")
    }
    private fun exitRelaxation(){
        if(!relaxation)return
        relaxation=false;tank.relaxMode=false
        relaxExit?.let{body.removeView(it)};relaxExit=null
        for((v,visible) in relaxVisibility)v.visibility=visible
        relaxVisibility.clear();headerUpdate();renderGuide();updateMode()
    }
    private fun applyAudio(){audio.ambience(if(game.supporter)game.ambientMode else 0);audio.volumes(game.musicVolume,game.effectsVolume)}
    private var settingsReturn="Tank"
    private var lastLevel=-1
    private lateinit var root:LinearLayout
    private lateinit var body:FrameLayout
    private lateinit var tank:AquariumView
    private lateinit var header:TextView
    private lateinit var balance:TextView
    private lateinit var notificationButton:TextView
    private lateinit var progress:ProgressBar
    private lateinit var info:TextView
    private lateinit var tankHint:TextView
    private lateinit var inspectButton:TextView
    private lateinit var feedButton:TextView
    private lateinit var funFeedButton:TextView
    private lateinit var normalControls:LinearLayout
    private lateinit var editControls:LinearLayout
    private lateinit var storeButton:TextView
    private lateinit var doneButton:TextView
    private lateinit var nav:LinearLayout
    private var awardsBadge:TextView?=null
    private var awardsNav:View?=null
    private var completedAwardsExpanded=false
    private var awardCelebration:String?=null
    private lateinit var tankPanel:LinearLayout
    private lateinit var tutorialBox:LinearLayout
    private lateinit var masterQuick:TextView
    private var sortMode=0
    private var filterMode=0
    private var visibleFish=24
    private val sorts=listOf("Rarity","Species","Age","Health")
    private val filters=listOf("All living fish","In tank","Stored","Needs care")
    private val guideTitles=listOf("Welcome to Living Aquarium","Feed your fish","Collect gold","Visit the shop","Discover rarity","Add fish to your tank","Inspect a fish","Decorate your aquarium","Keep the water clean","Make it your wallpaper")
    private val guideText=listOf(
        "Grow a living collection. Your fish continue producing gold while you are away.",
        "Tap the water or Feed to drop flakes. Hungry fish swim to the food and earn XP.",
        "Tap a falling coin or gold pile to collect it. If no gold has dropped yet, wait a little or continue.",
        "Browse unlocked fish in Shop. Buy one with gold; every purchase rolls a rarity.",
        "In Items, tap Inspect to see rarity, health and gold production. Rare designs are visibly different.",
        "In Items > Fish, tap Add to tank on a stored fish. Store returns it to your collection.",
        "Tap a highlighted fish to inspect its health. Press Done to resume feeding.",
        "Items > Decor lets you place owned items. Level 3 unlocks the first decoration. Drag owned items in Decorate mode. Fish explore caves, tunnels and resting leaves on their own.",
        "Check water quality, sick fish and medicine in Care. Clean tank when needed. Illness can become fatal if untreated.",
        "Tap Wallpaper and choose Set wallpaper in Android's preview. Your aquarium stays alive on your home screen."
    )

    private var menu:View?=null
    private var menuScroll:ScrollView?=null
    private var page="Tank"
    private var shopCategory="Fish"
    private var invCategory="Fish"
    private val game get()=tank.state
    private fun dp(v:Int)=(v*resources.displayMetrics.density+.5f).toInt()
    private fun mix(a:Int,b:Int,t:Float)=Color.argb(Color.alpha(a),(Color.red(a)*(1-t)+Color.red(b)*t).toInt(),(Color.green(a)*(1-t)+Color.green(b)*t).toInt(),(Color.blue(a)*(1-t)+Color.blue(b)*t).toInt())
    private fun bg(color:Int,r:Int=20,stroke:Int=0)=GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM,intArrayOf(mix(color,Color.WHITE,.075f),color,mix(color,navy,.14f))).apply{
        cornerRadius=dp(r).toFloat();setStroke(dp(1),if(stroke!=0)stroke else mix(color,mint,.24f))
    }
    private fun glassButton(color:Int,r:Int=22)=RippleDrawable(ColorStateList.valueOf(0x44c2ffff),bg(color,r),bg(Color.WHITE,r))
    private fun pageGradient()=GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM,intArrayOf(0xff143d50.toInt(),navy,0xff0b2638.toInt()))
    private fun pageBackdrop():Drawable{
        val picture=getDrawable(R.drawable.classic_aquascape)?.mutate()
        if(picture is BitmapDrawable){picture.gravity=Gravity.FILL;picture.alpha=62;return LayerDrawable(arrayOf<Drawable>(pageGradient(),picture))}
        return pageGradient()
    }
    private fun sound(cue:String="tap"){
        val reward=cue.startsWith("rarity")||cue in listOf("gold","purchase","rare","level","award","care","supporter")
        if(::audio.isInitialized&&cue.isNotEmpty()&&(!reward||!::tank.isInitialized||game.rewardSounds))audio.play(cue)
    }
    private fun rewardHaptic(){
        if(game.rewardHaptics&&::root.isInitialized)root.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY)
    }
    private fun playReward(cue:String="purchase"){sound(cue);rewardHaptic()}
    private var rewardBanner:TextView?=null
    private var coinFx:RewardEffects?=null
    private fun celebrate(message:String,cue:String="award",tint:Int=gold,tier:Int=2){
        playReward(cue)
        if(!game.rewardAnimations||root.width<=0||root.height<=0){toast(message);return}
        rewardBanner?.let{root.overlay.remove(it)}
        val banner=text(message,14f,white,true).apply{
            gravity=Gravity.CENTER;maxLines=3;setPadding(dp(14),dp(11),dp(14),dp(11))
            background=bg(0xff1d4555.toInt(),18,tint);alpha=0f;translationY=-dp(8).toFloat()
            importantForAccessibility=View.IMPORTANT_FOR_ACCESSIBILITY_YES
        }
        val w=minOf(dp(360),root.width-dp(28));if(w<=0){toast(message);return}
        banner.measure(View.MeasureSpec.makeMeasureSpec(w,View.MeasureSpec.EXACTLY),View.MeasureSpec.makeMeasureSpec(0,View.MeasureSpec.UNSPECIFIED))
        val top=(body.top+dp(12)).coerceIn(0,(root.height-dp(88)).coerceAtLeast(0))
        val left=(root.width-w)/2
        root.overlay.add(banner);banner.layout(left,top,left+w,top+banner.measuredHeight)
        rewardBanner=banner;banner.animate().alpha(1f).translationY(0f).setDuration(240L).start()
        banner.postDelayed({
            banner.animate().alpha(0f).setDuration(260L).withEndAction{root.overlay.remove(banner);if(rewardBanner===banner)rewardBanner=null}.start()
        },2200L)
        val fx=RewardEffects(this,tint,tier)
        val h=dp(160).coerceAtMost(root.height-top)
        if(h>0){root.overlay.add(fx);fx.layout(left,top,left+w,top+h);root.postDelayed({root.overlay.remove(fx)},1350L)}
        root.announceForAccessibility(message)
    }
    private fun flyGold(x:Float,y:Float){
        rewardHaptic();if(!game.rewardAnimations||root.width<=0)return
        val r=IntArray(2);val a=IntArray(2);val b=IntArray(2)
        root.getLocationOnScreen(r);tank.getLocationOnScreen(a);balance.getLocationOnScreen(b)
        val fx=RewardEffects(this,gold,1,true,a[0]-r[0]+tank.width*x,a[1]-r[1]+tank.height*y,
            b[0]-r[0]+balance.width*.5f,b[1]-r[1]+balance.height*.24f)
        coinFx?.let{root.overlay.remove(it)};coinFx=fx
        root.overlay.add(fx);fx.layout(0,0,root.width,root.height);root.postDelayed({root.overlay.remove(fx);if(coinFx===fx)coinFx=null},820L)
        balance.animate().cancel();balance.scaleX=1.06f;balance.scaleY=1.06f
        balance.animate().scaleX(1f).scaleY(1f).setDuration(350L).start()
    }
    private fun text(t:String,size:Float=14f,color:Int=white,bold:Boolean=false)=TextView(this).apply{
        text=t;textSize=size;setTextColor(color);includeFontPadding=false
        if(bold)typeface=Typeface.create("sans-serif-medium",Typeface.NORMAL)
    }
    private fun vertical(pad:Int=0)=LinearLayout(this).apply{orientation=LinearLayout.VERTICAL;setPadding(dp(pad),dp(pad),dp(pad),dp(pad))}
    private fun horizontal()=LinearLayout(this).apply{orientation=LinearLayout.HORIZONTAL;gravity=Gravity.CENTER_VERTICAL}
    private fun gap(n:Int=8)=View(this).apply{layoutParams=LinearLayout.LayoutParams(1,dp(n))}
    private fun action(t:String,primary:Boolean=false,enabled:Boolean=true,cue:String="tap",run:()->Unit):TextView=text(t,13f,if(!enabled)muted else if(primary)navy else white,true).apply{
        gravity=Gravity.CENTER;minHeight=dp(44);setPadding(dp(8),dp(9),dp(8),dp(9));background=glassButton(if(!enabled)0xff203e49.toInt() else if(primary)mint else 0xff276677.toInt())
        isEnabled=enabled;isClickable=enabled;isFocusable=enabled;isSoundEffectsEnabled=false
        if(enabled)setOnClickListener{
            sound(cue);animate().cancel();scaleX=.97f;scaleY=.97f;animate().scaleX(1f).scaleY(1f).setDuration(160L).start();run()
        }
    }
    private fun addFlex(r:LinearLayout,v:View,margin:Int=0){r.addView(v,LinearLayout.LayoutParams(0,-2,1f).apply{if(margin>0)setMargins(dp(margin),0,dp(margin),0)})}
    private fun bar():ProgressBar=ProgressBar(this,null,android.R.attr.progressBarStyleHorizontal).apply{
        progressTintList=android.content.res.ColorStateList.valueOf(mint)
        progressBackgroundTintList=android.content.res.ColorStateList.valueOf(0xff274b58.toInt())
        max=100
    }
    override fun onCreate(savedInstanceState:Bundle?){
        super.onCreate(savedInstanceState)
        window.statusBarColor=navy;window.navigationBarColor=navy
        if(android.os.Build.VERSION.SDK_INT>=30)window.setDecorFitsSystemWindows(false)
        root=vertical().apply{background=pageGradient()}
        volumeControlStream=android.media.AudioManager.STREAM_MUSIC
        audio=GameAudio(this)
        root.setOnApplyWindowInsetsListener{v,i->
            if(android.os.Build.VERSION.SDK_INT>=30){val b=i.getInsets(WindowInsets.Type.systemBars());v.setPadding(b.left,b.top,b.right,b.bottom)}
            else v.setPadding(i.systemWindowInsetLeft,i.systemWindowInsetTop,i.systemWindowInsetRight,i.systemWindowInsetBottom);i
        }
        val top=vertical(12).apply{background=bg(panel,23,0xff427181.toInt())}
        val line=horizontal();val title=vertical();titleLabel=text("LIVING AQUARIUM",13f,mint,true);title.addView(titleLabel);header=text("Level 1",22f,white,true);title.addView(header);line.addView(title,LinearLayout.LayoutParams(0,-2,1f))
        balance=text("",15f,gold,true).apply{gravity=Gravity.END};line.addView(balance)
        notificationButton=action("!"){showNotificationCenter()}.apply{textSize=14f;contentDescription="Aquarium notifications";setPadding(0,0,0,0)}
        line.addView(notificationButton,LinearLayout.LayoutParams(dp(34),dp(34)).apply{leftMargin=dp(6)})
        val gearButton=action("⚙"){settings()}.apply{textSize=23f;contentDescription="Settings";setPadding(0,0,0,0)}
        line.addView(gearButton,LinearLayout.LayoutParams(dp(40),dp(40)).apply{leftMargin=dp(5)})
        top.addView(line);top.addView(gap(7));progress=bar();top.addView(progress,LinearLayout.LayoutParams(-1,dp(8)));top.addView(gap(7));info=text("",12f,muted);top.addView(info);root.addView(top,LinearLayout.LayoutParams(-1,-2).apply{setMargins(dp(8),dp(6),dp(8),dp(5))})
        masterQuick=action("MASTER MODE · Open test controls",true){if(game.master)show("Master")}
        masterQuick.visibility=View.GONE;root.addView(masterQuick)
        tutorialBox=vertical(10).apply{background=bg(panel,18);visibility=View.GONE};root.addView(tutorialBox,LinearLayout.LayoutParams(-1,-2).apply{setMargins(dp(8),0,dp(8),dp(5))})
        body=FrameLayout(this);root.addView(body,LinearLayout.LayoutParams(-1,0,1f))
        tankPanel=vertical();tank=AquariumView(this,false).apply{background=bg(navy,22);clipToOutline=true}
        tankPanel.addView(tank,LinearLayout.LayoutParams(-1,0,1f).apply{setMargins(dp(5),0,dp(5),0)})
        val controls=vertical(8).apply{background=bg(panel,23)}
        tankHint=text("Tap gold to collect · Tap water to feed",12f,muted).apply{gravity=Gravity.CENTER};controls.addView(tankHint);controls.addView(gap(6))
        normalControls=horizontal()
        feedButton=action("Feed",true,cue=""){tank.selectFeedMode(false);tank.feed()}.apply{textSize=11.5f;setPadding(dp(2),dp(8),dp(2),dp(8));contentDescription="Normal feed"}
        addFlex(normalControls,feedButton,1)
        funFeedButton=action("Fun feed",cue=""){tank.selectFeedMode(true);tank.feed()}.apply{textSize=11.5f;setPadding(dp(2),dp(8),dp(2),dp(8));contentDescription="Fun feed · unlimited play food"}
        addFlex(normalControls,funFeedButton,1)
        inspectButton=action("Inspect"){tank.inspectMode=!tank.inspectMode;updateMode()}.apply{textSize=11.5f;setPadding(dp(2),dp(8),dp(2),dp(8))}
        addFlex(normalControls,inspectButton,1)
        addFlex(normalControls,action("Decorate"){tank.startDecorating()}.apply{textSize=11.5f;setPadding(dp(2),dp(8),dp(2),dp(8))},1)
        addFlex(normalControls,action("Wallpaper"){wallpaper()}.apply{textSize=10.5f;setPadding(dp(1),dp(8),dp(1),dp(8))},1)
        controls.addView(normalControls)
        editControls=horizontal()
        addFlex(editControls,action("Items"){invCategory="Decor";show("Items")},2)
        storeButton=action("Store"){tank.storeSelection()};addFlex(editControls,storeButton,2)
        doneButton=action("Done",true){tank.cancelPlacement()};addFlex(editControls,doneButton,2)
        editControls.visibility=View.GONE;controls.addView(editControls)
        tankPanel.addView(controls,LinearLayout.LayoutParams(-1,-2).apply{setMargins(dp(8),dp(5),dp(8),0)})
        body.addView(tankPanel,FrameLayout.LayoutParams(-1,-1))
        nav=horizontal().apply{setPadding(dp(5),dp(5),dp(5),dp(5));background=bg(panel,26,0xff437485.toInt())}
        root.addView(nav,LinearLayout.LayoutParams(-1,-2).apply{setMargins(dp(8),dp(5),dp(8),dp(6))})
        tank.feedback={toast(it);headerUpdate()}
        tank.changed={headerUpdate()}
        tank.modeChanged={updateMode()}
        tank.inspect={id->sound();inspectPet(id)}
        tank.sound={cue->sound(cue)}
        tank.collectedAt={x,y->flyGold(x,y)}
        tank.gearSettings={id->gearControls(id)}
        applyAudio()
        setContentView(root);root.requestApplyInsets();show("Tank");updateMode()
        if(intent?.action==HealthAlerts.OPEN_CARE)openHealthIntent(intent) else if(!game.master){if(game.tutorialStep==-1)game.startTutorial();if(game.tutorialStep in 0..9)openGuideStep()};renderGuide();HealthAlerts.ensureScheduled(this)
    }
    private fun headerUpdate(){
        val previous=lastLevel;lastLevel=game.level
        if(previous>=1&&game.level>previous&&!game.master){
            val unlocked=Catalog.all.filter{it.level in (previous+1)..game.level&&game.allowed(it.id)}
            val amount=((previous+1)..game.level).sumOf{Catalog.reward(it)}
            val names=unlocked.take(3).joinToString(" · "){it.name}
            celebrate("Level ${game.level}!  +$amount gold"+if(names.isNotEmpty())"\nUnlocked: $names" else "", "level",mint,3)
            if(game.rewardAnimations){progress.scaleY=1.45f;progress.animate().scaleY(1f).setDuration(620L).start()}
        }
        titleLabel.text=if(game.supporter)game.aquariumName.ifBlank{"LIVING AQUARIUM"}+"  ✦" else "LIVING AQUARIUM"
        header.text=if(game.master)"MASTER · Lv 50" else "Level ${game.level} / 50"
        balance.text=(if(game.master)"∞ gold" else "${game.coins} gold")+"\n+${game.pendingGold()} in tank"
        masterQuick.visibility=if(!relaxation&&BuildConfig.DEBUG&&game.master)View.VISIBLE else View.GONE
        progress.max=Catalog.threshold(game.level);progress.progress=if(game.level==50)progress.max else game.xp
        info.text=if(game.level==50)"MAX LEVEL  ·  ${game.feeds+game.premium} food  ·  Water ${game.quality.toInt()}%"
        else "${game.xp}/${progress.max} XP  ·  ${game.feeds+game.premium} food  ·  Water ${game.quality.toInt()}%"
        val sick=game.sickPets().size;if(sick>0)info.append("  ·  $sick sick")
        val lost=game.deceasedPets().count{it.active};if(lost>0)info.append("  ·  $lost deceased")
        val count=notices().size
        val label=if(count==0)"!" else "!$count"
        if(notificationButton.text.toString()!=label){
            notificationButton.text=label;notificationButton.background=glassButton(if(count>0)0xffb47545.toInt() else 0xff276677.toInt(),34)
        }
        notificationButton.contentDescription="$count aquarium notifications"
        val unclaimed=game.awardGroups().ready.size
        awardsBadge?.let{badge->
            badge.text=unclaimed.toString()
            badge.visibility=if(unclaimed>0)View.VISIBLE else View.GONE
        }
        awardsNav?.contentDescription=if(unclaimed>0)"Awards, $unclaimed rewards ready to claim" else "Awards"
    }
    private data class Notice(val title:String,val detail:String,val button:String,val color:Int,val run:()->Unit)
    private fun notices():List<Notice>{
        val list=mutableListOf<Notice>()
        val sick=game.sickPets()
        val untreated=sick.count{it.treatmentHours<=0f}
        if(untreated>0){
            val eligible=game.treatmentPlan().ids.size
            list.add(Notice("$untreated fish need medicine","$eligible can be treated with your inventory","Open Care",0xffffb1a0.toInt()){show("Care")})
        }
        val treating=sick.count{it.treatmentHours>0f}
        if(treating>0)list.add(Notice("$treating fish recovering","Treatment continues while away","View recovery",mint){show("Care")})
        val weak=game.needsCare().count{it.illness==null}
        if(weak>0)list.add(Notice("$weak fish need attention","Check health, food and water","Open Care",0xffffb1a0.toInt()){show("Care")})
        if(game.quality<60f)list.add(Notice("Water needs cleaning","${game.quality.toInt()}% clean","Clean tank",mint){toast(game.clean());tank.sync();if(page=="Care")show("Care",true)})
        val hungry=game.activePets().count{it.hunger>75f}
        if(hungry>0)list.add(Notice("$hungry hungry fish","Feed them when convenient","Open tank",mint){show("Tank")})
        val dead=game.deceasedPets().count{it.active}
        if(dead>0)list.add(Notice("$dead fish passed away","Visit the aquarium memorial","Open Care",muted){show("Care")})
        val rewards=game.awardGroups().ready.size
        if(rewards>0)list.add(Notice("$rewards achievement rewards","Your achievements are ready to claim","View awards",gold){show("Awards")})
        if(game.canDaily())list.add(Notice("Daily gift available","+${Economy.DAILY_GOLD} gold and ${Economy.DAILY_FOOD} food","Claim gift",gold){claimDailyGift()})
        val unlocked=game.unseenUnlocks()
        if(unlocked.isNotEmpty())list.add(Notice("${unlocked.size} new unlocks",unlocked.take(4).joinToString(" · "){it.name},"Visit shop",gold){shopCategory=unlocked.first().group;show("Shop")})
        return list
    }
    private fun showNotificationCenter(){
        game.advance();game.save();headerUpdate()
        val popup=PopupWindow(this)
        val box=vertical(13).apply{background=bg(panel,22,0xff6b9aab.toInt())}
        box.addView(text("Aquarium notifications",18f,white,true));box.addView(gap(9))
        val scroller=ScrollView(this);val rows=vertical()
        val list=notices()
        if(list.isEmpty())rows.addView(text("You're all caught up. Enjoy your aquarium.",14f,mint))
        for(n in list){
            val row=vertical(10).apply{background=bg(tile,16)}
            row.addView(text(n.title,15f,n.color,true));row.addView(gap(4));row.addView(text(n.detail,12f,muted));row.addView(gap(5))
            row.addView(action(n.button){popup.dismiss();n.run();headerUpdate()});rows.addView(row);rows.addView(gap(6))
        }
        scroller.addView(rows);box.addView(scroller,LinearLayout.LayoutParams(-1,if(list.size>=3)dp(320) else -2))
        popup.contentView=box;popup.width=minOf(dp(340),resources.displayMetrics.widthPixels-dp(24));popup.height=-2
        popup.isFocusable=true;popup.isOutsideTouchable=true;popup.setBackgroundDrawable(bg(panel,22));popup.elevation=dp(8).toFloat()
        popup.showAsDropDown(notificationButton,0,dp(6),Gravity.END)
    }
    private fun gearControls(id:String){
        if(id !in game.gear)return
        val item=Catalog.get(id) ?: return
        val labels=mutableListOf(when(id){"lamp"->if(game.lampOn)"Switch to daylight" else "Switch to moonlight";"pump"->if(game.pumpOn)"Turn off air pump" else "Turn on air pump";"collector"->"Collect all gold now";"auto"->"Dispense one serving";else->"Check filter status"})
        val actions=mutableListOf<()->Unit>({tank.gearAction(id)})
        labels.add("Move equipment");actions.add{show("Tank");tank.selectGear(id)}
        labels.add(if(game.gearVisibleOnWallpaper(id))"Hide in wallpaper" else "Show in wallpaper");actions.add{game.setWallpaperGearVisible(id,!game.gearVisibleOnWallpaper(id));toast("Wallpaper preference saved")}
        if(id=="auto"||id=="collector"){
            val enabled=if(id=="auto")game.autoOn else game.collectorOn
            labels.add(if(enabled)"Disable automatic operation" else "Enable automatic operation")
            actions.add{game.advance();if(id=="auto")game.autoOn=!enabled else game.collectorOn=!enabled;game.save();toast(if(enabled)"Automatic operation off" else "Automatic operation on")}
        }
        AlertDialog.Builder(this).setTitle(item.name).setItems(labels.toTypedArray()){_,i->sound();actions[i]();headerUpdate()}.setNegativeButton("Close",null).show()
    }
    private fun updateMode(){
        val editing=tank.decorateMode;val inspecting=tank.inspectMode
        normalControls.visibility=if(editing)View.GONE else View.VISIBLE
        editControls.visibility=if(editing)View.VISIBLE else View.GONE
        inspectButton.text=if(inspecting)"Done" else "Inspect"
        inspectButton.background=glassButton(if(inspecting)gold else 0xff276677.toInt())
        inspectButton.setTextColor(if(inspecting)navy else mint)
        for((button,isFun) in listOf(feedButton to false,funFeedButton to true)){
            val enabled=!inspecting&&!editing
            val chosen=tank.funFeedMode==isFun
            button.isEnabled=enabled;button.isClickable=enabled
            button.background=glassButton(if(!enabled)0xff203e49.toInt() else if(chosen)mint else 0xff276677.toInt())
            button.setTextColor(if(!enabled)muted else if(chosen)navy else mint)
        }
        storeButton.isEnabled=tank.canStoreSelection;storeButton.isClickable=tank.canStoreSelection
        storeButton.background=glassButton(if(tank.canStoreSelection)0xff276677.toInt() else 0xff203e49.toInt())
        storeButton.setTextColor(if(tank.canStoreSelection)mint else muted)
        doneButton.text=if(tank.placingNew)"Cancel" else "Done"
        tankHint.text=when{
            tank.placingNew->"Place ${tank.selectedName} · Green = fits"
            editing&&tank.selectedName!=null->"${tank.selectedName} · Drag · green = fits"
            editing->"Select and drag your decor or gear"
            inspecting->"Tap a fish to inspect · Feeding paused"
            tank.funFeedMode->"Fun feed · Tap water · No XP or food cost"
            else->"Tap gold or gear · Tap water to feed"
        }
    }
    private fun toast(t:String){Toast.makeText(this,t,Toast.LENGTH_SHORT).show()}
    private fun show(next:String,preserve:Boolean=false){
        if(relaxation)exitRelaxation()
        if(page=="Tank"&&next!="Tank"){tank.inspectMode=false;tank.cancelPlacement();updateMode();tank.save()}
        game.advance();game.save()
        val oldScroll=if(preserve)menuScroll?.scrollY ?: 0 else 0
        page=next
        if(next=="Shop")game.acknowledgeUnlocks()
        menu?.let{body.removeView(it)};menu=null;menuScroll=null
        tank.running=next=="Tank";tankPanel.visibility=if(next=="Tank")View.VISIBLE else View.GONE
        if(next!="Tank"){
            val outer=vertical(12);outer.background=pageBackdrop()
            val scroll=ScrollView(this).apply{isFillViewport=true;isVerticalScrollBarEnabled=false}
            val contents=vertical()
            when(next){
                "Shop"->shop(contents)
                "Supporter"->supporterPage(contents)
                "Items"->inventory(contents)
                "Care"->care(contents)
                "Awards"->awards(contents)
                "Master"->if(BuildConfig.DEBUG&&game.master)masterPanel(contents)
                "Book"->collectionBook(contents)
                "Settings"->settingsPage(contents)
            }
            scroll.addView(contents);outer.addView(scroll,LinearLayout.LayoutParams(-1,0,1f));body.addView(outer,FrameLayout.LayoutParams(-1,-1));menu=outer;menuScroll=scroll;scroll.post{scroll.scrollTo(0,oldScroll)};if(!preserve){outer.alpha=.65f;outer.animate().alpha(1f).setDuration(200L).start()}
        }else tank.sync()
        nav.removeAllViews();awardsBadge=null;awardsNav=null
        for(name in listOf("Tank","Shop","Items","Care","Awards")){
            val active=name==next||(name=="Items"&&next=="Book")||(name=="Shop"&&next=="Supporter")
            val b=vertical(4).apply{if(active)background=glassButton(0xff286c78.toInt(),20);gravity=Gravity.CENTER;isClickable=true;isFocusable=true;isSoundEffectsEnabled=false;contentDescription=name;setOnClickListener{sound();show(name)}}
            if(name=="Awards"){
                val iconBox=FrameLayout(this)
                iconBox.addView(OceanIcon(name,if(active)mint else muted),FrameLayout.LayoutParams(dp(26),dp(26),Gravity.CENTER))
                val badge=text("",10f,navy,true).apply{
                    gravity=Gravity.CENTER;minWidth=dp(18);setPadding(dp(3),0,dp(3),0)
                    background=bg(gold,12);visibility=View.GONE
                }
                iconBox.addView(badge,FrameLayout.LayoutParams(-2,dp(17),Gravity.TOP or Gravity.END))
                b.addView(iconBox,LinearLayout.LayoutParams(dp(51),dp(26)))
                awardsBadge=badge;awardsNav=b
            }else b.addView(OceanIcon(name,if(active)mint else muted),LinearLayout.LayoutParams(dp(26),dp(26)))
            b.addView(text(name,11f,if(active)white else muted,true).apply{gravity=Gravity.CENTER})
            nav.addView(b,LinearLayout.LayoutParams(0,dp(54),1f).apply{setMargins(dp(2),0,dp(2),0)})
        }
        headerUpdate();renderGuide()
    }
    private fun renderGuide(){
        tutorialBox.removeAllViews()
        val step=game.tutorialStep
        if(relaxation||game.master||step !in 0..9){tutorialBox.visibility=View.GONE;return}
        tutorialBox.visibility=View.VISIBLE
        tutorialBox.addView(text("${step+1}/10  ·  ${guideTitles[step]}",12f,mint,true))
        tutorialBox.addView(gap(3));tutorialBox.addView(text(guideText[step],12f,white))
        val row=horizontal()
        addFlex(row,action("Skip"){game.skipTutorial();renderGuide();toast("Tutorial skipped. Replay in Settings.")},2)
        addFlex(row,action(if(step==9)"Finish" else "Next",true){
            val reward=game.nextTutorial()
            if(reward!=null){renderGuide();headerUpdate();if(reward.contains("+100 gold"))celebrate(reward,"award",mint,2)else toast(reward)}else openGuideStep()
        },2)
        tutorialBox.addView(row)
    }
    private fun openGuideStep(){
        when(game.tutorialStep){
            0,1,2,9->{show("Tank");tank.inspectMode=false;tank.cancelPlacement();updateMode()}
            3->{shopCategory="Fish";show("Shop")}
            4,5->{invCategory="Fish";filterMode=0;show("Items")}
            6->{show("Tank");tank.inspectMode=true;updateMode()}
            7->{invCategory="Decor";show("Items")}
            8->show("Care")
        }
        renderGuide()
    }
    private fun heading(parent:LinearLayout,title:String,subtitle:String){
        parent.addView(text(title,28f,white,true));parent.addView(gap(5));parent.addView(text(subtitle,13f,muted));parent.addView(gap(16))
    }
    private fun tabs(parent:LinearLayout,selected:String,onTab:(String)->Unit){
        val scroll=HorizontalScrollView(this).apply{isHorizontalScrollBarEnabled=false;isFillViewport=true}
        val row=horizontal().apply{setPadding(dp(2),dp(4),dp(2),dp(4))}
        for(name in listOf("Fish","Food","Medicine","Decor","Gear","Backgrounds")){
            row.addView(action(name,selected==name){onTab(name)}.apply{setPadding(dp(13),dp(8),dp(13),dp(8));minHeight=dp(42)},LinearLayout.LayoutParams(-2,-2).apply{rightMargin=dp(6)})
        }
        scroll.addView(row);parent.addView(scroll);parent.addView(gap(12))
        scroll.post{val index=listOf("Fish","Food","Medicine","Decor","Gear","Backgrounds").indexOf(selected);if(index>=2)scroll.smoothScrollTo(row.getChildAt(index).left,0)}
    }
    private inner class Picture(id:String,private val rarity:Rarity=Rarity.COMMON,private val animated:Boolean=false,private val hidden:Boolean=false):View(this@MainActivity){
        private val art=Art(this@MainActivity);private val itemId=id
        private val bitmapPaint=Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
        private var image:Bitmap?=null
        override fun onSizeChanged(w:Int,h:Int,oldw:Int,oldh:Int){super.onSizeChanged(w,h,oldw,oldh);image=null}
        override fun onDraw(c:Canvas){
            super.onDraw(c);if(width<1||height<1)return
            if(Catalog.get(itemId)?.group=="Backgrounds"){
                if(image==null){val w=width.coerceAtMost(720);val h=(height.toFloat()*w/width).toInt().coerceAtLeast(1);image=art.scenePreview(w,h,itemId)}
                image?.let{c.drawBitmap(it,null,RectF(0f,0f,width.toFloat(),height.toFloat()),bitmapPaint)}
            }else{
                val phase=if(animated)(android.os.SystemClock.elapsedRealtime()%12000L)/1000f*6f else .7f
                art.thumbnail(c,itemId,width.toFloat(),height.toFloat(),rarity,phase,hidden)
                if(animated&&isShown)postInvalidateDelayed(33L)
            }
        }
    }
    private fun cards(parent:LinearLayout,items:List<Item>,inventoryMode:Boolean){
        if(items.isEmpty()){parent.addView(text("Nothing here yet. Visit the shop to collect items.",15f,muted));return}
        for(pair in items.chunked(2)){
            val row=horizontal().apply{gravity=Gravity.TOP}
            for(item in pair){
                val card=vertical(9).apply{background=bg(tile,22,0xff275264.toInt())}
                val pic=Picture(item.id).apply{background=bg(panel,18);clipToOutline=true;contentDescription=item.name}
                card.addView(pic,LinearLayout.LayoutParams(-1,dp(120)))
                card.addView(gap(8));card.addView(text(item.name,15f,white,true).apply{maxLines=2;minLines=2})
                card.addView(text(if(item.group=="Fish")"Random rarity · Lv ${item.level}" else "${item.rarity} · Lv ${item.level}",11f,if(item.rarity=="Legendary")gold else mint,true))
                card.addView(gap(6));card.addView(text(item.description,12f,muted).apply{minLines=2;maxLines=3});card.addView(gap(8))
                if(item.group=="Fish"){
                    val k=item.id.toInt()
                    card.addView(text("${Treasury.amount(k,Rarity.COMMON)}–${Treasury.amount(k,Rarity.LEGENDARY)} gold/drop",12f,gold,true))
                    card.addView(text("Healthy earning: ${Treasury.hourly(k,Rarity.COMMON).toInt()}–${Treasury.hourly(k,Rarity.LEGENDARY).toInt()}/hour",11f,muted));card.addView(gap(6))
                }
                if(!inventoryMode){
                    val locked=game.level<item.level
                    card.addView(text(if(item.group=="Gear"&&item.id in game.gear)"Owned" else "${item.price} gold",13f,gold,true))
                    card.addView(gap(6))
                    val ready=if(item.group=="Fish")game.fishPurchaseBlock(item)==null else !locked&&(game.master||game.coins>=item.price)&&!(item.group=="Gear"&&item.id in game.gear)
                    card.addView(action(if(locked)"Unlock Lv ${item.level}" else if(item.group=="Gear"&&item.id in game.gear)"Owned" else "Buy",!locked,ready){
                        if(item.group=="Fish")purchaseAndReveal(item) else {
                            val result=game.buy(item,tank.tankAspect(),tank.wallpaperAspect());show("Shop",true)
                            if(result.endsWith("added")||result.contains("purchased"))celebrate(result,"purchase",mint,1) else toast(result)
                        }
                    })
                }else when(item.group){
                    "Decor"->{
                        card.addView(text("Stored ${game.count(item.id)} · Tank ${game.active(item.id)}",12f,gold,true));card.addView(gap(6))
                        card.addView(action("Place",true,game.count(item.id)>0){show("Tank");tank.beginPlacement(item.id);updateMode()})
                        card.addView(gap(5));card.addView(action("Move in tank",false,game.active(item.id)>0){show("Tank");tank.selectDecor(item.id)})
                    }
                    "Medicine"->{card.addView(text("${game.count(item.id)} dose(s)",13f,gold,true));card.addView(gap(6));card.addView(action("Open Care",true){show("Care")})}
                    "Food"->{val qty=if(item.id=="food")game.feeds else game.premium;card.addView(text("$qty servings",13f,gold,true));card.addView(gap(6));card.addView(action(if(game.premiumSelected==(item.id=="premium"))"Selected" else "Select",true,qty>0){game.premiumSelected=item.id=="premium";game.save();show("Items",true)})}
                    else->{card.addView(text("Installed",13f,mint,true));card.addView(gap(6));card.addView(action("Move in tank",true){show("Tank");tank.selectGear(item.id)});card.addView(gap(5))
                        card.addView(action(if(game.gearVisibleOnWallpaper(item.id))"Hide in wallpaper" else "Show in wallpaper"){game.setWallpaperGearVisible(item.id,!game.gearVisibleOnWallpaper(item.id));show("Items",true)})
                        card.addView(gap(5));when(item.id){
                        "lamp"->card.addView(action(if(game.lampOn)"Turn off" else "Turn on"){game.lampOn=!game.lampOn;game.save();show("Items",true)})
                        "pump"->card.addView(action(if(game.pumpOn)"Turn off" else "Turn on"){game.advance();game.pumpOn=!game.pumpOn;game.save();show("Items",true)})
                        "auto"->card.addView(action(if(game.autoOn)"Disable auto" else "Enable auto"){game.autoOn=!game.autoOn;game.save();show("Items",true)})
                        "collector"->card.addView(action(if(game.collectorOn)"Disable" else "Enable"){game.advance();game.collectorOn=!game.collectorOn;game.save();show("Items",true)})
                    }}
                }
                row.addView(card,LinearLayout.LayoutParams(0,-2,1f).apply{setMargins(dp(3),0,dp(3),dp(12))})
            }
            if(pair.size==1)row.addView(View(this),LinearLayout.LayoutParams(0,1,1f))
            parent.addView(row)
        }
    }
    private fun shop(p:LinearLayout){
        heading(p,"Aquarium shop","Collect species and unlock new items as you level up.")
        p.addView(action(if(game.supporter)"✦ Supporter Pack · Active" else "✦ Supporter Pack & optional gifts",true){show("Supporter")});p.addView(gap(10))
        tabs(p,shopCategory){shopCategory=it;show("Shop")}
        if(shopCategory=="Backgrounds"){backgroundCards(p,false);return}
        if(shopCategory=="Fish"){p.addView(text("Each purchase rolls independently using earned gold: 60% Common · 25% Uncommon · 10% Rare · 4% Epic · 1% Legendary",12f,muted));p.addView(gap(12))}
        cards(p,Catalog.all.filter{it.group==shopCategory&&game.allowed(it.id)&&!(it.id in Catalog.supporterDecor)}.sortedBy{it.level},false)
    }
    private fun supporterPage(p:LinearLayout){
        heading(p,"Supporter Pack","One-time support for Living Aquarium. Enjoy more ways to personalize your tank.")
        p.addView(action("‹  Back to shop"){show("Shop")});p.addView(gap(10))
        val hero=vertical(14).apply{background=bg(panel,24,gold)}
        hero.addView(Picture("bg_zen").apply{background=bg(tile,18);clipToOutline=true},LinearLayout.LayoutParams(-1,dp(220)))
        hero.addView(gap(10));hero.addView(text(if(game.supporter)"✦ Supporter · Active" else "✦ Supporter · One-time unlock",20f,gold,true))
        hero.addView(gap(5));hero.addView(text("Planned price: ₱149 (final localized Google Play price may differ). No subscription. No exclusive earning boosts.",13f,white))
        hero.addView(gap(8))
        if(game.master){
            hero.addView(action(if(game.supporter)"Test pack active" else "Simulate one-time purchase",true,!game.supporter){
                AlertDialog.Builder(this).setTitle("Test purchase only").setMessage("No payment, no Play transaction. Unlock premium items in this private Master save?").setNegativeButton("Cancel",null).setPositiveButton("Simulate"){_,_->val result=game.testSupporterPurchase();tank.sync();show("Supporter",true);if(game.supporter)celebrate(result,"supporter",gold,4)else toast(result)}.show()
            })
            hero.addView(gap(5))
            hero.addView(action("Restore simulated purchase",false,!game.supporter&&game.hasTestReceipt){toast(game.testSupporterPurchase(true));tank.sync();show("Supporter",true)})
            if(game.supporter){hero.addView(gap(5));hero.addView(action("Simulate lost local access"){toast(game.testForgetAccess());applyAudio();tank.resetFromSave();show("Supporter",true)})}
            hero.addView(gap(5));hero.addView(text("Master Mode only · test receipt and rewards never affect your normal aquarium.",12f,muted))
        }else{
            hero.addView(text("Preview for v2.3 testing. Real purchases and restoration are not connected to Google Play yet.",13f,muted))
        }
        p.addView(hero);p.addView(gap(14))
        p.addView(text("Three exclusive backgrounds",19f,white,true));p.addView(gap(8))
        val scenes=horizontal()
        for(id in Catalog.supporterBackgrounds){
            val item=Catalog.get(id)!!;val box=vertical(4).apply{background=bg(tile,18)}
            box.addView(Picture(id).apply{clipToOutline=true;background=bg(panel,12)},LinearLayout.LayoutParams(-1,dp(142)))
            box.addView(text(item.name,12f,white,true).apply{minLines=2;gravity=Gravity.CENTER})
            box.addView(action("Preview"){previewBackground(item)});addFlex(scenes,box,2)
        }
        p.addView(scenes);p.addView(gap(15))
        p.addView(text("Two exclusive fish species",19f,white,true));p.addView(text("Five rarity styles each. Buy with normal in-game gold at the usual levels.",12f,muted));p.addView(gap(8))
        for(k in 14..15){
            val item=Catalog.fish[k];val box=vertical(10).apply{background=bg(tile,18)}
            box.addView(text(item.name,15f,white,true));box.addView(text("Level ${item.level} · ${item.price} gold",12f,gold));box.addView(gap(5))
            val row=horizontal()
            for(r in Rarity.values()){
                val cell=vertical(2);cell.addView(Picture(item.id,r),LinearLayout.LayoutParams(-1,dp(52)));cell.addView(text(r.label,8f,r.tint,true).apply{gravity=Gravity.CENTER});addFlex(row,cell,1)
            }
            box.addView(row);p.addView(box);p.addView(gap(8))
        }
        if(game.supporter)p.addView(action("Visit fish shop",true){shopCategory="Fish";show("Shop")})
        p.addView(gap(14));p.addView(text("Four animated decorations",19f,white,true));p.addView(gap(8))
        for(pair in Catalog.supporterDecor.chunked(2)){
            val row=horizontal()
            for(id in pair){val item=Catalog.get(id)!!;val box=vertical(8).apply{background=bg(tile,18)}
                box.addView(Picture(id),LinearLayout.LayoutParams(-1,dp(105)));box.addView(text(item.name,13f,white,true));box.addView(text(item.description,11f,muted).apply{minLines=3});addFlex(row,box,2)}
            p.addView(row);p.addView(gap(8))
        }
        if(game.supporter)p.addView(action("Open owned decorations",true){invCategory="Decor";show("Items")})
        p.addView(gap(12));val extras=vertical(12).apply{background=bg(panel,20)}
        extras.addView(text("Also included",17f,white,true));extras.addView(gap(6))
        extras.addView(text("• One-time ${Economy.SUPPORTER_TEST_GOLD} gold welcome gift\n• Supporter badge and custom aquarium name\n• Aqua, amethyst and amber lighting palettes\n• Gentle water ambience",13f,white))
        if(game.supporter){extras.addView(gap(8));extras.addView(action("Customize in Settings"){settingsReturn="Supporter";show("Settings")})}
        p.addView(extras);p.addView(gap(15))
        p.addView(text("Free for everyone",18f,mint,true));p.addView(text("Relaxation mode, all existing species, levels, backgrounds, achievements and wallpaper remain free. No forced ads or pay-to-win boosts.",13f,muted))
        p.addView(gap(6));p.addView(action("Relaxation mode"){enterRelaxation()});p.addView(gap(14))
        val rewards=vertical(12).apply{background=bg(panel,20)}
        rewards.addView(text("Optional rewarded gifts",18f,white,true))
        rewards.addView(text("Choose a gift, then voluntarily watch an ad. Maximum three combined rewards per day. Never shown on wallpaper.",13f,muted))
        rewards.addView(gap(8))
        if(game.master){
            rewards.addView(text("TEST ONLY · ${game.rewardRemaining()}/3 available today",14f,gold,true));rewards.addView(gap(6))
            rewards.addView(text("Test credit receipt: +${game.testGiftGold} gold · +${game.testGiftFood} basic · +${game.testGiftPremium} premium food",12f,muted));rewards.addView(gap(6))
            for((i,label) in listOf("${Economy.AD_TEST_GOLD} gold","${Economy.AD_TEST_FOOD} premium food","${Economy.AD_TEST_COMBO_GOLD} gold + ${Economy.AD_TEST_FOOD} basic food").withIndex()){
                rewards.addView(action("Test reward · $label",false,game.rewardRemaining()>0){
                    AlertDialog.Builder(this).setTitle("Simulated rewarded ad").setMessage("This is a test; no real ad is displayed. Only a completed ad grants the chosen reward.").setNegativeButton("Skip"){_,_->toast(game.testReward(i,false))}.setPositiveButton("Complete test ad"){_,_->val result=game.testReward(i,true);show("Supporter",true);if(result.startsWith("Test reward:"))celebrate(result,"award")else toast(result)}.show()
                });rewards.addView(gap(5))
            }
        }else rewards.addView(text("Not active in this test build. No ads will be shown.",13f,mint,true))
        p.addView(rewards);p.addView(gap(10))
    }
    private fun inventory(p:LinearLayout){
        heading(p,"Your collection","Tank ${game.activePets().size}/${game.capacity()} creatures · ${game.placements.size}/12 decorations")
        tabs(p,invCategory){invCategory=it;show("Items")}
        if(invCategory=="Fish"){p.addView(action("Collection book · ${game.freeDiscovered()}/70 free variants",true){show("Book")});p.addView(gap(10));individualCards(p);return}
        if(invCategory=="Backgrounds"){backgroundCards(p,true);return}
        val items=Catalog.all.filter{game.allowed(it.id)&&it.group==invCategory&&(when(it.group){"Decor"->game.count(it.id)>0||game.active(it.id)>0;"Food"->true;"Medicine"->game.count(it.id)>0;else->it.id in game.gear})}
        cards(p,items,true)
    }
    private fun backgroundCards(p:LinearLayout,ownedOnly:Boolean){
        p.addView(text(if(ownedOnly)"Choose a background you own. Switching is free." else "Unlock new scenery, preview it and use it in the game and wallpaper.",14f,muted))
        p.addView(gap(8));p.addView(text("Owned ${game.ownedBackgrounds.count{game.allowed(it)}}/${Catalog.backgrounds.count{game.allowed(it.id)}}  ·  Equipped: ${Catalog.get(game.backgroundId)?.name}",12f,mint,true));p.addView(gap(12))
        val list=Catalog.backgrounds.filter{game.allowed(it.id)&&(!ownedOnly||it.id in game.ownedBackgrounds)}
        for(pair in list.chunked(2)){
            val row=horizontal().apply{gravity=Gravity.TOP}
            for(item in pair){
                val equipped=game.backgroundId==item.id;val owned=item.id in game.ownedBackgrounds;val locked=!owned&&game.level<item.level
                val card=vertical(9).apply{background=bg(tile,22,if(equipped)mint else 0xff275264.toInt())}
                val pic=Picture(item.id).apply{background=bg(panel,18);clipToOutline=true;contentDescription="Preview ${item.name}";isClickable=true;isFocusable=true;setOnClickListener{sound();previewBackground(item)}}
                card.addView(pic,LinearLayout.LayoutParams(-1,dp(148)))
                card.addView(gap(7));card.addView(text(item.name,15f,white,true).apply{minLines=2;maxLines=2})
                card.addView(text(when{equipped->"EQUIPPED";owned->"OWNED";locked->"UNLOCK AT LV ${item.level}";else->"AVAILABLE"},11f,if(locked)muted else mint,true));card.addView(gap(5))
                card.addView(text(item.description,12f,muted).apply{minLines=3;maxLines=3});card.addView(gap(7))
                card.addView(text(if(owned)"Free to switch" else "${item.price} gold",13f,gold,true));card.addView(gap(5))
                val label=when{equipped->"Equipped";owned->"Equip";locked->"Locked · Lv ${item.level}";else->"Buy & equip"}
                val enabled=!equipped&&(owned||(!locked&&game.coins>=item.price))
                card.addView(action(label,!equipped,enabled){applyBackground(item)})
                card.addView(gap(5));card.addView(action("Preview"){previewBackground(item)})
                row.addView(card,LinearLayout.LayoutParams(0,-2,1f).apply{setMargins(dp(3),0,dp(3),dp(12))})
            }
            if(pair.size==1)row.addView(View(this),LinearLayout.LayoutParams(0,1,1f));p.addView(row)
        }
    }
    private fun applyBackground(item:Item){
        val wasOwned=item.id in game.ownedBackgrounds
        val result=if(wasOwned)game.equipBackground(item.id) else game.buy(item,tank.tankAspect(),tank.wallpaperAspect())
        tank.sync();show(page,true)
        if(!wasOwned&&item.id in game.ownedBackgrounds)celebrate(result,"purchase",mint,1) else toast(result)
    }
    private fun previewBackground(item:Item){
        val owned=item.id in game.ownedBackgrounds;val equipped=game.backgroundId==item.id
        val allowed=game.allowed(item.id)&&!equipped&&(owned||(game.level>=item.level&&game.coins>=item.price))
        val content=vertical(12)
        content.addView(Picture(item.id).apply{background=bg(panel,18);clipToOutline=true;contentDescription=item.name},LinearLayout.LayoutParams(-1,dp(290)))
        content.addView(gap(10));content.addView(text(item.description,14f,white));content.addView(gap(7))
        content.addView(text(when{!game.allowed(item.id)->"Supporter Pack preview · not unlocked";equipped->"Currently equipped";owned->"Owned · free to switch";game.level<item.level->"Unlocks at level ${item.level} · ${item.price} gold";game.coins<item.price->"Not enough gold · ${item.price} required";else->"${item.price} gold"},13f,gold,true))
        val scroll=ScrollView(this);scroll.addView(content)
        val builder=AlertDialog.Builder(this).setTitle(item.name).setView(scroll).setNegativeButton("Close",null)
        if(allowed)builder.setPositiveButton(if(owned)"Equip" else "Buy & equip"){_,_->applyBackground(item)}
        builder.show()
    }
    private fun individualCards(p:LinearLayout){
        val controls=horizontal()
        addFlex(controls,action("Sort: ${sorts[sortMode]}"){AlertDialog.Builder(this).setTitle("Sort fish").setItems(sorts.toTypedArray()){_,n->sortMode=n;visibleFish=24;show("Items")}.show()},2)
        addFlex(controls,action(filters[filterMode]){AlertDialog.Builder(this).setTitle("Filter fish").setItems(filters.toTypedArray()){_,n->filterMode=n;visibleFish=24;show("Items")}.show()},2)
        p.addView(controls);p.addView(gap(10))
        val compare=when(sortMode){
            1->compareBy<Pet>{Catalog.fish[it.kind].name}.thenByDescending{it.rarity.ordinal}
            2->compareBy<Pet>{it.born}
            3->compareBy<Pet>{it.health}
            else->compareByDescending<Pet>{it.rarity.ordinal}.thenBy{it.kind}
        }
        val all=game.livingPets().filter{game.allowed(it.kind.toString())}.filter{filterMode==0||(filterMode==1&&it.active)||(filterMode==2&&!it.active)||(filterMode==3&&(it.illness!=null||it.health<60f))}.sortedWith(compare.thenBy{it.id})
        val pets=all.take(visibleFish)
        p.addView(text("Showing ${pets.size} of ${all.size} fish",12f,muted));p.addView(gap(7))
        if(pets.isEmpty()){p.addView(text("No fish match this filter.",14f,muted));return}
        for(pair in pets.chunked(2)){
            val row=horizontal().apply{gravity=Gravity.TOP}
            for(pet in pair){
                val item=Catalog.fish[pet.kind];val card=vertical(9).apply{background=bg(tile,22,pet.rarity.tint)}
                card.addView(Picture(item.id,pet.rarity).apply{background=bg(panel,18);clipToOutline=true;contentDescription="${pet.rarity.label} ${item.name}"},LinearLayout.LayoutParams(-1,dp(120)))
                card.addView(gap(7));card.addView(text(game.petName(pet),15f,white,true).apply{minLines=2;maxLines=2})
                if(pet.nickname.isNotBlank())card.addView(text(item.name,11f,muted))
                card.addView(text("${pet.rarity.label} · #${pet.id}",12f,pet.rarity.tint,true));card.addView(gap(5))
                card.addView(text(if(pet.active)"IN TANK" else "STORED",11f,muted,true));card.addView(text("${Treasury.amount(pet)} gold/drop",12f,gold))
                card.addView(text("${Ecosystem.healthStatus(pet)} · ${pet.health.toInt()}%",11f,if(pet.illness!=null||pet.health<60f)0xffffa08f.toInt() else mint,true))
                card.addView(gap(5));card.addView(action("Inspect"){inspectPet(pet.id)});card.addView(gap(5))
                card.addView(action(if(pet.active)"Store" else "Add to tank",!pet.active){toast(if(pet.active)game.storeFish(pet.id) else game.deployFish(pet.id));tank.sync();show("Items",true)})
                if(game.canSellFish(pet.id)){
                    card.addView(gap(5));card.addView(action("Sell · ${Economy.resale(item.price)} gold"){confirmSell(pet.id)})
                }
                row.addView(card,LinearLayout.LayoutParams(0,-2,1f).apply{setMargins(dp(3),0,dp(3),dp(12))})
            }
            if(pair.size==1)row.addView(View(this),LinearLayout.LayoutParams(0,1,1f));p.addView(row)
        }
        if(all.size>pets.size){p.addView(action("Load more fish"){visibleFish+=24;show("Items",true)})}
    }
    private fun collectionBook(p:LinearLayout){
        heading(p,"Collection book","${game.freeDiscovered()}/70 free variants discovered · ${(0 until Catalog.FREE_SPECIES).count{game.discoveredCount(it)==5}}/14 free species completed")
        val progress=bar();progress.max=70;progress.progress=game.freeDiscovered();p.addView(progress,LinearLayout.LayoutParams(-1,dp(8)));p.addView(gap(10))
        p.addView(action("Back to inventory"){invCategory="Fish";show("Items")});p.addView(gap(12))
        for(k in Catalog.fish.indices.filter{game.allowed(it.toString())}){
            val item=Catalog.fish[k];val group=vertical(10).apply{background=bg(panel,14)}
            val title=horizontal();title.addView(text(item.name,16f,white,true),LinearLayout.LayoutParams(0,-2,1f));title.addView(text("${game.discoveredCount(k)}/5",13f,mint,true));group.addView(title);group.addView(gap(8))
            val row=horizontal()
            for(r in Rarity.values()){
                val known=game.hasVariant(k,r)
                val tile=vertical(2).apply{background=bg(if(known)0xff204756.toInt() else navy,8,if(known)r.tint else 0xff294452.toInt());isClickable=true;setOnClickListener{sound();bookPreview(k,r)}}
                tile.addView(Picture(item.id,r,hidden=!known),LinearLayout.LayoutParams(-1,dp(54)))
                tile.addView(text(r.label,8.5f,if(known)r.tint else muted,true).apply{gravity=Gravity.CENTER;maxLines=1})
                tile.addView(text(if(known)"Found" else "?",10f,if(known)mint else muted).apply{gravity=Gravity.CENTER})
                addFlex(row,tile,1)
            }
            group.addView(row)
            val award=game.awards().firstOrNull{it.id=="variant_$k"}
            if(award!=null&&award.progress>=award.target){group.addView(gap(7));group.addView(action(if(award.id in game.claimed)"Reward claimed" else "Claim ${award.reward} gold",true,award.id !in game.claimed){val result=game.claimAward(award.id);show("Book",true);if(result.count>0)celebrate(result.message(),"award")else toast(result.message())})}
            p.addView(group);p.addView(gap(9))
        }
        val finalAward=game.awards().first{it.id=="variantmaster"}
        if(finalAward.progress>=finalAward.target)p.addView(action(if(finalAward.id in game.claimed)"All variants reward claimed" else "Claim ${finalAward.reward} gold",true,finalAward.id !in game.claimed){val result=game.claimAward(finalAward.id);show("Book",true);if(result.count>0)celebrate(result.message(),"award")else toast(result.message())})
    }
    private fun bookPreview(kind:Int,rarity:Rarity){
        val known=game.hasVariant(kind,rarity);val item=Catalog.fish[kind];val content=vertical(12)
        content.addView(Picture(item.id,rarity,animated=known,hidden=!known),LinearLayout.LayoutParams(-1,dp(180)))
        content.addView(gap(8));content.addView(text(if(known)"Discovered · ${Treasury.amount(kind,rarity)} gold per drop" else "Not yet discovered · Purchase this species to roll a rarity.",14f,if(known)rarity.tint else muted,true))
        AlertDialog.Builder(this).setTitle("${rarity.label} ${item.name}").setView(content).setPositiveButton("Close",null).show()
    }
    private fun purchaseAndReveal(item:Item,old:AlertDialog?=null):Boolean{
        val known=game.discovered.toSet()
        val pet=game.purchaseFish(item)
        if(pet==null){toast(game.fishPurchaseBlock(item) ?: "Purchase unavailable");headerUpdate();return false}
        // The transaction already saved the fish as stored. Closing the reveal,
        // buying again or even losing focus never discards a purchased fish.
        if(old!=null){old.setOnDismissListener(null);old.dismiss()}
        headerUpdate()
        reveal(pet,game.variantKey(pet.kind,pet.rarity) !in known)
        return true
    }
    private fun reveal(pet:Pet,newVariant:Boolean){
        val item=Catalog.fish[pet.kind]
        val animate=game.rewardAnimations&&!game.skipPurchaseAnimation
        playReward("rarity${pet.rarity.ordinal}")
        val content=vertical(16).apply{background=bg(panel,24,pet.rarity.tint)}
        content.addView(text(if(newVariant)"NEW COLLECTION DISCOVERY" else "FISH ACQUIRED",13f,mint,true).apply{gravity=Gravity.CENTER})
        content.addView(gap(9))
        val preview=FrameLayout(this).apply{
            background=GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM,intArrayOf(mix(panel,pet.rarity.tint,.24f),navy)).apply{cornerRadius=dp(16).toFloat()}
            clipToOutline=true
        }
        val picture=Picture(item.id,pet.rarity,animated=animate).apply{contentDescription="${pet.rarity.label} ${item.name}"}
        preview.addView(picture,FrameLayout.LayoutParams(-1,-1))
        if(animate)preview.addView(RewardEffects(this,pet.rarity.tint,pet.rarity.ordinal),FrameLayout.LayoutParams(-1,-1))
        content.addView(preview,LinearLayout.LayoutParams(-1,dp(174)))
        content.addView(gap(9))
        content.addView(text(item.name,22f,white,true).apply{gravity=Gravity.CENTER})
        content.addView(gap(4))
        content.addView(text("${pet.rarity.label.uppercase()}  ·  #${pet.id}",18f,pet.rarity.tint,true).apply{gravity=Gravity.CENTER})
        content.addView(gap(5))
        content.addView(text(if(newVariant)"New variant added to your collection book" else "Safely stored in your fish inventory",12f,muted).apply{gravity=Gravity.CENTER})
        content.addView(gap(5))
        content.addView(text("${Treasury.amount(pet)} gold per drop  ·  ~${kotlin.math.round(Treasury.hourly(pet.kind,pet.rarity)).toInt()} gold/hour when healthy",12f,gold,true).apply{gravity=Gravity.CENTER})
        content.addView(gap(10))
        content.addView(text(if(game.master)"Master test · unlimited gold" else "Available gold: ${game.coins}",15f,gold,true).apply{gravity=Gravity.CENTER})
        content.addView(gap(6))
        val block=game.fishPurchaseBlock(item)
        val scroll=ScrollView(this).apply{isFillViewport=false;isVerticalScrollBarEnabled=false;addView(content)}
        val dialog=AlertDialog.Builder(this).setView(scroll).create()
        var busy=false
        content.addView(action("Buy Again · ${item.price} gold",true,block==null,cue=""){
            if(!busy){busy=true;if(!purchaseAndReveal(item,dialog))busy=false}
        })
        if(block!=null)content.addView(text(block,12f,muted).apply{gravity=Gravity.CENTER})
        content.addView(gap(5))
        val hasRoom=game.activePets().size<game.capacity()
        content.addView(action(if(hasRoom)"Add to Tank" else "Tank full · stored safely",false,hasRoom){
            if(!busy){busy=true;val result=game.deployFish(pet.id);toast(result);dialog.setOnDismissListener(null);dialog.dismiss();tank.sync();show("Tank")}
        })
        content.addView(gap(5))
        content.addView(action("Store in Inventory"){dialog.dismiss()})
        val skip=CheckBox(this).apply{
            text="Skip animation on repeat purchases";setTextColor(muted);textSize=12f;isChecked=game.skipPurchaseAnimation;isSoundEffectsEnabled=false
            buttonTintList=ColorStateList.valueOf(mint)
            setOnCheckedChangeListener{_,checked->game.skipPurchaseAnimation=checked;game.save()}
        }
        content.addView(skip)
        content.addView(action("Back to Shop"){dialog.dismiss()})
        dialog.setOnDismissListener{if(!isFinishing)show("Shop",true)}
        dialog.show()
        dialog.window?.setBackgroundDrawableResource(android.R.color.transparent)
        dialog.window?.setLayout(minOf(dp(382),resources.displayMetrics.widthPixels-dp(24)),-2)
        if(animate){picture.alpha=.25f;picture.translationX=-dp(38).toFloat();picture.scaleX=.88f;picture.scaleY=.88f
            picture.animate().alpha(1f).translationX(0f).scaleX(1f).scaleY(1f).setDuration(if(pet.rarity.ordinal>=3)850L else 520L).start()}
    }
    private fun confirmSell(id:Long){
        val pet=game.pet(id) ?: return
        if(!game.canSellFish(id)){toast("Only stored duplicates can be sold");return}
        val refund=Economy.resale(Catalog.fish[pet.kind].price)
        AlertDialog.Builder(this).setTitle("Sell stored duplicate?")
            .setMessage("${pet.rarity.label} ${game.petName(pet)} #$id will leave your inventory. Receive $refund gold (30% of shop price). Another fish of this exact variant stays in your collection.")
            .setNegativeButton("Keep fish",null)
            .setPositiveButton("Sell for $refund"){_,_->val result=game.sellFish(id);show("Items",true);if(result.startsWith("Duplicate sold"))celebrate(result,"gold",gold,1)else toast(result)}.show()
    }
    private fun claimDailyGift(){
        val result=game.daily();if(page=="Care")show("Care",true)else headerUpdate()
        if(result.startsWith("Daily gift:"))celebrate(result,"award",gold,1)else toast(result)
    }
    private fun inspectPet(id:Long){
        game.advance();val pet=game.pet(id) ?: return;val item=Catalog.fish[pet.kind]
        tank.running=false;val content=vertical(14)
        var opened:AlertDialog?=null
        var timerLabel:TextView?=null
        content.addView(Picture(item.id,pet.rarity).apply{background=bg(panel,18);clipToOutline=true},LinearLayout.LayoutParams(-1,dp(145)))
        content.addView(gap(8));content.addView(text("${pet.rarity.label}  ·  Fish #${pet.id}  ·  ${if(pet.dead)"Deceased" else if(pet.active)"In tank" else "Stored"}",16f,pet.rarity.tint,true))
        val age=(System.currentTimeMillis()-pet.born).coerceAtLeast(0L)/Treasury.HOUR
        content.addView(gap(6));content.addView(text("Age: ${if(age>=24)"${age/24}d ${age%24}h" else "${age}h"} · Size: ${String.format(java.util.Locale.US,"%.1f",2.5f+item.size*15+pet.growth*.035f)} cm",13f,muted))
        content.addView(gap(9));meter(content,"Health",pet.health.toInt(),Ecosystem.healthStatus(pet))
        if(pet.dead){
            content.addView(text("This fish has passed away. It cannot produce gold, be treated or be redeployed. Its discovered variant remains in your Collection Book.",14f,muted))
        }else{
            meter(content,"Fullness",(100-pet.hunger).toInt(),"Feed when hungry.");meter(content,"Happiness",pet.happiness.toInt(),"Clean water and food improve mood.");meter(content,"Growth",pet.growth.toInt(),"Grows while active and healthy.")
            val remaining=((pet.nextGold-System.currentTimeMillis()).coerceAtLeast(0L)+59999)/60000
            val rate=Ecosystem.productionRate(pet)
            val hourly=Treasury.amount(pet)*Treasury.HOUR.toFloat()/Treasury.period(pet).toFloat()
            content.addView(text(if(pet.active)"Gold: ${Treasury.amount(pet)} per drop · Next in about ${remaining}m\nProduction: ${(rate*100).toInt()}% · ~${hourly.toInt()} gold/hour" else "Stored fish do not produce gold.",14f,gold,true));content.addView(gap(8))
            val illness=pet.illness
            if(illness!=null){
                val med=Catalog.get(illness.medicine)!!
                val warning=vertical(12).apply{background=bg(0xff443a40.toInt(),18,0xffce8279.toInt())}
                warning.addView(text(illness.label,19f,0xffffb1a0.toInt(),true));warning.addView(gap(5));warning.addView(text(illness.symptom,13f,white))
                if(pet.treatmentHours>0f){
                    warning.addView(gap(6))
                    val countdown=text("Treatment: ${Ecosystem.remaining(pet)} remaining",14f,mint,true);timerLabel=countdown;warning.addView(countdown)
                    warning.addView(text("Recovery continues even when the app is closed. Keep water clean and feed when needed.",12f,muted))
                }else{
                    warning.addView(gap(6));warning.addView(text("Required: ${med.name} · ${game.count(med.id)} in inventory",14f,white,true))
                    if(game.count(med.id)>0)warning.addView(action("Administer treatment",true){opened?.dismiss();toast(game.treat(id));tank.sync();inspectPet(id)})
                    else if(game.canEmergencyTreat(pet))warning.addView(action("Emergency treatment · free",true){opened?.dismiss();toast(game.treat(id,true));tank.sync();inspectPet(id)})
                    else warning.addView(action("Buy medicine · ${med.price} gold",true){opened?.dismiss();shopCategory="Medicine";show("Shop")})
                    warning.addView(gap(5));warning.addView(text("Untreated illness can become fatal. One dose cures the illness in three minutes.",12f,muted))
                }
                content.addView(warning)
            }else if(pet.immuneUntil>System.currentTimeMillis()){
                content.addView(text("Recovered · Protected from new illness for up to 60 minutes",13f,mint,true))
            }
        }
        val scroll=ScrollView(this);scroll.addView(content)
        val builder=AlertDialog.Builder(this).setTitle(game.petName(pet)).setView(scroll).setNegativeButton("Close",null)
        if(pet.dead){
            if(pet.active)builder.setPositiveButton("Remove from tank"){_,_->toast(game.removeDeceased(id));tank.sync();if(page=="Care")show("Care",true)}
        }else{
            builder.setNeutralButton("Rename"){_,_->renamePet(id)}
            builder.setPositiveButton(if(pet.active)"Store in inventory" else "Add to tank"){_,_->toast(if(pet.active)game.storeFish(id) else game.deployFish(id));tank.sync();if(page=="Items"||page=="Care")show(page,true);headerUpdate()}
        }
        val dialog=builder.create();opened=dialog
        dialog.setOnDismissListener{tank.running=page=="Tank";tank.sync()}
        dialog.show()
        timerLabel?.let{label->
            val tick=object:Runnable{override fun run(){
                if(!dialog.isShowing||isFinishing)return
                game.advance();game.save();headerUpdate()
                val latest=game.pet(id) ?: return
                if(latest.treatmentHours<=0f){dialog.dismiss();if(page=="Care")show("Care",true);celebrate("♥ ${game.petName(latest)} recovered","care",mint,1);return}
                label.text="Treatment: ${Ecosystem.remaining(latest)} remaining";label.postDelayed(this,1000L)
            }}
            label.postDelayed(tick,1000L)
        }
    }
    private fun renamePet(id:Long){
        val pet=game.pet(id) ?: return
        val edit=EditText(this).apply{hint=Catalog.fish[pet.kind].name;setText(pet.nickname);isSingleLine=true;this.filters=arrayOf(android.text.InputFilter.LengthFilter(24))}
        AlertDialog.Builder(this).setTitle("Name your fish").setMessage("Leave blank to use the species name.").setView(edit).setNegativeButton("Cancel",null).setPositiveButton("Save"){_,_->if(game.rename(id,edit.text.toString())){toast("Name saved");if(page=="Items")show("Items",true)}}.show()
    }
    private fun meter(p:LinearLayout,title:String,value:Int,desc:String){
        val box=horizontal().apply{background=bg(panel,24);setPadding(dp(12),dp(12),dp(12),dp(12))}
        box.addView(Ring(value,if(title=="Average hunger")gold else mint),LinearLayout.LayoutParams(dp(62),dp(62)).apply{rightMargin=dp(13)})
        val words=vertical();words.addView(text(title,16f,white,true));words.addView(gap(5));words.addView(text(desc,12f,muted));box.addView(words,LinearLayout.LayoutParams(0,-2,1f));p.addView(box);p.addView(gap(10))
    }
    private fun bulkTreatment(){
        game.advance();val plan=game.treatmentPlan()
        if(plan.rows.isEmpty()){toast("No untreated illness");return}
        val details=plan.rows.joinToString("\n"){row->
            "${row.illness.label}: ${row.ids.size}/${row.needed} treatable · ${row.stock} in stock"
        }
        val message="$details\n\n${plan.ids.size} fish will receive treatment. ${plan.missing} need additional medicine. One matching dose per fish, lowest health first. No purchase or gold charge."
        val builder=AlertDialog.Builder(this).setTitle("Treat all with available medicine").setMessage(message).setNegativeButton("Cancel",null)
        if(plan.ids.isNotEmpty())builder.setPositiveButton("Treat ${plan.ids.size} fish"){_,_->toast(game.treatAll(plan.ids.toSet()));tank.sync();show("Care",true)}
        else builder.setPositiveButton("Medicine shop"){_,_->shopCategory="Medicine";show("Shop")}
        builder.show()
    }
    private fun care(p:LinearLayout){heading(p,"Tank care","Healthy water and timely feeding keep your fish active.")
        meter(p,"Water quality",game.quality.toInt(),"${Ecosystem.waterStatus(game.quality)} · Waste lowers cleanliness. Clean water supports recovery.")
        meter(p,"Average hunger",game.hunger.toInt(),"Higher means hungrier. Fish feed when they detect food.")
        val watch=game.needsCare().sortedBy{it.health}
        if(watch.isNotEmpty()){
            val clinic=vertical(12).apply{background=bg(panel,22,0xffac7972.toInt())}
            clinic.addView(text("Health watch · ${watch.size} fish",18f,0xffffbaaa.toInt(),true));clinic.addView(gap(7))
            val plan=game.treatmentPlan()
            if(plan.rows.isNotEmpty()){
                clinic.addView(text("${plan.ids.size} treatable now · ${plan.missing} missing medicine",13f,mint,true));clinic.addView(gap(5))
                clinic.addView(action("Treat All · ${plan.ids.size} available",true){bulkTreatment()});clinic.addView(gap(9))
            }
            val timers=mutableListOf<Pair<Long,TextView>>()
            for(pet in watch.take(20)){
                clinic.addView(text("${game.petName(pet)} #${pet.id} · ${pet.health.toInt()}% · ${Ecosystem.healthStatus(pet)}${pet.illness?.let{" · "+it.label} ?: ""}",13f,white))
                if(pet.treatmentHours>0f){val label=text("Recovery · ${Ecosystem.remaining(pet)}",13f,mint,true);clinic.addView(label);timers.add(pet.id to label)}
                clinic.addView(action("Inspect & treat",true){inspectPet(pet.id)});clinic.addView(gap(6))
            }
            if(watch.size>20)clinic.addView(action("See all fish needing care"){invCategory="Fish";filterMode=3;show("Items")})
            p.addView(clinic);p.addView(gap(10))
            if(game.sickPets().any{it.treatmentHours>0f}){
                val initial=game.sickPets().count{it.treatmentHours>0f}
                clinic.postDelayed(object:Runnable{override fun run(){
                    if(!clinic.isAttachedToWindow||page!="Care"||isFinishing)return
                    game.advance();game.save();headerUpdate()
                    if(game.sickPets().count{it.treatmentHours>0f}!=initial){val remaining=game.sickPets().count{it.treatmentHours>0f};show("Care",true);if(remaining<initial)celebrate("♥ Fish recovery complete","care",mint,1);return}
                    for((id,label) in timers)game.pet(id)?.let{label.text="Recovery · ${Ecosystem.remaining(it)}"}
                    clinic.postDelayed(this,1000L)
                }},1000L)
            }
        }
        p.addView(action("Medicine shop"){shopCategory="Medicine";show("Shop")});p.addView(gap(8))
        p.addView(action("Medicine inventory"){invCategory="Medicine";show("Items")});p.addView(gap(8))
        p.addView(action(if(HealthAlerts.ready(this))"Health alerts enabled · Settings" else "Enable fish health alerts"){settingsReturn="Care";show("Settings")});p.addView(gap(10))
        val deceased=game.deceasedPets()
        if(deceased.isNotEmpty()){
            val memorial=vertical(12).apply{background=bg(panel)}
            memorial.addView(text("Aquarium memorial · ${deceased.size}",17f,muted,true));memorial.addView(gap(7))
            for(pet in deceased.take(30)){
                memorial.addView(text("${game.petName(pet)} #${pet.id} · ${pet.rarity.label}${if(pet.active)" · In tank" else ""}",13f,pet.rarity.tint))
                if(pet.active)memorial.addView(action("Remove deceased fish"){toast(game.removeDeceased(pet.id));tank.sync();show("Care",true)})
                memorial.addView(gap(5))
            }
            p.addView(memorial);p.addView(gap(10))
        }
        val treasury=vertical(14).apply{background=bg(panel)};treasury.addView(text("Treasure on the floor",17f,gold,true));treasury.addView(gap(6))
        treasury.addView(text("${game.pendingGold()} gold · ${game.drops.size}/${game.goldLimit()} drops · ${game.goldHours()}h lifetime for new drops",13f,white));treasury.addView(gap(5));treasury.addView(text("Tap gold piles in the tank to collect. Stored fish do not produce gold.",12f,muted));p.addView(treasury);p.addView(gap(10))
        p.addView(action("Clean tank",true){toast(game.clean());show("Care",true)});p.addView(gap(10));p.addView(action("Claim daily gift",false,game.canDaily()){claimDailyGift()});p.addView(gap(10))
        if(game.feeds+game.premium==0&&game.coins<30){p.addView(action("Emergency food supply"){toast(game.rescueFood());show("Care",true)});p.addView(gap(10))}
        val section=vertical(14).apply{background=bg(panel)};section.addView(text("Equipment",16f,white,true));section.addView(gap(8));for(id in listOf("filter","pump","lamp","auto","collector"))section.addView(text("${Catalog.get(id)?.name}  ·  ${if(id in game.gear)"Installed" else "Not installed"}",13f,muted));p.addView(section)
    }
    private fun awardClaim(id:String?=null){
        val result=if(id==null)game.claimAllAwards() else game.claimAward(id)
        if(result.count>0){awardCelebration=if(game.master)"${result.count} test rewards claimed · ${result.reward} gold (Master)" else result.message();completedAwardsExpanded=false}
        else toast(result.message())
        // Re-sort and return to the top after claiming. No old scroll position
        // can hide newly available rewards.
        show("Awards")
        if(result.count>0)celebrate("🏆 "+(awardCelebration ?: result.message()),"award",gold,3)
    }
    private fun awards(p:LinearLayout){
        val groups=game.awardGroups()
        heading(p,"Achievements","${groups.earned} of ${groups.total} earned · ${groups.completed.size} claimed")
        val summary=vertical(14).apply{background=bg(panel,22,if(groups.ready.isNotEmpty())gold else 0xff437485.toInt())}
        val rewardRow=horizontal()
        val symbol=OceanIcon("Awards",gold)
        rewardRow.addView(symbol,LinearLayout.LayoutParams(dp(38),dp(38)).apply{rightMargin=dp(12)})
        val lines=vertical()
        lines.addView(text(if(groups.ready.isEmpty())"All caught up" else "${groups.ready.size} reward${if(groups.ready.size==1)"" else "s"} ready to claim",17f,if(groups.ready.isEmpty())mint else gold,true))
        lines.addView(gap(5))
        lines.addView(text(if(groups.ready.isEmpty())"Keep caring for your aquarium." else "${groups.readyGold} gold available",13f,muted))
        rewardRow.addView(lines,LinearLayout.LayoutParams(0,-2,1f));summary.addView(rewardRow);summary.addView(gap(11))
        val track=bar();track.max=groups.total.coerceAtLeast(1);track.progress=groups.earned
        summary.addView(track,LinearLayout.LayoutParams(-1,dp(7)))
        summary.addView(gap(11))
        summary.addView(action("Claim All Rewards",true,groups.ready.isNotEmpty(),cue=""){awardClaim()})
        val celebration=awardCelebration
        if(celebration!=null){
            awardCelebration=null
            val glow=text("✓  $celebration",14f,gold,true).apply{gravity=Gravity.CENTER;setPadding(dp(8),dp(10),dp(8),dp(10));background=bg(0xff344b48.toInt(),14,gold);alpha=.35f}
            summary.addView(gap(9));summary.addView(glow);glow.animate().alpha(1f).setDuration(480L).start()
        }
        p.addView(summary);p.addView(gap(10))
        p.addView(action("Invite friends · Share Game"){inviteFriends()});p.addView(gap(16))
        fun section(title:String,n:Int){
            p.addView(text("$title  ·  $n",16f,white,true));p.addView(gap(8))
        }
        fun card(a:Award,ready:Boolean,done:Boolean){
            val box=vertical(12).apply{background=bg(panel,18,if(ready)gold else 0xff436e7b.toInt())}
            val top=horizontal()
            top.addView(text(a.name,15f,if(done)muted else if(ready)gold else white,true),LinearLayout.LayoutParams(0,-2,1f))
            top.addView(text(if(done)"✓ Claimed" else "${a.reward} gold",12f,if(done)mint else gold,true))
            box.addView(top);box.addView(gap(5));box.addView(text(a.description,12f,muted))
            if(!done){
                box.addView(gap(7));val b=bar();b.max=a.target;b.progress=a.progress.coerceAtMost(a.target)
                box.addView(b,LinearLayout.LayoutParams(-1,dp(7)));box.addView(gap(5))
                box.addView(text("${a.progress.coerceAtMost(a.target)} / ${a.target}",12f,if(ready)mint else muted,true))
                if(ready){box.addView(gap(8));box.addView(action("Claim ${a.reward} gold",true,cue=""){awardClaim(a.id)})}
            }
            p.addView(box);p.addView(gap(8))
        }
        if(groups.ready.isNotEmpty()){section("Ready to claim",groups.ready.size);for(a in groups.ready)card(a,true,false);p.addView(gap(8))}
        if(groups.progress.isNotEmpty()){section("In progress",groups.progress.size);for(a in groups.progress)card(a,false,false)}
        // Compact, collapsed history rather than making players scroll past
        // every claimed achievement. Toggle preserves the scroll position.
        val history=vertical(10).apply{background=bg(panel,18)}
        val toggle=action("Completed achievements  (${groups.completed.size})  "+if(completedAwardsExpanded)"▴" else "▾"){
            completedAwardsExpanded=!completedAwardsExpanded
            show("Awards",true)
        }
        history.addView(toggle)
        if(completedAwardsExpanded){
            history.addView(gap(6))
            if(groups.completed.isEmpty())history.addView(text("No claimed achievements yet.",13f,muted))
        }
        p.addView(history);p.addView(gap(8))
        if(completedAwardsExpanded)for(a in groups.completed)card(a,false,true)
        val next=Catalog.all.filter{it.level>game.level}.sortedBy{it.level}.take(5)
        if(next.isNotEmpty()){p.addView(text("Next unlocks",19f,white,true));p.addView(gap(9));for(i in next){p.addView(text("Level ${i.level}  ·  ${i.name}",14f,muted));p.addView(gap(7))}}
        p.addView(text("Every new level grants gold and 5 servings of food.",13f,mint,true));p.addView(gap(16))
    }
    private fun wallpaper(){tank.save();try{startActivity(Intent(WallpaperManager.ACTION_CHANGE_LIVE_WALLPAPER).putExtra(WallpaperManager.EXTRA_LIVE_WALLPAPER_COMPONENT,ComponentName(this,AquariumWallpaperService::class.java)))}catch(_:Exception){toast("Wallpaper picker unavailable")}}
    private fun switchToMaster(master:Boolean){
        if(!BuildConfig.DEBUG)return
        tank.switchProfile(master);completedAwardsExpanded=false;awardCelebration=null;lastLevel=-1;applyAudio();filterMode=0;visibleFish=24;invCategory="Fish";shopCategory="Fish"
        show(if(master)"Master" else "Tank");headerUpdate()
        toast(if(master)"Master test aquarium opened" else "Normal aquarium restored")
        if(!master){if(game.tutorialStep==-1)game.startTutorial();if(game.tutorialStep in 0..9)openGuideStep()}
    }
    private fun masterPanel(p:LinearLayout){
        if(!BuildConfig.DEBUG||!game.master)return
        heading(p,"Master Mode","PRIVATE TEST AQUARIUM · Regular progress is stored separately.")
        val summary=vertical(12).apply{background=bg(panel,14,0xffbfa16a.toInt())}
        summary.addView(text("Level 50   ·   Unlimited gold & food",16f,gold,true));summary.addView(gap(6))
        summary.addView(text(if(game.supporter)"80 variants available · All backgrounds and decorations" else "70 free variants · All free backgrounds and decorations",13f,white))
        summary.addView(gap(6));summary.addView(text("${game.activePets().size}/${game.capacity()} fish in tank",13f,mint,true));p.addView(summary);p.addView(gap(12))
        fun button(label:String,primary:Boolean=false,run:()->Unit){p.addView(action(label,primary,run=run));p.addView(gap(8))}
        button("Test Supporter Pack & rewards",true){show("Supporter")}
        p.addView(text("Economy & feedback",17f,white,true));p.addView(gap(6))
        p.addView(text("Current tank estimate: ${Economy.currentHourly(game.activePets()).toInt()} gold/hour · ${game.drops.size}/${game.goldLimit()} stored drops",13f,gold,true));p.addView(gap(6))
        button("Forecast income & feeding cost",true){economyForecast()}
        button("Preview reward animation & sound"){AlertDialog.Builder(this).setTitle("Reward preview (no credit)").setItems(arrayOf("Level up","Achievement reward","Daily gift","Fish recovery","Gold collection")){_,n->
            when(n){0->celebrate("Level up!  +200 gold (preview)","level",mint,3);1->celebrate("🏆 Achievement reward (preview)","award",gold,3);2->celebrate("Daily gift (preview)","award",gold,1);3->celebrate("♥ Fish recovered (preview)","care",mint,1);else->celebrate("Gold collected (preview)","gold",gold,1)}
        }.show()}
        p.addView(text("Fish testing",17f,white,true));p.addView(gap(7))
        button("Choose exact fish & rarity",true){masterFishPicker(false)}
        button("Compare all 5 rarities of one species",true){masterFishPicker(true)}
        button("Fill tank for swimming test",true){
            val counts=intArrayOf(20,30)
            AlertDialog.Builder(this).setTitle("Swimming test")
                .setItems(counts.map{"Fill to $it fish"}.toTypedArray()){_,i->
                    toast(game.masterFillForSwimming(counts[i]));tank.sync();show("Tank")
                }.show()
        }
        button("Store all active fish"){game.masterClearTank();tank.resetFromSave();show("Master");toast("Tank cleared; fish are in storage")}
        button("Open complete collection book"){show("Book")}
        p.addView(gap(6));p.addView(text("Items and equipment",17f,white,true));p.addView(gap(7))
        button("Test all decorations"){invCategory="Decor";show("Items")}
        button("Test archway passage",true){show("Tank");tank.post{toast(tank.testHabitat("ruins"))}}
        button("Test tunnel passage",true){show("Tank");tank.post{toast(tank.testHabitat("tunnel"))}}
        button("Test cave shelter"){show("Tank");tank.post{toast(tank.testHabitat("cave"))}}
        if(game.supporter){
            button("Test Zen Lantern passage",true){show("Tank");tank.post{toast(tank.testHabitat("premium_lantern"))}}
            button("Explore Mystic Crystal"){show("Tank");tank.post{toast(tank.testHabitat("premium_crystal"))}}
            button("Explore Pearl Oyster"){show("Tank");tank.post{toast(tank.testHabitat("premium_oyster"))}}
            button("Explore Mystic Anemone"){show("Tank");tank.post{toast(tank.testHabitat("premium_anemone"))}}
        }
        button("Move equipment"){invCategory="Gear";show("Items")}
        button("Install / uninstall test equipment"){masterGearPicker()}
        button("Select any background"){invCategory="Backgrounds";show("Items")}
        button("Restore all equipment & stock"){game.masterRestock(tank.tankAspect(),tank.wallpaperAspect());tank.sync();show("Master",true);toast("Stock restored · equipment installed where space permits")}
        p.addView(gap(6));p.addView(text("Simulate game events",17f,white,true));p.addView(gap(7))
        button("Generate gold piles now"){toast(game.masterGold());show("Tank")}
        button("Make fish healthy & full"){game.masterHealth(true);show("Tank")}
        button("Make fish hungry & water dirty"){game.masterHealth(false);show("Tank")}
        button("Set limited medicine stock"){toast(game.masterLimitedMedicine());show("Care")}
        button("Test illness on first fish"){val illnesses=Illness.values();AlertDialog.Builder(this).setTitle("Choose game illness").setItems(illnesses.map{it.label}.toTypedArray()){_,i->toast(game.masterIllness(illnesses[i]));tank.sync();show("Tank")}.show()}
        button("Test fish death"){AlertDialog.Builder(this).setTitle("Test mortality?").setMessage("Only the first fish in your private Master aquarium will die.").setNegativeButton("Cancel",null).setPositiveButton("Test"){_,_->toast(game.masterDeath());tank.sync();show("Tank")}.show()}
        button("Send test health notification"){if(HealthAlerts.ready(this)){toast(if(HealthAlerts.test(this))"Test notification sent" else "Notifications unavailable")}else toast("Enable health alerts in Settings first")}
        button("Simulate elapsed time"){val hours=intArrayOf(1,8,24,48,72);AlertDialog.Builder(this).setTitle("Advance test time").setItems(hours.map{"$it hours"}.toTypedArray()){_,i->toast(game.masterAdvance(hours[i]));tank.resetFromSave();show("Tank")}.show()}
        button("Reset test aquarium"){AlertDialog.Builder(this).setTitle("Reset Master Mode only?").setMessage("Your normal save will not be changed.").setNegativeButton("Cancel",null).setPositiveButton("Reset"){_,_->game.resetMaster();applyAudio();tank.resetFromSave();show("Master");toast("Test aquarium reset")}.show()}
        button("Return to normal aquarium",true){switchToMaster(false)}
    }
    private fun economyForecast(){
        if(!game.master)return
        val content=vertical(12)
        val labels=arrayOf("Current tank","Level 1 · 3 Neon Tetras","Level 10 · 6 mixed fish","Level 25 · 12 mixed fish","Level 40 · 20 mixed fish","Level 50 · ${Catalog.capacity(50)} mixed fish")
        val spinner=Spinner(this)
        spinner.adapter=ArrayAdapter(this,android.R.layout.simple_spinner_dropdown_item,labels)
        content.addView(spinner);content.addView(gap(8))
        val estimate=text("",14f,white);content.addView(estimate)
        fun refresh(){
            val choice=spinner.selectedItemPosition.coerceIn(0,5)
            val tankCount=intArrayOf(game.activePets().size,3,6,12,20,Catalog.capacity(50))[choice]
            val kinds=when(choice){1->listOf(0);2->listOf(0,1,2,3,4);3->listOf(0,2,4,6,8,9,10);4->listOf(1,3,6,8,10,11,12);else->listOf(2,4,6,9,10,11,12,13)}
            val hourly=if(choice==0)Economy.currentHourly(game.activePets()) else (0 until tankCount).sumOf{Treasury.hourly(kinds[it%kinds.size],Rarity.COMMON).toDouble()}
            val rows=listOf(1,8,24,72).joinToString("\n\n"){h->val e=Economy.estimate(hourly,tankCount,h);"${e.hours}h: ~${e.gold} gold · ${e.servings} basic servings (~${e.foodCost} gold)"}
            estimate.text="Approx. ${hourly.toInt()} gold/hour\n$rows\n\nForecast only. Presets assume healthy Common fish, efficient feeding and regular collection; excludes illness, medicine, waste, expiration and storage caps. No gold credited."
        }
        spinner.onItemSelectedListener=object:AdapterView.OnItemSelectedListener{
            override fun onItemSelected(parent:AdapterView<*>?,view:View?,position:Int,id:Long){refresh()}
            override fun onNothingSelected(parent:AdapterView<*>?){}
        }
        refresh()
        AlertDialog.Builder(this).setTitle("Economy forecast").setView(content).setPositiveButton("Close",null).show()
    }
    private fun masterFishPicker(compare:Boolean){
        if(!BuildConfig.DEBUG||!game.master)return
        val box=vertical(15)
        val species=Spinner(this);species.adapter=ArrayAdapter(this,android.R.layout.simple_spinner_dropdown_item,Catalog.fish.filter{game.allowed(it.id)}.map{it.name})
        box.addView(text("Species",14f,mint,true));box.addView(species);box.addView(gap(10))
        val rarity=Spinner(this);rarity.adapter=ArrayAdapter(this,android.R.layout.simple_spinner_dropdown_item,Rarity.values().map{it.label})
        if(!compare){box.addView(text("Rarity",14f,mint,true));box.addView(rarity)}
        else{
            box.addView(text("Temporarily stores all active fish and displays one of each rarity of the selected species.",14f,muted))
            box.addView(gap(8));val preview=horizontal();box.addView(preview)
            fun drawComparison(){
                preview.removeAllViews()
                val kind=species.selectedItemPosition.coerceIn(0,Catalog.fish.lastIndex)
                for(r in Rarity.values()){
                    val tile=vertical(2).apply{background=bg(panel,8,r.tint)}
                    tile.addView(Picture(Catalog.fish[kind].id,r),LinearLayout.LayoutParams(-1,dp(52)))
                    tile.addView(text(r.label,8.5f,r.tint,true).apply{gravity=Gravity.CENTER;maxLines=1})
                    addFlex(preview,tile,1)
                }
            }
            species.onItemSelectedListener=object:AdapterView.OnItemSelectedListener{
                override fun onItemSelected(parent:AdapterView<*>?,view:View?,position:Int,id:Long){drawComparison()}
                override fun onNothingSelected(parent:AdapterView<*>?){}
            }
            drawComparison()
        }
        AlertDialog.Builder(this).setTitle(if(compare)"Compare five rarities" else "Choose exact creature").setView(box).setNegativeButton("Cancel",null).setPositiveButton(if(compare)"Compare" else "Add to tank"){_,_->
            val result=if(compare)game.masterCompare(species.selectedItemPosition) else game.masterSpawn(species.selectedItemPosition,Rarity.from(rarity.selectedItemPosition))
            tank.resetFromSave();show("Tank");toast(result)
        }.show()
    }
    private fun masterGearPicker(){
        if(!BuildConfig.DEBUG||!game.master)return
        val gear=Catalog.other.filter{it.group=="Gear"}
        AlertDialog.Builder(this).setTitle("Test installed equipment").setItems(gear.map{"${it.name} · ${if(it.id in game.gear)"Installed" else "Removed"}"}.toTypedArray()){_,i->toast(game.masterToggleGear(gear[i].id,tank.tankAspect(),tank.wallpaperAspect()));tank.sync();show("Master",true)}.show()
    }
    private fun settings(){
        if(page=="Settings"){show(settingsReturn);return}
        settingsReturn=page;show("Settings")
    }
    private fun inviteFriends(){
        val content=vertical(16)
        content.addView(text("Share Living Aquarium",18f,white,true));content.addView(gap(8))
        content.addView(text("Invite friends to discover a relaxing aquarium and live wallpaper.",14f,muted))
        content.addView(gap(10))
        if(ShareGame.STORE_URL.isBlank()){
            content.addView(text("Test build: shares a game introduction. The download link will be added after release.",13f,mint))
            content.addView(gap(10))
        }
        val planned=vertical(12).apply{background=bg(panel,16)}
        planned.addView(text("Invitation rewards · planned for v2.4",15f,white,true));planned.addView(gap(5))
        planned.addView(text("80% Rare · 20% Epic",14f,Rarity.RARE.tint,true));planned.addView(gap(5))
        planned.addView(text("Future verified invitations will award an unlocked species based on your level when your friend reaches Level 3.",13f,muted))
        planned.addView(gap(5));planned.addView(text("Not active yet. Sharing now does not earn fish or gold.",13f,gold,true))
        content.addView(planned)
        AlertDialog.Builder(this).setTitle("Invite a friend").setView(content)
            .setNegativeButton("Close",null)
            .setPositiveButton("Share Game"){_,_->shareGame()}.show()
    }
    private fun shareGame(){
        // The owner chooses a destination through Android's share sheet.
        // No contacts, identifiers, save files or background sharing.
        val intent=Intent(Intent.ACTION_SEND).apply{
            type="text/plain"
            putExtra(Intent.EXTRA_SUBJECT,"Living Aquarium")
            putExtra(Intent.EXTRA_TEXT,ShareGame.message())
        }
        try{startActivity(Intent.createChooser(intent,"Share Living Aquarium"))}
        catch(_:ActivityNotFoundException){toast("No sharing app available")}
    }
    private fun settingsPage(p:LinearLayout){
        heading(p,"Settings","Make your aquarium feel like home.")
        val version=vertical(14).apply{background=bg(panel,22,0xff477784.toInt())}
        version.addView(text("Living Aquarium",19f,white,true));version.addView(gap(5))
        version.addView(text("Version ${BuildConfig.VERSION_NAME} · Feeding & Legendary Update",16f,mint,true))
        version.addView(gap(4));version.addView(text("Build ${BuildConfig.VERSION_CODE} · "+(if(game.master)"Master Test Aquarium" else if(BuildConfig.DEBUG)"Test build" else "Release"),12f,muted))
        p.addView(version);p.addView(gap(12))
        p.addView(action("‹  Back to $settingsReturn"){show(settingsReturn)});p.addView(gap(12))
        fun section(name:String):LinearLayout{
            val box=vertical(15).apply{background=bg(panel,24,0xff477784.toInt())}
            box.addView(text(name,20f,white,true));box.addView(gap(12))
            p.addView(box);p.addView(gap(12));return box
        }
        fun option(box:LinearLayout,label:String,description:String,checked:Boolean,change:(Boolean)->Unit){
            val row=horizontal();val words=vertical();words.addView(text(label,15f,white,true));if(description.isNotEmpty()){words.addView(gap(4));words.addView(text(description,12f,muted))}
            row.addView(words,LinearLayout.LayoutParams(0,-2,1f))
            val button=Switch(this).apply{isChecked=checked;contentDescription=label;isSoundEffectsEnabled=false
                thumbTintList=ColorStateList(arrayOf(intArrayOf(android.R.attr.state_checked),intArrayOf()),intArrayOf(mint,muted))
                trackTintList=ColorStateList(arrayOf(intArrayOf(android.R.attr.state_checked),intArrayOf()),intArrayOf(0xff388b89.toInt(),0xff34505f.toInt()))
                setOnCheckedChangeListener{_,v->sound();change(v);game.save();tank.invalidate()}
            }
            row.addView(button);box.addView(row);box.addView(gap(9))
        }
        fun volume(box:LinearLayout,label:String,current:Int,changed:(Int)->Unit){
            val row=horizontal();row.addView(text(label,15f,white,true),LinearLayout.LayoutParams(0,-2,1f))
            val value=text("$current%",14f,mint,true);row.addView(value);box.addView(row)
            val slider=SeekBar(this).apply{max=100;progress=current;contentDescription=label;progressTintList=ColorStateList.valueOf(mint);thumbTintList=ColorStateList.valueOf(white)
                setOnSeekBarChangeListener(object:SeekBar.OnSeekBarChangeListener{
                    override fun onProgressChanged(seekBar:SeekBar?,progress:Int,fromUser:Boolean){value.text="$progress%";if(fromUser){changed(progress);audio.volumes(game.musicVolume,game.effectsVolume)}}
                    override fun onStartTrackingTouch(seekBar:SeekBar?){}
                    override fun onStopTrackingTouch(seekBar:SeekBar?){game.save();if(label=="Sound effects")sound()}
                })
            };box.addView(slider);box.addView(gap(7))
        }
        fun choices(box:LinearLayout,labels:List<Pair<String,Int>>,selected:Int,changed:(Int)->Unit){
            val row=horizontal();for((label,n) in labels)addFlex(row,action(label,selected==n){changed(n);game.save();tank.sync();show("Settings",true)},2);box.addView(row);box.addView(gap(9))
        }
        fun link(box:LinearLayout,label:String,run:()->Unit){box.addView(action(label,run=run));box.addView(gap(7))}
        val audioBox=section("Audio")
        volume(audioBox,"Background music",game.musicVolume){game.musicVolume=it}
        volume(audioBox,"Sound effects",game.effectsVolume){game.effectsVolume=it}
        option(audioBox,"Reward sounds","Chimes for discoveries and rewards",game.rewardSounds){game.rewardSounds=it}
        option(audioBox,"Reward vibration","Subtle haptic feedback (uses device setting)",game.rewardHaptics){game.rewardHaptics=it}
        audioBox.addView(text("Music and effects play only inside the game. The live wallpaper is always silent.",12f,muted))
        if(game.supporter){
            audioBox.addView(gap(8));audioBox.addView(text("Ambient sound",15f,white,true));audioBox.addView(gap(5))
            choices(audioBox,listOf("Calming music" to 0,"Gentle water" to 1),game.ambientMode){game.ambientMode=it;applyAudio()}
        }
        val display=section("Display & motion")
        option(display,"Reward animations","Soft particles, coin flights and reward celebrations",game.rewardAnimations){game.rewardAnimations=it}
        option(display,"Skip fish reveal animation","Show purchased fish immediately",game.skipPurchaseAnimation){game.skipPurchaseAnimation=it}
        if(game.supporter){
            display.addView(text("Lighting color",15f,white,true));display.addView(gap(5))
            choices(display,listOf("Natural" to 0,"Aqua" to 1),game.lightingPalette){game.lightingPalette=it}
            choices(display,listOf("Amethyst" to 2,"Amber" to 3),game.lightingPalette){game.lightingPalette=it}
        }
        display.addView(text("Game frame rate",15f,white,true));display.addView(gap(5))
        choices(display,listOf("Battery · 30" to 30,"Smooth · 60" to 60),game.fps){game.fps=it}
        display.addView(text("Wallpaper quality",15f,white,true));display.addView(gap(5))
        choices(display,listOf("Battery · 20" to 20,"Balanced · 30" to 30,"Smooth · 60" to 60),game.wallpaperFps){game.wallpaperFps=it}
        display.addView(text("Balanced is recommended; Smooth uses more battery.",12f,muted));display.addView(gap(12))
        option(display,"Rarity glimmers","Legendary golden aura, shimmer and sparkle trail",game.rarityEffects){game.rarityEffects=it}
        option(display,"Water rays & lamp glow","Dim the classic scene and disable extra lighting",game.lightEffects){game.lightEffects=it}
        option(display,"Bubbles","Ambient and air-stone bubbles",game.bubbles){game.bubbles=it}
        option(display,"Living plants","Leaves and tentacles sway; the air pump strengthens the current",game.plantMotion){game.plantMotion=it}
        val gearBox=section("Wallpaper equipment")
        gearBox.addView(text("Hide individual devices without changing their benefits. Gear stays visible in the playable tank.",12f,muted));gearBox.addView(gap(8))
        val visibility=horizontal()
        addFlex(visibility,action("Show all"){game.setAllWallpaperGearVisible(true);show("Settings",true)},2)
        addFlex(visibility,action("Hide all"){game.setAllWallpaperGearVisible(false);show("Settings",true)},2)
        gearBox.addView(visibility);gearBox.addView(gap(12))
        for(item in Catalog.other.filter{it.group=="Gear"})option(gearBox,item.name,if(item.id in game.gear)"Installed" else "Not yet installed",game.gearVisibleOnWallpaper(item.id)){game.setWallpaperGearVisible(item.id,it)}
        val healthBox=section("Fish health alerts")
        option(healthBox,"Illness & critical health alerts","Optional local reminders for your normal aquarium. Timing is subject to Android battery settings.",HealthAlerts.enabled(this)){v->
            HealthAlerts.setEnabled(this,v)
            if(v&&!HealthAlerts.allowed(this)){
                if(android.os.Build.VERSION.SDK_INT>=33&&checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS)!=android.content.pm.PackageManager.PERMISSION_GRANTED)
                    requestPermissions(arrayOf(android.Manifest.permission.POST_NOTIFICATIONS),220)
                else toast("Allow Living Aquarium notifications in Android app settings")
            }
        }
        if(HealthAlerts.enabled(this)&&!HealthAlerts.allowed(this)){
            healthBox.addView(action("Open Android notification settings"){try{startActivity(Intent(android.provider.Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(android.provider.Settings.EXTRA_APP_PACKAGE,packageName))}catch(_:Exception){toast("Open Android Settings > Apps > Living Aquarium")}})
        }
        val community=section("Community")
        link(community,"Invite friends · Share Game"){inviteFriends()}
        val general=section("Game & saves")
        link(general,"Set live wallpaper"){wallpaper()}
        link(general,"Relaxation mode · Hide controls"){enterRelaxation()}
        link(general,"Supporter Pack & optional gifts"){show("Supporter")}
        if(game.supporter)link(general,"Name your aquarium"){
            val edit=EditText(this).apply{setText(game.aquariumName);hint="Aquarium name";filters=arrayOf(android.text.InputFilter.LengthFilter(24))}
            AlertDialog.Builder(this).setTitle("Aquarium name").setView(edit).setNegativeButton("Cancel",null).setPositiveButton("Save"){_,_->game.aquariumName=edit.text.toString().trim().replace(Regex("[\r\n\t]+")," ").take(24);game.save();headerUpdate();show("Settings",true)}.show()
        }
        if(!game.master)link(general,"Replay beginner tutorial"){game.startTutorial();openGuideStep()}
        link(general,"Copy save backup"){tank.save();val clip=getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager;clip.setPrimaryClip(ClipData.newPlainText(if(game.master)"Master test save" else "Living Aquarium save",game.toJson().toString()));toast("Save copied. Paste into a private note.")}
        link(general,"Restore save backup"){
            val edit=EditText(this).apply{hint="Paste save backup";inputType=android.text.InputType.TYPE_CLASS_TEXT or android.text.InputType.TYPE_TEXT_FLAG_MULTI_LINE}
            AlertDialog.Builder(this).setTitle("Replace current save?").setMessage("Restoring replaces only the current profile. Normal and Master backups cannot be mixed.").setView(edit).setNegativeButton("Cancel",null).setPositiveButton("Restore"){_,_->if(game.import(edit.text.toString())){tank.resetFromSave();lastLevel=-1;applyAudio();show("Tank");toast("Save restored")}else toast("Invalid save or wrong profile")}.show()
        }
        if(BuildConfig.DEBUG){
            val test=section("Developer testing")
            if(game.master){link(test,"Master test controls"){show("Master")};link(test,"Return to normal aquarium"){switchToMaster(false)}}
            else link(test,"Master Mode"){
                AlertDialog.Builder(this).setTitle("Enter Master Mode?").setMessage("Opens a separate private test aquarium with level 50, unlimited supplies and every item. Normal progress stays safe. Wallpaper follows the active profile.").setNegativeButton("Cancel",null).setPositiveButton("Enter"){_,_->switchToMaster(true)}.show()
            }
        }
        p.addView(gap(12))
    }
    private inner class Ring(val value:Int,val tint:Int):View(this@MainActivity){
        private val paint=Paint(Paint.ANTI_ALIAS_FLAG)
        override fun onDraw(c:Canvas){
            val r=minOf(width,height)*.38f;val x=width*.5f;val y=height*.5f
            paint.style=Paint.Style.STROKE;paint.strokeWidth=dp(5).toFloat();paint.strokeCap=Paint.Cap.ROUND;paint.color=0xff385762.toInt();c.drawCircle(x,y,r,paint)
            paint.color=tint;c.drawArc(x-r,y-r,x+r,y+r,-90f,value.coerceIn(0,100)*3.6f,false,paint)
            paint.style=Paint.Style.FILL;paint.textSize=dp(13).toFloat();paint.typeface=Typeface.DEFAULT_BOLD;paint.textAlign=Paint.Align.CENTER;paint.color=white;c.drawText("$value%",x,y-(paint.ascent()+paint.descent())/2,paint)
        }
    }
    private inner class OceanIcon(val name:String,val tint:Int):View(this@MainActivity){
        private val paint=Paint(Paint.ANTI_ALIAS_FLAG)
        override fun onDraw(c:Canvas){
            c.save();c.scale(width/24f,height/24f);paint.color=tint;paint.style=Paint.Style.STROKE;paint.strokeWidth=1.65f;paint.strokeCap=Paint.Cap.ROUND;paint.strokeJoin=Paint.Join.ROUND
            fun path(block:Path.()->Unit){c.drawPath(Path().apply(block),paint)}
            when(name){
                "Tank"->{path{moveTo(2f,12f);quadTo(11f,1f,20f,12f);quadTo(11f,23f,2f,12f);moveTo(2f,12f);lineTo(.7f,6f);lineTo(.7f,18f);close()};paint.style=Paint.Style.FILL;c.drawCircle(16f,10f,1.2f,paint)}
                "Shop"->{path{moveTo(3f,9f);lineTo(5f,3f);lineTo(19f,3f);lineTo(21f,9f);quadTo(20f,13f,17f,11f);quadTo(12f,15f,9f,11f);quadTo(5f,13f,3f,9f);moveTo(5f,12f);lineTo(5f,21f);lineTo(19f,21f);lineTo(19f,12f);moveTo(10f,21f);lineTo(10f,15f);lineTo(14f,15f);lineTo(14f,21f)}}
                "Items"->{c.drawRoundRect(4f,7f,20f,21f,3f,3f,paint);c.drawRoundRect(8f,2f,16f,9f,3f,3f,paint);path{moveTo(4f,12f);lineTo(20f,12f)}}
                "Care"->{path{moveTo(12f,22f);cubicTo(10f,15f,2f,13f,3f,7f);cubicTo(4f,1f,10f,5f,12f,10f);cubicTo(13f,5f,20f,2f,21f,6f);cubicTo(23f,13f,15f,15f,12f,22f);moveTo(12f,21f);lineTo(12f,10f)}}
                else->{path{moveTo(7f,3f);lineTo(17f,3f);lineTo(17f,9f);quadTo(17f,15f,12f,15f);quadTo(7f,15f,7f,9f);close();moveTo(7f,5f);lineTo(3f,5f);quadTo(2f,13f,8f,13f);moveTo(17f,5f);lineTo(21f,5f);quadTo(22f,13f,16f,13f);moveTo(12f,15f);lineTo(12f,20f);moveTo(7f,21f);lineTo(17f,21f)}}
            };c.restore()
        }
    }
    private fun openHealthIntent(i:Intent?){
        if(i?.action!=HealthAlerts.OPEN_CARE)return
        val test=i.getBooleanExtra(HealthAlerts.MASTER_EXTRA,false)&&BuildConfig.DEBUG
        // Normal health notifications never redirect into Master Mode.
        if(test!=game.master){tank.switchProfile(test);audio.volumes(game.musicVolume,game.effectsVolume);lastLevel=-1}
        show("Care")
    }
    override fun onNewIntent(intent:Intent){super.onNewIntent(intent);setIntent(intent);if(::tank.isInitialized)openHealthIntent(intent)}
    override fun onRequestPermissionsResult(requestCode:Int,permissions:Array<out String>,grantResults:IntArray){
        super.onRequestPermissionsResult(requestCode,permissions,grantResults)
        if(requestCode==220){if(HealthAlerts.ready(this)){HealthAlerts.ensureScheduled(this,true);toast("Fish health alerts enabled")}else toast("Notification permission not granted");if(page=="Settings")show("Settings",true)}
    }
    override fun onPause(){if(::audio.isInitialized)audio.pause();super.onPause();if(::tank.isInitialized){tank.running=false;tank.save()}}
    override fun onResume(){super.onResume();HealthAlerts.ensureScheduled(this);if(::tank.isInitialized){tank.sync();tank.running=page=="Tank";applyAudio();audio.resume();if(page=="Awards")show("Awards",true)}}
    override fun onDestroy(){if(::audio.isInitialized)audio.release();super.onDestroy()}
    @Deprecated("Legacy back navigation") override fun onBackPressed(){if(relaxation){exitRelaxation()}else if(page=="Supporter"){show("Shop")}else if(page=="Settings"){show(settingsReturn)}else if(page=="Book"){invCategory="Fish";show("Items")}else if(page!="Tank")show("Tank")else if(tank.decorateMode)tank.cancelPlacement()else if(tank.inspectMode){tank.inspectMode=false;updateMode()}else super.onBackPressed()}
}
