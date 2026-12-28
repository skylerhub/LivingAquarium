package com.example.livingaquarium

import android.content.Context
import android.graphics.*
import android.os.SystemClock
import android.view.View
import kotlin.math.*

/** Short, bounded visual celebration; never used by the wallpaper or game simulation. */
class RewardEffects(context:Context,private val tint:Int,private val tier:Int,
                    private val coins:Boolean=false,private val fromX:Float=0f,
                    private val fromY:Float=0f,private val toX:Float=0f,
                    private val toY:Float=0f):View(context) {
    private val p=Paint(Paint.ANTI_ALIAS_FLAG)
    private val start=SystemClock.uptimeMillis()
    private val duration=if(coins)760L else if(tier>=3)1200L else 820L
    private val path=Path()
    init {isClickable=false;isFocusable=false;importantForAccessibility=IMPORTANT_FOR_ACCESSIBILITY_NO}
    override fun onDraw(c:Canvas){
        val t=((SystemClock.uptimeMillis()-start).toFloat()/duration).coerceIn(0f,1f)
        if(t>=1f)return
        val d=resources.displayMetrics.density
        if(coins){
            repeat(6){i->
                val u=((t-i*.065f)/.65f).coerceIn(0f,1f)
                if(u>0f&&u<1f){
                    val e=u*u*(3f-2f*u)
                    val x=fromX+(toX-fromX)*e+sin(u*PI).toFloat()*(i-2.5f)*d*7
                    val y=fromY+(toY-fromY)*e-sin(u*PI).toFloat()*d*35
                    val r=d*(5f+2f*sin(u*PI).toFloat())
                    p.style=Paint.Style.FILL;p.color=0xffedb84d.toInt();p.alpha=(255*(1f-u*.25f)).toInt()
                    c.drawOval(x-r,y-r*.65f,x+r,y+r*.65f,p)
                    p.style=Paint.Style.STROKE;p.strokeWidth=d;p.color=0xffffe0a0.toInt()
                    c.drawOval(x-r*.76f,y-r*.50f,x+r*.76f,y+r*.50f,p)
                }
            }
        }else{
            val cx=width*.5f;val cy=height*.48f
            val radius=min(width,height)*(.12f+t*.40f)
            if(tier>=3){
                val a=(40f*(1-t)*min(1f,t*6f)).toInt().coerceIn(0,40)
                p.style=Paint.Style.FILL
                p.shader=RadialGradient(cx,cy,min(width,height)*.55f,Color.argb(a,Color.red(tint),Color.green(tint),Color.blue(tint)),Color.TRANSPARENT,Shader.TileMode.CLAMP)
                c.drawCircle(cx,cy,min(width,height)*.55f,p);p.shader=null
                if(tier==4){
                    p.color=tint;p.alpha=a;p.strokeWidth=d*1.2f;p.strokeCap=Paint.Cap.ROUND
                    for(i in 0..6){val angle=(-PI/2+i*.65).toFloat();c.drawLine(cx+cos(angle)*radius*.45f,cy+sin(angle)*radius*.45f,cx+cos(angle)*radius,cy+sin(angle)*radius,p)}
                }
            }
            val count=(7+tier*3).coerceIn(7,19)
            for(i in 0 until count){
                val angle=(i*2.399963+t*.25).toFloat()
                val x=cx+cos(angle)*radius*(.70f+(i%3)*.13f)
                val y=cy+sin(angle)*radius-t*height*.12f
                val alpha=(190f*(1-t)*min(1f,t*7f)).toInt().coerceIn(0,255)
                p.color=tint;p.alpha=alpha
                val r=d*(2.5f+(i%3)*1.3f)
                if(tier>=2&&i%3==0){
                    p.style=Paint.Style.FILL
                    path.reset();path.moveTo(x,y-r*1.8f);path.lineTo(x+r*.45f,y-r*.4f);path.lineTo(x+r*1.8f,y)
                    path.lineTo(x+r*.45f,y+r*.4f);path.lineTo(x,y+r*1.8f);path.lineTo(x-r*.45f,y+r*.4f)
                    path.lineTo(x-r*1.8f,y);path.lineTo(x-r*.45f,y-r*.4f);path.close();c.drawPath(path,p)
                }else{
                    p.style=Paint.Style.STROKE;p.strokeWidth=d*.8f;c.drawCircle(x,y,r,p)
                }
            }
        }
        p.alpha=255;p.style=Paint.Style.FILL
        postInvalidateOnAnimation()
    }
}
