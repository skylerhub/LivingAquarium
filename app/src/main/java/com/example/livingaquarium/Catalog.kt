package com.example.livingaquarium

data class Item(val id:String,val name:String,val group:String,val level:Int,val price:Int,val rarity:String,val description:String,
                val color:Int=0,val speed:Float=.09f,val size:Float=.15f)
object Catalog {
    val fish=listOf(
        Item("0","Neon Tetra","Fish",1,50,"Common","A tiny, shimmering schooling fish.",0xff3ce8f6.toInt(),.13f,.105f),
        Item("1","Fancy Guppy","Fish",2,100,"Common","A colorful fan-tailed swimmer.",0xffffb64f.toInt(),.105f,.14f),
        Item("2","Royal Betta","Fish",4,250,"Uncommon","Graceful flowing fins with distinctive rarity patterns.",0xffb16ef9.toInt(),.065f,.18f),
        Item("3","Angelfish","Fish",6,450,"Rare","Tall fins and silver stripes.",0xffe4e7d7.toInt(),.075f,.17f),
        Item("4","Pearl Gourami","Fish",10,750,"Rare","Pearlescent spots and long delicate feelers. A graceful mid-to-upper swimmer.",0xffb8d4ce.toInt(),.071f,.17f),
        Item("5","Clownfish","Fish",8,500,"Rare","Orange reef fish with white bands.",0xffff8b40.toInt(),.095f,.16f),
        Item("6","Blue Tang","Fish",12,800,"Epic","Electric blue with a golden tail.",0xff407cfb.toInt(),.14f,.17f),
        Item("7","Cherry Shrimp","Fish",8,150,"Uncommon","A delicate bottom explorer.",0xffea6478.toInt(),.045f,.13f),
        Item("8","Golden Seahorse","Fish",14,1000,"Epic","An upright swimmer with a curled tail.",0xffe7b75b.toInt(),.047f,.16f),
        Item("9","Golden Discus","Fish",15,1500,"Epic","Radiant gold with turquoise markings.",0xfff4ce52.toInt(),.06f,.19f),
        Item("10","Lionfish","Fish",25,2200,"Legendary","Dramatic striped fins.",0xffd59364.toInt(),.06f,.21f),
        Item("11","Sapphire Koi","Fish",40,5000,"Legendary","A long, lustrous blue-and-white koi.",0xff67b9ed.toInt(),.09f,.22f),
        Item("12","Mandarin Dragonet","Fish",30,3000,"Legendary","Vivid swirling colors and fluttering fins. Hovers near the aquarium floor.",0xff35aec6.toInt(),.052f,.135f),
        Item("13","Moonlight Jelly","Fish",50,8000,"Legendary","A translucent drifting bell.",0xffb2c0fa.toInt(),.04f,.21f),
        Item("14","Imperial Butterfly Koi","Fish",40,5000,"Legendary","Supporter species · long flowing fins and five distinct color patterns.",0xffffa158.toInt(),.09f,.22f),
        Item("15","Emperor Angelfish","Fish",12,800,"Epic","Supporter species · elegant stripes and five distinctive color patterns.",0xff407cfb.toInt(),.12f,.17f)
    )
    val other=listOf(
        Item("food","Basic Flakes ×20","Food",1,30,"Common","Four flakes per serving."),
        Item("premium","Premium Pellets ×20","Food",9,80,"Rare","More XP and improved fullness."),
        Item("med_parasite","Parasite Treatment","Medicine",1,80,"Common","Game treatment for White Spot. One 3-minute course."),
        Item("med_fin","Fin Recovery","Medicine",1,120,"Common","Game treatment for Fin Rot. One 3-minute course."),
        Item("med_gill","Gill Treatment","Medicine",1,100,"Common","Game treatment for Gill Stress. One 3-minute course."),
        Item("med_recovery","Recovery Medicine","Medicine",1,150,"Common","Game treatment for Infection. One 3-minute course."),
        Item("med_digestive","Digestive Treatment","Medicine",1,60,"Common","Game treatment for Digestive Disorder. One 3-minute course."),
        Item("plant","Anubias","Decor",3,100,"Common","Rooted leaves sway independently with the current; small fish swim among them."),
        Item("wood","Bonsai Driftwood","Decor",5,250,"Uncommon","Natural branches where seahorses can rest."),
        Item("cave","Stone Cave","Decor",7,150,"Common","A mossy shelter where small fish and shrimp rest."),
        Item("coral","Rose Coral","Decor",10,350,"Rare","Detailed pink branches for small fish to explore."),
        Item("ruins","Ancient Ruins","Decor",15,800,"Epic","An ancient stone arch small fish can swim through."),
        Item("chest","Sunken Treasure","Decor",30,1600,"Legendary","Extends gold lifetime to 48h; two chests to 72h."),
        Item("tunnel","Hollow Driftwood Tunnel","Decor",9,400,"Rare","Small fish explore the hollow log and emerge from the other side."),
        Item("hammock","Leaf Hammock","Decor",6,200,"Uncommon","A broad natural leaf for bettas and guppies to rest on."),
        Item("ribbon","Ribbon Grass","Decor",3,150,"Common","Swaying ribbon leaves, anchored to either side."),
        Item("moss","Hanging Moss","Decor",8,300,"Uncommon","A soft curtain of moss drifting in the current."),
        Item("seafan","Sea Fan Coral","Decor",12,450,"Rare","Fine coral branches gently moving with the current."),
        Item("anemone","Sea Anemone","Decor",20,900,"Epic","Pearlescent tendrils sway along the side of the tank."),
        Item("filter","Water Filter","Gear",5,300,"Uncommon","Passively improves water quality."),
        Item("lamp","Moonlight Lamp","Gear",12,450,"Rare","Tap to switch the tank between daylight and violet-blue light."),
        Item("pump","Air Pump","Gear",18,600,"Epic","Tap to toggle bubbles, stronger plant currents and slower water decay."),
        Item("auto","Auto Feeder","Gear",20,1500,"Epic","Tap to dispense a serving. Optional automatic feeding every 35s."),
        Item("collector","Auto Gold Collector","Gear",25,1800,"Epic","Tap to suction existing gold. Optional automatic collection of new gold."),
        Item("premium_crystal","Mystic Crystal","Decor",1,0,"Supporter","Cyan and violet crystals glow independently in gentle cycles."),
        Item("premium_oyster","Pearl Oyster","Decor",1,0,"Supporter","A realistically hinged shell with a polished pearl that slowly closes and reopens."),
        Item("premium_lantern","Zen Lantern","Decor",1,0,"Supporter","Tap to light or extinguish its softly flickering flame. Small fish can pass through its lower arch."),
        Item("premium_anemone","Mystic Anemone","Decor",1,0,"Supporter","Soft pink tentacles drift gently in the water.")
    )
    const val DEFAULT_BACKGROUND="bg_classic"
    val backgrounds=listOf(
        Item(DEFAULT_BACKGROUND,"Classic Aquarium","Backgrounds",1,0,"Common","A tranquil planted aquarium with sunlight and sandy substrate."),
        Item("bg_amazon","Amazon River","Backgrounds",3,220,"Common","Emerald water, river roots and lush reeds."),
        Item("bg_reef","Coral Garden","Backgrounds",7,500,"Uncommon","Colorful branching coral and tropical blue water."),
        Item("bg_lagoon","Sapphire Lagoon","Backgrounds",12,850,"Rare","Sunlit turquoise water and pale rippling sand."),
        Item("bg_cave","Moonlit Cavern","Backgrounds",18,1250,"Epic","Slate cliffs, amethyst crystals and soft moonlight."),
        Item("bg_temple","Sunken Temple","Backgrounds",25,2000,"Epic","Ancient stone columns and submerged arches."),
        Item("bg_abyss","Luminous Abyss","Backgrounds",35,3200,"Legendary","Bioluminescent plants in deep violet water."),
        Item("bg_gold","Golden Sanctuary","Backgrounds",45,4500,"Legendary","Warm amber rays and ornate underwater ruins."),
        Item("bg_zen","Zen Sanctuary","Backgrounds",1,0,"Supporter","A peaceful Japanese-inspired underwater garden."),
        Item("bg_crystal","Crystal Paradise","Backgrounds",1,0,"Supporter","Glowing crystals in a pristine blue lagoon."),
        Item("bg_atlantis","Lost Atlantis","Backgrounds",1,0,"Supporter","Elaborate underwater ruins in golden sunlight.")
    )
    const val FREE_SPECIES=14
    const val FREE_BACKGROUNDS=8
    val supporterDecor=listOf("premium_crystal","premium_oyster","premium_lantern","premium_anemone")
    val supporterBackgrounds=listOf("bg_zen","bg_crystal","bg_atlantis")
    fun isPremium(id:String)=id in supporterDecor||id in supporterBackgrounds||id=="14"||id=="15"
    val all=fish+other+backgrounds
    fun get(id:String)=all.firstOrNull{it.id==id}
    fun threshold(level:Int)=100+5*(level-1)
    fun capacity(level:Int)= (10+((level-1)/5)*2).coerceAtMost(30)
    fun reward(level:Int)=Economy.levelReward(level)
}
