package com.example.livingaquarium
object SideDecor {
    val ids=listOf("ribbon","moss","seafan","anemone")
    fun isSide(id:String)=id in ids
    const val SIZE=.30f
    fun anchor(x:Float)=if(x<.5f).18f else .82f
}
