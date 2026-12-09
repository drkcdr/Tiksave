package com.example.tiktoksaver

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

class LinkStore(context: Context) {
    private val prefs =
        context.getSharedPreferences("saved_links", Context.MODE_PRIVATE)

    fun all(): MutableList<LinkItem> {
        val arr = JSONArray(prefs.getString("items", "[]") ?: "[]")
        val out = mutableListOf<LinkItem>()

        for (i in 0 until arr.length()) {
            val o = arr.getJSONObject(i)
            out.add(
                LinkItem(
                    o.optString("id"),
                    o.optString("url"),
                    o.optLong("addedAt"),
                    o.optString("status", "Saved"),
                    o.optString("username"),
                    o.optString("videoId"),
                    o.optString("filename"),
                    o.optLong("downloadId", 0L)
                )
            )
        }

        return out.sortedByDescending { it.addedAt }.toMutableList()
    }

    fun add(url: String): Boolean {
        if (!isTikTokUrl(url)) return false

        val items = all()
        if (items.any { it.url == url }) return false

        items.add(
            LinkItem(
                UUID.randomUUID().toString(),
                url,
                System.currentTimeMillis()
            )
        )

        save(items)
        return true
    }

    fun update(item: LinkItem) {
        val items = all()
        val i = items.indexOfFirst { it.id == item.id }

        if (i >= 0) {
            items[i] = item
            save(items)
        }
    }

    fun delete(ids: Set<String>) {
        save(all().filterNot { it.id in ids })
    }

    fun clearDownloaded(): Int {
        val items = all()
        val remaining = items.filterNot { it.status == "Downloaded" }
        val removed = items.size - remaining.size
        save(remaining)
        return removed
    }

    private fun save(items: List<LinkItem>) {
        val a = JSONArray()

        items.forEach { x ->
            a.put(JSONObject().apply {
                put("id", x.id)
                put("url", x.url)
                put("addedAt", x.addedAt)
                put("status", x.status)
                put("username", x.username)
                put("videoId", x.videoId)
                put("filename", x.filename)
                put("downloadId", x.downloadId)
            })
        }

        prefs.edit().putString("items", a.toString()).apply()
    }

    companion object {
        fun isTikTokUrl(s: String): Boolean = runCatching {
            val u = java.net.URI(s.trim())
            u.scheme == "https" &&
                (u.host == "tiktok.com" || u.host?.endsWith(".tiktok.com") == true)
        }.getOrDefault(false)

        fun extract(text: String?): String? {
            if (text.isNullOrBlank()) return null

            val found = Regex(
                "https?://[^\\s]+",
                RegexOption.IGNORE_CASE
            ).find(text)?.value ?: return null

            val cleaned = found.trimEnd('.', ',', ')', ']', '>')
            return cleaned.takeIf { isTikTokUrl(it) }
        }
    }
}
