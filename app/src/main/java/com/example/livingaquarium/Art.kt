package com.example.livingaquarium

import android.graphics.*
import android.content.Context
import kotlin.math.*
import kotlin.random.Random

/** Original procedural illustrations. The same artwork is used in-game and in the catalog. */
class Art(private val context:Context?=null) {
    companion object {
        // Shared across the game, catalog previews and wallpaper: bounded bitmap memory.
        private class DecorCache : android.util.LruCache<Int,Bitmap>(8*1024*1024) {
            override fun sizeOf(key:Int,value:Bitmap)=value.byteCount
        }
        private val decorCache=DecorCache()
        private var lastBackgroundRes=0
        private var lastBackground:Bitmap?=null
    }
    private fun backgroundRes(id:String)=when(id){
        "bg_classic"->R.drawable.classic_aquascape
        "bg_amazon"->R.drawable.bg_amazon
        "bg_reef"->R.drawable.bg_reef
        "bg_lagoon"->R.drawable.bg_lagoon
        "bg_cave"->R.drawable.bg_cave
        "bg_temple"->R.drawable.bg_temple
        "bg_abyss"->R.drawable.bg_abyss
        "bg_gold"->R.drawable.bg_gold
        "bg_zen"->R.drawable.bg_zen
        "bg_crystal"->R.drawable.bg_crystal
        "bg_atlantis"->R.drawable.bg_atlantis
        else->0
    }
    private fun backgroundImage(id:String):Bitmap?{
        val ctx=context ?: return null
        val res=backgroundRes(id);if(res==0)return null
        if(res==lastBackgroundRes)lastBackground?.let{return it}
        val b=try{BitmapFactory.decodeResource(ctx.resources,res,BitmapFactory.Options().apply{inScaled=false;inPreferredConfig=Bitmap.Config.ARGB_8888})}catch(_:Exception){null}
        if(b!=null){lastBackgroundRes=res;lastBackground=b}
        return b
    }
    fun hasClassicArtwork()=backgroundRes(Catalog.DEFAULT_BACKGROUND)!=0&&context!=null
    private fun decorImage(id:String):Bitmap?{
        val ctx=context ?: return null
        val res=when(id){
            "plant"->R.drawable.decor_plant
            "wood"->R.drawable.decor_wood
            "cave"->R.drawable.decor_cave
            "coral"->R.drawable.decor_coral
            "ruins"->R.drawable.decor_ruins
            "chest"->R.drawable.decor_chest
            "tunnel"->R.drawable.decor_tunnel
            "hammock"->R.drawable.decor_hammock
            "ribbon"->R.drawable.decor_ribbon
            "moss"->R.drawable.decor_moss
            "seafan"->R.drawable.decor_seafan
            "anemone"->R.drawable.decor_anemone
            "premium_crystal"->R.drawable.decor_premium_crystal
            "premium_oyster"->R.drawable.decor_premium_oyster
            "premium_lantern"->R.drawable.decor_premium_lantern
            "premium_anemone"->R.drawable.decor_premium_anemone
            else->return null
        }
        decorCache.get(res)?.let{return it}
        return try{BitmapFactory.decodeResource(ctx.resources,res,BitmapFactory.Options().apply{inScaled=false})?.let{OpaqueArtwork.strengthen(it)}?.also{decorCache.put(res,it)}}catch(_:Exception){null}
    }
    private val p=Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
    private fun fill(c:Int){p.shader=null;p.color=c;p.style=Paint.Style.FILL}
    private fun gradient(x1:Float,y1:Float,x2:Float,y2:Float,colors:IntArray){fill(colors[0]);p.shader=LinearGradient(x1,y1,x2,y2,colors,null,Shader.TileMode.CLAMP)}
    private fun oval(c:Canvas,l:Float,t:Float,r:Float,b:Float,col:Int){fill(col);c.drawOval(l,t,r,b,p)}
    private val detailed=DetailedArt(context)
    fun fish(c:Canvas,kind:Int,x:Float,y:Float,size:Float,phase:Float,face:Float=1f,tilt:Float=0f,rarity:Rarity=Rarity.COMMON,effects:Boolean=true,wallpaper:Boolean=false,depthHaze:Float=0f,condition:Float=0f,illness:Illness?=null)=detailed.fish(c,kind,x,y,size,phase,face,tilt,rarity,effects,wallpaper,depthHaze,condition,illness)
    private val sideMesh=FloatArray(2*7*9)
    private val simpleMesh=FloatArray(2*3*5)
    fun decor(c:Canvas,id:String,x:Float,y:Float,size:Float,t:Float=0f,still:Boolean=false,mirror:Boolean=false,lit:Boolean=true){
        val sprite=decorImage(id)
        if(sprite==null){
            detailed.objectArt(c,id,x,y,size,t,still)
            if(id=="lamp"&&!lit){
                // Dim the individual lenses; the cached scene crossfades separately.
                fill(0xcd263442.toInt())
                for(i in 0..10){val xx=x+(-50f+i*10f)*size/100f;val radius=size*.015f
                    c.drawRoundRect(xx,y-size*.01f,xx+size*.07f,y+size*.07f,radius,radius,p)
                }
            }
            return
        }
        val r=size*DecorHabitat.scale(id)*.5f
        fill(Color.WHITE)
        if(SideDecor.isSide(id)){
            val saved=c.save();c.translate(x,y);if(mirror)c.scale(-1f,1f)
            if(t==0f)c.drawBitmap(sprite,null,RectF(-r,-r,r,r),p)
            else {
                val cols=if(still)2 else 6;val rows=if(still)4 else 8;val mesh=if(still)simpleMesh else sideMesh
                var i=0
                for(j in 0..rows)for(k in 0..cols){
                    val u=k.toFloat()/cols;val v=j.toFloat()/rows
                    val free=if(id=="moss")max(u,v) else max(u,1f-v)
                    val swing=sin(t*.86f+u*2f+v*1.9f+x*.012f)*r*.065f*free*free
                    mesh[i++]=-r+2*r*u+swing
                    mesh[i++]=-r+2*r*v+cos(t*.65f+u*2f)*r*.025f*free*free
                }
                c.drawBitmapMesh(sprite,cols,rows,mesh,0,null,0,p)
            }
            c.restoreToCount(saved)
        }else if(id=="premium_oyster"||id=="premium_anemone"){
            // Anchor the oyster's lower shell and pearl; flex only the upper lid.
            // Anemone motion is isolated to its pink tentacles.
            var i=0
            for(j in 0..8)for(k in 0..6){
                val u=k/6f;val v=j/8f
                val lid=(1f-v*1.9f).coerceIn(0f,1f)
                val free=if(id=="premium_anemone")sin(PI.toFloat()*v).coerceAtLeast(0f)*u else 0f
                val bend=if(id=="premium_oyster"&&t!=0f)(.5f+.5f*sin(t*.44f))*r*.62f*lid*lid else 0f
                sideMesh[i++]=x-r+2*r*u+sin(t*.95f+u*3f+v*3f)*r*.055f*free
                sideMesh[i++]=y-r+2*r*v+bend
            }
            c.drawBitmapMesh(sprite,6,8,sideMesh,0,null,0,p)
        }else {
            val rect=RectF(x-r,y-r,x+r,y+r)
            if(id=="premium_lantern"&&!lit){
                // Darken the window only, keeping the stone texture.
                p.colorFilter=LightingColorFilter(0xffc6beb2.toInt(),0);c.drawBitmap(sprite,null,rect,p);p.colorFilter=null
                fill(0xb92b332d.toInt());c.drawRoundRect(x-r*.29f,y-r*.31f,x+r*.29f,y+r*.02f,r*.03f,r*.03f,p)
            }else{
                c.drawBitmap(sprite,null,rect,p)
                if(id=="premium_crystal"||id=="premium_lantern"){
                    val cy=y-r*.22f
                    val alpha=if(id=="premium_crystal")(25+22*(.5f+.5f*sin(t*.8f))).toInt() else 50
                    val tint=if(id=="premium_crystal")Color.argb(alpha,127,194,255) else Color.argb(alpha,255,200,105)
                    fill(Color.WHITE);p.shader=RadialGradient(x,cy,r*.78f,intArrayOf(tint,Color.TRANSPARENT),null,Shader.TileMode.CLAMP)
                    c.drawCircle(x,cy,r*.78f,p);p.shader=null
                }
            }
        }
    }
    fun thumbnail(c:Canvas,id:String,w:Float,h:Float,rarity:Rarity=Rarity.COMMON,phase:Float=.7f,hidden:Boolean=false){
        gradient(0f,0f,w,h,intArrayOf(0xff184b5f.toInt(),0xff09283b.toInt()));c.drawRect(0f,0f,w,h,p)
        val k=id.toIntOrNull()
        if(k!=null&&k in Catalog.fish.indices){
            val layer=if(hidden){val mask=Paint(Paint.ANTI_ALIAS_FLAG);mask.colorFilter=PorterDuffColorFilter(0xff081e2f.toInt(),PorterDuff.Mode.SRC_IN);c.saveLayer(0f,0f,w,h,mask)}else -1
            fish(c,k,w*.56f,h*.52f,min(w*.60f,h*(if(k==8).64f else .72f)),phase,rarity=rarity,effects=!hidden)
            if(layer>=0)c.restoreToCount(layer)
        }else if(Catalog.get(id)?.group=="Medicine"){
            val center=w*.5f;val y=h*.52f;val r=min(w,h)*.23f
            val accent=when(id){"med_parasite"->0xff72cbb8.toInt();"med_fin"->0xff9c9ce1.toInt();"med_gill"->0xff75bde9.toInt();"med_recovery"->0xffe5b277.toInt();else->0xff95c781.toInt()}
            fill(0xff284553.toInt());c.drawRoundRect(center-r*.68f,y-r*1.34f,center+r*.68f,y-r*.85f,r*.12f,r*.12f,p)
            gradient(center-r,y,center+r,y,intArrayOf(0xff46616c.toInt(),0xffc4d9d3.toInt(),0xff749c9f.toInt()));c.drawRoundRect(center-r,y-r,center+r,y+r*1.45f,r*.25f,r*.25f,p);p.shader=null
            fill(accent);c.drawRoundRect(center-r*.86f,y-r*.38f,center+r*.86f,y+r*.85f,r*.12f,r*.12f,p)
            fill(0xff12383f.toInt());c.drawRoundRect(center-r*.11f,y-r*.13f,center+r*.11f,y+r*.62f,r*.05f,r*.05f,p);c.drawRoundRect(center-r*.38f,y+r*.13f,center+r*.38f,y+r*.35f,r*.05f,r*.05f,p)
        }else decor(c,id,w*.5f,h*.55f,min(w*.63f,h*.66f))
    }
    fun sceneBitmap(w:Int,h:Int,night:Boolean,wallpaper:Boolean,id:String,lights:Boolean=true):Bitmap {
        val source=backgroundImage(id)
        return if(source!=null)illustratedScene(source,w,h,night,wallpaper,lights)
        else if(id==Catalog.DEFAULT_BACKGROUND)background(w,h,night,wallpaper,lights)
        else SceneArt().render(w,h,id,night,wallpaper,lights)
    }
    fun scenePreview(w:Int,h:Int,id:String):Bitmap{
        val b=sceneBitmap(w,h,false,false,id)
        if(id==Catalog.DEFAULT_BACKGROUND&&!hasClassicArtwork()){
            val c=Canvas(b);val wf=w.toFloat();val hf=h.toFloat()
            decor(c,"plant",wf*.045f,hf*.84f,wf*.26f);decor(c,"wood",wf*.19f,hf*.89f,wf*.25f)
            decor(c,"plant",wf*.35f,hf*.89f,wf*.17f);decor(c,"cave",wf*.70f,hf*.91f,wf*.18f);decor(c,"plant",wf*.93f,hf*.83f,wf*.29f)
        }
        return b
    }
    private fun illustratedScene(source:Bitmap,w:Int,h:Int,night:Boolean,wallpaper:Boolean,lights:Boolean):Bitmap{
        val out=Bitmap.createBitmap(w,h,Bitmap.Config.ARGB_8888);val c=Canvas(out);val wf=w.toFloat();val hf=h.toFloat()
        // Keep the substrate above Android's launcher dock without distorting the whole image.
        val split=(source.height*.82f).toInt()
        val stop=hf*(if(wallpaper).71f else .84f)
        fill(Color.WHITE)
        c.drawBitmap(source,Rect(0,0,source.width,split),RectF(0f,0f,wf,stop),p)
        c.drawBitmap(source,Rect(0,split,source.width,source.height),RectF(0f,stop,wf,hf),p)
        if(night){
            fill(0x77413e81);c.drawRect(0f,0f,wf,hf,p)
            if(lights){gradient(0f,0f,0f,hf,intArrayOf(0x284a69d4,0x001c345e));c.drawRect(0f,0f,wf,hf,p)}
        }else if(!lights){fill(0x330b3443);c.drawRect(0f,0f,wf,hf,p)}
        return out
    }
    fun background(w:Int,h:Int,night:Boolean,wallpaper:Boolean=false,lights:Boolean=true):Bitmap {
        val b=Bitmap.createBitmap(w.coerceAtLeast(1),h.coerceAtLeast(1),Bitmap.Config.ARGB_8888);val c=Canvas(b);val wf=w.toFloat();val hf=h.toFloat()
        gradient(0f,0f,wf*.18f,hf,if(night)intArrayOf(0xff425c91.toInt(),0xff172d56.toInt(),0xff071a32.toInt())else intArrayOf(0xff49aeb5.toInt(),0xff1c7086.toInt(),0xff0b3850.toInt(),0xff082b3d.toInt()));c.drawRect(0f,0f,wf,hf,p)
        val r=Random(22);val shift=if(wallpaper).12f else 0f
        if(lights)for(i in 0..6){
            val x=wf*(i-1)*.19f;val ray=Path().apply{moveTo(x,0f);lineTo(x+wf*.10f,0f);lineTo(x+wf*.54f,hf*.80f);lineTo(x+wf*.36f,hf*.80f);close()}
            c.save();c.clipPath(ray);fill(0xffd9ffff.toInt());p.shader=LinearGradient(x,0f,x+wf*.12f,hf*.69f,intArrayOf(0x22ddffff,0x0cc9ffff,0x00ffffff),null,Shader.TileMode.CLAMP);c.drawRect(0f,0f,wf,hf,p);p.shader=null;c.restore()
        }
        fill(0xffb5f9f8.toInt());p.shader=RadialGradient(wf*.36f,0f,wf*.9f,intArrayOf(0x28e8ffff,0x00ffffff),null,Shader.TileMode.CLAMP);c.drawRect(0f,0f,wf,hf,p);p.shader=null
        for(i in 0..18){val x=r.nextFloat()*wf;val y=hf*(.65f-shift+r.nextFloat()*.27f);val radius=wf*(.035f+r.nextFloat()*.10f);oval(c,x-radius,y-radius*.7f,x+radius,y+radius*.7f,0xff164353.toInt())}
        gradient(0f,hf*(.86f-shift),0f,hf,intArrayOf(0xffa99e78.toInt(),0xff655d49.toInt()));c.drawPath(Path().apply{moveTo(0f,hf*(.90f-shift));quadTo(wf*.3f,hf*(.86f-shift),wf*.6f,hf*(.91f-shift));quadTo(wf*.82f,hf*(.94f-shift),wf,hf*(.88f-shift));lineTo(wf,hf);lineTo(0f,hf);close()},p)
        for(i in 0..230){val x=r.nextFloat()*wf;val y=hf*(.915f-shift+r.nextFloat()*(.085f+shift));val s=wf*(.004f+r.nextFloat()*.011f);oval(c,x,y,x+s,y+s*.55f,if(i%3==0)0xff807963.toInt() else 0xffb4aa86.toInt())}
        return b
    }
}
