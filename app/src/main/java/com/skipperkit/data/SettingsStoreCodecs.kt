package com.skipperkit.data

import com.skipperkit.config.CustomButton
import com.skipperkit.config.SkipTarget
import com.skipperkit.discovery.DiscoveredEntry
import com.skipperkit.settings.TaughtApp
import org.json.JSONArray
import org.json.JSONObject

internal object SettingsStoreCodecs {

    fun entriesToJson(entries: List<DiscoveredEntry>): String {
        val arr = JSONArray()
        entries.forEach { e ->
            arr.put(
                JSONObject()
                    .put("packageName", e.packageName)
                    .put("target", e.target.name)
                    .put("viewId", e.viewId ?: JSONObject.NULL)
                    .put("label", e.label ?: JSONObject.NULL),
            )
        }
        return arr.toString()
    }

    fun parseEntries(json: String): List<DiscoveredEntry> = runCatching {
        val arr = JSONArray(json)
        (0 until arr.length()).mapNotNull { i ->
            val o = arr.optJSONObject(i) ?: return@mapNotNull null
            val target = runCatching { SkipTarget.valueOf(o.optString("target")) }.getOrNull()
                ?: return@mapNotNull null
            DiscoveredEntry(
                packageName = o.optString("packageName"),
                target = target,
                viewId = o.optString("viewId").ifEmpty { null }.takeUnless { o.isNull("viewId") },
                label = o.optString("label").ifEmpty { null }.takeUnless { o.isNull("label") },
            )
        }
    }.getOrDefault(emptyList())

    fun keysToJson(keys: Set<String>): String =
        JSONArray().apply { keys.forEach { put(it) } }.toString()

    fun parseKeys(json: String): Set<String> = runCatching {
        val arr = JSONArray(json)
        (0 until arr.length()).map { arr.getString(it) }.toSet()
    }.getOrDefault(emptySet())

    fun taughtAppsToJson(apps: List<TaughtApp>): String {
        val arr = JSONArray()
        apps.forEach { arr.put(JSONObject().put("packageName", it.packageName).put("displayName", it.displayName)) }
        return arr.toString()
    }

    fun parseTaughtApps(json: String): List<TaughtApp> = runCatching {
        val arr = JSONArray(json)
        (0 until arr.length()).mapNotNull { i ->
            val o = arr.optJSONObject(i) ?: return@mapNotNull null
            val pkg = o.optString("packageName")
            if (pkg.isEmpty()) return@mapNotNull null
            TaughtApp(pkg, o.optString("displayName", pkg))
        }
    }.getOrDefault(emptyList())

    fun customButtonsToJson(map: Map<String, List<CustomButton>>): String {
        val root = JSONObject()
        map.forEach { (pkg, buttons) ->
            val arr = JSONArray()
            buttons.forEach { b ->
                val viewIds = JSONArray()
                b.viewIds.forEach { viewIds.put(it.take(256)) }
                val labels = JSONArray()
                b.labels.forEach { labels.put(it.take(256)) }
                arr.put(
                    JSONObject()
                        .put("key", b.key.take(256))
                        .put("name", b.name.take(256))
                        .put("viewIds", viewIds)
                        .put("labels", labels)
                        .put("enabled", b.enabled),
                )
            }
            root.put(pkg, arr)
        }
        return root.toString()
    }

    fun parseCustomButtons(json: String): Map<String, List<CustomButton>> = runCatching {
        val root = JSONObject(json)
        val result = mutableMapOf<String, List<CustomButton>>()
        root.keys().forEach { pkg ->
            val arr = root.optJSONArray(pkg) ?: return@forEach
            val buttons = (0 until minOf(arr.length(), 50)).mapNotNull { i ->
                val o = arr.optJSONObject(i) ?: return@mapNotNull null
                val key = o.optString("key").take(256).ifEmpty { return@mapNotNull null }
                val name = o.optString("name").take(256).ifEmpty { return@mapNotNull null }
                val viewIds = o.optJSONArray("viewIds")
                    ?.let { a -> (0 until a.length()).map { a.getString(it).take(256) } }
                    ?: emptyList()
                val labels = o.optJSONArray("labels")
                    ?.let { a -> (0 until a.length()).map { a.getString(it).take(256) } }
                    ?: emptyList()
                val enabled = o.optBoolean("enabled", true)
                CustomButton(key = key, name = name, viewIds = viewIds, labels = labels, enabled = enabled)
            }
            result[pkg] = buttons
        }
        result
    }.getOrDefault(emptyMap())
}
