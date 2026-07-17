package com.skipperkit.config

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class RemoteConfigParserTest {

    @Test
    fun `parses a full app entry`() {
        val json = """
            {
              "version": 1,
              "apps": [
                {
                  "packageName": "com.netflix.mediaclient",
                  "locale": "en",
                  "skipIntroViewIds": ["skipCreditsButtonTestTag"],
                  "skipIntroLabels": ["Skip Intro"],
                  "skipRecapViewIds": ["skipCreditsButtonTestTag"],
                  "skipRecapLabels": ["Skip Recap"],
                  "nextEpisodeViewIds": ["NextEpisodeButtonTestTag"],
                  "nextEpisodeLabels": ["Next Episode"],
                  "enabled": true,
                  "autoNextEnabled": false
                }
              ]
            }
        """.trimIndent()

        val configs = RemoteConfigParser.parse(json)
        assertEquals(1, configs.size)
        val c = configs.first()
        assertEquals("com.netflix.mediaclient", c.packageName)
        assertEquals(listOf("skipCreditsButtonTestTag"), c.spec(SkipTarget.SKIP_INTRO).viewIds)
        assertEquals(listOf("Next Episode"), c.spec(SkipTarget.NEXT_EPISODE).labels)
        assertTrue(c.enabled)
    }

    @Test
    fun `applies defaults for missing optional fields`() {
        val json = """{ "apps": [ { "packageName": "com.x.y" } ] }"""
        val c = RemoteConfigParser.parse(json).single()
        assertEquals("en", c.locale)
        assertTrue(c.spec(SkipTarget.SKIP_INTRO).isEmpty)
        assertTrue(c.enabled)          // defaults true
        assertEquals(false, c.autoNextEnabled) // defaults false
    }

    @Test
    fun `skips entries without a package name`() {
        val json = """{ "apps": [ { "locale": "en" }, { "packageName": "com.ok" } ] }"""
        val configs = RemoteConfigParser.parse(json)
        assertEquals(listOf("com.ok"), configs.map { it.packageName })
    }

    @Test
    fun `skips entries with malformed package names`() {
        val json = """
            {
              "apps": [
                { "packageName": "not a package!" },
                { "packageName": "singleword" },
                { "packageName": "../etc/passwd" },
                { "packageName": "com.ok.app" }
              ]
            }
        """.trimIndent()
        val configs = RemoteConfigParser.parse(json)
        assertEquals(listOf("com.ok.app"), configs.map { it.packageName })
    }

    @Test
    fun `empty apps array yields empty list`() {
        assertTrue(RemoteConfigParser.parse("""{ "apps": [] }""").isEmpty())
    }

    @Test(expected = org.json.JSONException::class)
    fun `malformed json throws`() {
        RemoteConfigParser.parse("not json at all")
    }

    // ── customButtons parsing ─────────────────────────────────────────────────

    @Test
    fun `parses customButtons with all fields including enabled=false`() {
        val json = """
            {
              "apps": [
                {
                  "packageName": "com.example.app",
                  "customButtons": [
                    {
                      "key": "a/b",
                      "name": "Dismiss nag",
                      "viewIds": ["a/b"],
                      "labels": ["Maybe later"],
                      "enabled": false
                    }
                  ]
                }
              ]
            }
        """.trimIndent()
        val c = RemoteConfigParser.parse(json).single()
        assertEquals(1, c.customButtons.size)
        val btn = c.customButtons.first()
        assertEquals("a/b", btn.key)
        assertEquals("Dismiss nag", btn.name)
        assertEquals(listOf("a/b"), btn.viewIds)
        assertEquals(listOf("Maybe later"), btn.labels)
        assertEquals(false, btn.enabled)
    }

    @Test
    fun `customButton enabled defaults to true when field absent`() {
        val json = """
            {
              "apps": [
                {
                  "packageName": "com.example.app",
                  "customButtons": [
                    { "key": "x/y", "name": "Close", "viewIds": ["x/y"], "labels": [] }
                  ]
                }
              ]
            }
        """.trimIndent()
        val btn = RemoteConfigParser.parse(json).single().customButtons.single()
        assertEquals(true, btn.enabled)
    }

    @Test
    fun `customButton entries missing key or name are skipped`() {
        val json = """
            {
              "apps": [
                {
                  "packageName": "com.example.app",
                  "customButtons": [
                    { "name": "No key here", "viewIds": [], "labels": [] },
                    { "key": "k/v", "viewIds": [], "labels": [] },
                    { "key": "good/key", "name": "Valid", "viewIds": ["good/key"], "labels": [] }
                  ]
                }
              ]
            }
        """.trimIndent()
        val c = RemoteConfigParser.parse(json).single()
        assertEquals(1, c.customButtons.size)
        assertEquals("good/key", c.customButtons.first().key)
    }

    @Test
    fun `malformed customButtons array elements are skipped`() {
        val json = """
            {
              "apps": [
                {
                  "packageName": "com.example.app",
                  "customButtons": [
                    "not an object",
                    42,
                    { "key": "ok/key", "name": "Valid", "viewIds": [], "labels": [] }
                  ]
                }
              ]
            }
        """.trimIndent()
        val c = RemoteConfigParser.parse(json).single()
        assertEquals(1, c.customButtons.size)
        assertEquals("ok/key", c.customButtons.first().key)
    }

    @Test
    fun `config without customButtons field parses exactly as before`() {
        val json = """
            {
              "apps": [
                {
                  "packageName": "com.example.app",
                  "skipIntroViewIds": ["intro_btn"],
                  "enabled": true
                }
              ]
            }
        """.trimIndent()
        val c = RemoteConfigParser.parse(json).single()
        assertTrue(c.customButtons.isEmpty())
        assertEquals(listOf("intro_btn"), c.spec(SkipTarget.SKIP_INTRO).viewIds)
    }

    @Test
    fun `customButton strings are trimmed`() {
        val json = """
            {
              "apps": [
                {
                  "packageName": "com.example.app",
                  "customButtons": [
                    {
                      "key": "  a/b  ",
                      "name": "  Dismiss  ",
                      "viewIds": ["  a/b  "],
                      "labels": ["  Maybe later  "]
                    }
                  ]
                }
              ]
            }
        """.trimIndent()
        val btn = RemoteConfigParser.parse(json).single().customButtons.single()
        assertEquals("a/b", btn.key)
        assertEquals("Dismiss", btn.name)
        assertEquals(listOf("a/b"), btn.viewIds)
        assertEquals(listOf("Maybe later"), btn.labels)
    }

    @Test
    fun `customButton name is capped at 50 chars`() {
        val longName = "A".repeat(60)
        val json = """
            {
              "apps": [
                {
                  "packageName": "com.example.app",
                  "customButtons": [
                    { "key": "k", "name": "$longName", "viewIds": [], "labels": [] }
                  ]
                }
              ]
            }
        """.trimIndent()
        val btn = RemoteConfigParser.parse(json).single().customButtons.single()
        assertEquals(50, btn.name.length)
    }

    @Test
    fun `customButton key and viewId and label strings are capped at 256 chars`() {
        val long = "B".repeat(300)
        val json = """
            {
              "apps": [
                {
                  "packageName": "com.example.app",
                  "customButtons": [
                    { "key": "$long", "name": "Valid", "viewIds": ["$long"], "labels": ["$long"] }
                  ]
                }
              ]
            }
        """.trimIndent()
        val btn = RemoteConfigParser.parse(json).single().customButtons.single()
        assertEquals(256, btn.key.length)
        assertEquals(256, btn.viewIds.single().length)
        assertEquals(256, btn.labels.single().length)
    }

    // ── M-1 / M-2: matcher string + array caps, and apps array cap ───────────

    @Test
    fun parse_truncatesMatcherStringToMaxLength() {
        val longLabel = "x".repeat(500)
        val json = """
            {"version":1,"apps":[{
              "packageName":"com.example.app",
              "skipIntroLabels":["$longLabel"]
            }]}
        """.trimIndent()

        val result = RemoteConfigParser.parse(json)

        val labels = result.single().matchers[SkipTarget.SKIP_INTRO]!!.labels
        assertEquals(1, labels.size)
        assertEquals(256, labels.single().length)
    }

    @Test
    fun parse_capsMatcherArrayAt50Entries() {
        val labels = (1..100).joinToString(",") { "\"label$it\"" }
        val json = """
            {"version":1,"apps":[{
              "packageName":"com.example.app",
              "skipIntroLabels":[$labels]
            }]}
        """.trimIndent()

        val result = RemoteConfigParser.parse(json)

        val stored = result.single().matchers[SkipTarget.SKIP_INTRO]!!.labels
        assertEquals(50, stored.size)
        assertEquals("label1", stored.first())
        assertEquals("label50", stored.last())
    }

    @Test
    fun parse_capsAppsArrayAt50Entries() {
        val apps = (1..60).joinToString(",") { i ->
            """{"packageName":"com.example.app$i"}"""
        }
        val json = "{\"version\":1,\"apps\":[$apps]}"

        val result = RemoteConfigParser.parse(json)

        assertEquals(50, result.size)
        assertEquals("com.example.app1", result.first().packageName)
        assertEquals("com.example.app50", result.last().packageName)
    }
}
