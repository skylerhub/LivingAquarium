package com.example.livingaquarium

import android.graphics.*
import kotlin.math.*

/** Artwork is drawn in the same 448px local coordinate system as collision
 * geometry. All lighting textures and flicker frames are rasterized once.
 * No bitmap creation, full-screen shader, or mesh warping in frame rendering. */
class PremiumDecorArt {
    companion object {
        private const val PIX=448f
        private fun polygon(vararg xy:Float)=Path().apply{
            moveTo(xy[0],xy[1]);for(i in 2 until xy.size step 2)lineTo(xy[i],xy[i+1]);close()
        }
        private val innerLid=polygon(0f,0f,448f,0f,448f,244f,397f,245f,368f,248f,326f,249f,285f,246f,263f,229f,247f,221f,211f,218f,180f,221f,155f,214f,127f,205f,91f,194f,44f,178f,0f,177f)
        // At the closed pose the exterior is a real separate illustration.
        // Its upper valve is isolated at the scalloped seam.
        private val outerLid=polygon(0f,0f,448f,0f,448f,322f,423f,329f,397f,336f,373f,328f,354f,327f,323f,341f,299f,343f,274f,333f,249f,329f,224f,332f,205f,328f,182f,317f,163f,318f,145f,327f,127f,332f,103f,321f,86f,313f,67f,325f,48f,323f,17f,325f,0f,323f)
        private val lowerShell=Path().apply{
            addRect(0f,0f,PIX,PIX,Path.Direction.CW);op(innerLid,Path.Op.DIFFERENCE)
        }
        private val cyanFacets=polygon(105f,79f,149f,9f,207f,59f,212f,150f,234f,108f,281f,92f,292f,131f,268f,234f,247f,282f,147f,282f,119f,208f)
        private val violetFacets=polygon(243f,190f,282f,141f,355f,115f,404f,164f,392f,232f,408f,237f,388f,287f,357f,330f,271f,345f,221f,287f,213f,235f)
        private val panes=Path().apply{
            // The new lantern's real smoky panes; preserve the stone mullions.
            for(y in listOf(164f,190f)){
                val b=if(y<180f)183f else 211f
                for((l,r) in listOf(166f to 182f,201f to 223f,232f to 256f,274f to 281f))
                    addRoundRect(l,y,r,b,1.5f,1.5f,Path.Direction.CW)
            }
        }
        private fun texture(draw:(Canvas,Paint)->Unit):Bitmap{
            val b=Bitmap.createBitmap(256,256,Bitmap.Config.ARGB_8888)
            val c=Canvas(b);c.scale(256f/PIX,256f/PIX)
            draw(c,Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG))
            return b
        }
        private fun radial(c:Canvas,p:Paint,x:Float,y:Float,r:Float,tint:Int,alpha:Int){
            p.shader=RadialGradient(x,y,r,intArrayOf(Color.argb(alpha,Color.red(tint),Color.green(tint),Color.blue(tint)),Color.TRANSPARENT),null,Shader.TileMode.CLAMP)
            c.drawCircle(x,y,r,p);p.shader=null
        }
        private fun reflected(c:Canvas,p:Paint,x:Float,y:Float,r:Float,tint:Int){
            val saved=c.save();c.scale(1f,.24f,x,y);radial(c,p,x,y,r,tint,65);c.restoreToCount(saved)
        }
        private val cyanTint=Color.rgb(43,254,234)
        private val violetTint=Color.rgb(194,89,255)
        private val cyanHalo by lazy {texture{c,p->radial(c,p,175f,172f,165f,cyanTint,140);reflected(c,p,147f,411f,114f,cyanTint)}}
        private val violetHalo by lazy {texture{c,p->radial(c,p,311f,224f,131f,violetTint,145);reflected(c,p,316f,412f,115f,violetTint)}}
        private val cyanSurface by lazy {texture{c,p->
            c.clipPath(cyanFacets);radial(c,p,179f,184f,135f,cyanTint,220);radial(c,p,164f,255f,91f,Color.rgb(147,255,246),225)
        }}
        private val violetSurface by lazy {texture{c,p->
            c.clipPath(violetFacets);radial(c,p,312f,221f,130f,violetTint,225);radial(c,p,286f,266f,73f,Color.rgb(237,166,255),215)
        }}
        private val lampHalo by lazy {texture{c,p->
            radial(c,p,225f,186f,149f,Color.rgb(255,168,54),122)
            reflected(c,p,224f,430f,145f,Color.rgb(255,190,90))
        }}
        private val paneLighting by lazy {texture{c,p->
            c.clipPath(panes);radial(c,p,228f,186f,100f,Color.rgb(255,133,37),215)
            radial(c,p,227f,198f,46f,Color.rgb(255,212,105),230)
        }}
        // A loop of distinct curved flame silhouettes, not a blinking square.
        private val flameFrames by lazy {Array(20){i->
            val b=Bitmap.createBitmap(96,96,Bitmap.Config.ARGB_8888);val c=Canvas(b);c.scale(96f/64f,96f/64f)
            val p=Paint(Paint.ANTI_ALIAS_FLAG)
            val t=i/20f*2f*PI.toFloat()
            val wind=sin(t)*6f+sin(t*2f+.45f)*2f
            val top=4f+sin(t+1.4f)*4f;val height=53f-top
            val path=Path().apply{
                moveTo(31f,58f);cubicTo(9f,55f,4f,37f,18f,27f)
                cubicTo(24f,22f,29f+wind,top+11f,27f+wind,top)
                cubicTo(47f+wind,top+12f,51f,31f,44f,35f)
                cubicTo(60f,32f,58f,53f,40f,57f);close()
            }
            p.shader=LinearGradient(0f,top,0f,59f,intArrayOf(0xffff8127.toInt(),0xffffa72f.toInt(),0xffffe286.toInt()),null,Shader.TileMode.CLAMP)
            c.drawPath(path,p)
            p.shader=null;p.color=0xfffff4c5.toInt()
            c.drawPath(Path().apply{moveTo(31f,56f);cubicTo(19f,52f,23f,43f,30f+wind*.4f,top+height*.38f);cubicTo(39f,42f,45f,51f,37f,56f);close()},p)
            b
        }}
    }
    private val p=Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
    private val logical=RectF(0f,0f,448f,448f)
    private val flameRect=RectF(198f,157f,257f,213f)
    private fun bitmap(c:Canvas,b:Bitmap,alpha:Int=255){p.alpha=alpha.coerceIn(0,255);c.drawBitmap(b,null,logical,p);p.alpha=255}
    private fun local(c:Canvas,x:Float,y:Float,r:Float,block:()->Unit){
        val saved=c.save();c.translate(x-r,y-r);c.scale(2*r/PIX,2*r/PIX)
        block();c.restoreToCount(saved)
    }
    fun crystal(c:Canvas,sprite:Bitmap,x:Float,y:Float,r:Float,t:Float,effects:Boolean){
        local(c,x,y,r){
            val a=PremiumDecorMotion.cyan(t);val b=PremiumDecorMotion.violet(t)
            if(effects){bitmap(c,cyanHalo,(a*190).toInt());bitmap(c,violetHalo,(b*190).toInt())}
            bitmap(c,sprite)
            // Separate color washes remain tied to actual facets, never the moss.
            if(effects){bitmap(c,cyanSurface,(a*150).toInt());bitmap(c,violetSurface,(b*150).toInt())}
        }
    }
    fun lantern(c:Canvas,sprite:Bitmap,x:Float,y:Float,r:Float,t:Float,on:Boolean,effects:Boolean){
        local(c,x,y,r){
            val pulse=PremiumDecorMotion.flame(t)
            if(on&&effects)bitmap(c,lampHalo,(pulse*228).toInt())
            bitmap(c,sprite)
            if(on){
                bitmap(c,paneLighting,(pulse*255).toInt())
                val saved=c.save();c.clipPath(panes)
                val frame=((t*10f).toInt()%flameFrames.size+flameFrames.size)%flameFrames.size
                p.alpha=255;c.drawBitmap(flameFrames[frame],null,flameRect,p)
                c.restoreToCount(saved)
            }
            // OFF draws only the original dark glass. No flame or halo.
        }
    }
    fun oyster(c:Canvas,open:Bitmap,closed:Bitmap?,x:Float,y:Float,r:Float,t:Float){
        local(c,x,y,r){
            val a=PremiumDecorMotion.closure(t)
            if(a<.001f||closed==null){bitmap(c,open);return@local}
            if(a>.999f){bitmap(c,closed);return@local}
            // The lower valve is stationary. Rotate the isolated inside lid
            // toward an edge-on hinge, then reveal its separately illustrated
            // exterior as it swings down over the pearl. Never mesh-stretch
            // the pearl, substrate, or complete shell.
            val base=c.save();c.clipPath(lowerShell);bitmap(c,open);c.restoreToCount(base)
            val p1=(a/.68f).coerceIn(0f,1f)
            if(a<.76f){
                val token=c.save()
                c.scale(1f,max(.045f,cos(p1*PI.toFloat()*.5f)),224f,226f)
                c.clipPath(innerLid)
                val opacity=(255*(1f-((a-.60f)/.16f).coerceIn(0f,1f))).toInt()
                bitmap(c,open,opacity);c.restoreToCount(token)
            }
            if(a>.55f){
                val q=((a-.55f)/.45f).coerceIn(0f,1f)
                val token=c.save()
                // Outer upper valve moves from the same hinge to its seated seam.
                c.scale(1f,.12f+.88f*sin(q*PI.toFloat()*.5f),224f,226f)
                c.clipPath(outerLid)
                bitmap(c,closed,(255*((a-.55f)/.16f).coerceIn(0f,1f)).toInt())
                c.restoreToCount(token)
            }
            // Seam and shell edging match the fully shut authored silhouette.
            // Blend only in the final few degrees, with a fixed bottom anchor.
            if(a>.88f)bitmap(c,closed,(255*((a-.88f)/.12f).coerceIn(0f,1f)).toInt())
        }
    }
}
