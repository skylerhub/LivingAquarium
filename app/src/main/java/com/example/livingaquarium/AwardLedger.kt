package com.example.livingaquarium

data class Award(val id:String,val name:String,val description:String,val target:Int,val progress:Int,val reward:Int)
data class AwardGroups(val ready:List<Award>,val progress:List<Award>,val completed:List<Award>){
    val total:Int get()=ready.size+progress.size+completed.size
    val earned:Int get()=ready.size+completed.size
    val readyGold:Int get()=ready.sumOf{it.reward}
}
data class AwardClaim(val count:Int,val reward:Int,val credited:Int){
    fun message()=when{
        count==0->"No rewards ready to claim"
        reward!=credited->"Claimed $count reward${if(count==1)"" else "s"} · +$credited gold (balance limit)"
        else->"Claimed $count reward${if(count==1)"" else "s"} · +$credited gold!"
    }
}

/** All eligibility and reward selection comes from current state, not UI cards.
 * Earned milestones remain earned even when a temporary care condition changes.
 */
object AwardLedger{
    fun earnedIds(awards:List<Award>)=awards.filter{it.progress>=it.target}.map{it.id}
    fun groups(awards:List<Award>,earned:Set<String>,claimed:Set<String>):AwardGroups{
        val rows=awards.distinctBy{it.id}.map{a->
            if(a.id in earned||a.id in claimed) a.copy(progress=maxOf(a.target,a.progress)) else a
        }
        val ready=rows.filter{it.id !in claimed&&it.progress>=it.target}
        val progress=rows.filter{it.id !in claimed&&it.progress<it.target}
            .sortedByDescending{it.progress.toFloat()/it.target.coerceAtLeast(1)}
        return AwardGroups(ready,progress,rows.filter{it.id in claimed})
    }
    fun toClaim(groups:AwardGroups,only:String?=null)=groups.ready.filter{only==null||it.id==only}
}
