// DeadEye — Config.kt
package com.deadeye

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

data class Profile(
    var espEnabled: Boolean = true,
    var aimEnabled: Boolean = true,
    var triggerEnabled: Boolean = true,
    var fovRadius: Float = 180f,
    var smoothMs: Long = 220L,
    var jitterPx: Float = 6f
)

object Config {

    private const val FILE_NAME = "deadeye_config.json"
    private const val SLOT_COUNT = 3

    @Volatile var activeSlot: Int = 0
    @Volatile var active: Profile = Profile()

    private val profiles: Array<Profile> = Array(SLOT_COUNT) { Profile() }

    fun load(context: Context) {
        val f = File(context.filesDir, FILE_NAME)
        if (!f.exists()) return

        runCatching {
            val root = JSONObject(f.readText())
            activeSlot = root.optInt("activeSlot", 0).coerceIn(0, SLOT_COUNT - 1)
            val arr = root.optJSONArray("profiles") ?: return@runCatching

            for (i in 0 until minOf(arr.length(), SLOT_COUNT)) {
                val o = arr.getJSONObject(i)
                profiles[i] = Profile(
                    espEnabled = o.optBoolean("espEnabled", true),
                    aimEnabled = o.optBoolean("aimEnabled", true),
                    triggerEnabled = o.optBoolean("triggerEnabled", true),
                    fovRadius = o.optDouble("fovRadius", 180.0).toFloat(),
                    smoothMs = o.optLong("smoothMs", 220L),
                    jitterPx = o.optDouble("jitterPx", 6.0).toFloat()
                )
            }
            active = profiles[activeSlot]
        }
    }

    fun save(context: Context) {
        profiles[activeSlot] = active
        val arr = JSONArray()
        for (p in profiles) {
            arr.put(JSONObject().apply {
                put("espEnabled", p.espEnabled)
                put("aimEnabled", p.aimEnabled)
                put("triggerEnabled", p.triggerEnabled)
                put("fovRadius", p.fovRadius.toDouble())
                put("smoothMs", p.smoothMs)
                put("jitterPx", p.jitterPx.toDouble())
            })
        }
        val root = JSONObject().apply {
            put("activeSlot", activeSlot)
            put("profiles", arr)
        }
        runCatching {
            File(context.filesDir, FILE_NAME).writeText(root.toString(2))
        }
    }

    fun switchSlot(context: Context, slot: Int) {
        if (slot !in 0 until SLOT_COUNT) return
        profiles[activeSlot] = active
        activeSlot = slot
        active = profiles[slot]
        save(context)
    }
}
