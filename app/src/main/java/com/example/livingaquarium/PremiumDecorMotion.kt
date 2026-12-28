package com.example.livingaquarium

import kotlin.math.*

/** Deterministic decor animation. Both tank and wallpaper call these same
 * functions; geometry changes only at the eight coarse lid-pose boundaries. */
object PremiumDecorMotion {
    private fun ease(v:Float):Float {val t=v.coerceIn(0f,1f);return t*t*(3f-2f*t)}
    fun phase(clock:Float,x:Float,y:Float)=clock+x*4f+y*2f
    // Open 5 s, close 3 s, remain completely shut 4 s, reopen 3 s, rest open 3 s.
    fun closure(t:Float):Float {
        val a=((t%18f)+18f)%18f
        return when {
            a<5f->0f
            a<8f->ease((a-5f)/3f)
            a<12f->1f
            a<15f->1f-ease((a-12f)/3f)
            else->0f
        }
    }
    // The same authored hinge pose drives artwork and collision. Each coarse
    // collision bucket covers the union of all corresponding atlas frames.
    fun oysterFrame(t:Float)=(closure(t)*28f).roundToInt().coerceIn(0,28)
    fun lidBucket(t:Float)=(oysterFrame(t)*8f/28f).roundToInt().coerceIn(0,8)
    fun cyan(t:Float)=.32f+.68f*(.5f+.5f*sin(t*1.07f))
    fun violet(t:Float)=.30f+.70f*(.5f+.5f*sin(t*.81f+2.3f))
    fun flame(t:Float)=(.74f+.13f*sin(t*3.7f)+.08f*sin(t*6.8f+1.1f)+.045f*sin(t*9.3f)).coerceIn(.50f,1f)
}
