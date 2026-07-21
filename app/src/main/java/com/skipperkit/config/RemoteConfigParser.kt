package com.skipperkit.config

import org.json.JSONArray
import org.json.JSONObject

/**
 * Parses the remote config JSON into [AppConfig]s using the built-in org.json
 * (no extra dependency). Pure and unit-testable.
 *
 * Schema:
 * {
 *   "version": 1,
 *   "apps": [
 *     {
 *       "packageName": "com.netflix.mediaclient",
 *       "locale": "en",
 *       "skipIntroViewIds": ["..."], "skipIntroLabels": ["..."],
 *       "skipRecapViewIds": ["..."], "skipRecapLabels": ["..."],
 *       "nextEpisodeViewIds": ["..."], "nextEpisodeLabels": ["..."],
 *       "enabled": true, "autoNextEnabled": false,
 *       "customButtons": [                          // optional — forward-compat
 *         {
 *           "key": "view/id-or-label:text",         // stable identity (≤256 chars)
 *           "name": "User-visible name",            // display name (≤50 chars)
 *           "viewIds": ["..."],                     // exact view-id matches
 *           "labels":  ["..."],                     // exact label matches
 *           "enabled": true                         // defaults true when absent
 *         }
 *       ]
 *     }
 *   ]
 * }
 *
 * Entries missing a packageName are skipped. Throws on structurally invalid JSON
 * (the caller treats that as a failed fetch and keeps the current configs).
 */
object RemoteConfigParser {

    private const val MAX_MATCHER_STRING = 256
    private const val MAX_MATCHER_LIST = 50
    private const val MAX_APPS = 50

    fun parse(json: String): List<AppConfig> {
        val root = JSONObject(json)
        val apps = root.optJSONArray("apps") ?: return emptyList()
        val limit = minOf(apps.length(), MAX_APPS)
        val result = ArrayList<AppConfig>(limit)
        for (i in 0 until limit) {
            val o = apps.optJSONObject(i) ?: continue
            val packageName = o.optString("packageName").trim()
            if (!isValidPackageName(packageName)) continue
            result.add(
                AppConfig(
                    packageName = packageName,
                    locale = o.optString("locale", "en"),
                    matchers = mapOf(
                        SkipTarget.SKIP_INTRO to o.matchSpec("skipIntro"),
                        SkipTarget.SKIP_RECAP to o.matchSpec("skipRecap"),
                        SkipTarget.NEXT_EPISODE to o.matchSpec("nextEpisode"),
                    ),
                    enabled = o.optBoolean("enabled", true),
                    autoNextEnabled = o.optBoolean("autoNextEnabled", false),
                    customButtons = o.customButtonList(),
                ),
            )
        }
        return result
    }

    /** Maps the wire field triple `<prefix>ViewIds/Labels/LabelPrefixes` to one [MatchSpec]. */
    private fun JSONObject.matchSpec(prefix: String): MatchSpec = MatchSpec(
        viewIds = stringList("${prefix}ViewIds"),
        labels = stringList("${prefix}Labels"),
        labelPrefixes = stringList("${prefix}LabelPrefixes"),
    )

    private fun JSONObject.stringList(key: String): List<String> {
        val arr: JSONArray = optJSONArray(key) ?: return emptyList()
        val limit = minOf(arr.length(), MAX_MATCHER_LIST)
        val out = ArrayList<String>(limit)
        for (i in 0 until limit) {
            val s = arr.optString(i, "").trim().take(MAX_MATCHER_STRING)
            if (s.isNotEmpty()) out.add(s)
        }
        return out
    }

    private fun JSONObject.customButtonList(): List<CustomButton> {
        val arr: JSONArray = optJSONArray("customButtons") ?: return emptyList()
        val out = ArrayList<CustomButton>(arr.length())
        for (i in 0 until arr.length()) {
            val o = arr.optJSONObject(i) ?: continue
            val key = o.optString("key", "").trim().take(256)
            if (key.isEmpty()) continue
            val name = o.optString("name", "").trim().take(50)
            if (name.isEmpty()) continue
            out.add(
                CustomButton(
                    key = key,
                    name = name,
                    // stringList already caps each entry at MAX_MATCHER_STRING.
                    viewIds = o.stringList("viewIds"),
                    labels = o.stringList("labels"),
                    enabled = o.optBoolean("enabled", true),
                ),
            )
        }
        return out
    }
}
