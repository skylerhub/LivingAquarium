package com.example.livingaquarium

/** Screen-space food simulation. Time is counted only after contact with sand. */
object FeedMotion {
    const val SETTLE_SECONDS=10f
    const val MAX_FUN=48
    const val MAX_NORMAL=40
    data class Tick(val y:Float,val settled:Float)
    fun waterTap(y:Float,horizon:Float)=y>=0f&&y<horizon
    fun floor(horizon:Float)=(horizon+.015f).coerceAtMost(.96f)
    fun spawnY(y:Float,horizon:Float)=y.coerceIn(.02f,horizon-.006f)
    fun advance(y:Float,settled:Float,dt:Float,floor:Float,premium:Boolean):Tick {
        val speed=if(premium).035f else .028f
        val delta=dt.coerceAtLeast(0f)
        val remaining=(floor-y).coerceAtLeast(0f)/speed
        val next=(y+speed*delta).coerceAtMost(floor)
        return Tick(next,settled+(delta-remaining).coerceAtLeast(0f))
    }
    fun expired(settled:Float)=settled>=SETTLE_SECONDS
    fun opacity(settled:Float)=((SETTLE_SECONDS-settled)/2f).coerceIn(0f,1f)
}
