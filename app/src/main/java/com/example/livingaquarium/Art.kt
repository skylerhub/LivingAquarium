package com.example.livingaquarium

import android.graphics.*
import kotlin.math.*
import kotlin.random.Random

/** Original procedural illustrations. The same artwork is used in-game and in the catalog. */
class Art {
    private val p=Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
    private fun fill(c:Int){p.shader=null;p.color=c;p.style=Paint.Style.FILL}
    private fun gradient(x1:Float,y1:Float,x2:Float,y2:Float,colors:IntArray){fill(colors[0]);p.shader=LinearGradient(x1,y1,x2,y2,colors,null,Shader.TileMode.CLAMP)}
    private fun mix(a:Int,b:Int,t:Float):Int=Color.rgb((Color.red(a)*(1-t)+Color.red(b)*t).toInt(),(Color.green(a)*(1-t)+Color.green(b)*t).toInt(),(Color.blue(a)*(1-t)+Color.blue(b)*t).toInt())
    private fun path(c:Canvas,col:Int,block:Path.()->Unit){fill(col);c.drawPath(Path().apply(block),p)}
    private fun stroke(c:Canvas,col:Int,width:Float,block:Path.()->Unit){fill(col);p.style=Paint.Style.STROKE;p.strokeWidth=width;p.strokeCap=Paint.Cap.ROUND;p.strokeJoin=Paint.Join.ROUND;c.drawPath(Path().apply(block),p);p.style=Paint.Style.FILL}
    private fun oval(c:Canvas,l:Float,t:Float,r:Float,b:Float,col:Int){fill(col);c.drawOval(l,t,r,b,p)}
    private fun eye(c:Canvas,x:Float,y:Float,r:Float){oval(c,x-r,y-r,x+r,y+r,0xffe2dca8.toInt());oval(c,x-r*.72f,y-r*.72f,x+r*.72f,y+r*.72f,0xff142c3b.toInt());oval(c,x-r*.30f,y-r*.50f,x+r*.10f,y-r*.1f,0xfff5ffff.toInt())}
    fun fish(c:Canvas,kind:Int,x:Float,y:Float,size:Float,phase:Float,face:Float=1f,tilt:Float=0f,rarity:Rarity=Rarity.COMMON) {
        val s=Catalog.fish[kind];val base=when(rarity){
            Rarity.COMMON->s.color
            Rarity.UNCOMMON->mix(s.color,0xff66e5bf.toInt(),.35f)
            Rarity.RARE->mix(s.color,0xff67b3ff.toInt(),.66f)
            Rarity.EPIC->mix(s.color,0xffdd81f7.toInt(),.70f)
            Rarity.LEGENDARY->mix(s.color,0xffffd062.toInt(),.85f)
        };val dark=mix(base,0xff071e34.toInt(),.60f);val light=mix(base,Color.WHITE,.50f)
        c.save();c.translate(x,y);c.rotate(tilt);c.scale(size/100f*face,size/100f)
        when(kind){
            7->{ // shrimp segment shell and wriggling swimmerets
                val w=sin(phase)*4f
                for(i in 0..5){val cx=32f-i*12f;val cy=i*i*.5f-9f;gradient(cx,cy-11,cx,cy+11,intArrayOf(light,base,dark));c.drawOval(cx-10,cy-10,cx+10,cy+10,p);p.shader=null
                    stroke(c,0xffdcaab1.toInt(),1.4f){moveTo(cx,cy+6);quadTo(cx-2,cy+17+w,cx-10,cy+17)}}
                path(c,base){moveTo(-26f,2f);quadTo(-52f,4+w,-54f,-13f);lineTo(-27f,-5f);close()}
                stroke(c,light,1.2f){moveTo(40f,-10f);quadTo(65f,-38f,85f,-20f);moveTo(40f,-8f);quadTo(71f,-18f,88f,-3f)}
                eye(c,39f,-12f,4f)
            }
            8->{ // seahorse
                val bob=sin(phase)*4f
                stroke(c,dark,14f){moveTo(0f,5f);cubicTo(15f,26f,20f,54f,-5f,55f);cubicTo(-29f,54f,-25f,30f,-8f,37f)}
                stroke(c,base,10f){moveTo(0f,5f);cubicTo(15f,26f,20f,54f,-5f,55f);cubicTo(-29f,54f,-25f,30f,-8f,37f)}
                gradient(-15f,-40f,18f,24f,intArrayOf(light,base,dark))
                c.drawPath(Path().apply{moveTo(-12f,14f);cubicTo(-27f,-5f,-24f,-28f,-12f,-43f);quadTo(5f,-55f,13f,-33f);lineTo(38f,-24f);lineTo(33f,-14f);lineTo(11f,-20f);quadTo(23f,-3f,7f,19f);close()},p)
                p.shader=null
                path(c,0x99fff2b0.toInt()){moveTo(-15f,-10f);quadTo(-35f,-16+bob,-38f,8+bob);quadTo(-25f,17f,-13f,8f);close()}
                for(i in 0..4)stroke(c,dark,1.2f){moveTo(-14f,-14+i*6f);quadTo(-2f,-9+i*6f,9f,-14+i*6f)}
                eye(c,10f,-32f,5f)
            }
            12->{ // starfish
                val star=Path();for(i in 0..9){val a=i*PI/5-PI/2;val r=if(i%2==0)43f else 17f;val px=cos(a).toFloat()*r;val py=sin(a).toFloat()*r;if(i==0)star.moveTo(px,py)else star.lineTo(px,py)};star.close()
                gradient(0f,-42f,0f,45f,intArrayOf(light,base,dark));c.drawPath(star,p);p.shader=null
                for(i in 0..4){val a=i*2*PI/5-PI/2;for(j in 1..5){val r=j*6f;oval(c,cos(a).toFloat()*r-2,sin(a).toFloat()*r-2,cos(a).toFloat()*r+2,sin(a).toFloat()*r+2,light)}}
            }
            13->{ // moon jelly
                val bell=sin(phase*.7f)*4f
                for(i in 0..6){val xx=(i-3)*10f;stroke(c,0x99d0ccff.toInt(),2.1f){moveTo(xx,8f);cubicTo(xx+sin(phase+i)*12,24f,xx-10,35f,xx+sin(phase+i)*10,59f)}}
                gradient(0f,-45f,0f,15f,intArrayOf(0xffe9e6ff.toInt(),0xff9baaf6.toInt(),0x887270bf.toInt()));c.drawPath(Path().apply{moveTo(-43f,6f);cubicTo(-46f,-43-bell,46f,-43-bell,43f,6f);quadTo(0f,23f,-43f,6f);close()},p)
                p.shader=null;stroke(c,0xbbf7eeff.toInt(),2f){moveTo(-43f,6f);quadTo(0f,22f,43f,6f)}
                for(i in 0..3)oval(c,-24+i*13f,-9f,-15+i*13f,-2f,0xaaf6e9ff.toInt())
            }
            else->{
                val tall=kind==3||kind==4||kind==9||kind==6
                val h=when(kind){3->29f;4,9->34f;6->27f;0->14f;11->17f;else->21f}
                val longFin=kind==1||kind==2||kind==10
                val tail=(when(kind){1,2->-72f;10->-66f;else->-59f})*(1f+rarity.ordinal*.055f)
                val wag=sin(phase)*7f;val bend=sin(phase-.8f)*4f;val finStretch=1f+rarity.ordinal*.075f
                val finColor=if(kind==6)0xfff6d743.toInt() else if(kind==11)0xffc7eaf3.toInt() else base
                gradient(-25f,0f,tail,0f,intArrayOf(dark,finColor,light))
                c.drawPath(Path().apply{moveTo(-32f,bend);cubicTo(-44f,-3+wag*.3f,tail+5,-h*.9f+wag,tail,-h*(if(longFin)1.35f else .85f)*finStretch+wag);quadTo(tail-7f,wag-h*.32f,tail+4f,wag);quadTo(tail-7f,wag+h*.32f,tail,h*(if(longFin)1.35f else .85f)*finStretch+wag);cubicTo(tail+5,h*.9f+wag,-45f,4+wag*.3f,-32f,bend);close()},p)
                p.shader=null
                for(i in 0..5){val a=(i-2.5f)/2.5f;stroke(c,mix(finColor,Color.WHITE,.45f),.7f){moveTo(-35f,bend);quadTo(-50f,wag+a*h*.5f,tail,wag+a*h*(if(longFin)1.15f else .7f))}}
                val top=when(kind){3->-53f;10->-50f;2->-40f;else->-h-12f}
                path(c,finColor){moveTo(-28f,-h*.55f);quadTo(-19f,top+wag*.2f,-9f,top);quadTo(9f,-h*1.2f,26f,-h*.65f);close()}
                path(c,mix(finColor,dark,.3f)){moveTo(-30f,h*.45f);quadTo(-17f,h*(if(kind==3||kind==2)2f else 1.3f),-4f,h*1.25f);quadTo(10f,h*.95f,20f,h*.55f);close()}
                if(kind==3||kind==10){for(i in 0..5){val xx=-23+i*6f;stroke(c,light,1f){moveTo(xx,-h*.6f);lineTo(xx-8,top+i*2.0f)}}}
                val body=Path().apply{moveTo(-37f,bend);cubicTo(-31f,-h*.65f,-15f,-h,5f,-h);cubicTo(30f,-h,43f,-h*.65f,47f,-1f);cubicTo(43f,h*.69f,23f,h,5f,h);cubicTo(-16f,h,-30f,h*.5f,-37f,bend);close()}
                gradient(0f,-h,0f,h,intArrayOf(dark,base,light,base,dark));c.drawPath(body,p);p.shader=null
                c.save();c.clipPath(body)
                when(kind){
                    0->{path(c,0xffe34e66.toInt()){moveTo(-39f,1f);lineTo(21f,4f);lineTo(10f,13f);lineTo(-38f,12f);close()};stroke(c,0xffa7ffff.toInt(),3f){moveTo(-34f,-4f);quadTo(5f,-12f,39f,-5f)}}
                    3,5,10->{val stripes=if(kind==10)5 else 3;for(i in 0 until stripes){val xx=-30f+i*(if(kind==10)15 else 26);path(c,if(kind==5||kind==10)0xfff6e8c9.toInt() else 0xff344958.toInt()){moveTo(xx-4,-h-5);quadTo(xx+5,0f,xx-5,h+5);lineTo(xx+5,h+5);quadTo(xx+14,0f,xx+6,-h-5);close()}}}
                    6->{path(c,0xff0a2757.toInt()){moveTo(-30f,-h);quadTo(45f,-h,33f,-4f);quadTo(-10f,-13f,-14f,14f);lineTo(-36f,12f);close()}}
                    4,9->{for(i in 0..5){val yy=-h+6+i*h/3;stroke(c,if(kind==9)0xff8cbdc8.toInt() else 0xfffbd999.toInt(),1.8f){moveTo(-35f,yy);cubicTo(-12f,yy+11,0f,yy-10,43f,yy+1)}}}
                    11->{path(c,0xffe3f2ef.toInt()){moveTo(-45f,-h);quadTo(-5f,-6f,1f,h);lineTo(15f,h);quadTo(5f,-22f,47f,-h);close()}}
                }
                // A fine scale pattern, subdued enough to retain the identifying markings.
                for(row in 0..3)for(i in 0..7){val sx=-31f+i*9f+(row%2)*4f;val sy=-h*.7f+row*h*.43f;stroke(c,0x267effff,0.65f){moveTo(sx,sy-2f);quadTo(sx+5f,sy,sx,sy+2f)}}
                if(rarity.ordinal>=2){for(j in 0..5){val xx=-24+j*10f;val yy=sin(j*.8f)*h*.35f;oval(c,xx-1.5f,yy-1.5f,xx+1.5f,yy+1.5f,rarity.tint)}}
                stroke(c,0x99ffffff.toInt(),1.4f){moveTo(-25f,-h*.55f);quadTo(4f,-h*.94f,29f,-h*.5f)}
                c.restore()
                // Pectoral fin pulses separately from the tail.
                path(c,mix(base,light,.35f)){moveTo(17f,2f);quadTo(-8f,8+wag*.5f,-6f,17+wag*.4f);quadTo(9f,14f,17f,2f);close()}
                stroke(c,mix(dark,base,.3f),1.1f){moveTo(25f,-h*.45f);quadTo(20f,0f,25f,h*.55f);moveTo(42f,3f);lineTo(47f,2f)}
                eye(c,34f,-h*.26f,if(tall)4.7f else 4f)
            }
        }
        if(rarity.ordinal>=3){
            for(i in 0..2){val xx=-45f-i*8f;val yy=sin(phase*.7f+i)*13f;oval(c,xx-1.6f,yy-1.6f,xx+1.6f,yy+1.6f,rarity.tint)}
        }
        c.restore()
    }
    fun decor(c:Canvas,id:String,x:Float,y:Float,size:Float,t:Float=0f){
        c.save();c.translate(x,y);c.scale(size/100f,size/100f)
        when(id){
            "plant"->{for(i in 0..8){val a=(i-4)*.31f;val tipX=sin(a)*45+sin(t+i)*2;val tipY=-cos(a)*66;stroke(c,0xff337f54.toInt(),3f){moveTo(0f,36f);quadTo(tipX*.2f,0f,tipX,tipY+22)}
                gradient(0f,30f,tipX,tipY+22,intArrayOf(0xff164a40.toInt(),0xff68b478.toInt(),0xffa7d68c.toInt()));c.drawPath(Path().apply{moveTo(tipX*.25f,13f);quadTo(tipX-22,tipY+32,tipX,tipY+13);quadTo(tipX+20,tipY+35,tipX*.25f,13f);close()},p);p.shader=null}}
            "wood"->{stroke(c,0xff342c28.toInt(),22f){moveTo(-43f,31f);cubicTo(-7f,20f,-22f,-8f,8f,-35f);lineTo(43f,-49f)};stroke(c,0xffa07952.toInt(),13f){moveTo(-43f,28f);cubicTo(-7f,17f,-22f,-11f,8f,-35f);lineTo(43f,-49f);moveTo(-10f,4f);quadTo(21f,17f,42f,6f)};for(i in 0..5)oval(c,10f+i*6-12,-49f-i%2*3,10f+i*6+13,-35f,0xff4c9767.toInt())}
            "cave"->{for(i in 0..5){val xx=-40f+i*16;val yy=if(i%2==0)8f else -9f;gradient(xx,yy-23,xx,yy+23,intArrayOf(0xffb8c7bc.toInt(),0xff6c8b91.toInt(),0xff344956.toInt()));c.drawRoundRect(xx-20,yy-25,xx+20,yy+25,9f,9f,p)};oval(c,-23f,2f,23f,38f,0xff0a2530.toInt())}
            "coral"->{for(i in 0..6){val xx=(i-3)*12f;val yy=-33f-(i%3)*10;stroke(c,0xffb75c79.toInt(),8f){moveTo(0f,37f);quadTo(xx*.3f,-1f,xx,yy);moveTo(xx*.5f,0f);lineTo(xx+12,yy+10)};stroke(c,0xffff967e.toInt(),3f){moveTo(0f,35f);quadTo(xx*.3f,-1f,xx,yy)}}}
            "ruins"->{for(xx in listOf(-32f,32f)){gradient(xx-11,-35f,xx+10,35f,intArrayOf(0xffc4bd9a.toInt(),0xff738e87.toInt(),0xff465d5d.toInt()));c.drawRect(xx-11,-26f,xx+11,36f,p)};stroke(c,0xff8a9e8c.toInt(),17f){moveTo(-32f,-20f);quadTo(-34f,-62f,0f,-62f);quadTo(34f,-62f,32f,-20f)};for(i in 0..4)stroke(c,0xff506e68.toInt(),1.5f){moveTo(-43f,-22+i*13f);lineTo(-21f,-22+i*13f);moveTo(21f,-22+i*13f);lineTo(43f,-22+i*13f)}}
            "chest"->{gradient(0f,-24f,0f,35f,intArrayOf(0xffb78a57.toInt(),0xff795332.toInt(),0xff4c3225.toInt()));c.drawRoundRect(-42f,-27f,42f,35f,8f,8f,p);for(xx in listOf(-31f,25f)){fill(0xffd7b35c.toInt());c.drawRect(xx,-27f,xx+7,35f,p)};fill(0xffe8cc70.toInt());c.drawRoundRect(-9f,-4f,9f,14f,3f,3f,p);oval(c,-2f,0f,2f,7f,0xff28353a.toInt())}
            "food","premium"->{val col=if(id=="premium")0xffe6b66a.toInt() else 0xff70babc.toInt();gradient(-27f,-20f,28f,27f,intArrayOf(col,0xff225264.toInt()));c.drawRoundRect(-29f,-32f,29f,38f,8f,8f,p);fill(0xffd2e4dd.toInt());c.drawRoundRect(-32f,-43f,32f,-29f,5f,5f,p);oval(c,-16f,-12f,16f,20f,0xfff6dc98.toInt());for(i in 0..5)oval(c,-10f+i%3*8,-5f+i/3*9,-5f+i%3*8,0f+i/3*9,0xff997048.toInt())}
            else->{gradient(-26f,-32f,27f,34f,intArrayOf(0xff7cabb6.toInt(),0xff203d53.toInt()));c.drawRoundRect(-32f,-35f,32f,35f,10f,10f,p);oval(c,-18f,-18f,18f,18f,0xff102e43.toInt());oval(c,-12f,-12f,12f,12f,if(id=="lamp")0xffc8baff.toInt() else 0xff76dcbd.toInt());for(i in 0..3)stroke(c,0xff96b2bd.toInt(),2.2f){moveTo(-18f,23+i*2f);lineTo(18f,23+i*2f)}}
        };c.restore()
    }
    fun thumbnail(c:Canvas,id:String,w:Float,h:Float,rarity:Rarity=Rarity.COMMON){gradient(0f,0f,w,h,intArrayOf(0xff184b5f.toInt(),0xff09283b.toInt()));c.drawRect(0f,0f,w,h,p);val k=id.toIntOrNull();if(k!=null&&k in Catalog.fish.indices)fish(c,k,w*.52f,h*.52f,min(w*.70f,h*.80f),.7f,rarity=rarity)else decor(c,id,w*.5f,h*.55f,min(w*.70f,h*.77f))}
    fun sceneBitmap(w:Int,h:Int,night:Boolean,wallpaper:Boolean,id:String):Bitmap {
        return if(id==Catalog.DEFAULT_BACKGROUND)background(w,h,night,wallpaper) else SceneArt().render(w,h,id,night,wallpaper)
    }
    fun scenePreview(w:Int,h:Int,id:String):Bitmap{
        val b=sceneBitmap(w,h,false,false,id)
        if(id==Catalog.DEFAULT_BACKGROUND){
            val c=Canvas(b);val wf=w.toFloat();val hf=h.toFloat()
            decor(c,"plant",wf*.045f,hf*.84f,wf*.26f);decor(c,"wood",wf*.19f,hf*.89f,wf*.25f)
            decor(c,"plant",wf*.35f,hf*.89f,wf*.17f);decor(c,"cave",wf*.70f,hf*.91f,wf*.18f);decor(c,"plant",wf*.93f,hf*.83f,wf*.29f)
        }
        return b
    }
    fun background(w:Int,h:Int,night:Boolean,wallpaper:Boolean=false):Bitmap {
        val b=Bitmap.createBitmap(w.coerceAtLeast(1),h.coerceAtLeast(1),Bitmap.Config.ARGB_8888);val c=Canvas(b);val wf=w.toFloat();val hf=h.toFloat()
        gradient(0f,0f,wf*.18f,hf,if(night)intArrayOf(0xff425c91.toInt(),0xff172d56.toInt(),0xff071a32.toInt())else intArrayOf(0xff49aeb5.toInt(),0xff1c7086.toInt(),0xff0b3850.toInt(),0xff082b3d.toInt()));c.drawRect(0f,0f,wf,hf,p)
        val r=Random(22);val shift=if(wallpaper).12f else 0f
        for(i in 0..6){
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
