package com.example.livingaquarium

import kotlin.math.ceil
import kotlin.math.roundToInt

/** Shared amounts for UI, save transactions and private forecast. No real-money purchases. */
object Economy {
    const val DAILY_GOLD=60
    const val DAILY_FOOD=20
    const val SUPPORTER_TEST_GOLD=250
    const val AD_TEST_GOLD=60
    const val AD_TEST_COMBO_GOLD=40
    const val AD_TEST_FOOD=20
    const val CLEAN_GOLD=10
    fun levelReward(level:Int)=when(level.coerceIn(1,50)){
        10->200;20->350;30->500;40->750;50->1500
        else->50+level.coerceIn(1,50)*5
    }
    fun resale(price:Int)=price.coerceAtLeast(0)*30/100
    fun currentHourly(pets:List<Pet>)=pets.filter{it.active&&!it.dead}.sumOf{
        (Treasury.hourly(it.kind,it.rarity)*Ecosystem.productionRate(it)).toDouble()
    }
    data class Estimate(val hours:Int,val gold:Int,val servings:Int,val foodCost:Int)
    /** A steady-care forecast, not a promise: actual waste, illness, capacity,
     * expiry, hunger and the player's collection routine may change earnings. */
    fun estimate(hourly:Double,fish:Int,hours:Int):Estimate {
        val h=hours.coerceIn(1,72)
        // Four basic flakes per serving; each eaten flake satisfies 18 hunger.
        val servings=ceil(fish.coerceAtLeast(0)*h*2.0/72.0).toInt()
        return Estimate(h,(hourly.coerceAtLeast(0.0)*h).roundToInt(),servings,ceil(servings*30.0/20.0).toInt())
    }
}
