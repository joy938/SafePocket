package com.joy.safepocket

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

data class VaultItem(
    val id: Long,
    var title: String,
    var category: String,
    var value: String,
    var updated: Long
)

object VaultStore {
    private fun file(ctx: Context) = File(ctx.filesDir, "vault.json")

    fun load(ctx: Context): ArrayList<VaultItem> {
        val out = ArrayList<VaultItem>()
        val f = file(ctx)
        if (!f.exists()) return out
        try {
            val arr = JSONArray(f.readText())
            for (i in 0 until arr.length()) {
                val o = arr.getJSONObject(i)
                out.add(
                    VaultItem(
                        o.getLong("id"),
                        o.optString("title", ""),
                        o.optString("category", "লিংক"),
                        o.optString("value", ""),
                        o.optLong("updated", 0L)
                    )
                )
            }
        } catch (_: Exception) {
        }
        return out
    }

    fun save(ctx: Context, list: List<VaultItem>) {
        val arr = JSONArray()
        for (item in list) {
            val o = JSONObject()
            o.put("id", item.id)
            o.put("title", item.title)
            o.put("category", item.category)
            o.put("value", item.value)
            o.put("updated", item.updated)
            arr.put(o)
        }
        val tmp = File(ctx.filesDir, "vault.json.tmp")
        tmp.writeText(arr.toString())
        tmp.renameTo(file(ctx))
    }
}
