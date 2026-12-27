package com.example.livingaquarium

/** All coordinates are measured in the actual 448-pixel supporter sprites.
 * These are depth-local rigid regions. They never become all-depth walls.
 * Decorative placement still uses the original padded full footprint.
 */
object PremiumDecorCollision {
    data class PixelBox(val l:Float,val t:Float,val r:Float,val b:Float)
    private fun box(l:Int,t:Int,r:Int,b:Int)=PixelBox(l.toFloat(),t.toFloat(),r.toFloat(),b.toFloat())
    val ids=setOf("premium_crystal","premium_oyster","premium_lantern","premium_anemone")
    fun shaped(id:String)=id in ids
    private val crystal=listOf(
        box(132,25,175,65),box(111,65,205,112),box(111,112,218,204),
        box(207,126,283,191),box(128,204,247,282),
        box(323,132,371,165),box(293,165,404,218),box(258,218,392,282),
        box(233,282,366,332),box(42,291,211,359),
        box(23,341,410,401),box(79,398,374,431)
    )
    // The true open gateway is under the lintel, not the chimney or roof.
    // No threshold runs across the transparent arch opening.
    private val lantern=listOf(
        box(191,13,257,71),box(153,68,287,102),box(69,101,379,147),
        box(152,147,294,225),box(119,227,327,256),
        box(107,256,192,276),box(261,256,337,276),
        box(92,276,163,303),box(286,276,353,303),
        box(81,303,142,360),box(307,303,371,360),
        box(74,360,135,431),box(315,360,369,431),
        box(26,384,112,435),box(359,384,430,435)
    )
    private val anchor=listOf(
        box(277,14,362,64),box(235,65,360,119),box(209,113,298,173),
        box(53,137,97,197),box(37,197,94,270),box(49,270,122,343),
        box(88,312,174,377),box(205,277,275,333),
        box(55,354,379,409),box(87,409,341,437)
    )
    // Oyster base/pearl never move, even while the lid is swinging shut.
    private val oysterBase=listOf(
        box(38,245,161,286),box(165,224,264,298),box(264,256,385,298),
        box(20,284,409,332),box(53,332,389,377),box(90,377,342,421)
    )
    private val oysterInside=listOf(
        box(153,28,278,71),box(93,65,319,109),box(43,108,369,158),
        box(51,158,407,200),box(129,200,434,241)
    )
    private val oysterOutside=listOf(
        box(160,211,291,245),box(80,245,373,282),box(23,282,426,324)
    )
    private fun project(b:PixelBox,scale:Float)=PixelBox(b.l,226f+(b.t-226f)*scale,b.r,226f+(b.b-226f)*scale)
    fun boxes(id:String,lidBucket:Int=0):List<PixelBox> = when(id){
        "premium_crystal"->crystal
        "premium_lantern"->lantern
        // Metal anchor and rocks are rigid, not the softly waving tentacles.
        "premium_anemone"->anchor
        "premium_oyster"->{
            val a=lidBucket.coerceIn(0,8)/8f
            val out=ArrayList<PixelBox>(14);out.addAll(oysterBase)
            if(a<.85f){
                val p=(a/.68f).coerceIn(0f,1f)
                val scale=kotlin.math.max(.08f,kotlin.math.cos(p*kotlin.math.PI.toFloat()*.5f))
                out.addAll(oysterInside.map{project(it,scale)})
            }
            if(a>.5f){
                val q=((a-.5f)/.5f).coerceIn(0f,1f)
                val scale=.12f+.88f*kotlin.math.sin(q*kotlin.math.PI.toFloat()*.5f)
                out.addAll(oysterOutside.map{project(it,scale)})
            }
            out
        }
        else->emptyList()
    }
    fun solids(index:Int,p:Placement,aspect:Float,z:Float,lidBucket:Int=0):List<AquariumDepth.Solid>{
        val span=DecorGeometry.size(p.id)*DecorHabitat.scale(p.id)
        fun x(px:Float)=p.x+(px/448f-.5f)*span
        fun y(py:Float)=p.y*aspect+(py/448f-.5f)*span
        return boxes(p.id,lidBucket).map{b->
            AquariumDepth.Solid(index,z,DecorGeometry.Box(x(b.l),y(b.t),x(b.r),y(b.b)))
        }
    }
    /** A conservative empty rectangle sampled inside the actual transparent
     * lantern aperture. The depth-facing body's whole envelope must fit. */
    fun lanternAperture(px:Float,py:Float,rx:Float,ry:Float)=
        px-rx>=166f&&px+rx<=286f&&py-ry>=288f&&py+ry<=439f
}
