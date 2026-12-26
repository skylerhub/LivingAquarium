package com.example.livingaquarium

import android.graphics.*
import android.util.LruCache
import kotlin.math.*
import kotlin.random.Random

/**
 * Original hand-built, layered aquarium sprites. Each species/rarity is painted once
 * into a bounded shared bitmap cache. A small deforming mesh animates the tail and
 * body continuously, without recreating the detailed scales and fins every frame.
 */
class DetailedArt {
    companion object {
        private const val EDGE=90f
        private const val PIXELS=256
        private const val COLS=14
        private const val ROWS=8
        private val sprites=object:LruCache<String,Bitmap>(24*1024*1024){
            override fun sizeOf(key:String,value:Bitmap)=value.byteCount
        }
    }
    private val p=Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
    private val vertices=FloatArray((COLS+1)*(ROWS+1)*2)
    private fun col(hex:Long)=hex.toInt()
    private fun blend(a:Int,b:Int,t:Float)=Color.rgb((Color.red(a)*(1f-t)+Color.red(b)*t).toInt(),(Color.green(a)*(1f-t)+Color.green(b)*t).toInt(),(Color.blue(a)*(1f-t)+Color.blue(b)*t).toInt())
    private fun alpha(a:Int,n:Int)=Color.argb(n,Color.red(a),Color.green(a),Color.blue(a))
    private fun use(a:Int){p.shader=null;p.color=a;p.style=Paint.Style.FILL;p.alpha=Color.alpha(a)}
    private fun shape(block:Path.()->Unit)=Path().apply(block)
    private fun draw(c:Canvas,a:Int,block:Path.()->Unit){use(a);c.drawPath(shape(block),p)}
    private fun fill(c:Canvas,z:Path,a:Int){use(a);c.drawPath(z,p)}
    private fun shade(c:Canvas,z:Path,x:Float,y:Float,xx:Float,yy:Float,vararg colors:Int){
        use(Color.WHITE);p.shader=LinearGradient(x,y,xx,yy,colors,null,Shader.TileMode.CLAMP);c.drawPath(z,p);p.shader=null
    }
    private fun line(c:Canvas,a:Int,w:Float,block:Path.()->Unit){
        use(a);p.style=Paint.Style.STROKE;p.strokeWidth=w;p.strokeCap=Paint.Cap.ROUND;p.strokeJoin=Paint.Join.ROUND;c.drawPath(shape(block),p);p.style=Paint.Style.FILL
    }
    private fun oval(c:Canvas,l:Float,t:Float,r:Float,b:Float,a:Int){use(a);c.drawOval(l,t,r,b,p)}
    private fun ovalShade(c:Canvas,l:Float,t:Float,r:Float,b:Float,vararg colors:Int){use(Color.WHITE);p.shader=LinearGradient(l,t,r,b,colors,null,Shader.TileMode.CLAMP);c.drawOval(l,t,r,b,p);p.shader=null}
    private fun circle(c:Canvas,x:Float,y:Float,r:Float,a:Int){use(a);c.drawCircle(x,y,r,p)}
    private fun round(c:Canvas,l:Float,t:Float,r:Float,b:Float,rad:Float,vararg colors:Int){
        use(Color.WHITE);p.shader=LinearGradient(l,t,r,b,colors,null,Shader.TileMode.CLAMP);c.drawRoundRect(l,t,r,b,rad,rad,p);p.shader=null
    }
    private fun cache(key:String,render:(Canvas)->Unit):Bitmap{
        sprites.get(key)?.let{return it}
        val b=Bitmap.createBitmap(PIXELS,PIXELS,Bitmap.Config.ARGB_8888)
        val c=Canvas(b);c.translate(PIXELS*.5f,PIXELS*.5f);c.scale(PIXELS/(EDGE*2f),PIXELS/(EDGE*2f))
        render(c);sprites.put(key,b);return b
    }
    fun fish(c:Canvas,k:Int,x:Float,y:Float,size:Float,phase:Float,face:Float,tilt:Float,rarity:Rarity,effects:Boolean=true){
        val b=cache("fish:$k:${rarity.ordinal}"){paintFish(it,k,rarity)}
        c.save();c.translate(x,y);c.rotate(tilt);c.scale(size/100f*face,size/100f)
        var n=0
        for(row in 0..ROWS)for(col in 0..COLS){
            val xx=-EDGE+col*2f*EDGE/COLS;val yy=-EDGE+row*2f*EDGE/ROWS
            val tail=((-xx+18f)/98f).coerceIn(0f,1f)
            val wave=sin(phase-xx*.042f)
            var vx=xx;var vy=yy
            when(k){
                13->{val pulse=sin(phase*.55f);vx=xx*(1f+.075f*pulse);vy=yy+sin(phase+yy*.06f)*4f*(yy/60f).coerceIn(0f,1f)-pulse*2}
                12->{vx=xx*(1f+.016f*sin(phase));vy=yy*(1f+.022f*cos(phase))}
                8->{vx=xx+sin(phase*.8f+yy*.05f)*4f*(yy/60f).coerceIn(0f,1f);vy=yy}
                7->{vx=xx;vy=yy+wave*3.2f*tail}
                else->{
                    vx=xx+cos(phase-xx*.045f)*tail*tail*3.8f
                    vy=yy+wave*tail*tail*(if(k==2||k==1)12f else 8f)*(1f+rarity.ordinal*.10f)+sin(phase*.65f)*2f
                    val finFlex=(abs(yy)-15f).coerceAtLeast(0f)/75f
                    vx+=sin(phase*1.75f+yy*.08f)*finFlex*(2f+rarity.ordinal*.7f)
                }
            }
            vertices[n++]=vx;vertices[n++]=vy
        }
        use(Color.WHITE);c.drawBitmapMesh(b,COLS,ROWS,vertices,0,null,0,p)
        if(effects&&rarity.ordinal>=1){
            val mark=rarity.tint;val n=if(rarity==Rarity.LEGENDARY)5 else if(rarity==Rarity.EPIC)3 else 1
            for(i in 0 until n){
                val xx=if(rarity==Rarity.UNCOMMON)sin(phase*.55f)*19f else -37f-i*7f+sin(phase*.33f+i)*5f;val yy=if(rarity==Rarity.UNCOMMON)-5f else sin(phase*.63f+i*2f)*(12f+i*1.8f)
                val a=(110+80f*sin(phase*.7f+i)).toInt().coerceIn(0,255)
                val r=if(rarity==Rarity.LEGENDARY)2f else 1.4f
                circle(c,xx,yy,r,alpha(mark,a))
                if(rarity==Rarity.LEGENDARY){line(c,alpha(mark,a),.65f){moveTo(xx-r*2,yy);lineTo(xx+r*2,yy);moveTo(xx,yy-r*2);lineTo(xx,yy+r*2)}}
            }
        }
        c.restore()
    }
    fun objectArt(c:Canvas,id:String,x:Float,y:Float,size:Float,t:Float){
        val b=cache("item:$id"){paintObject(it,id)}
        c.save();c.translate(x,y);c.scale(size/100f,size/100f)
        use(Color.WHITE)
        if(id=="plant"||id=="coral"){
            var n=0
            for(row in 0..ROWS)for(col in 0..COLS){
                val xx=-EDGE+col*2f*EDGE/COLS;val yy=-EDGE+row*2f*EDGE/ROWS
                val bend=((36f-yy)/98f).coerceIn(0f,1f)
                vertices[n++]=xx+sin(t*.9f+xx*.03f+yy*.03f)*bend*bend*3.4f;vertices[n++]=yy
            }
            c.drawBitmapMesh(b,COLS,ROWS,vertices,0,null,0,p)
        }else c.drawBitmap(b,null,RectF(-EDGE,-EDGE,EDGE,EDGE),p)
        c.restore()
    }
    private fun eye(c:Canvas,x:Float,y:Float,r:Float){
        ovalShade(c,x-r*1.25f,y-r*1.25f,x+r*1.25f,y+r*1.25f,col(0xff132e34),col(0xff849f8b),col(0xff10242b))
        ovalShade(c,x-r,y-r,x+r,y+r,col(0xffeaf0bb),col(0xffbc8b43),col(0xff725035))
        circle(c,x+.3f,y,r*.68f,col(0xff081522));circle(c,x-r*.26f,y-r*.36f,r*.24f,Color.WHITE);circle(c,x+r*.33f,y+r*.35f,r*.10f,col(0xff9ce9ec))
    }
    private fun paintFish(c:Canvas,k:Int,rarity:Rarity){
        val s=Catalog.fish[k]
        // A large-area palette change rather than the previous barely visible tint.
        val base=when(rarity){
            Rarity.COMMON->s.color
            Rarity.UNCOMMON->blend(col(0xff168e57),s.color,.12f)
            Rarity.RARE->blend(col(0xff2457d8),s.color,.10f)
            Rarity.EPIC->blend(col(0xff8b35c7),s.color,.12f)
            Rarity.LEGENDARY->blend(col(0xffbc7b18),s.color,.09f)
        }
        val mark=when(rarity){
            Rarity.COMMON->col(0xff93faff)
            Rarity.UNCOMMON->col(0xffd7ff76)
            Rarity.RARE->col(0xffdff6ff)
            Rarity.EPIC->col(0xffffa9fc)
            Rarity.LEGENDARY->col(0xfffff0b0)
        }
        val accent=when(rarity){
            Rarity.COMMON->col(0xffba344e)
            Rarity.UNCOMMON->col(0xffb5ce35)
            Rarity.RARE->col(0xff8297ff)
            Rarity.EPIC->col(0xffec54c5)
            Rarity.LEGENDARY->col(0xffffc13c)
        }
        val dark=blend(base,col(0xff102f43),.72f)
        val deep=blend(base,col(0xff142435),.48f)
        val bright=blend(base,Color.WHITE,.59f)
        if(k in listOf(7,8,12,13)){paintCreature(c,k,base,dark,bright,rarity);return}
        val h=when(k){0->12f;1->17f;2->18f;3->30f;4,9->33f;5->24f;6->28f;10->25f;11->18f;else->21f}
        val nose=when(k){0->44f;1->32f;2->38f;3->37f;4,9->40f;5->46f;6->44f;10->43f;11->53f;else->43f}
        val back=when(k){4,9->-26f;3->-28f;1->-27f;11->-45f;else->-35f}
        val tail=when(k){1->-75f;2->-77f;3,4,9->-52f;11->-77f;else->-63f}
        val tH=when(k){1->31f;2->43f;3->16f;4,9->17f;5->24f;6->23f;10->24f;11->27f;else->15f}
        val fin=if(rarity!=Rarity.COMMON)blend(base,mark,.33f) else when(k){0->blend(base,col(0xffa4eeed),.5f);5->col(0xfff39b48);6->col(0xfff4d557);11->col(0xffa5d9f2);else->base}
        val finDark=blend(fin,col(0xff203d54),.55f)
        val finLight=blend(fin,Color.WHITE,.53f)
        val tailHeight=tH*(1f+rarity.ordinal*.085f)
        // Distinct forked, rounded and flowing caudal fins, all painted with translucent rays.
        val tailPath=shape{
            moveTo(back+4f,0f);cubicTo(back-10,-7f,tail+7f,-tailHeight,tail,-tailHeight)
            if(k==0||k==6||k==11){quadTo(tail+8f,-tailHeight*.45f,tail+19f-rarity.ordinal*2f,0f);quadTo(tail+8f,tailHeight*.45f,tail,tailHeight)}
            else if(k==1||k==2){cubicTo(tail-11f,-tailHeight*.7f,tail-12f,tailHeight*.45f,tail,tailHeight)}
            else{quadTo(tail-7f,0f,tail,tailHeight)}
            cubicTo(tail+12f,tailHeight*.86f,back-9f,6f,back+4f,0f);close()
        }
        shade(c,tailPath,back,0f,tail,0f,finDark,alpha(fin,235),alpha(finLight,205))
        c.save();c.clipPath(tailPath)
        for(i in 0..16){val yy=(i-8)*tailHeight/8f;line(c,alpha(if(i%3==0)finLight else finDark,if(i%3==0)165 else 82),if(i%3==0).85f else .55f){moveTo(back,0f);quadTo((back+tail)*.5f,yy*.43f,tail-5f,yy)}}
        if(rarity.ordinal>=2){
            line(c,alpha(mark,220),2.0f){moveTo(tail+8f,-tailHeight);quadTo(tail-4f,0f,tail+8f,tailHeight)}
            for(i in 0..4){val yy=(i-2)*tailHeight*.34f;circle(c,tail+8f,yy,2.0f,alpha(mark,215))}
        }
        if(k==1||k==2){for(i in 0..9){val yy=(i-4.5f)*tailHeight*.19f;oval(c,tail+6f,yy-2.1f,tail+10.8f,yy+2.1f,alpha(dark,125))}}
        c.restore()
        // Dorsal and ventral fins have species-specific profiles.
        val top=(when(k){3->-67f;2->-42f;10->-63f;4,9->-44f;6->-40f;11->-29f;else->-h-10})-rarity.ordinal*1.6f
        val dorsal=shape{
            moveTo(back+2,-h*.32f)
            if(k==3){cubicTo(-25f,-h,-10f,top,-5f,top);quadTo(6f,top*.70f,15f,-h*.79f)}
            else if(k==10){for(i in 0..7){val xx=back+2f+i*7f;lineTo(xx-4f,top+abs(i-3)*5f);lineTo(xx+1f,-h*.67f)}}
            else{cubicTo(back+6f,top+12f,-17f,top,5f,top);quadTo(23f,-h*1.17f,nose-15f,-h*.65f)}
            lineTo(back+2,-h*.32f);close()
        }
        shade(c,dorsal,0f,top,0f,-h*.25f,alpha(finLight,220),fin,finDark)
        c.save();c.clipPath(dorsal)
        for(i in 0..16){val xx=back+i*(nose-back)/16f;line(c,alpha(finLight,128),.72f){moveTo(xx,-h*.55f);lineTo(xx-11f,top-2f)}}
        c.restore()
        val bottom=(when(k){3->64f;2->45f;4,9->42f;10->38f;else->h+12f})+rarity.ordinal*1.5f
        val anal=shape{
            moveTo(back+2,h*.33f);cubicTo(back-2f,bottom*.8f,-7f,bottom,-2f,bottom);quadTo(12f,bottom*.63f,20f,h*.55f);close()
        }
        shade(c,anal,0f,h*.35f,0f,bottom,finDark,alpha(fin,240),alpha(finLight,195))
        c.save();c.clipPath(anal);for(i in 0..11){val xx=back+i*5f;line(c,alpha(finLight,140),.75f){moveTo(xx,h*.45f);lineTo(xx-5f,bottom)}};c.restore()
        if(k==3||k==2){line(c,alpha(finLight,220),1.6f){moveTo(16f,h*.56f);quadTo(5f,h+17f,-2f,bottom+9f);moveTo(12f,h*.6f);quadTo(17f,h+13f,10f,bottom+5f)}}
        if(k==10){ // Broad radial pectoral fans behind body.
            for(i in 0..10){val a=(-1.13f+i*.23f);val ex=-13+sin(a)*55f;val ey=10+cos(a)*47f
                line(c,if(rarity==Rarity.COMMON)col(0xfff5d4b0) else mark,4.4f){moveTo(13f,4f);quadTo(ex*.45f,ey*.65f,ex,ey)}
                line(c,alpha(dark,215),1.8f){moveTo(13f,4f);quadTo(ex*.45f,ey*.65f,ex,ey)}
            }
        }
        val body=shape{
            moveTo(back,0f)
            cubicTo(back+6,-h*.67f,-17f,-h,2f,-h)
            cubicTo(nose*.62f,-h,nose-5f,-h*.70f,nose,-2f)
            quadTo(nose+2f,2f,nose-1f,5f)
            cubicTo(nose-11f,h*.82f,7f,h,0f,h)
            cubicTo(-18f,h,back+5,h*.47f,back,0f);close()
        }
        shade(c,body,0f,-h,0f,h,dark,deep,base,bright,base,deep)
        c.save();c.clipPath(body)
        // Iridescent dorsal sheen and fine overlapping scale arcs.
        for(row in 0..8)for(i in 0..13){
            val xx=back+3+i*6.1f+(row%2)*3f;val yy=-h+row*h/4
            line(c,alpha(dark,if(k==0)25 else 52),.55f){moveTo(xx-2f,yy-2.5f);quadTo(xx+3f,yy,xx-2f,yy+2.5f)}
            line(c,alpha(bright,if(k==11)95 else 68),.52f){moveTo(xx-3f,yy-2f);quadTo(xx+.5f,yy-.7f,xx+.2f,yy+.65f)}
        }
        when(k){
            0->{
                draw(c,accent){moveTo(back,1f);lineTo(24f,4f);quadTo(7f,h+1f,back,h+1f);close()}
                line(c,if(rarity==Rarity.COMMON)col(0xff0d678d) else dark,5.7f){moveTo(back+2,-2f);quadTo(2f,-8f,nose-6,-4f)}
                line(c,mark,if(rarity==Rarity.COMMON)2.7f else 4f){moveTo(back+2,-2.5f);quadTo(2f,-8.8f,nose-6,-4.5f)}
                line(c,blend(mark,Color.WHITE,.6f),.8f){moveTo(back+4,-3.4f);quadTo(2f,-10f,nose-7,-5.5f)}
            }
            1->{for(i in 0..11){val xx=-22f+i*4.4f;val yy=sin(i*1.8f)*h*.5f;oval(c,xx-2.1f,yy-1.2f,xx+2.1f,yy+1.2f,alpha(bright,190))}}
            2->{for(i in 0..7){val yy=-h+i*h*.28f;line(c,alpha(bright,115),1.0f){moveTo(back+3,yy*.7f);quadTo(-3f,yy-3f,nose-14f,yy*.8f)}}}
            3,5,10->{
                val spots=when(k){3->listOf(-23f,-3f,23f);5->listOf(-26f,3f,29f);else->listOf(-26f,-10f,7f,24f)}
                for(xx in spots){
                    val wide=if(k==5)5.8f else if(k==3)3f else 4.2f
                    val stripe=shape{moveTo(xx-wide,-h-4);quadTo(xx+6f,0f,xx-wide-3f,h+5);lineTo(xx+wide,h+5);quadTo(xx+wide+7,0f,xx+wide,-h-4);close()}
                    if(k==5){use(col(0xff30273a));p.style=Paint.Style.STROKE;p.strokeWidth=2.3f;c.drawPath(stripe,p);p.style=Paint.Style.FILL}
                    if(rarity!=Rarity.COMMON)shade(c,stripe,0f,-h,0f,h,deep,mark,accent) else shade(c,stripe,0f,-h,0f,h,if(k==3)col(0xff183b4b)else col(0xffc3c3b9),if(k==3)col(0xff3c6171)else col(0xfffff7e4),if(k==3)col(0xff526578)else col(0xffb0c0be))
                }
            }
            4,9->{
                for(i in 0..9){val yy=-h+i*h*.23f;line(c,alpha(if(rarity!=Rarity.COMMON)mark else if(k==9)col(0xff49b8c6)else col(0xfffbc0a1),190),1.4f){moveTo(back-1,yy);cubicTo(-12f,yy+8f,9f,yy-8f,nose,yy+2f)}}
                line(c,alpha(dark,105),6f){moveTo(28f,-h);quadTo(21f,0f,25f,h)}
            }
            6->{
                draw(c,if(rarity==Rarity.COMMON)col(0xff112d58) else dark){moveTo(back,-h*.73f);cubicTo(-2f,-h,28f,-h,32f,-5f);quadTo(9f,-14f,-8f,-5f);quadTo(-27f,11f,-11f,h+2f);lineTo(back,h+3f);close()}
                line(c,alpha(mark,180),1.6f){moveTo(-20f,-11f);quadTo(5f,-22f,24f,-12f)}
            }
            11->{
                draw(c,if(rarity==Rarity.COMMON)col(0xffe5efea) else mark){moveTo(back,-h);quadTo(-6f,-10f,-9f,5f);quadTo(-10f,h+2f,8f,h+3f);quadTo(3f,-12f,22f,-h);close()}
                draw(c,if(rarity==Rarity.COMMON)col(0xffb6e4ed) else accent){moveTo(33f,-h);quadTo(22f,-2f,45f,5f);lineTo(nose+4,h+1f);lineTo(nose+4,-h);close()}
            }
        }
        use(Color.WHITE);p.shader=RadialGradient(nose*.18f,-h*.36f,h*1.5f,intArrayOf(0x65ffffff,0x10ffffff,0x00ffffff),null,Shader.TileMode.CLAMP);c.drawPath(body,p);p.shader=null
        line(c,alpha(bright,160),1.0f){moveTo(back+7,-h*.22f);quadTo(4f,-h*.93f,nose-13,-h*.51f)}
        // Broad, deliberate rarity signatures survive even the smallest in-tank sprite.
        when(rarity){
            Rarity.UNCOMMON->for(i in 0..3){val xx=back+12f+i*13f;circle(c,xx,-h*.35f,2.4f,mark)}
            Rarity.RARE->line(c,mark,2.1f){moveTo(back+5,h*.25f);quadTo(0f,h*.72f,nose-11,h*.32f)}
            Rarity.EPIC->for(i in 0..4){val xx=back+8+i*11f;draw(c,mark){moveTo(xx,-h*.65f);lineTo(xx+4f,-h*.15f);lineTo(xx,-h*.01f);lineTo(xx-4f,-h*.15f);close()}}
            Rarity.LEGENDARY->{line(c,mark,2.4f){moveTo(back+3,-h*.38f);quadTo(4f,-h*.85f,nose-10,-h*.34f)}
                line(c,mark,1.7f){moveTo(back+4,h*.35f);quadTo(4f,h*.85f,nose-10,h*.30f)}
                for(i in 0..3){val xx=back+10+i*13f;circle(c,xx,h*.08f,2.2f,mark)}}
            else->Unit
        }
        if(rarity.ordinal>=1){
            val r=Random(52+k*31)
            for(i in 0 until (8+rarity.ordinal*9)){
                val xx=back+r.nextFloat()*(nose-back-10);val yy=(r.nextFloat()-.5f)*h*1.55f;val rr=.6f+r.nextFloat()*.85f
                circle(c,xx,yy,rr,alpha(rarity.tint,135+rarity.ordinal*22))
            }
        }
        c.restore()
        // Semi-transparent pectoral fin, gill plate, lip and glint.
        val pectoral=shape{moveTo(nose-21,1f);quadTo(-4f,2f,-12f,13f);quadTo(3f,21f,nose-21,1f);close()}
        shade(c,pectoral,nose-21,0f,-12f,17f,base,alpha(finLight,180),alpha(finDark,140))
        for(i in 0..5)line(c,alpha(finLight,155),.6f){moveTo(nose-21,1f);quadTo(5f,4f+i*1.6f,-6f,8f+i*1.7f)}
        line(c,alpha(dark,190),1.1f){moveTo(nose-18,-h*.60f);quadTo(nose-26,0f,nose-19,h*.55f)}
        line(c,alpha(bright,140),.8f){moveTo(nose-16,-h*.50f);quadTo(nose-22,-h*.03f,nose-16,h*.45f)}
        line(c,dark,1.0f){moveTo(nose-5,4f);quadTo(nose-2,5.5f,nose+1,3f)}
        eye(c,nose-10,h*(-.26f),if(k==0)3.7f else 4.6f)
    }
    private fun paintCreature(c:Canvas,k:Int,base:Int,dark:Int,bright:Int,rarity:Rarity){
        when(k){
            7->{
                // Curved translucent carapace, segmented belly, swimmerets and antennae.
                val light=blend(base,Color.WHITE,.43f)
                val tail=shape{moveTo(-35f,12f);quadTo(-62f,2f,-64f,-17f);quadTo(-46f,-19f,-32f,2f);quadTo(-50f,25f,-65f,27f);quadTo(-65f,18f,-35f,12f);close()}
                shade(c,tail,-35f,0f,-65f,20f,dark,base,light)
                for(i in 0..6){
                    val xx=34-i*10f;val yy=-15f+i*i*.67f
                    ovalShade(c,xx-11f,yy-11f,xx+12f,yy+12f,dark,base,light,base,dark)
                    line(c,alpha(bright,190),.85f){moveTo(xx-5,yy-7);quadTo(xx-11,yy,xx-6,yy+8)}
                    line(c,alpha(bright,200),1.0f){moveTo(xx,yy+7);quadTo(xx-3f,yy+17,xx+4f,yy+21);moveTo(xx+2,yy+8);quadTo(xx+10,yy+15,xx+7,yy+22)}
                    for(j in 0..4)circle(c,xx-5+j*2.2f,yy+sin(j*2f)*3f,1f,alpha(dark,125))
                }
                line(c,bright,1.2f){moveTo(42f,-19f);cubicTo(61f,-41f,75f,-30f,84f,-42f);moveTo(42f,-16f);cubicTo(65f,-26f,78f,-11f,85f,-20f);moveTo(41f,-10f);lineTo(56f,-7f)}
                eye(c,42f,-19f,3.6f)
            }
            8->{
                line(c,dark,13f){moveTo(-6f,8f);cubicTo(20f,27f,21f,55f,-5f,56f);cubicTo(-29f,58f,-25f,29f,-8f,38f)}
                line(c,base,9.2f){moveTo(-7f,8f);cubicTo(20f,27f,21f,55f,-5f,56f);cubicTo(-29f,58f,-25f,29f,-8f,38f)}
                line(c,bright,1.6f){moveTo(-3f,16f);cubicTo(18f,34f,11f,55f,-6f,53f);quadTo(-19f,52f,-17f,40f)}
                val body=shape{moveTo(-9f,23f);cubicTo(-34f,9f,-27f,-23f,-15f,-42f);quadTo(-6f,-54f,9f,-42f);lineTo(15f,-34f);lineTo(39f,-25f);lineTo(36f,-15f);lineTo(11f,-19f);cubicTo(25f,-5f,21f,17f,-9f,23f);close()}
                shade(c,body,-22f,-20f,24f,14f,dark,base,bright,base,dark)
                c.save();c.clipPath(body)
                for(i in 0..9){val yy=-37f+i*6f;line(c,alpha(dark,144),1.25f){moveTo(-27f,yy);quadTo(-2f,yy+7f,19f,yy)}}
                c.restore()
                for(i in 0..6){val yy=-38f+i*7.3f;draw(c,base){moveTo(-20f,yy+6f);lineTo(-25f,yy-2f);lineTo(-16f,yy);close()}}
                val fin=shape{moveTo(-19f,-5f);quadTo(-43f,-14f,-40f,15f);quadTo(-25f,13f,-18f,7f);close()}
                shade(c,fin,-17f,0f,-42f,0f,base,alpha(bright,172))
                for(i in 0..6)line(c,alpha(bright,180),.75f){moveTo(-19f,3f);lineTo(-40f,-7f+i*3.4f)}
                eye(c,8f,-33f,5f)
            }
            12->{
                val z=Path()
                for(i in 0..9){val a=i*PI/5-PI/2;val rr=if(i%2==0)54f else 19f;val xx=cos(a).toFloat()*rr;val yy=sin(a).toFloat()*rr
                    if(i==0)z.moveTo(xx,yy)else z.lineTo(xx,yy)}
                z.close();shade(c,z,-45f,-47f,40f,40f,dark,base,bright,base,dark)
                c.save();c.clipPath(z)
                val rng=Random(21)
                repeat(260){val xx=rng.nextFloat()*110-55;val yy=rng.nextFloat()*110-55;val r=1f+rng.nextFloat()*1.4f;circle(c,xx+.4f,yy+.7f,r,alpha(dark,165));circle(c,xx,yy,r*.8f,alpha(bright,170))}
                c.restore()
                for(i in 0..4){val a=i*2*PI/5-PI/2;for(j in 1..7){val r=j*6f;circle(c,cos(a).toFloat()*r,sin(a).toFloat()*r,2.1f,alpha(bright,215))}}
            }
            13->{
                for(i in 0..13){val xx=(i-6.5f)*5.1f;val end=49f+(i%4)*6f
                    line(c,alpha(if(i%2==0)bright else base,170),1.4f){moveTo(xx,0f);cubicTo(xx+12f,15f,xx-14f,35f,xx+3f,end)}
                }
                for(i in 0..3){val xx=(i-1.5f)*9f;line(c,alpha(bright,185),4.7f){moveTo(xx,2f);cubicTo(xx+11f,17f,xx-11f,28f,xx+5f,49f)}}
                val bell=shape{moveTo(-47f,3f);cubicTo(-52f,-32f,-30f,-54f,0f,-54f);cubicTo(29f,-54f,52f,-32f,47f,3f);quadTo(0f,25f,-47f,3f);close()}
                shade(c,bell,0f,-54f,0f,16f,alpha(bright,230),alpha(base,180),alpha(dark,155),alpha(bright,220))
                ovalShade(c,-39f,-5f,39f,13f,alpha(bright,130),alpha(base,100),alpha(bright,180))
                line(c,alpha(bright,220),1.9f){moveTo(-47f,3f);quadTo(0f,23f,47f,3f);moveTo(-40f,-10f);quadTo(-28f,-46f,0f,-47f)}
                for(i in 0..7){val xx=(i-3.5f)*10;line(c,alpha(bright,120),1f){moveTo(xx,-44f);quadTo(xx*1.3f,-15f,xx*1.15f,7f)}}
                for(i in 0..3)ovalShade(c,-19f+i*11f,-14f,-11f+i*11f,-4f,alpha(bright,180),alpha(base,128))
            }
        }
        if(rarity.ordinal>=1){
            val mark=when(rarity){Rarity.UNCOMMON->col(0xffe0ff9c);Rarity.RARE->col(0xffd5efff);Rarity.EPIC->col(0xffffa5ef);else->col(0xffffe79c)}
            when(k){
                7->for(i in 0..5){val xx=34-i*10f;val yy=-15f+i*i*.67f;line(c,mark,2.1f){moveTo(xx-5,yy-7);quadTo(xx-9,yy,xx-5,yy+6)}}
                8->for(i in 0..5){val yy=-26f+i*6.3f;line(c,mark,1.8f){moveTo(-18f,yy);quadTo(-5f,yy+4f,9f,yy)}}
                12->for(i in 0..4){val a=i*2*PI/5-PI/2;for(j in 2..6){val rr=j*6f;circle(c,cos(a).toFloat()*rr,sin(a).toFloat()*rr,2.6f,mark)}}
                13->{line(c,mark,2.8f){moveTo(-47f,3f);quadTo(0f,23f,47f,3f)}
                    for(i in 0..5)circle(c,-25+i*10f,-19f+abs(i-2.5f)*3f,2.5f,mark)}
            }
        }
    }

    private fun stone(c:Canvas,x:Float,y:Float,w:Float,h:Float,tone:Int,seed:Int){
        val rnd=Random(seed);val edge=shape{
            moveTo(x-w*.5f,y+h*.34f);lineTo(x-w*.58f,y-h*.06f);lineTo(x-w*.30f,y-h*.49f)
            lineTo(x+w*.14f,y-h*.55f);lineTo(x+w*.48f,y-h*.30f);lineTo(x+w*.56f,y+h*.24f);lineTo(x+w*.21f,y+h*.5f);close()
        }
        val hi=blend(tone,col(0xffd6e1cc),.47f);val lo=blend(tone,col(0xff132c37),.64f)
        shade(c,edge,x-w*.3f,y-h*.5f,x+w*.3f,y+h*.5f,hi,tone,lo)
        c.save();c.clipPath(edge)
        draw(c,alpha(hi,90)){moveTo(x-w*.52f,y-h*.1f);lineTo(x-w*.28f,y-h*.46f);lineTo(x+w*.14f,y-h*.55f);lineTo(x+w*.43f,y-h*.24f);lineTo(x+w*.11f,y-h*.05f);close()}
        repeat(35){val xx=x+(rnd.nextFloat()-.5f)*w;val yy=y+(rnd.nextFloat()-.5f)*h;val r=.4f+rnd.nextFloat()*1.1f;circle(c,xx,yy,r,alpha(if(it%2==0)lo else hi,120))}
        line(c,alpha(lo,170),.85f){moveTo(x-w*.2f,y-h*.38f);lineTo(x-w*.12f,y-h*.08f);lineTo(x+w*.04f,y+h*.03f);lineTo(x+w*.13f,y+h*.25f)}
        c.restore()
    }
    private fun leaf(c:Canvas,x:Float,y:Float,tipX:Float,tipY:Float,width:Float,tone:Int){
        val dx=tipX-x;val dy=tipY-y;val length=hypot(dx,dy).coerceAtLeast(1f);val px=-dy/length*width;val py=dx/length*width
        val blade=shape{moveTo(x,y);cubicTo(x+dx*.28f+px,y+dy*.28f+py,tipX+px*.7f,tipY+py*.7f,tipX,tipY);cubicTo(tipX-px,tipY-py,x+dx*.30f-px,y+dy*.30f-py,x,y);close()}
        val lo=blend(tone,col(0xff12473b),.62f);val hi=blend(tone,col(0xffd4efa0),.52f)
        shade(c,blade,x-px*.4f,y-py*.4f,tipX+px*.42f,tipY+py*.42f,lo,tone,hi,tone)
        c.save();c.clipPath(blade)
        line(c,alpha(hi,185),.9f){moveTo(x,y);quadTo(x+dx*.55f+px*.16f,y+dy*.55f+py*.16f,tipX,tipY)}
        for(i in 1..6){val f=i/7f;val xx=x+dx*f;val yy=y+dy*f;val spread=sin(f*PI.toFloat())*.72f
            line(c,alpha(lo,110),.6f){moveTo(xx,yy);lineTo(xx+dx*.16f+px*spread,yy+dy*.16f+py*spread);moveTo(xx,yy);lineTo(xx+dx*.12f-px*spread,yy+dy*.12f-py*spread)}
        }
        c.restore()
    }
    private fun plant(c:Canvas){
        val r=Random(39)
        for(i in 0..10){val angle=(i-5)*.23f;val length=44f+r.nextFloat()*29
            val tx=sin(angle)*length;val ty=38f-cos(angle)*length
            line(c,col(0xff2e7652),2.8f){moveTo(0f,40f);quadTo(tx*.25f,10f,tx*.65f,ty+15f)}
            leaf(c,tx*.38f,ty+22f,tx,ty-9f,9+r.nextFloat()*8,if(i%2==0)col(0xff439967)else col(0xff739f4c))
        }
        for(i in 0..4){val xx=(i-2)*10f;leaf(c,0f,40f,xx,-13f+abs(i-2)*9f,10f,col(0xff65ad65))}
        stone(c,-13f,39f,22f,11f,col(0xff627d76),12);stone(c,12f,42f,20f,10f,col(0xff506e64),99)
    }
    private fun coralBranch(c:Canvas,x:Float,y:Float,x2:Float,y2:Float,w:Float){
        line(c,col(0xff8f3e73),w+2){moveTo(x,y);quadTo(x+(x2-x)*.2f,(y+y2)*.5f,x2,y2)}
        line(c,col(0xffd8718a),w){moveTo(x-1,y);quadTo(x+(x2-x)*.2f-1,(y+y2)*.5f,x2,y2)}
        line(c,col(0xffffb4a3),w*.30f){moveTo(x-1.9f,y-1);quadTo(x+(x2-x)*.2f-2,(y+y2)*.5f,x2-.8f,y2)}
        circle(c,x2,y2,w*.46f,col(0xfff49c9c))
    }
    private fun paintObject(c:Canvas,id:String){
        when(id){
            "plant"->plant(c)
            "wood"->{
                // Branched wood, grain, knotted ends and moss.
                val z=shape{moveTo(-55f,37f);quadTo(-21f,22f,-15f,-6f);quadTo(-11f,-31f,11f,-38f);lineTo(39f,-51f);lineTo(50f,-42f);quadTo(24f,-27f,20f,-14f);quadTo(16f,1f,25f,4f);lineTo(52f,-1f);lineTo(54f,10f);quadTo(15f,17f,2f,17f);quadTo(-8f,35f,-39f,45f);close()}
                shade(c,z,-40f,-28f,45f,43f,col(0xffd0ad79),col(0xff805339),col(0xffb18355),col(0xff49372e))
                c.save();c.clipPath(z)
                for(i in 0..11){val off=i*3f;line(c,if(i%3==0)0x88d9b37a.toInt() else 0x88563930.toInt(),.9f){moveTo(-58f+off,40f);cubicTo(-20f+off,17f,-28f+off,-28f,44f+off,-49f)}}
                c.restore()
                ovalShade(c,35f,-52f,52f,-37f,col(0xffc89c67),col(0xff5c4035),col(0xff956e4b))
                line(c,col(0xffd0a875),1.3f){moveTo(40f,-48f);quadTo(48f,-53f,49f,-45f);quadTo(46f,-39f,40f,-44f)}
                val r=Random(23);repeat(34){val xx=6+r.nextFloat()*35;val yy=-36f-r.nextFloat()*7f;circle(c,xx,yy,1.5f+r.nextFloat()*2.9f,if(it%3==0)col(0xff8cb56a)else col(0xff466f48))}
            }
            "cave"->{
                ovalShade(c,-56f,-14f,56f,43f,col(0xff637f78),col(0xff182d39),col(0xff071e30))
                stone(c,-39f,15f,35f,48f,col(0xff6f8882),8);stone(c,39f,16f,32f,49f,col(0xff587b79),6)
                stone(c,-25f,-15f,41f,33f,col(0xff8d9f94),2);stone(c,21f,-19f,49f,31f,col(0xff79938f),4)
                stone(c,-1f,-30f,42f,26f,col(0xffa4afa1),10);stone(c,-48f,39f,27f,13f,col(0xff637d77),12);stone(c,44f,39f,24f,15f,col(0xff6d8178),11)
            }
            "coral"->{
                for(i in 0..6){val xx=(i-3)*15f;val yy=-25f-(i%3)*13f
                    coralBranch(c,0f,38f,xx,yy,9f);coralBranch(c,xx*.48f,4f,xx-12f,yy+12f,5.5f);coralBranch(c,xx*.75f,-10f,xx+9f,yy+2f,4.5f)
                }
                stone(c,0f,40f,60f,16f,col(0xff897e85),31)
            }
            "ruins"->{
                val sandstone=col(0xffa3ab8e)
                for(x in listOf(-36f,36f)){
                    for(i in 0..4){val yy=34f-i*15f;stone(c,x,yy,24f,17f,sandstone,20+i)}
                    stone(c,x,41f,38f,12f,sandstone,10);stone(c,x,-31f,34f,12f,sandstone,4)
                }
                for(i in 0..8){val a=PI+i*PI/8;val xx=cos(a).toFloat()*37;val yy=-29f+sin(a).toFloat()*21;stone(c,xx,yy,17f,19f,sandstone,40+i)}
                for(i in 0..20){val xx=sin(i*2.2f)*43;val yy=cos(i*1.3f)*10-38;circle(c,xx,yy,1.7f,col(0xff537c57))}
            }
            "chest"->{
                val front=shape{moveTo(-48f,-12f);lineTo(38f,-12f);lineTo(40f,36f);lineTo(-48f,40f);close()}
                val side=shape{moveTo(38f,-12f);lineTo(53f,-24f);lineTo(53f,25f);lineTo(40f,36f);close()}
                shade(c,front,-45f,-15f,36f,40f,col(0xffd0a06b),col(0xff90613c),col(0xff533b2c));shade(c,side,38f,-10f,53f,36f,col(0xff7e5036),col(0xff3c302c))
                val lid=shape{moveTo(-48f,-12f);quadTo(-50f,-45f,-8f,-46f);quadTo(36f,-47f,38f,-12f);lineTo(53f,-24f);quadTo(44f,-54f,9f,-54f);quadTo(-39f,-55f,-48f,-12f);close()}
                shade(c,lid,0f,-55f,0f,-11f,col(0xffd5ac70),col(0xffa27344),col(0xff523a2b))
                for(i in 0..3)line(c,col(0xff593b2c),1.4f){moveTo(-48f,-7f+i*12f);lineTo(40f,-11f+i*12f)}
                for(x in listOf(-36f,23f)){
                    round(c,x,-33f,x+7f,39f,2f,col(0xfff5d589),col(0xffb27c37),col(0xffedcd81))
                    for(y in listOf(-18f,-1f,17f,33f))circle(c,x+3.5f,y,1.5f,col(0xff6e542e))
                }
                round(c,-11f,-16f,11f,12f,4f,col(0xffffe2a1),col(0xffaf782d),col(0xffeec36f))
                circle(c,0f,-4f,3.2f,col(0xff352b27));draw(c,col(0xff352b27)){moveTo(0f,-4f);lineTo(-1.7f,4f);lineTo(1.7f,4f);close()}
                for(i in 0..4)ovalShade(c,-15f+i*6f,41f,-5f+i*6f,46f,col(0xffffe7a1),col(0xffbc822a))
            }
            "filter"->{
                line(c,col(0xff172d3a),10f){moveTo(23f,-41f);lineTo(38f,-41f);lineTo(38f,31f)}
                line(c,col(0xff819eaa),5f){moveTo(23f,-41f);lineTo(38f,-41f);lineTo(38f,31f)}
                round(c,-34f,-44f,29f,45f,9f,col(0xffb4cbd0),col(0xff536d7b),col(0xff253e4c))
                round(c,-26f,-33f,21f,20f,5f,col(0xff203e4c),col(0xff456f75),col(0xff112c3b))
                for(i in 0..7)round(c,-22f,-27f+i*6f,17f,-24f+i*6f,1f,col(0xff69949e),col(0xff203f4b))
                circle(c,-18f,32f,3.5f,col(0xff8bf4b7));round(c,30f,25f,46f,42f,4f,col(0xff6b8e97),col(0xff273e49))
            }
            "lamp"->{
                round(c,-48f,-21f,48f,19f,9f,col(0xffb8c5e5),col(0xff435071),col(0xff1b2e49))
                round(c,-41f,1f,41f,15f,4f,col(0xff545587),col(0xff878fff),col(0xff322b65))
                for(i in 0..7)circle(c,-33f+i*9.4f,8f,3.2f,col(0xfff0e3ff))
                line(c,col(0xff91a4bd),2f){moveTo(-35f,-11f);lineTo(35f,-11f)}
            }
            "pump"->{
                line(c,col(0xff7796a0),6f){moveTo(25f,-8f);quadTo(47f,-10f,49f,-38f)}
                round(c,-42f,-31f,38f,37f,18f,col(0xffa7cbd0),col(0xff3e6477),col(0xff203745))
                ovalShade(c,-26f,-21f,19f,25f,col(0xff224554),col(0xff658e94),col(0xff173945))
                ovalShade(c,-15f,-10f,9f,14f,col(0xff97dfd7),col(0xff3e7b80),col(0xff204454))
                circle(c,26f,-18f,3.3f,col(0xff9ff8ae))
                round(c,-33f,34f,-17f,42f,2f,col(0xff334650),col(0xff122632));round(c,13f,34f,29f,42f,2f,col(0xff334650),col(0xff122632))
            }
            "auto"->{
                round(c,-39f,-43f,39f,2f,8f,col(0xffc6dbe0),col(0xff7195a4),col(0xff2e4a59))
                round(c,-31f,-35f,31f,-5f,5f,col(0xff634b36),col(0xffb28d59),col(0xff493927))
                val r=Random(6);repeat(34){circle(c,-26+r.nextFloat()*52,-31+r.nextFloat()*22,1.5f+r.nextFloat()*1.2f,col(0xffd7aa68))}
                round(c,-34f,1f,34f,31f,6f,col(0xff7197a5),col(0xff2c4455));round(c,-13f,26f,13f,39f,3f,col(0xffa4b5ac),col(0xff263c48))
                circle(c,20f,14f,3f,col(0xff9be5bf))
            }
            "collector"->{
                round(c,-45f,-29f,45f,34f,13f,col(0xffb6cbd0),col(0xff516b79),col(0xff1b3447))
                ovalShade(c,-32f,-20f,32f,22f,col(0xff163449),col(0xff407b82),col(0xff102c3a))
                ovalShade(c,-24f,-16f,24f,17f,col(0xfff5d886),col(0xffad7932),col(0xffebc46c))
                ovalShade(c,-16f,-10f,16f,10f,col(0xffce9a45),col(0xffedc772),col(0xff97702d))
                for(i in 0..2)circle(c,-13f+i*13f,27f,2.8f,col(0xff98eacb))
            }
            "food","premium"->{
                round(c,-29f,-33f,29f,41f,8f,if(id=="premium")col(0xffd9ae70)else col(0xff77d1ce),col(0xff214b5b))
                round(c,-33f,-45f,33f,-29f,5f,col(0xffe5f2e8),col(0xff7dacae))
                for(i in 0..8)line(c,col(0xff638b96),1.5f){moveTo(-25f+i*6.3f,-41f);lineTo(-25f+i*6.3f,-32f)}
                ovalShade(c,-20f,-16f,20f,25f,col(0xffeaddab),col(0xffb99160))
                for(i in 0..7)ovalShade(c,-13f+i%4*7,-5f+i/4*10,-7f+i%4*7,1f+i/4*10,col(0xfff1bf78),col(0xff8e5534))
            }
        }
    }
}
