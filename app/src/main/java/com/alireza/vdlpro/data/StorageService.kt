package com.alireza.vdlpro.data

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

class StorageService(context: Context) {
    private val prefs = context.getSharedPreferences("vdl_pro_prefs", Context.MODE_PRIVATE)

    fun isDarkTheme(): Boolean = prefs.getBoolean("is_dark", false)
    fun setDarkTheme(dark: Boolean) = prefs.edit().putBoolean("is_dark", dark).apply()

    fun getLanguage(): AppLanguage {
        val code = prefs.getString("lang", "fa") ?: "fa"
        return if (code == "en") AppLanguage.EN else AppLanguage.FA
    }

    fun setLanguage(lang: AppLanguage) = prefs.edit().putString("lang", lang.code).apply()

    fun getFontScale(): Float = prefs.getFloat("font_scale", 1.0f).coerceIn(0.85f, 1.30f)
    fun setFontScale(scale: Float) = prefs.edit().putFloat("font_scale", scale.coerceIn(0.85f, 1.30f)).apply()

    fun getDefaultQuality(): String = prefs.getString("default_quality", "1080p") ?: "1080p"
    fun setDefaultQuality(q: String) = prefs.edit().putString("default_quality", q).apply()

    fun getEngineVersion(): String = prefs.getString("engine_version", "v1.0.0 - Core") ?: "v1.0.0 - Core"
    fun setEngineVersion(v: String) = prefs.edit().putString("engine_version", v).apply()

    fun getEngineLastCheck(): String = prefs.getString("engine_last_check", "-") ?: "-"
    fun setEngineLastCheck(t: String) = prefs.edit().putString("engine_last_check", t).apply()

    fun getHistory(): List<HistoryEntry> {
        val raw = prefs.getString("history_json", "[]") ?: "[]"
        val arr = runCatching { JSONArray(raw) }.getOrNull() ?: return emptyList()
        val list = mutableListOf<HistoryEntry>()
        for (i in 0 until arr.length()) {
            val obj = arr.optJSONObject(i) ?: continue
            list.add(
                HistoryEntry(
                    id = obj.optString("id"),
                    title = obj.optString("title"),
                    sourceUrl = obj.optString("sourceUrl"),
                    qualityLabel = obj.optString("qualityLabel"),
                    timestampText = obj.optString("timestampText"),
                    status = obj.optString("status")
                )
            )
        }
        return list
    }

    fun saveHistory(entries: List<HistoryEntry>) {
        val arr = JSONArray()
        entries.take(50).forEach { e ->
            arr.put(
                JSONObject().apply {
                    put("id", e.id)
                    put("title", e.title)
                    put("sourceUrl", e.sourceUrl)
                    put("qualityLabel", e.qualityLabel)
                    put("timestampText", e.timestampText)
                    put("status", e.status)
                }
            )
        }
        prefs.edit().putString("history_json", arr.toString()).apply()
    }
}
