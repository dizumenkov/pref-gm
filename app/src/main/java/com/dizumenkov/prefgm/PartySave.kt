package com.dizumenkov.prefgm

import com.dizumenkov.prefgm.model.*
import com.dizumenkov.prefgm.engine.*
import com.dizumenkov.prefgm.scoring.*
import org.json.JSONObject
import org.json.JSONArray

internal data class PartySave(val settings:GameSettings,val policy:SessionScorePolicy,val results:List<RoundResult>,val nextDealer:Int) {
    fun encode():String {
        fun map(values:Map<Int,*>):JSONObject=JSONObject().apply { values.forEach { (k,v)->put(k.toString(),v.toString()) } }
        return JSONObject().apply {
            put("version",1);put("variant",settings.variant.name);put("count",settings.playerCount);put("limit",settings.pulyaLimit)
            put("stalingrad",settings.stalingrad);put("misere",settings.misereOverbiddable);put("dealer",nextDealer);put("raspassTalon",settings.raspassTalon)
            put("bots",JSONArray().apply { settings.opponents.forEach { b->put(JSONObject().put("name",b.name).put("difficulty",b.difficulty.name).put("risk",b.riskLevel).put("depth",b.analysisDepth)) } })
            put("responsibility",policy.responsibility.name);put("distribution",policy.distribution.name)
            put("initial",policy.raspass.initial);put("maximum",policy.raspass.maximum);put("progression",policy.raspass.progression.name);put("closure",policy.experimentalClosure);put("finishAtLimit",policy.finishAtLimit);put("rulesRevision",policy.rulesRevision)
            put("exitLevel",policy.raspassExit.level.name);put("exitMade",policy.raspassExit.requireMade);put("exitWhist",policy.raspassExit.requireWhist);put("exitMisere",policy.raspassExit.misereExits);put("highWhist",policy.highWhist.name);put("zeroExits",policy.raspassExit.zeroExits)
            put("tenCheck",policy.tenCheck);put("keepDealer",policy.keepRaspassDealer);put("talonPremium",policy.talonPremium);put("allowWithdraw",policy.allowWithdraw);put("firstMoveClosed",policy.firstMoveClosed);put("returnHighWhist",policy.returnHighWhist)
            put("results",JSONArray().apply { results.forEach { result ->
                put(JSONObject().apply {
                    when(result) {
                        is RoundResult.Ordinary -> { val d=result.result;put("kind","ordinary");put("declarer",d.declarer);put("contract",d.contract.tricks);put("strain",d.contract.strain.name);put("tricks",map(d.tricks));put("defense",map(d.defenseChoices));put("conceded",d.conceded);put("withdrawn",d.withdrawn);put("premiumUnits",d.talonPremiumUnits) }
                        is RoundResult.Misere -> { put("kind","misere");put("declarer",requireNotNull(result.result.declarer));put("tricks",map(result.result.tricks)) }
                        is RoundResult.Raspass -> { put("kind","raspass");put("tricks",map(result.result.tricks)) }
                    }
                })
            } })
        }.toString()
    }
    companion object {
        fun decode(raw:String?,allowEmpty:Boolean=false):PartySave? = runCatching {
            val j=JSONObject(requireNotNull(raw));require(j.getInt("version")==1)
            val bots=j.getJSONArray("bots")
            val settings=GameSettings(GameVariant.valueOf(j.getString("variant")),j.getInt("count"),j.getInt("limit"),
                (0 until bots.length()).map { i-> val b=bots.getJSONObject(i);BotSettings(b.getString("name"),Difficulty.valueOf(b.getString("difficulty")),b.getInt("risk"),b.getInt("depth")) },j.getBoolean("stalingrad"),j.getBoolean("misere"),j.optBoolean("raspassTalon",false))
            val policy=SessionScorePolicy(WhistResponsibility.valueOf(j.getString("responsibility")),WhistDistribution.valueOf(j.getString("distribution")),RaspassPolicy(j.getInt("initial"),RaspassProgression.valueOf(j.getString("progression")),j.getInt("maximum")),j.getBoolean("closure"),j.optBoolean("finishAtLimit",j.getBoolean("closure")),j.optInt("rulesRevision",1),RaspassExitPolicy(RaspassExit.valueOf(j.optString("exitLevel",RaspassExit.SIMPLE.name)),j.optBoolean("exitMade",false),j.optBoolean("exitWhist",false),j.optBoolean("exitMisere",true),j.optBoolean("zeroExits",false)),HighWhistRule.valueOf(j.optString("highWhist",HighWhistRule.SECOND.name)),j.optBoolean("tenCheck",false),j.optBoolean("keepDealer",false),j.optBoolean("talonPremium",false),j.optBoolean("allowWithdraw",false),j.optBoolean("firstMoveClosed",false),j.optBoolean("returnHighWhist",false))
            val array=j.getJSONArray("results")
            val results=(0 until array.length()).map { i->
                val d=array.getJSONObject(i);val t=d.getJSONObject("tricks");val tricks=t.keys().asSequence().associate { it.toInt() to t.getString(it).toInt() }
                require(tricks.keys.all { it in 0 until settings.playerCount } && tricks.values.all { it in 0..10 })
                when(d.getString("kind")) {
                    "ordinary" -> { val f=d.getJSONObject("defense");RoundResult.Ordinary(DealResult(d.getInt("declarer"),Contract(d.getInt("contract"),Strain.valueOf(d.getString("strain"))),tricks,f.keys().asSequence().associate { it.toInt() to DefenseChoice.valueOf(f.getString(it)) },d.getBoolean("conceded"),d.optBoolean("withdrawn",false),d.optInt("premiumUnits",0))) }
                    "misere" -> RoundResult.Misere(LowTrickResult(LowTrickMode.MISERE,d.getInt("declarer"),tricks))
                    "raspass" -> RoundResult.Raspass(LowTrickResult(LowTrickMode.RASPASS,null,tricks))
                    else -> error("Unknown result")
                }
            }
            val dealer=j.getInt("dealer");require(dealer in 0 until settings.playerCount && (allowEmpty || results.isNotEmpty()))
            requireNotNull(SessionScoring.preview(settings,results,policy))
            PartySave(settings,policy,results,dealer)
        }.getOrNull()
    }
}
