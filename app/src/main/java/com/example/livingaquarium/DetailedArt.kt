package com.example.livingaquarium

import android.graphics.*
import android.content.Context
import android.util.LruCache
import kotlin.math.*
import kotlin.random.Random

/**
 * Premium alpha-cutout artwork, with the v1.9 procedural renderer as a fallback.
 * Each original fish/rarity bitmap is decoded once into a bounded shared cache.
 * Localized mesh regions deform independently at different rates: tail, dorsal
 * and anal fins, pectoral/gill area, and the specialised invertebrate anatomy.
 */
class DetailedArt(private val context:Context?=null) {
    companion object {
        private const val EDGE=90f
        private const val PIXELS=256
        private const val COLS=14
        private const val ROWS=8
        private const val WALL_FRAMES=16
        private const val WALL_PIXELS=144
        private val wallSprites=object:LruCache<String,Bitmap>(42*1024*1024){
            override fun sizeOf(key:String,value:Bitmap)=value.byteCount
        }
        private val sprites=object:LruCache<String,Bitmap>(32*1024*1024){
            override fun sizeOf(key:String,value:Bitmap)=value.byteCount
        }
    }
    private val p=Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
    // Cached, subtle water tint: no per-fish bitmap copies, blur or new layers.
    private val depthFilters=Array<ColorFilter?>(9*6){i->
        val depth=i%9;val condition=i/9
        if(i==0)null else {
            val t=depth/8f*.23f;val shade=condition/5f*.62f;val a=(1f-t)*(1f-shade)
            val gray=(1f-t)*shade*.55f
            ColorMatrixColorFilter(floatArrayOf(
                a+gray*.213f,gray*.715f,gray*.072f,0f,39f*t+72f*shade*.35f,
                gray*.213f,a+gray*.715f,gray*.072f,0f,111f*t+86f*shade*.35f,
                gray*.213f,gray*.715f,a+gray*.072f,0f,126f*t+87f*shade*.35f,
                0f,0f,0f,1f,0f))
        }
    }
    // A warm, alpha-preserving shimmer pulses directly within the animated fish
    // texture. Cache the complete condition/depth/pulse color matrices once;
    // the wallpaper still draws a single cached fish frame.
    private val legendaryFilters by lazy {
        Array(54*5){i->
            val index=i%54;val level=i/54
            val t=index%9/8f*.23f;val shade=index/9/5f*.62f
            val a=(1f-t)*(1f-shade);val gray=(1f-t)*shade*.55f
            val glow=.025f+level*.034f
            ColorMatrixColorFilter(floatArrayOf(
                (a+gray*.213f)*(1f-glow),gray*.715f*(1f-glow),gray*.072f*(1f-glow),0f,39f*t+72f*shade*.35f+255f*glow,
                gray*.213f*(1f-glow),(a+gray*.715f)*(1f-glow),gray*.072f*(1f-glow),0f,111f*t+86f*shade*.35f+222f*glow,
                gray*.213f*(1f-glow),gray*.715f*(1f-glow),(a+gray*.072f)*(1f-glow),0f,126f*t+87f*shade*.35f+136f*glow,
                0f,0f,0f,1f,0f))
        }
    }
    private val legendaryAura=RadialGradient(0f,0f,90f,intArrayOf(0x68ffe8a0,0x42ffdd86,0x14f9cb63,0x00ffca60),floatArrayOf(0f,.38f,.72f,1f),Shader.TileMode.CLAMP)
    private val fishRect=RectF(-EDGE,-EDGE,EDGE,EDGE)
    private fun legendaryBack(c:Canvas,k:Int,t:Float,haze:Float,battery:Boolean){
        val pulse=.5f+.5f*sin(t*1.15f)
        c.save()
        if(k!=8&&k!=13)c.scale(1.06f,.63f)
        use(Color.WHITE);p.shader=legendaryAura
        p.alpha=((105f+85f*pulse)*(1f-.38f*haze)*(if(battery).82f else 1f)).toInt()
        c.drawCircle(0f,0f,90f,p);p.shader=null;p.alpha=255;c.restore()
    }
    private fun legendaryFront(c:Canvas,k:Int,t:Float,haze:Float,battery:Boolean){
        // Soft points lift from the fins and drift away. No new particles,
        // bitmaps, shaders, paths or compositing layers are allocated per frame.
        val n=if(battery)3 else 6
        for(i in 0 until n){
            val u=((t*.38f+i*.173f)%1f+1f)%1f
            val lx=if(k==8||k==13)(i%3-1)*21f+sin(u*3.14f+i)*8f else -25f-u*59f+sin(i*2.1f)*8f
            val ly=if(k==8||k==13)18f+u*56f else sin(i*2.4f)*22f+sin(u*3.14f)*9f
            val twinkle=sin(u*PI.toFloat()).coerceAtLeast(0f)
            val a=(twinkle*twinkle*(if(battery)178f else 218f)*(1f-.38f*haze)).toInt()
            val r=1.4f+1.3f*twinkle
            use(Color.argb(a,255,224,138));c.drawCircle(lx,ly,r,p)
            use(Color.argb(a,255,250,215));p.strokeWidth=.9f
            c.drawLine(lx-r*1.9f,ly,lx+r*1.9f,ly,p)
            c.drawLine(lx,ly-r*2.4f,lx,ly+r*2.4f,p)
        }
    }
    private val vertices=FloatArray((COLS+1)*(ROWS+1)*2)
    private val meshX=FloatArray((COLS+1)*(ROWS+1)){i->-EDGE+(i%(COLS+1))*2f*EDGE/COLS}
    private val meshY=FloatArray(meshX.size){i->-EDGE+(i/(COLS+1))*2f*EDGE/ROWS}
    private val tailWeights=FloatArray(meshX.size){i->((-meshX[i]+18f)/98f).coerceIn(0f,1f)}
    private val bodyWeights=FloatArray(meshX.size){i->1f-((meshX[i]+5f)/75f).coerceIn(0f,1f)}
    private val fringeWeights=FloatArray(meshX.size){i->((abs(meshY[i])-13f)/62f).coerceIn(0f,1f)}
    private val waveCos=FloatArray(meshX.size){i->cos(meshX[i]*.042f)}
    private val waveSin=FloatArray(meshX.size){i->sin(meshX[i]*.042f)}
    private val dragonFinWeights=region(5f,14f,700f,430f)
    private val gouramiFeelers=region(18f,40f,390f,1500f)
    // Fixed anatomy weights avoid per-frame gaussian calculations.
    private fun region(cx:Float,cy:Float,rx:Float,ry:Float)=FloatArray((COLS+1)*(ROWS+1)){i->
        val xx=-EDGE+(i%(COLS+1))*2f*EDGE/COLS
        val yy=-EDGE+(i/(COLS+1))*2f*EDGE/ROWS
        exp(-((xx-cx)*(xx-cx)/rx+(yy-cy)*(yy-cy)/ry))
    }
    private val gillWeights=region(35f,0f,260f,230f)
    private val pectoralWeights=region(14f,13f,420f,350f)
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
    private fun mesh(c:Canvas,b:Bitmap,k:Int,phase:Float,rarity:Rarity,loop:Boolean=false,filter:ColorFilter?=null){
        var n=0
        val sinPhase=sin(phase);val cosPhase=cos(phase)
        val pulse3=sin(phase*3f)
        for(i in meshX.indices){
            val xx=meshX[i];val yy=meshY[i]
            val tail=tailWeights[i]
            val wave=sinPhase*waveCos[i]-cosPhase*waveSin[i]
            var vx=xx;var vy=yy
            when(k){
                13->{
                    val pulse=sin(phase);val tips=((yy+5f)/75f).coerceIn(0f,1f)
                    val bell=(1f-tips);vx=xx*(1f+.12f*pulse*bell)+sin(phase-yy*.085f+xx*.041f)*tips*tips*6f
                    vy=yy*(1f-.09f*pulse*bell)+sin(phase-yy*.06f+xx*.033f)*tips*3.5f
                }
                12->{
                    // Mandarin dragonet: rapid soft pectoral flutter and short
                    // tail sweeps while the face stays steady during hovering.
                    val fin=dragonFinWeights[i]
                    val fringe=fringeWeights[i]
                    vx=xx+cos(phase-xx*.05f)*tail*tail*2.5f+sin(phase*3f+yy*.12f)*fin*3.6f
                    vy=yy+wave*tail*tail*5.8f+sin(phase*3f-xx*.09f)*fin*2.8f+sin(phase*2f+xx*.10f)*fringe*1.5f
                }
                4->{
                    // Pearl gourami: flowing anal fin and delicate trailing
                    // feelers move at a different rate from the slow tail stroke.
                    val feeler=gouramiFeelers[i];val fringe=fringeWeights[i]
                    vx=xx+cos(phase-xx*.042f)*tail*tail*2.4f+sin(phase*2f+yy*.075f)*feeler*3.8f
                    vy=yy+wave*tail*tail*6.1f+sin(phase*2f-xx*.085f)*fringe*2.4f+sin(phase*3f-xx*.06f)*pectoralWeights[i]*1.65f
                }
                8->{
                    val tailCurl=(yy/69f).coerceIn(0f,1f)
                    val finFlex=((-xx-7f)/50f).coerceIn(0f,1f)*(1f-abs(yy+1f)/40f).coerceIn(0f,1f)
                    vx=xx+sin(phase+yy*.05f)*2.2f*tailCurl+sin(phase*3f+yy*.18f)*4f*finFlex
                    vy=yy+sin(phase*2f+xx*.09f)*finFlex*1.3f
                }
                7->{
                    val legs=((yy+2f)/33f).coerceIn(0f,1f);val antenna=((xx-37f)/45f).coerceIn(0f,1f)
                    vx=xx+sin(phase*2f+xx*.16f)*legs*2.4f
                    vy=yy+wave*3.1f*tail+cos(phase*2f+xx*.16f)*legs*2f+sin(phase*2f-xx*.05f)*antenna*2.5f
                }
                else->{
                    val flowing=if(k==2||k==1||k==14)1.30f else if(k==3||k==10)1.15f else 1f
                    val amplitude=if(k==9)6.6f else if(k==2||k==1||k==14)11.5f else 8.2f
                    // Stable head, traveling tail/body flex and separate fin ripples.
                    val bodyFlex=bodyWeights[i]
                    val fringe=fringeWeights[i]
                    val gill=gillWeights[i]
                    val pectoral=pectoralWeights[i]
                    vx=xx+cos(phase-xx*.045f)*tail*tail*3.1f
                    vy=yy+wave*tail*tail*amplitude*(1f+rarity.ordinal*.07f)
                    vy+=sin(phase-xx*.028f)*bodyFlex*1.15f
                    vx+=sin(phase*(if(loop)2f else 1.72f)+yy*.08f+xx*.025f)*fringe*flowing*3.0f
                    vy+=sin(phase*(if(loop)2f else 1.72f)-xx*.065f)*fringe*flowing*2.1f
                    vx+=pulse3*gill*.75f
                    vy+=sin(phase*2f-xx*.045f)*pectoral*1.8f
                }
            }
            vertices[n++]=vx;vertices[n++]=vy
        }

        use(Color.WHITE);p.colorFilter=filter;c.drawBitmapMesh(b,COLS,ROWS,vertices,0,null,0,p);p.colorFilter=null
    }
    private fun wallFrame(b:Bitmap,k:Int,rarity:Rarity,phase:Float):Bitmap{
        val cycle=((phase%(2f*PI.toFloat()))+2f*PI.toFloat())%(2f*PI.toFloat())
        val frame=(cycle/(2f*PI.toFloat())*WALL_FRAMES).toInt().coerceIn(0,WALL_FRAMES-1)
        val key="$k:${rarity.ordinal}:$frame"
        wallSprites.get(key)?.let{return it}
        val out=Bitmap.createBitmap(WALL_PIXELS,WALL_PIXELS,Bitmap.Config.ARGB_8888)
        val c=Canvas(out);c.translate(WALL_PIXELS*.5f,WALL_PIXELS*.5f);c.scale(WALL_PIXELS/(EDGE*2),WALL_PIXELS/(EDGE*2))
        mesh(c,b,k,frame*2f*PI.toFloat()/WALL_FRAMES,rarity,true);wallSprites.put(key,out);return out
    }
    fun fish(c:Canvas,k:Int,x:Float,y:Float,size:Float,phase:Float,face:Float,tilt:Float,rarity:Rarity,effects:Boolean=true,wallpaper:Boolean=false,depthHaze:Float=0f,condition:Float=0f,illness:Illness?=null,battery:Boolean=false,effectTime:Float=phase){
        val key="fish:$k:${rarity.ordinal}"
        // Original transparent 320px sprite replaces the procedural painting.
        // No runtime rarity tint: all five variants are individually illustrated.
        val b=sprites.get(key) ?: (FishSprites.load(context,k,rarity)?.also{sprites.put(key,it)}
            ?: cache(key){paintFish(it,k,rarity)})
        c.save();c.translate(x,y)
        if(k==13){c.rotate(tilt);c.scale(size/100f,size/100f)}
        else{c.rotate(tilt);c.scale(size/100f*face,size/100f)}
        val filterIndex=(condition.coerceIn(0f,1f)*5f).roundToInt()*9+(depthHaze.coerceIn(0f,1f)*8f).roundToInt()
        val legendary=effects&&rarity==Rarity.LEGENDARY
        val sheen=((.5f+.5f*sin(effectTime*1.65f))*4f).roundToInt().coerceIn(0,4)
        val filter=if(legendary)legendaryFilters[sheen*54+filterIndex] else depthFilters[filterIndex]
        if(legendary)legendaryBack(c,k,effectTime,depthHaze,battery)
        if(wallpaper){
            val frame=wallFrame(b,k,rarity,phase)
            use(Color.WHITE);p.colorFilter=filter;c.drawBitmap(frame,null,fishRect,p);p.colorFilter=null
        }else mesh(c,b,k,phase,rarity,filter=filter)
        // A few visible signs on the creature itself, not floating warning labels.
        if(illness==Illness.WHITE_SPOT){
            val cx=when(k){8,13->0f;else->22f}
            for(i in 0..4){
                val xx=cx+((i*13)%21-10)*(if(k==8).40f else 1f);val yy=((i*17)%19-9).toFloat()
                circle(c,xx,yy,1.9f,0xe5f3eee1.toInt())
            }
        }
        if(legendary){legendaryFront(c,k,effectTime,depthHaze,battery)}
        else if(effects&&!battery&&rarity.ordinal>=3){
            val mark=rarity.tint;val n=1
            for(i in 0 until n){
                val xx=if(rarity==Rarity.UNCOMMON)sin(phase*.55f)*19f else -37f-i*7f+sin(phase*.33f+i)*5f;val yy=if(rarity==Rarity.UNCOMMON)-5f else sin(phase*.63f+i*2f)*(12f+i*1.8f)
                val a=(70+58f*sin(phase*.7f+i)).toInt().coerceIn(0,160)
                val r=1.1f
                circle(c,xx,yy,r,alpha(mark,a))
            }
        }
        c.restore()
    }
    fun objectArt(c:Canvas,id:String,x:Float,y:Float,size:Float,t:Float,still:Boolean=false){
        val b=cache("item:$id"){paintObject(it,id)}
        c.save();c.translate(x,y);c.scale(size/100f,size/100f)
        use(Color.WHITE)
        if(!still&&(id=="plant"||id=="coral")){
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
        if(k in listOf(7,8,13)){paintCreature(c,k,base,dark,bright,rarity);return}
        val h=when(k){0->12f;1->17f;2->18f;3->30f;4->19f;9->33f;12->14f;5->24f;6->28f;10->25f;11->18f;else->21f}
        val nose=when(k){0->44f;1->32f;2->38f;3->37f;4,9->40f;12->48f;5->46f;6->44f;10->43f;11->53f;else->43f}
        val back=when(k){4->-36f;9->-26f;12->-39f;3->-28f;1->-27f;11->-45f;else->-35f}
        val tail=when(k){1->-75f;2->-77f;3,9->-52f;4,12->-65f;11->-77f;else->-63f}
        val tH=when(k){1->31f;2->43f;3->16f;9->17f;4->19f;12->16f;5->24f;6->23f;10->24f;11->27f;else->15f}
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
        val top=(when(k){3->-67f;2->-42f;10->-63f;4->-31f;9->-44f;12->-34f;6->-40f;11->-29f;else->-h-10})-rarity.ordinal*1.6f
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
        val bottom=(when(k){3->64f;2->45f;4->31f;9->42f;12->27f;10->38f;else->h+12f})+rarity.ordinal*1.5f
        val anal=shape{
            moveTo(back+2,h*.33f);cubicTo(back-2f,bottom*.8f,-7f,bottom,-2f,bottom);quadTo(12f,bottom*.63f,20f,h*.55f);close()
        }
        shade(c,anal,0f,h*.35f,0f,bottom,finDark,alpha(fin,240),alpha(finLight,195))
        c.save();c.clipPath(anal);for(i in 0..11){val xx=back+i*5f;line(c,alpha(finLight,140),.75f){moveTo(xx,h*.45f);lineTo(xx-5f,bottom)}};c.restore()
        if(k==3||k==2||k==4){line(c,alpha(finLight,220),1.6f){moveTo(16f,h*.56f);quadTo(5f,h+17f,-2f,bottom+9f);moveTo(12f,h*.6f);quadTo(17f,h+13f,10f,bottom+5f)}}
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
            4->{
                line(c,alpha(dark,180),2.2f){moveTo(back,0f);quadTo(-3f,-3f,nose-4f,3f)}
                for(row in 0..6)for(i in 0..12){val x=back+5+i*5.5f;val y=-h+row*6f;circle(c,x,y,1.55f,alpha(bright,215))}
            }
            12->{
                for(i in 0..7){val yy=-h+i*4f;line(c,if(i%2==0)accent else mark,2.5f){moveTo(back-2f,yy);cubicTo(-20f,yy+8f,10f,yy-10f,nose,yy+1f)}}
                for(i in 0..8){circle(c,back+8f+i*7f,sin(i*1.3f)*h*.45f,2f,mark)}
            }
            9->{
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
                // Hippocampus profile: prominent coronet, tubular snout, bent neck,
                // ridged bony plates, rounded brood pouch and a true coiled tail.
                val rim=blend(dark,base,.35f)
                val light=blend(base,Color.WHITE,.48f)
                val tail=shape{moveTo(-13f,15f);cubicTo(-4f,31f,13f,36f,14f,51f);cubicTo(16f,70f,-11f,77f,-24f,61f);cubicTo(-36f,43f,-17f,35f,-7f,44f);cubicTo(-1f,50f,-5f,59f,-12f,57f);lineTo(-13f,52f);cubicTo(-7f,54f,-6f,48f,-12f,47f);cubicTo(-22f,43f,-25f,55f,-17f,61f);cubicTo(-7f,70f,6f,62f,5f,52f);cubicTo(4f,38f,-16f,35f,-22f,23f);close()}
                shade(c,tail,-24f,20f,14f,65f,dark,base,light,base,dark)
                c.save();c.clipPath(tail)
                for(i in 0..19){val yy=24f+i*2.6f;line(c,alpha(dark,165),1.1f){moveTo(-40f,yy);quadTo(-3f,yy+7f,20f,yy-4f)}}
                c.restore()
                line(c,alpha(light,180),1.2f){moveTo(-15f,24f);cubicTo(-2f,37f,8f,39f,9f,52f);cubicTo(11f,68f,-14f,73f,-21f,60f)}
                val dorsal=shape{moveTo(-18f,-9f);cubicTo(-28f,-23f,-40f,-23f,-45f,-8f);quadTo(-49f,1f,-46f,14f);quadTo(-29f,14f,-18f,7f);close()}
                shade(c,dorsal,-18f,0f,-47f,0f,alpha(base,215),alpha(light,150),alpha(base,115))
                for(i in 0..12)line(c,alpha(light,190),.7f){moveTo(-20f,0f+i*.48f);lineTo(-43f,-14f+i*2.2f)}
                val body=shape{moveTo(-13f,31f);cubicTo(-25f,24f,-30f,4f,-25f,-13f);cubicTo(-22f,-23f,-14f,-30f,-8f,-37f);quadTo(-15f,-44f,-14f,-58f);lineTo(-19f,-63f);lineTo(-11f,-64f);lineTo(-8f,-73f);lineTo(-2f,-64f);lineTo(6f,-68f);lineTo(11f,-59f);quadTo(19f,-55f,21f,-47f);lineTo(43f,-41f);quadTo(47f,-38f,43f,-34f);lineTo(20f,-35f);quadTo(10f,-30f,4f,-36f);cubicTo(-1f,-24f,12f,-15f,14f,-2f);cubicTo(20f,11f,8f,26f,-5f,29f);close()}
                shade(c,body,-26f,-35f,20f,15f,rim,base,light,base,rim)
                c.save();c.clipPath(body)
                for(i in 0..12){val yy=-38f+i*5.6f;line(c,alpha(dark,190),1.4f){moveTo(-30f,yy-2f);quadTo(-15f,yy+7f,13f,yy-1f)}
                    line(c,alpha(light,170),.9f){moveTo(-29f,yy-3f);quadTo(-15f,yy+5f,14f,yy-2f)}
                    circle(c,-15f+sin(i*.7f)*5f,yy+2f,1.6f,alpha(light,180))}
                for(i in 0..24){val x=-21f+(i*17%32);val y=-50f+(i*13%69);circle(c,x,y,.7f+(i%3)*.25f,alpha(dark,130))}
                c.restore()
                for(i in 0..6){val yy=-27f+i*7.4f;draw(c,rim){moveTo(-23f,yy);lineTo(-29f,yy-3f);lineTo(-24f,yy+5f);close()};circle(c,-24f,yy,1.2f,light)}
                // Cheek, gill opening, mouth seam and small transparent pectoral fin.
                ovalShade(c,-12f,-52f,13f,-32f,alpha(light,180),alpha(base,150),alpha(dark,115))
                line(c,alpha(dark,190),1.4f){moveTo(-4f,-44f);quadTo(-9f,-35f,-3f,-30f);moveTo(25f,-38f);lineTo(43f,-36f)}
                line(c,alpha(light,200),1.1f){moveTo(19f,-45f);lineTo(42f,-40f)}
                val pectoral=shape{moveTo(-5f,-29f);quadTo(-26f,-41f,-23f,-21f);quadTo(-14f,-18f,-5f,-29f);close()}
                shade(c,pectoral,-5f,-29f,-25f,-25f,alpha(base,140),alpha(light,150))
                for(i in 0..4)line(c,alpha(light,125),.65f){moveTo(-5f,-29f);lineTo(-23f,-35f+i*3.5f)}
                eye(c,8f,-48f,4.3f)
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
                8->for(i in 0..5){val yy=-20f+i*6.5f;line(c,mark,1.25f){moveTo(-21f,yy);quadTo(-7f,yy+5f,8f,yy)}}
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
                // Submersible filter, intake slits, return elbow and suction cups.
                circle(c,32f,-25f,10f,col(0xff213741));circle(c,32f,29f,10f,col(0xff213741))
                line(c,col(0xff152c39),15f){moveTo(8f,-29f);lineTo(8f,-53f);quadTo(8f,-60f,18f,-60f);lineTo(43f,-60f)}
                line(c,col(0xff91adb6),6f){moveTo(8f,-30f);lineTo(8f,-52f);quadTo(8f,-60f,18f,-60f);lineTo(43f,-60f)}
                round(c,37f,-67f,52f,-53f,3f,col(0xffc1d3d5),col(0xff38535f))
                round(c,-24f,-40f,31f,49f,7f,col(0xffb2cbd1),col(0xff506d78),col(0xff1b303a))
                round(c,-19f,-36f,25f,-20f,4f,col(0xff324d58),col(0xff172c35))
                round(c,-18f,-17f,24f,43f,5f,col(0xff274551),col(0xff091f2b))
                for(i in 0..8){round(c,-14f,-12f+i*5.9f,20f,-9f+i*5.9f,1f,col(0xff6f969a),col(0xff1b3741));line(c,col(0xff0b2430),.8f){moveTo(-11f,-11f+i*5.9f);lineTo(17f,-11f+i*5.9f)}}
                circle(c,-12f,-28f,2.6f,col(0xff9ceac9));line(c,alpha(Color.WHITE,110),1.1f){moveTo(-22f,-30f);lineTo(-22f,41f)}
            }
            "lamp"->{
                // Slim aluminium LED light with end brackets and individual lenses.
                line(c,col(0xff203742),6f){moveTo(-51f,-7f);lineTo(-59f,17f);lineTo(-48f,24f);moveTo(51f,-7f);lineTo(59f,17f);lineTo(48f,24f)}
                round(c,-62f,-16f,62f,5f,4f,col(0xffd6e2e4),col(0xff8194ae),col(0xff263a55))
                round(c,-57f,-4f,57f,10f,3f,col(0xff182a4b),col(0xff6764a2),col(0xff32375d))
                for(i in 0..10){val x=-50f+i*10f;round(c,x,-1f,x+7f,7f,2f,col(0xffeaf0ff),col(0xff8aabff));circle(c,x+3.5f,3f,1.3f,col(0xfff8e4ff))}
                line(c,col(0xffe2edee),1.6f){moveTo(-55f,-12f);lineTo(55f,-12f)}
                line(c,col(0xff1b3341),3f){moveTo(61f,-7f);quadTo(73f,-7f,71f,-21f)}
            }
            "pump"->{
                // Porous cylindrical air stone, silicone tube and connector.
                line(c,col(0xff4d8c99),7f){moveTo(27f,23f);cubicTo(57f,23f,54f,-22f,45f,-36f);lineTo(45f,-64f)}
                line(c,col(0xffa1d6d5),3.8f){moveTo(27f,23f);cubicTo(57f,23f,54f,-22f,45f,-36f);lineTo(45f,-64f)}
                round(c,24f,15f,42f,29f,3f,col(0xffd2e6dc),col(0xff587477))
                round(c,-48f,3f,30f,41f,16f,col(0xffb3c6b5),col(0xff6d8785),col(0xff34545f))
                val rng=Random(87);repeat(155){val x=-43+rng.nextFloat()*67;val y=8+rng.nextFloat()*27;circle(c,x,y,.6f+rng.nextFloat()*.8f,if(it%2==0)col(0xffc0d1be) else col(0xff3b626a))}
                ovalShade(c,-49f,6f,-33f,38f,col(0xffc6d6c3),col(0xff63817f),col(0xff2d4d58))
                for(i in 0..15){val x=-43f+(i*19%63);val y=9f+(i*13%24);circle(c,x,y,1f,col(0xff344f58))}
            }
            "auto"->{
                // Pellet hopper, clear reservoir, control housing and dispensing chute.
                round(c,-34f,-56f,32f,-47f,4f,col(0xffc6d4ce),col(0xff344c56))
                round(c,-31f,-47f,29f,-4f,7f,col(0xff869a9a),col(0xff304c59),col(0xff7b9a9b))
                round(c,-25f,-42f,23f,-8f,4f,col(0xff8a673d),col(0xff4e3c2b))
                val rng=Random(9);repeat(67){val x=-22+rng.nextFloat()*42;val y=-39+rng.nextFloat()*26;ovalShade(c,x,y,x+3f,y+2.6f,col(0xffe2bb81),col(0xff915f37))}
                round(c,-34f,-5f,34f,22f,7f,col(0xffa2b7ba),col(0xff42606d),col(0xff203b49))
                round(c,-24f,0f,3f,12f,3f,col(0xff183745),col(0xff446c72));line(c,col(0xff9ae0c9),1.2f){moveTo(-19f,6f);lineTo(-10f,6f);lineTo(-7f,3f)}
                circle(c,20f,5f,4.7f,col(0xff203742));circle(c,20f,5f,2.4f,col(0xffc0eccf))
                round(c,-16f,20f,15f,34f,4f,col(0xff91a3a4),col(0xff203b47))
                ovalShade(c,-9f,29f,9f,35f,col(0xff314b57),col(0xff081d28))
                line(c,col(0xff263d4b),5f){moveTo(25f,20f);lineTo(42f,20f);lineTo(42f,42f)}
            }
            "collector"->{
                // Fictional collector with a visible gold chamber and funnel intake.
                val funnel=shape{moveTo(-46f,-41f);lineTo(46f,-41f);lineTo(23f,-15f);lineTo(20f,-6f);lineTo(-20f,-6f);lineTo(-23f,-15f);close()}
                shade(c,funnel,-45f,-42f,45f,-6f,col(0xff779aa1),col(0xffc2d7d7),col(0xff335563))
                ovalShade(c,-46f,-49f,46f,-34f,col(0xff6c8990),col(0xff203642),col(0xff9eb7b9))
                round(c,-27f,-12f,27f,42f,8f,col(0xff97b9b9),col(0xff315e71),col(0xff6d9a9f))
                round(c,-21f,-6f,21f,34f,6f,col(0xff234858),col(0xff102d3b))
                for(i in 0..7){val x=-17f+(i%4)*9f;val y=19f-(i/4)*6f;ovalShade(c,x,y,x+15f,y+7f,col(0xffffe4a1),col(0xffd2983b),col(0xff966020))}
                line(c,col(0xffbbe3e2),1.8f){moveTo(-18f,-3f);lineTo(-18f,27f)}
                round(c,-33f,35f,33f,48f,4f,col(0xffa9bec0),col(0xff263d49));circle(c,19f,42f,2.5f,col(0xff9beacd))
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
