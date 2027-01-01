package com.dizumenkov.prefgm

import android.content.SharedPreferences
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

internal class CheckpointStore(private val preferences:SharedPreferences) {
    fun load():PartySave? = PartySave.decode(preferences.getString("party_checkpoint",null))
    fun hasCheckpoint():Boolean=preferences.contains("party_checkpoint")
    suspend fun save(checkpoint:PartySave):Boolean=withContext(Dispatchers.IO) {
        runCatching {
            val raw=checkpoint.encode()
            require(PartySave.decode(raw)==checkpoint)
            val previous=preferences.getString("party_checkpoint",null)
            val editor=preferences.edit().putString("party_checkpoint",raw)
            if(PartySave.decode(previous)!=null)editor.putString("party_checkpoint_backup",previous)
            editor.commit()
        }.getOrDefault(false)
    }
    fun clear():Boolean=preferences.edit().remove("party_checkpoint").remove("party_checkpoint_backup").commit()
    fun restoreBackup():PartySave? {
        val raw=preferences.getString("party_checkpoint_backup",null)
        val restored=PartySave.decode(raw) ?: return null
        return if(preferences.edit().putString("party_checkpoint",raw).commit())restored else null
    }
}
