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
    // Nine pose buckets, each measured from the union of its actual rendered silhouettes.
    // Adjacent rectangular strips are merged; empty water outside the shell is not solid.
    private val oysterPoses=listOf(
        listOf( // pose 0: 13 rigid strips
            box(75,100,249,124),box(50,124,324,149),box(75,149,398,174),box(75,174,423,199),
            box(100,199,423,224),box(149,224,448,249),box(174,249,423,274),box(50,274,398,299),
            box(0,299,373,324),box(25,324,398,348),box(50,348,398,373),box(75,373,373,398),
            box(124,398,348,423)
        ),
        listOf( // pose 1: 13 rigid strips
            box(100,100,224,124),box(50,124,324,149),box(50,149,373,174),box(50,174,398,199),
            box(75,199,423,224),box(124,224,423,249),box(174,249,423,274),box(50,274,398,299),
            box(0,299,373,324),box(25,324,398,348),box(50,348,398,373),box(75,373,373,398),
            box(124,398,348,423)
        ),
        listOf( // pose 2: 12 rigid strips
            box(75,124,299,149),box(25,149,348,174),box(50,174,373,199),box(50,199,398,224),
            box(124,224,423,249),box(149,249,423,274),box(50,274,423,299),box(0,299,373,324),
            box(25,324,398,348),box(50,348,398,373),box(75,373,373,398),box(124,398,348,423)
        ),
        listOf( // pose 3: 12 rigid strips
            box(124,124,224,149),box(50,149,299,174),box(25,174,348,199),box(25,199,398,224),
            box(50,224,398,249),box(149,249,423,274),box(50,274,423,299),box(0,299,373,324),
            box(25,324,398,348),box(50,348,398,373),box(75,373,373,398),box(124,398,348,423)
        ),
        listOf( // pose 4: 11 rigid strips
            box(100,149,249,174),box(25,174,324,199),box(25,199,373,224),box(50,224,398,249),
            box(124,249,423,274),box(50,274,423,299),box(0,299,398,324),box(25,324,398,348),
            box(50,348,398,373),box(75,373,373,398),box(124,398,348,423)
        ),
        listOf( // pose 5: 10 rigid strips
            box(50,174,299,199),box(25,199,348,224),box(25,224,373,249),box(25,249,398,274),
            box(50,274,423,299),box(0,299,423,324),box(25,324,398,348),box(50,348,398,373),
            box(75,373,373,398),box(124,398,348,423)
        ),
        listOf( // pose 6: 10 rigid strips
            box(149,174,224,199),box(50,199,299,224),box(25,224,348,249),box(0,249,373,274),
            box(25,274,398,299),box(0,299,423,324),box(25,324,398,348),box(50,348,398,373),
            box(75,373,373,398),box(124,398,348,423)
        ),
        listOf( // pose 7: 8 rigid strips
            box(100,199,274,224),box(50,224,324,249),box(0,249,373,274),box(0,274,398,324),
            box(25,324,423,348),box(50,348,398,373),box(75,373,373,398),box(124,398,348,423)
        ),
        listOf( // pose 8: 9 rigid strips
            box(149,199,174,224),box(75,224,299,249),box(25,249,348,274),box(0,274,373,299),
            box(0,299,398,324),box(25,324,398,348),box(50,348,398,373),box(75,373,373,398),
            box(124,398,348,423)
        )
    )
    fun boxes(id:String,lidBucket:Int=0):List<PixelBox> = when(id){
        "premium_crystal"->crystal
        "premium_lantern"->lantern
        // Metal anchor and rocks are rigid, not the softly waving tentacles.
        "premium_anemone"->anchor
        "premium_oyster"->oysterPoses[lidBucket.coerceIn(0,8)]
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
