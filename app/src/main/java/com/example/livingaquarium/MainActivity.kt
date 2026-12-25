package com.example.livingaquarium
import android.app.*
import android.content.*
import android.os.Bundle
import android.view.*
import android.widget.*
class MainActivity:Activity(){
 private lateinit var tank:AquariumView;private lateinit var status:TextView
 override fun onCreate(savedInstanceState:Bundle?){super.onCreate(savedInstanceState)
 val root=LinearLayout(this).apply{orientation=1;setBackgroundColor(0xff08283b.toInt());setPadding(10,8,10,8)}
 root.setOnApplyWindowInsetsListener{v,i-> if(android.os.Build.VERSION.SDK_INT>=30){val b=i.getInsets(WindowInsets.Type.systemBars());v.setPadding(b.left+10,b.top+8,b.right+10,b.bottom+8)}else{v.setPadding(10,i.systemWindowInsetTop+8,10,i.systemWindowInsetBottom+8)};i}
 fun label(t:String,size:Float)=TextView(this).apply{text=t;textSize=size;gravity=Gravity.CENTER;setTextColor(0xffe2f5ff.toInt())}
 root.addView(label("LIVING AQUARIUM  •  1.1",20f));status=label("",14f);root.addView(status);tank=AquariumView(this,false);root.addView(tank,LinearLayout.LayoutParams(-1,0,1f));root.addView(label("Tap water to drop food • Fish eat to earn rewards",12f));
 val row=LinearLayout(this);fun button(parent:LinearLayout,t:String,action:()->Unit){parent.addView(Button(this).apply{text=t;setOnClickListener{action()}},LinearLayout.LayoutParams(0,-2,1f))}
 button(row,"Shop"){shop()};button(row,"Care"){AlertDialog.Builder(this).setTitle("Tank care").setMessage(tank.careText()).setPositiveButton("Clean tank"){_,_->tank.clean()}.setNegativeButton("Close",null).show()};button(row,"Feed"){tank.feed()};root.addView(row)
 val row2=LinearLayout(this);button(row2,"Live wallpaper"){try{startActivity(Intent(WallpaperManager.ACTION_CHANGE_LIVE_WALLPAPER).putExtra(WallpaperManager.EXTRA_LIVE_WALLPAPER_COMPONENT,ComponentName(this,AquariumWallpaperService::class.java)))}catch(e:Exception){toast("Wallpaper picker unavailable")}};root.addView(row2);setContentView(root);root.requestApplyInsets();tank.changed={update()};update()}
 private fun update(){status.text="Lv ${tank.xp/100+1}  •  XP ${tank.xp%100}/100  •  Coins ${tank.coins}\nFood ${tank.feeds}  •  Water ${tank.quality.toInt()}%"}
 private fun toast(s:String){Toast.makeText(this,s,Toast.LENGTH_SHORT).show()}
 private fun shop(){val names=tank.species.map{"${it.name} — ${it.price} coins"}+listOf("Food ×20 — 30 coins","Driftwood — 100 coins","Rock cave — 150 coins","Water filter — 300 coins");AlertDialog.Builder(this).setTitle("Shop • ${tank.coins} coins").setItems(names.toTypedArray()){_,i->val n=tank.species.size;toast(when(i){n->tank.buyFood();n+1->tank.buyDecor(1);n+2->tank.buyDecor(2);n+3->tank.buyFilter();else->tank.buyFish(i)})}.setNegativeButton("Close",null).show()}
 override fun onPause(){super.onPause();tank.save()}
}
