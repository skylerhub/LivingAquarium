package com.example.livingaquarium

import android.graphics.*
import kotlin.math.*
import kotlin.random.Random

/** Original, resolution-independent painted environments. Render once when a theme is equipped. */
class SceneArt {
    private val paint=Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
    private val W=500f;private val H=800f
    private fun col(hex:String)=Color.parseColor(hex)
    private fun fill(c:Int){paint.shader=null;paint.color=c;paint.style=Paint.Style.FILL}
    private fun gradient(x1:Float,y1:Float,x2:Float,y2:Float,vararg colors:Int){
        fill(Color.WHITE);paint.shader=LinearGradient(x1,y1,x2,y2,colors,null,Shader.TileMode.CLAMP)
    }
    private fun tint(a:Int,b:Int,t:Float):Int=Color.rgb((Color.red(a)*(1-t)+Color.red(b)*t).toInt(),(Color.green(a)*(1-t)+Color.green(b)*t).toInt(),(Color.blue(a)*(1-t)+Color.blue(b)*t).toInt())
    private fun path(c:Canvas,color:Int,build:Path.()->Unit){fill(color);c.drawPath(Path().apply(build),paint)}
    private fun stroke(c:Canvas,color:Int,width:Float,build:Path.()->Unit){fill(color);paint.style=Paint.Style.STROKE;paint.strokeWidth=width;paint.strokeCap=Paint.Cap.ROUND;paint.strokeJoin=Paint.Join.ROUND;c.drawPath(Path().apply(build),paint);paint.style=Paint.Style.FILL}
    private fun oval(c:Canvas,x:Float,y:Float,rx:Float,ry:Float,color:Int){fill(color);c.drawOval(x-rx,y-ry,x+rx,y+ry,paint)}
    private data class Palette(val top:String,val mid:String,val deep:String,val sand:String,val darkSand:String,val rock:String,val glow:String)
    private fun palette(id:String)=when(id){
        "bg_amazon"->Palette("#6DA99A","#245F54","#102D31","#9A8660","#4B4937","#234439","#BDE1AC")
        "bg_reef"->Palette("#5FC9D1","#1B7896","#123B5B","#E3C6A0","#927A66","#244B68","#D5FAF4")
        "bg_lagoon"->Palette("#90E5DB","#37A8B9","#1D587D","#E8D5B0","#A4936B","#39788A","#FFFFFF")
        "bg_cave"->Palette("#747CA9","#394563","#111C37","#79718F","#423D57","#151E38","#C7B8FF")
        "bg_temple"->Palette("#8CB6B9","#386C79","#1A3549","#B9A98B","#625F55","#40565B","#F6E4C4")
        "bg_abyss"->Palette("#41496D","#22284C","#0A122C","#46455C","#252338","#172341","#B7B1FF")
        else->Palette("#C8B77D","#697F72","#253D48","#B99A61","#67553D","#445757","#FFE6AB")
    }

    fun render(width:Int,height:Int,id:String,night:Boolean,wallpaper:Boolean,lights:Boolean=true):Bitmap{
        val bitmap=Bitmap.createBitmap(width.coerceAtLeast(1),height.coerceAtLeast(1),Bitmap.Config.ARGB_8888)
        val c=Canvas(bitmap);c.save();c.scale(width/W,height/H)
        val pal=palette(id);val floor=if(wallpaper)624f else 720f
        val seed=Random(id.hashCode())
        gradient(0f,0f,90f,H,col(pal.top),col(pal.mid),col(pal.deep));c.drawRect(0f,0f,W,H,paint)
        // Broad atmospheric glow rather than solid light bands.
        fill(Color.WHITE);paint.shader=RadialGradient(175f,0f,510f,intArrayOf(Color.argb(70,Color.red(col(pal.glow)),Color.green(col(pal.glow)),Color.blue(col(pal.glow))),0x00ffffff),null,Shader.TileMode.CLAMP)
        c.drawRect(0f,0f,W,H,paint);paint.shader=null
        if(lights)rays(c,pal,if(id=="bg_abyss"||id=="bg_cave")3 else 7)
        // Distant aquatic landscape, faded into the water column, leaving the center open.
        for(i in 0 until 9){
            val x=seed.nextFloat()*W;val y=floor-28f-seed.nextFloat()*110f;val r=27f+seed.nextFloat()*60f
            rock(c,x,y,r,r*.72f,tint(col(pal.rock),col(pal.mid),.32f),seed)
        }
        when(id){
            "bg_amazon"->{reeds(c,-5f,floor,300f,13,0xff194d44.toInt(),seed);reeds(c,485f,floor,280f,13,0xff265c4d.toInt(),seed);root(c,-12f,floor-10f,1.35f,0xff315144.toInt());root(c,510f,floor-15f,-1.15f,0xff2a4f3f.toInt())}
            "bg_reef"->{coral(c,22f,floor-25f,135f,0xff5b8296.toInt(),seed);coral(c,475f,floor-20f,154f,0xff5f7894.toInt(),seed)}
            "bg_lagoon"->{for(i in 0..3)rock(c,100f+i*112f,floor-8f,74f,32f,0xff70b4bb.toInt(),seed)}
            "bg_cave","bg_abyss"->{cavern(c,floor,pal,id=="bg_abyss",seed)}
            "bg_temple","bg_gold"->{temple(c,floor,pal,id=="bg_gold",seed)}
        }
        terrain(c,floor,pal,id,seed)
        // Foreground plants and ornaments are part of the backdrop, not purchasable gear.
        when(id){
            "bg_amazon"->{
                reeds(c,34f,floor+9f,194f,10,0xff4D956A.toInt(),seed)
                reeds(c,450f,floor+16f,205f,11,0xff4C8C6B.toInt(),seed)
                root(c,3f,floor+14f,1.2f,0xff765740.toInt());root(c,490f,floor+14f,-.85f,0xff835E43.toInt())
                fern(c,131f,floor+4f,85f,0xff8AB877.toInt());fern(c,374f,floor+7f,100f,0xff64A46E.toInt())
            }
            "bg_reef"->{
                coral(c,35f,floor+12f,118f,0xffEE856F.toInt(),seed)
                coral(c,109f,floor+2f,75f,0xffCA83B3.toInt(),seed)
                coral(c,458f,floor+12f,126f,0xffF4A66D.toInt(),seed)
                fan(c,400f,floor+8f,88f,0xffB878AC.toInt())
                fan(c,148f,floor+13f,42f,0xffDC9D73.toInt())
            }
            "bg_lagoon"->{
                reeds(c,38f,floor+5f,110f,6,0xff63B995.toInt(),seed)
                reeds(c,456f,floor+10f,120f,7,0xff4BAE96.toInt(),seed)
                for(i in 0..5){val x=if(i<3)34f+i*24f else 380f+(i-3)*29f;rock(c,x,floor+12f,20f+i%3*8f,15f,0xffA5B6AE.toInt(),seed)}
                shell(c,144f,floor+19f,22f,0xffD8A78A.toInt());shell(c,358f,floor+25f,25f,0xffD7B79A.toInt())
            }
            "bg_cave"->{crystals(c,42f,floor+15f,94f,0xffA88DE8.toInt(),seed);crystals(c,456f,floor+14f,135f,0xff78A6EC.toInt(),seed);crystals(c,115f,floor+6f,45f,0xff9079D6.toInt(),seed)}
            "bg_temple"->{fern(c,43f,floor+15f,70f,0xff6A987C.toInt());fern(c,454f,floor+15f,75f,0xff83A17A.toInt());rock(c,101f,floor+11f,35f,24f,0xff979882.toInt(),seed);rock(c,417f,floor+13f,28f,17f,0xff9F9982.toInt(),seed)}
            "bg_abyss"->{glowPlants(c,24f,floor+16f,170f,0xff76D8E6.toInt(),seed);glowPlants(c,474f,floor+16f,183f,0xffBD9DF6.toInt(),seed);glowPlants(c,120f,floor+8f,72f,0xff7DA6FE.toInt(),seed)}
            "bg_gold"->{fern(c,42f,floor+12f,88f,0xffA7A46B.toInt());fern(c,454f,floor+12f,102f,0xffD1B477.toInt());crystals(c,102f,floor+9f,47f,0xffDEB55F.toInt(),seed);crystals(c,405f,floor+12f,62f,0xffE5C77E.toInt(),seed)}
        }
        // Sparse drifting motes add depth; all dynamic bubbles and fish are drawn separately.
        for(i in 0 until 90){val x=seed.nextFloat()*W;val y=25f+seed.nextFloat()*(floor-50f)
            val a=if(id=="bg_abyss")45+seed.nextInt(90) else 12+seed.nextInt(36)
            oval(c,x,y,.6f+seed.nextFloat()*1.5f,.6f+seed.nextFloat()*1.5f,Color.argb(a,193,233,238))}
        if(night){fill(0x55232e62);c.drawRect(0f,0f,W,H,paint)}
        c.restore();return bitmap
    }
    private fun rays(c:Canvas,p:Palette,count:Int){
        for(i in 0 until count){
            val x=-110f+i*108f
            val ray=Path().apply{moveTo(x,-10f);lineTo(x+30f,-10f);lineTo(x+285f,590f);lineTo(x+160f,590f);close()}
            c.save();c.clipPath(ray)
            val glow=col(p.glow);fill(Color.WHITE);paint.shader=LinearGradient(x,0f,x+170f,500f,intArrayOf(Color.argb(25,Color.red(glow),Color.green(glow),Color.blue(glow)),0x08ffffff,0x00ffffff),null,Shader.TileMode.CLAMP)
            c.drawRect(0f,0f,W,H,paint);paint.shader=null;c.restore()
        }
    }
    private fun rock(c:Canvas,x:Float,y:Float,rx:Float,ry:Float,base:Int,r:Random){
        val a=Path().apply{moveTo(x-rx,y+ry*.5f);lineTo(x-rx*.74f,y-ry*.55f);lineTo(x-rx*.18f,y-ry);lineTo(x+rx*.46f,y-ry*.77f);lineTo(x+rx,y+ry*.1f);lineTo(x+rx*.75f,y+ry*.7f);close()}
        gradient(x-rx*.35f,y-ry,x+rx*.4f,y+ry,tint(base,Color.WHITE,.22f),base,tint(base,Color.BLACK,.4f));c.drawPath(a,paint);paint.shader=null
        path(c,tint(base,Color.WHITE,.12f)){moveTo(x-rx*.74f,y-ry*.55f);lineTo(x-rx*.18f,y-ry);lineTo(x+rx*.46f,y-ry*.77f);lineTo(x+rx*.13f,y-ry*.26f);close()}
        stroke(c,tint(base,Color.BLACK,.16f),1.1f){moveTo(x-rx*.63f,y+ry*.12f);lineTo(x-rx*.12f,y-ry*.1f);lineTo(x+rx*.22f,y+ry*.15f)}
    }
    private fun terrain(c:Canvas,f:Float,p:Palette,id:String,r:Random){
        val sand=col(p.sand);val dark=col(p.darkSand)
        gradient(0f,f-10f,0f,H,sand,dark);c.drawPath(Path().apply{moveTo(0f,f-12f);cubicTo(95f,f-38f,170f,f+5f,245f,f-4f);cubicTo(330f,f-10f,400f,f-34f,500f,f-7f);lineTo(500f,H);lineTo(0f,H);close()},paint);paint.shader=null
        for(i in 0..7){val y=f+7f+i*13f;stroke(c,Color.argb(if(id=="bg_lagoon")42 else 22,255,244,210),1.4f){moveTo(0f,y);cubicTo(140f,y-17f,270f,y+14f,500f,y-4f)}}
        repeat(260){val x=r.nextFloat()*W;val y=f+5+r.nextFloat()*(H-f-5);val rr=.5f+r.nextFloat()*2.5f
            oval(c,x,y,rr,rr*.42f,if(it%3==0)tint(dark,sand,.25f) else tint(sand,Color.WHITE,.20f))}
    }
    private fun reeds(c:Canvas,x:Float,y:Float,height:Float,n:Int,base:Int,r:Random){
        for(i in 0 until n){
            val tip=x+(r.nextFloat()-.5f)*height*.8f;val h=height*(.45f+r.nextFloat()*.55f);val w=3f+r.nextFloat()*7f
            val shade=tint(base,Color.WHITE,r.nextFloat()*.2f)
            gradient(x,y,tip,y-h,tint(base,Color.BLACK,.35f),shade,tint(shade,Color.WHITE,.25f))
            c.drawPath(Path().apply{moveTo(x+(i-n*.5f)*2f,y);cubicTo(x-25f,y-h*.35f,tip-12f,y-h*.7f,tip,y-h);cubicTo(tip+5f,y-h*.58f,x+w,y-h*.28f,x+w+(i-n*.5f)*2f,y);close()},paint);paint.shader=null
        }
    }
    private fun root(c:Canvas,x:Float,y:Float,k:Float,base:Int){
        c.save();c.translate(x,y);c.scale(k,abs(k))
        stroke(c,tint(base,Color.BLACK,.45f),27f){moveTo(-20f,-5f);cubicTo(58f,-13f,31f,-87f,111f,-129f);lineTo(162f,-150f)}
        stroke(c,base,18f){moveTo(-20f,-8f);cubicTo(57f,-16f,31f,-92f,111f,-129f);lineTo(162f,-150f)}
        stroke(c,tint(base,Color.WHITE,.15f),4f){moveTo(12f,-20f);cubicTo(55f,-26f,41f,-99f,126f,-137f)}
        stroke(c,tint(base,Color.BLACK,.12f),11f){moveTo(50f,-70f);quadTo(99f,-29f,138f,-49f);moveTo(89f,-112f);quadTo(67f,-165f,89f,-184f)}
        c.restore()
    }
    private fun fern(c:Canvas,x:Float,y:Float,height:Float,base:Int){
        for(a in -2..2){val bend=a*.28f
            stroke(c,tint(base,Color.BLACK,.3f),2.3f){moveTo(x,y);quadTo(x+height*bend*.4f,y-height*.45f,x+height*bend,y-height)}
            for(i in 1..6){val t=i/7f;val yy=y-height*t;val xx=x+height*bend*t*t;val len=height*.25f*(1f-t*.75f)
                for(sign in listOf(-1,1)){
                    val tip=xx+sign*len;val leaf=tint(base,Color.WHITE,.13f+t*.13f)
                    path(c,leaf){moveTo(xx,yy);quadTo(tip,yy-5f,tip,yy-len*.52f);quadTo(xx+sign*len*.65f,yy-len*.8f,xx,yy);close()}
                }}
        }
    }
    private fun coral(c:Canvas,x:Float,y:Float,height:Float,base:Int,r:Random){
        for(i in 0 until 8){
            val xx=x+(i-3.5f)*height*.16f;val yy=y-height*(.53f+r.nextFloat()*.47f)
            val dark=tint(base,Color.BLACK,.3f);val w=height*.075f
            stroke(c,dark,w+3f){moveTo(x,y);quadTo(xx-(xx-x)*.4f,y-height*.4f,xx,yy);moveTo(xx-(xx-x)*.2f,yy+height*.21f);lineTo(xx+height*.16f,yy-height*.08f)}
            stroke(c,base,w){moveTo(x,y);quadTo(xx-(xx-x)*.4f,y-height*.4f,xx,yy);moveTo(xx-(xx-x)*.2f,yy+height*.21f);lineTo(xx+height*.16f,yy-height*.08f)}
            stroke(c,tint(base,Color.WHITE,.3f),w*.22f){moveTo(x+1f,y-height*.12f);quadTo(xx-(xx-x)*.3f,y-height*.4f,xx,yy)}
            oval(c,xx,yy,w*.47f,w*.44f,tint(base,Color.WHITE,.22f))
        }
    }
    private fun fan(c:Canvas,x:Float,y:Float,size:Float,base:Int){
        path(c,tint(base,Color.BLACK,.15f)){moveTo(x,y);cubicTo(x-size,y-size*.3f,x-size*.95f,y-size,x,y-size);cubicTo(x+size*.95f,y-size,x+size,y-size*.3f,x,y);close()}
        for(i in -6..6){val a=i*PI/15-PI/2;val px=x+cos(a).toFloat()*size;val py=y+sin(a).toFloat()*size
            stroke(c,tint(base,Color.WHITE,.30f),1.2f){moveTo(x,y);quadTo((x+px)*.5f,y-size*.43f,px,py)}
        }
        for(i in 0..3){val r=size*(.30f+i*.18f);stroke(c,tint(base,Color.WHITE,.20f),1f){moveTo(x-r*.8f,y-r*.5f);quadTo(x,y-r*1.0f,x+r*.8f,y-r*.5f)}}
    }
    private fun shell(c:Canvas,x:Float,y:Float,s:Float,base:Int){
        path(c,base){moveTo(x-s,y);quadTo(x-s*.8f,y-s,x,y-s);quadTo(x+s*.8f,y-s,x+s,y);close()}
        for(i in -3..3)stroke(c,tint(base,Color.WHITE,.5f),1f){moveTo(x,y);lineTo(x+i*s/4,y-s*(1f-abs(i)*.12f))}
    }
    private fun cavern(c:Canvas,f:Float,p:Palette,abyss:Boolean,r:Random){
        val rock=col(p.rock)
        for(side in listOf(0,1)){
            c.save();if(side==1){c.translate(W,0f);c.scale(-1f,1f)}
            gradient(0f,0f,150f,f,tint(rock,Color.BLACK,.2f),rock,tint(rock,col(p.mid),.35f))
            c.drawPath(Path().apply{moveTo(0f,0f);lineTo(105f,0f);lineTo(173f,56f);lineTo(115f,144f);lineTo(142f,233f);lineTo(67f,335f);lineTo(101f,472f);lineTo(138f,f);lineTo(0f,f);close()},paint);paint.shader=null
            for(i in 0..7){val yy=60f+i*(f-65f)/8;stroke(c,tint(rock,Color.WHITE,.10f),1.6f){moveTo(0f,yy);lineTo(55f,yy+12f);lineTo(100f,yy-20f)}}
            c.restore()
        }
    }
    private fun crystals(c:Canvas,x:Float,y:Float,h:Float,base:Int,r:Random){
        for(i in 0..4){val xx=x+(i-2)*h*.22f;val yy=y-h*(.35f+r.nextFloat()*.62f);val w=h*.10f
            val crystal=Path().apply{moveTo(xx-w,y);lineTo(xx-w*.65f,yy+w*.6f);lineTo(xx,yy);lineTo(xx+w,yy+w);lineTo(xx+w,y);close()}
            gradient(xx-w,y,xx+w,yy,tint(base,Color.BLACK,.5f),base,tint(base,Color.WHITE,.65f));c.drawPath(crystal,paint);paint.shader=null
            path(c,tint(base,Color.WHITE,.42f)){moveTo(xx,yy);lineTo(xx+w,yy+w);lineTo(xx+w*.3f,y);close()}
        }
    }
    private fun temple(c:Canvas,f:Float,p:Palette,golden:Boolean,r:Random){
        val stone=if(golden)0xffB79F64.toInt() else 0xff8C9C95.toInt()
        for(x in listOf(70f,430f)){
            val top=f-325f
            gradient(x-34f,0f,x+34f,0f,tint(stone,Color.BLACK,.32f),tint(stone,Color.WHITE,.18f),stone,tint(stone,Color.BLACK,.4f))
            c.drawRect(x-28f,top,x+28f,f+8f,paint);paint.shader=null
            for(i in 0..4){val xx=x-20+i*10;stroke(c,tint(stone,Color.BLACK,.15f),2f){moveTo(xx,top+24f);lineTo(xx,f-15f)}}
            for(yy in listOf(top-16f,top+2f,f-27f,f-8f)){fill(stone);c.drawRect(x-39f,yy,x+39f,yy+12f,paint)}
            for(i in 0..4)stroke(c,tint(stone,Color.BLACK,.21f),1.3f){moveTo(x-28f,top+65f+i*47f);lineTo(x+28f,top+65f+i*47f)}
        }
        stroke(c,tint(stone,Color.BLACK,.33f),33f){moveTo(70f,f-320f);cubicTo(95f,f-482f,405f,f-482f,430f,f-320f)}
        stroke(c,stone,25f){moveTo(70f,f-320f);cubicTo(95f,f-482f,405f,f-482f,430f,f-320f)}
        stroke(c,tint(stone,Color.WHITE,.25f),2.5f){moveTo(74f,f-329f);cubicTo(104f,f-470f,400f,f-470f,426f,f-329f)}
        if(golden){for(i in 0..5){val xx=96f+i*62f;oval(c,xx,f-398f-14f*sin(i*.6f),3f,3f,0xffF3D894.toInt())}}
    }
    private fun glowPlants(c:Canvas,x:Float,y:Float,h:Float,base:Int,r:Random){
        repeat(7){i->val tip=x+(i-3)*h*.16f;val yy=y-h*(.46f+r.nextFloat()*.53f)
            stroke(c,tint(base,Color.BLACK,.42f),4f){moveTo(x,y);cubicTo(x-18f,y-h*.3f,tip+10f,yy+30f,tip,yy)}
            for(j in 0..3){val t=.4f+j*.17f;val xx=x+(tip-x)*t;val cy=y+(yy-y)*t
                fill(Color.WHITE);paint.shader=RadialGradient(xx,cy,13f,intArrayOf(Color.argb(115,Color.red(base),Color.green(base),Color.blue(base)),0x00000000),null,Shader.TileMode.CLAMP);c.drawCircle(xx,cy,13f,paint);paint.shader=null
                oval(c,xx,cy,3.6f,2.6f,tint(base,Color.WHITE,.35f))
            }
        }
    }
}
