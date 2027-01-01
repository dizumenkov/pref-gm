package com.dizumenkov.prefgm

import androidx.test.platform.app.InstrumentationRegistry
import com.dizumenkov.prefgm.engine.*
import com.dizumenkov.prefgm.model.*
import com.dizumenkov.prefgm.scoring.*
import kotlinx.coroutines.runBlocking
import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Test

class PartyPersistenceTest {
    private val settings=GameSettings(GameVariant.SOCHI,3,10,List(2){BotSettings("Bot",Difficulty.MEDIUM)})
    private val result=RoundResult.Raspass(LowTrickResult(LowTrickMode.RASPASS,null,mapOf(0 to 0,1 to 4,2 to 6)))
    @Test fun roundTripAndLegacy() {
        val p=SessionScorePolicy(rulesRevision=4,tenCheck=true,keepRaspassDealer=true,talonPremium=true,allowWithdraw=true,
            firstMoveClosed=true,returnHighWhist=true,raspassExit=RaspassExitPolicy(RaspassExit.HARD,zeroExits=true))
        val saved=PartySave(settings,p,listOf(result),2)
        assertEquals(saved,PartySave.decode(saved.encode()))
        val legacy=PartySave(settings,SessionScorePolicy(rulesRevision=2),listOf(result),0)
        val j=JSONObject(legacy.encode())
        for(k in listOf("tenCheck","keepDealer","talonPremium","allowWithdraw","firstMoveClosed","returnHighWhist","zeroExits"))j.remove(k)
        assertEquals(legacy,PartySave.decode(j.toString()))
        assertNull(PartySave.decode(JSONObject(saved.encode()).put("count",4).toString()))
        assertNull(PartySave.decode(JSONObject(saved.encode()).put("rulesRevision",999).toString()))
        val bad=JSONObject(saved.encode())
        bad.getJSONArray("results").getJSONObject(0).getJSONObject("tricks").put("1","3")
        assertNull(PartySave.decode(bad.toString()))
    }
    @Test fun backupAndCorruptSave()=runBlocking {
        val context=InstrumentationRegistry.getInstrumentation().targetContext
        val prefs=context.getSharedPreferences("checkpoint_test",0)
        prefs.edit().clear().commit()
        try {
            val store=CheckpointStore(prefs)
            val one=PartySave(settings,SessionScorePolicy(rulesRevision=4),listOf(result),0)
            val two=one.copy(results=listOf(result,result),nextDealer=1)
            assertTrue(store.save(one))
            assertTrue(store.save(two))
            assertEquals(two,store.load())
            prefs.edit().putString("party_checkpoint","{broken").commit()
            assertNull(store.load())
            assertEquals(one,store.restoreBackup())
            assertEquals(one,store.load())
            assertTrue(store.clear())
            assertFalse(store.hasCheckpoint())
        } finally { prefs.edit().clear().commit() }
        Unit
    }
}
