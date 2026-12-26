package com.example.livingaquarium

import android.app.Activity
import android.app.AlertDialog
import android.app.WallpaperManager
import android.content.*
import android.graphics.*
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.view.*
import android.widget.*

class MainActivity:Activity(){
    private val navy=0xff071f30.toInt()
    private val panel=0xff123647.toInt()
    private val tile=0xff153b4d.toInt()
    private val mint=0xff9de8d0.toInt()
    private val white=0xffe9f5f4.toInt()
    private val muted=0xffa0bac5.toInt()
    private val gold=0xffffd584.toInt()
    private lateinit var root:LinearLayout
    private lateinit var body:FrameLayout
    private lateinit var tank:AquariumView
    private lateinit var header:TextView
    private lateinit var balance:TextView
    private lateinit var progress:ProgressBar
    private lateinit var info:TextView
    private lateinit var tankHint:TextView
    private lateinit var inspectButton:TextView
    private lateinit var feedButton:TextView
    private lateinit var normalControls:LinearLayout
    private lateinit var editControls:LinearLayout
    private lateinit var storeButton:TextView
    private lateinit var doneButton:TextView
    private lateinit var nav:LinearLayout
    private lateinit var tankPanel:LinearLayout
    private var menu:View?=null
    private var menuScroll:ScrollView?=null
    private var page="Tank"
    private var shopCategory="Fish"
    private var invCategory="Fish"
    private val game get()=tank.state
    private fun dp(v:Int)=(v*resources.displayMetrics.density+.5f).toInt()
    private fun bg(color:Int,r:Int=14,stroke:Int=0)=GradientDrawable().apply{setColor(color);cornerRadius=dp(r).toFloat();if(stroke!=0)setStroke(dp(1),stroke)}
    private fun text(t:String,size:Float=14f,color:Int=white,bold:Boolean=false)=TextView(this).apply{
        text=t;textSize=size;setTextColor(color);includeFontPadding=false
        if(bold)typeface=Typeface.create("sans-serif-medium",Typeface.NORMAL)
    }
    private fun vertical(pad:Int=0)=LinearLayout(this).apply{orientation=LinearLayout.VERTICAL;setPadding(dp(pad),dp(pad),dp(pad),dp(pad))}
    private fun horizontal()=LinearLayout(this).apply{orientation=LinearLayout.HORIZONTAL;gravity=Gravity.CENTER_VERTICAL}
    private fun gap(n:Int=8)=View(this).apply{layoutParams=LinearLayout.LayoutParams(1,dp(n))}
    private fun action(t:String,primary:Boolean=false,enabled:Boolean=true,run:()->Unit):TextView=text(t,13f,if(!enabled)muted else if(primary)navy else mint,true).apply{
        gravity=Gravity.CENTER;minHeight=dp(44);setPadding(dp(6),dp(8),dp(6),dp(8));background=bg(if(!enabled)0xff203e49.toInt() else if(primary)mint else 0xff215164.toInt(),12)
        isEnabled=enabled;isClickable=enabled;isFocusable=enabled;if(enabled)setOnClickListener{run()}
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
        root=vertical().apply{setBackgroundColor(navy)}
        root.setOnApplyWindowInsetsListener{v,i->
            if(android.os.Build.VERSION.SDK_INT>=30){val b=i.getInsets(WindowInsets.Type.systemBars());v.setPadding(b.left,b.top,b.right,b.bottom)}
            else v.setPadding(i.systemWindowInsetLeft,i.systemWindowInsetTop,i.systemWindowInsetRight,i.systemWindowInsetBottom);i
        }
        val top=vertical(12)
        val line=horizontal();val title=vertical();title.addView(text("LIVING AQUARIUM",13f,mint,true));header=text("Level 1",22f,white,true);title.addView(header);line.addView(title,LinearLayout.LayoutParams(0,-2,1f))
        balance=text("",15f,gold,true).apply{gravity=Gravity.END};line.addView(balance)
        top.addView(line);top.addView(gap(7));progress=bar();top.addView(progress,LinearLayout.LayoutParams(-1,dp(8)));top.addView(gap(7));info=text("",12f,muted);top.addView(info);root.addView(top)
        body=FrameLayout(this);root.addView(body,LinearLayout.LayoutParams(-1,0,1f))
        tankPanel=vertical();tank=AquariumView(this,false)
        tankPanel.addView(tank,LinearLayout.LayoutParams(-1,0,1f))
        val controls=vertical(10).apply{setBackgroundColor(navy)}
        tankHint=text("Tap gold to collect · Tap water to feed",12f,muted).apply{gravity=Gravity.CENTER};controls.addView(tankHint);controls.addView(gap(6))
        normalControls=horizontal()
        feedButton=action("Feed",true){tank.feed()};addFlex(normalControls,feedButton,2)
        inspectButton=action("Inspect"){tank.inspectMode=!tank.inspectMode;updateMode()}
        addFlex(normalControls,inspectButton,2)
        addFlex(normalControls,action("Decorate"){tank.startDecorating()}.apply{textSize=11.5f;setPadding(dp(2),dp(8),dp(2),dp(8))},2)
        addFlex(normalControls,action("Wallpaper"){wallpaper()}.apply{textSize=11.5f;setPadding(dp(2),dp(8),dp(2),dp(8))},2)
        addFlex(normalControls,action("Settings"){settings()}.apply{textSize=11.5f;setPadding(dp(2),dp(8),dp(2),dp(8))},2)
        controls.addView(normalControls)
        editControls=horizontal()
        addFlex(editControls,action("Items"){invCategory="Decor";show("Items")},2)
        storeButton=action("Store"){tank.storeSelection()};addFlex(editControls,storeButton,2)
        doneButton=action("Done",true){tank.cancelPlacement()};addFlex(editControls,doneButton,2)
        editControls.visibility=View.GONE;controls.addView(editControls)
        tankPanel.addView(controls)
        body.addView(tankPanel,FrameLayout.LayoutParams(-1,-1))
        nav=horizontal().apply{setPadding(dp(8),dp(6),dp(8),dp(10));setBackgroundColor(0xff092638.toInt())}
        root.addView(nav)
        tank.feedback={toast(it);headerUpdate()}
        tank.changed={headerUpdate()}
        tank.modeChanged={updateMode()}
        tank.inspect={id->inspectPet(id)}
        setContentView(root);root.requestApplyInsets();show("Tank");updateMode()
    }
    private fun headerUpdate(){
        header.text="Level ${game.level} / 50"
        balance.text="${game.coins} gold\n+${game.pendingGold()} in tank"
        progress.max=Catalog.threshold(game.level);progress.progress=if(game.level==50)progress.max else game.xp
        info.text=if(game.level==50)"MAX LEVEL  ·  ${game.feeds+game.premium} food  ·  Water ${game.quality.toInt()}%"
        else "${game.xp}/${progress.max} XP  ·  ${game.feeds+game.premium} food  ·  Water ${game.quality.toInt()}%"
    }
    private fun updateMode(){
        val editing=tank.decorateMode;val inspecting=tank.inspectMode
        normalControls.visibility=if(editing)View.GONE else View.VISIBLE
        editControls.visibility=if(editing)View.VISIBLE else View.GONE
        inspectButton.text=if(inspecting)"Done" else "Inspect"
        inspectButton.background=bg(if(inspecting)gold else 0xff215164.toInt(),12)
        inspectButton.setTextColor(if(inspecting)navy else mint)
        feedButton.isEnabled=!inspecting&&!editing
        feedButton.isClickable=!inspecting&&!editing
        feedButton.background=bg(if(inspecting||editing)0xff203e49.toInt() else mint,12)
        feedButton.setTextColor(if(inspecting||editing)muted else navy)
        storeButton.isEnabled=tank.canStoreSelection;storeButton.isClickable=tank.canStoreSelection
        storeButton.background=bg(if(tank.canStoreSelection)0xff215164.toInt() else 0xff203e49.toInt(),12)
        storeButton.setTextColor(if(tank.canStoreSelection)mint else muted)
        doneButton.text=if(tank.placingNew)"Cancel" else "Done"
        tankHint.text=when{
            tank.placingNew->"Place ${tank.selectedName} · Tap or drag"
            editing&&tank.selectedName!=null->"${tank.selectedName} · Drag to reposition"
            editing->"Select and drag your decor or gear"
            inspecting->"Tap a fish to inspect · Feeding paused"
            else->"Tap gold to collect · Tap water to feed"
        }
    }
    private fun toast(t:String){Toast.makeText(this,t,Toast.LENGTH_SHORT).show()}
    private fun show(next:String,preserve:Boolean=false){
        if(page=="Tank"&&next!="Tank"){tank.inspectMode=false;tank.cancelPlacement();updateMode();tank.save()}
        game.advance();game.save()
        val oldScroll=if(preserve)menuScroll?.scrollY ?: 0 else 0
        page=next
        menu?.let{body.removeView(it)};menu=null;menuScroll=null
        tank.running=next=="Tank";tankPanel.visibility=if(next=="Tank")View.VISIBLE else View.GONE
        if(next!="Tank"){
            val outer=vertical(12);outer.setBackgroundColor(navy)
            val scroll=ScrollView(this).apply{isFillViewport=true;isVerticalScrollBarEnabled=false}
            val contents=vertical()
            when(next){
                "Shop"->shop(contents)
                "Items"->inventory(contents)
                "Care"->care(contents)
                "Awards"->awards(contents)
            }
            scroll.addView(contents);outer.addView(scroll,LinearLayout.LayoutParams(-1,0,1f));body.addView(outer,FrameLayout.LayoutParams(-1,-1));menu=outer;menuScroll=scroll;scroll.post{scroll.scrollTo(0,oldScroll)}
        }else tank.sync()
        nav.removeAllViews()
        for((symbol,name) in listOf("◉" to "Tank","▦" to "Shop","▣" to "Items","♥" to "Care","★" to "Awards")){
            val active=name==next;val b=vertical(5).apply{background=bg(if(active)0xff235566.toInt() else navy,12);gravity=Gravity.CENTER;isClickable=true;isFocusable=true;contentDescription=name;setOnClickListener{show(name)}}
            b.addView(text(symbol,22f,if(active)mint else muted,true).apply{gravity=Gravity.CENTER})
            b.addView(text(name,11f,if(active)white else muted,true).apply{gravity=Gravity.CENTER})
            nav.addView(b,LinearLayout.LayoutParams(0,dp(54),1f).apply{setMargins(dp(2),0,dp(2),0)})
        }
        headerUpdate()
    }
    private fun heading(parent:LinearLayout,title:String,subtitle:String){
        parent.addView(text(title,27f,white,true));parent.addView(gap(5));parent.addView(text(subtitle,13f,muted));parent.addView(gap(16))
    }
    private fun tabs(parent:LinearLayout,selected:String,onTab:(String)->Unit){
        val row=horizontal()
        for(name in listOf("Fish","Food","Decor","Gear"))addFlex(row,action(name,selected==name){onTab(name)},2)
        parent.addView(row);parent.addView(gap(6))
        parent.addView(action("Backgrounds",selected=="Backgrounds"){onTab("Backgrounds")})
        parent.addView(gap(12))
    }
    private inner class Picture(id:String,private val rarity:Rarity=Rarity.COMMON):View(this@MainActivity){
        private val art=Art();private val itemId=id
        private val bitmapPaint=Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
        private var image:Bitmap?=null
        override fun onSizeChanged(w:Int,h:Int,oldw:Int,oldh:Int){super.onSizeChanged(w,h,oldw,oldh);image=null}
        override fun onDraw(c:Canvas){
            super.onDraw(c);if(width<1||height<1)return
            if(Catalog.get(itemId)?.group=="Backgrounds"){
                if(image==null){val w=width.coerceAtMost(720);val h=(height.toFloat()*w/width).toInt().coerceAtLeast(1);image=art.scenePreview(w,h,itemId)}
                image?.let{c.drawBitmap(it,null,RectF(0f,0f,width.toFloat(),height.toFloat()),bitmapPaint)}
            }else art.thumbnail(c,itemId,width.toFloat(),height.toFloat(),rarity)
        }
    }
    private fun cards(parent:LinearLayout,items:List<Item>,inventoryMode:Boolean){
        if(items.isEmpty()){parent.addView(text("Nothing here yet. Visit the shop to collect items.",15f,muted));return}
        for(pair in items.chunked(2)){
            val row=horizontal().apply{gravity=Gravity.TOP}
            for(item in pair){
                val card=vertical(9).apply{background=bg(tile,15,0xff275264.toInt())}
                val pic=Picture(item.id).apply{background=bg(panel,12);clipToOutline=true;contentDescription=item.name}
                card.addView(pic,LinearLayout.LayoutParams(-1,dp(112)))
                card.addView(gap(8));card.addView(text(item.name,15f,white,true).apply{maxLines=2;minLines=2})
                card.addView(text(if(item.group=="Fish")"Random rarity · Lv ${item.level}" else "${item.rarity} · Lv ${item.level}",11f,if(item.rarity=="Legendary")gold else mint,true))
                card.addView(gap(6));card.addView(text(item.description,12f,muted).apply{minLines=3;maxLines=3});card.addView(gap(8))
                if(!inventoryMode){
                    val locked=game.level<item.level
                    card.addView(text(if(item.group=="Gear"&&item.id in game.gear)"Owned" else "${item.price} gold",13f,gold,true))
                    card.addView(gap(6))
                    card.addView(action(if(locked)"Unlock Lv ${item.level}" else if(item.group=="Gear"&&item.id in game.gear)"Owned" else "Buy",!locked,!locked&&game.coins>=item.price&&!(item.group=="Gear"&&item.id in game.gear)){val before=game.pets.size;val result=game.buy(item);show("Shop",true);if(item.group=="Fish"&&game.pets.size>before)reveal(game.pets.last())else toast(result)})
                }else when(item.group){
                    "Decor"->{
                        card.addView(text("Stored ${game.count(item.id)} · Tank ${game.active(item.id)}",12f,gold,true));card.addView(gap(6))
                        card.addView(action("Place",true,game.count(item.id)>0){show("Tank");tank.beginPlacement(item.id);updateMode()})
                        card.addView(gap(5));card.addView(action("Move in tank",false,game.active(item.id)>0){show("Tank");tank.selectDecor(item.id)})
                    }
                    "Food"->{val qty=if(item.id=="food")game.feeds else game.premium;card.addView(text("$qty servings",13f,gold,true));card.addView(gap(6));card.addView(action(if(game.premiumSelected==(item.id=="premium"))"Selected" else "Select",true,qty>0){game.premiumSelected=item.id=="premium";game.save();show("Items",true)})}
                    else->{card.addView(text("Installed",13f,mint,true));card.addView(gap(6));card.addView(action("Move in tank",true){show("Tank");tank.selectGear(item.id)});card.addView(gap(5));when(item.id){
                        "lamp"->card.addView(action(if(game.lampOn)"Turn off" else "Turn on"){game.lampOn=!game.lampOn;game.save();show("Items",true)})
                        "auto"->card.addView(action(if(game.autoOn)"Disable" else "Enable"){game.autoOn=!game.autoOn;game.save();show("Items",true)})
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
        tabs(p,shopCategory){shopCategory=it;show("Shop")}
        if(shopCategory=="Backgrounds"){backgroundCards(p,false);return}
        if(shopCategory=="Fish"){p.addView(text("Every fish purchase: 60% Common · 25% Uncommon · 10% Rare · 4% Epic · 1% Legendary",12f,muted));p.addView(gap(12))}
        cards(p,Catalog.all.filter{it.group==shopCategory}.sortedBy{it.level},false)
    }
    private fun inventory(p:LinearLayout){
        heading(p,"Your collection","Tank ${game.activePets().size}/${game.capacity()} creatures · ${game.placements.size}/12 decorations")
        tabs(p,invCategory){invCategory=it;show("Items")}
        if(invCategory=="Fish"){individualCards(p);return}
        if(invCategory=="Backgrounds"){backgroundCards(p,true);return}
        val items=Catalog.all.filter{it.group==invCategory&&(when(it.group){"Decor"->game.count(it.id)>0||game.active(it.id)>0;"Food"->true;else->it.id in game.gear})}
        cards(p,items,true)
    }
    private fun backgroundCards(p:LinearLayout,ownedOnly:Boolean){
        p.addView(text(if(ownedOnly)"Choose a background you own. Switching is free." else "Unlock new scenery, preview it and use it in the game and wallpaper.",14f,muted))
        p.addView(gap(8));p.addView(text("Owned ${game.ownedBackgrounds.size}/${Catalog.backgrounds.size}  ·  Equipped: ${Catalog.get(game.backgroundId)?.name}",12f,mint,true));p.addView(gap(12))
        val list=Catalog.backgrounds.filter{!ownedOnly||it.id in game.ownedBackgrounds}
        for(pair in list.chunked(2)){
            val row=horizontal().apply{gravity=Gravity.TOP}
            for(item in pair){
                val equipped=game.backgroundId==item.id;val owned=item.id in game.ownedBackgrounds;val locked=!owned&&game.level<item.level
                val card=vertical(9).apply{background=bg(tile,15,if(equipped)mint else 0xff275264.toInt())}
                val pic=Picture(item.id).apply{background=bg(panel,12);clipToOutline=true;contentDescription="Preview ${item.name}";isClickable=true;isFocusable=true;setOnClickListener{previewBackground(item)}}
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
        val result=if(item.id in game.ownedBackgrounds)game.equipBackground(item.id) else game.buy(item)
        toast(result);tank.sync();show(page,true)
    }
    private fun previewBackground(item:Item){
        val owned=item.id in game.ownedBackgrounds;val equipped=game.backgroundId==item.id
        val allowed=!equipped&&(owned||(game.level>=item.level&&game.coins>=item.price))
        val content=vertical(12)
        content.addView(Picture(item.id).apply{background=bg(panel,12);clipToOutline=true;contentDescription=item.name},LinearLayout.LayoutParams(-1,dp(290)))
        content.addView(gap(10));content.addView(text(item.description,14f,white));content.addView(gap(7))
        content.addView(text(when{equipped->"Currently equipped";owned->"Owned · free to switch";game.level<item.level->"Unlocks at level ${item.level} · ${item.price} gold";game.coins<item.price->"Not enough gold · ${item.price} required";else->"${item.price} gold"},13f,gold,true))
        val scroll=ScrollView(this);scroll.addView(content)
        val builder=AlertDialog.Builder(this).setTitle(item.name).setView(scroll).setNegativeButton("Close",null)
        if(allowed)builder.setPositiveButton(if(owned)"Equip" else "Buy & equip"){_,_->applyBackground(item)}
        builder.show()
    }
    private fun individualCards(p:LinearLayout){
        val pets=game.pets.sortedWith(compareBy<Pet>{!it.active}.thenByDescending{it.rarity.ordinal}.thenBy{it.id})
        if(pets.isEmpty()){p.addView(text("No fish yet. Visit the shop.",14f,muted));return}
        for(pair in pets.chunked(2)){
            val row=horizontal().apply{gravity=Gravity.TOP}
            for(pet in pair){
                val item=Catalog.fish[pet.kind];val card=vertical(9).apply{background=bg(tile,15,pet.rarity.tint)}
                card.addView(Picture(item.id,pet.rarity).apply{background=bg(panel,12);clipToOutline=true;contentDescription="${pet.rarity.label} ${item.name}"},LinearLayout.LayoutParams(-1,dp(108)))
                card.addView(gap(7));card.addView(text(item.name,15f,white,true).apply{minLines=2;maxLines=2})
                card.addView(text("${pet.rarity.label} · #${pet.id}",12f,pet.rarity.tint,true));card.addView(gap(5))
                card.addView(text(if(pet.active)"IN TANK" else "STORED",11f,muted,true))
                card.addView(gap(5));card.addView(action("Inspect"){inspectPet(pet.id)});card.addView(gap(5))
                card.addView(action(if(pet.active)"Store" else "Add to tank",!pet.active){toast(if(pet.active)game.storeFish(pet.id) else game.deployFish(pet.id));tank.sync();show("Items",true)})
                row.addView(card,LinearLayout.LayoutParams(0,-2,1f).apply{setMargins(dp(3),0,dp(3),dp(12))})
            }
            if(pair.size==1)row.addView(View(this),LinearLayout.LayoutParams(0,1,1f));p.addView(row)
        }
    }
    private fun reveal(pet:Pet){
        val item=Catalog.fish[pet.kind];val content=vertical(16)
        content.addView(Picture(item.id,pet.rarity).apply{background=bg(panel,14);clipToOutline=true},LinearLayout.LayoutParams(-1,dp(168)))
        content.addView(gap(12));content.addView(text("${pet.rarity.label}  ·  #${pet.id}",21f,pet.rarity.tint,true).apply{gravity=Gravity.CENTER})
        content.addView(gap(7));content.addView(text("${item.name} is now in your inventory. Produces ${pet.rarity.gold} gold per drop.",14f,white).apply{gravity=Gravity.CENTER})
        AlertDialog.Builder(this).setTitle("New creature discovered!").setView(content).setPositiveButton("View inventory"){_,_->invCategory="Fish";show("Items")}.setNegativeButton("Keep shopping",null).show()
    }
    private fun inspectPet(id:Long){
        game.advance();val pet=game.pet(id) ?: return;val item=Catalog.fish[pet.kind]
        tank.running=false;val content=vertical(14)
        content.addView(Picture(item.id,pet.rarity).apply{background=bg(panel,12);clipToOutline=true},LinearLayout.LayoutParams(-1,dp(145)))
        content.addView(gap(8));content.addView(text("${pet.rarity.label}  ·  Fish #${pet.id}  ·  ${if(pet.active)"In tank" else "Stored"}",16f,pet.rarity.tint,true))
        val age=(System.currentTimeMillis()-pet.born).coerceAtLeast(0L)/Treasury.HOUR
        content.addView(gap(6));content.addView(text("Age: ${if(age>=24)"${age/24}d ${age%24}h" else "${age}h"} · Size: ${String.format(java.util.Locale.US,"%.1f",2.5f+item.size*15+pet.growth*.035f)} cm",13f,muted))
        content.addView(gap(9));meter(content,"Health",pet.health.toInt(),if(pet.health>=75)"Healthy" else "Needs care")
        meter(content,"Fullness",(100-pet.hunger).toInt(),"Feed when hungry.");meter(content,"Happiness",pet.happiness.toInt(),"Clean water and food improve mood.");meter(content,"Growth",pet.growth.toInt(),"Grows while active and healthy.")
        val remaining=((pet.nextGold-System.currentTimeMillis()).coerceAtLeast(0L)+59999)/60000
        content.addView(text(if(pet.active)"Gold: ${pet.rarity.gold} per drop · Next in about ${remaining}m" else "Stored fish do not produce gold.",14f,gold,true));content.addView(gap(8))
        val scroll=ScrollView(this);scroll.addView(content)
        val dialog=AlertDialog.Builder(this).setTitle(item.name).setView(scroll).setNegativeButton("Close",null).setPositiveButton(if(pet.active)"Store in inventory" else "Add to tank"){_,_->toast(if(pet.active)game.storeFish(id) else game.deployFish(id));tank.sync();if(page=="Items")show("Items",true);headerUpdate()}.create()
        dialog.setOnDismissListener{tank.running=page=="Tank";tank.sync()}
        dialog.show()
    }
    private fun meter(p:LinearLayout,title:String,value:Int,desc:String){
        val box=vertical(14).apply{background=bg(panel)};val row=horizontal();row.addView(text(title,15f,white,true),LinearLayout.LayoutParams(0,-2,1f));row.addView(text("$value%",16f,mint,true));box.addView(row);box.addView(gap(9));val b=bar();b.progress=value;box.addView(b,LinearLayout.LayoutParams(-1,dp(8)));box.addView(gap(7));box.addView(text(desc,12f,muted));p.addView(box);p.addView(gap(10))
    }
    private fun care(p:LinearLayout){heading(p,"Tank care","Healthy water and timely feeding keep your fish active.")
        meter(p,"Water quality",game.quality.toInt(),"Uneaten food and waste lower water quality.")
        meter(p,"Average hunger",game.hunger.toInt(),"Higher means hungrier. Fish feed when they detect food.")
        val treasury=vertical(14).apply{background=bg(panel)};treasury.addView(text("Treasure on the floor",17f,gold,true));treasury.addView(gap(6))
        treasury.addView(text("${game.pendingGold()} gold · ${game.drops.size}/${game.goldLimit()} drops · ${game.goldHours()}h lifetime for new drops",13f,white));treasury.addView(gap(5));treasury.addView(text("Tap gold piles in the tank to collect. Stored fish do not produce gold.",12f,muted));p.addView(treasury);p.addView(gap(10))
        p.addView(action("Clean tank",true){toast(game.clean());show("Care",true)});p.addView(gap(10));p.addView(action("Claim daily gift"){toast(game.daily());show("Care",true)});p.addView(gap(10))
        if(game.feeds+game.premium==0&&game.coins<30){p.addView(action("Emergency food supply"){toast(game.rescueFood());show("Care",true)});p.addView(gap(10))}
        val section=vertical(14).apply{background=bg(panel)};section.addView(text("Equipment",16f,white,true));section.addView(gap(8));for(id in listOf("filter","pump","lamp","auto","collector"))section.addView(text("${Catalog.get(id)?.name}  ·  ${if(id in game.gear)"Installed" else "Not installed"}",13f,muted));p.addView(section)
    }
    private fun awards(p:LinearLayout){heading(p,"Achievements","Earn rewards for caring, collecting, and exploring.")
        for(a in game.awards()){
            val box=vertical(14).apply{background=bg(panel)};val done=a.id in game.claimed
            box.addView(text("★  ${a.name}",17f,gold,true));box.addView(gap(6));box.addView(text(a.description,13f,muted));box.addView(gap(9));val b=bar();b.max=a.target;b.progress=a.progress.coerceAtMost(a.target);box.addView(b,LinearLayout.LayoutParams(-1,dp(8)));box.addView(gap(7));box.addView(text("${a.progress.coerceAtMost(a.target)}/${a.target}   ·   ${a.reward} gold",13f,white));box.addView(gap(9));box.addView(action(if(done)"Claimed" else "Claim reward",true,!done&&a.progress>=a.target){toast(game.claim(a));show("Awards",true)});p.addView(box);p.addView(gap(10))
        }
        val next=Catalog.all.filter{it.level>game.level}.sortedBy{it.level}.take(5)
        if(next.isNotEmpty()){p.addView(text("Next unlocks",19f,white,true));p.addView(gap(9));for(i in next){p.addView(text("Level ${i.level}  ·  ${i.name}",14f,muted));p.addView(gap(7))}}
        p.addView(text("Every new level grants gold and 5 servings of food.",13f,mint,true));p.addView(gap(16))
    }
    private fun wallpaper(){tank.save();try{startActivity(Intent(WallpaperManager.ACTION_CHANGE_LIVE_WALLPAPER).putExtra(WallpaperManager.EXTRA_LIVE_WALLPAPER_COMPONENT,ComponentName(this,AquariumWallpaperService::class.java)))}catch(_:Exception){toast("Wallpaper picker unavailable")}}
    private fun settings(){
        val options=arrayOf("60 FPS — smooth","30 FPS — battery saver","Copy save backup","Restore save backup","Exit Decorate mode")
        AlertDialog.Builder(this).setTitle("Aquarium settings").setItems(options){_,which->when(which){
            0,1->{game.fps=if(which==0)60 else 30;game.save();toast("${game.fps} FPS selected")}
            2->{tank.save();val clip=getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager;clip.setPrimaryClip(ClipData.newPlainText("Living Aquarium save",game.toJson().toString()));toast("Save copied. Paste into a private note.")}
            3->{val edit=EditText(this).apply{hint="Paste save backup";inputType=android.text.InputType.TYPE_CLASS_TEXT or android.text.InputType.TYPE_TEXT_FLAG_MULTI_LINE};AlertDialog.Builder(this).setTitle("Replace current save?").setMessage("Restoring replaces your current aquarium.").setView(edit).setNegativeButton("Cancel",null).setPositiveButton("Restore"){_,_->if(game.import(edit.text.toString())){tank.resetFromSave();show("Tank");toast("Save restored")}else toast("Invalid save")}.show()}
            4->{tank.cancelPlacement();toast("Decoration mode closed")}
        }}.setNegativeButton("Close",null).show()
    }
    override fun onPause(){super.onPause();if(::tank.isInitialized){tank.running=false;tank.save()}}
    override fun onResume(){super.onResume();if(::tank.isInitialized){tank.sync();tank.running=page=="Tank"}}
    @Deprecated("Legacy back navigation") override fun onBackPressed(){if(page!="Tank")show("Tank")else if(tank.decorateMode)tank.cancelPlacement()else if(tank.inspectMode){tank.inspectMode=false;updateMode()}else super.onBackPressed()}
}
