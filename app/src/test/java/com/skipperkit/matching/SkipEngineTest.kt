package com.skipperkit.matching

import com.skipperkit.config.AppConfig
import com.skipperkit.config.CustomButton
import com.skipperkit.config.MatchSpec
import com.skipperkit.config.SkipTarget
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SkipEngineTest {

    private val pkg = "com.netflix.mediaclient"

    private fun config(
        enabled: Boolean = true,
        autoNext: Boolean = false,
    ) = AppConfig(
        packageName = pkg,
        locale = "en",
        matchers = mapOf(
            SkipTarget.SKIP_INTRO to MatchSpec(
                viewIds = listOf("skipCreditsButtonTestTag"),
                labels = listOf("SKIP INTRO"),
            ),
            SkipTarget.SKIP_RECAP to MatchSpec(
                viewIds = listOf("skipCreditsButtonTestTag"),
                labels = listOf("SKIP RECAP"),
            ),
            SkipTarget.NEXT_EPISODE to MatchSpec(
                viewIds = listOf("NextEpisodeButtonTestTag"),
                labels = listOf("Next Episode"),
            ),
        ),
        enabled = enabled,
        autoNextEnabled = autoNext,
    )

    private fun skipButton(): FakeNode {
        val text = FakeNode(text = "SKIP INTRO")
        val button = FakeNode(viewId = "skipCreditsButtonTestTag", isClickable = true, children = listOf(text))
        return FakeNode(children = listOf(FakeNode(text = "Audio & Subtitles"), button))
    }

    private fun fixedClock(timeRef: LongArray) = { timeRef[0] }

    @Test
    fun `clicks the skip button`() {
        val now = longArrayOf(10_000)
        val engine = SkipEngine(clock = fixedClock(now))
        val result = engine.onTree(pkg, skipButton(), config())
        assertEquals(SkipEngine.Result.Clicked(SkipTarget.SKIP_INTRO, "SKIP_INTRO"), result)
    }

    @Test
    fun `second pass within debounce window is suppressed`() {
        val now = longArrayOf(10_000)
        val engine = SkipEngine(debounceMs = 1500, clock = fixedClock(now))

        assertTrue(engine.onTree(pkg, skipButton(), config()) is SkipEngine.Result.Clicked)

        now[0] = 11_000 // +1000ms, still inside 1500ms window
        assertEquals(SkipEngine.Result.Debounced, engine.onTree(pkg, skipButton(), config()))
    }

    @Test
    fun `click allowed again after debounce window passes`() {
        val now = longArrayOf(10_000)
        val engine = SkipEngine(debounceMs = 1500, clock = fixedClock(now))

        assertTrue(engine.onTree(pkg, skipButton(), config()) is SkipEngine.Result.Clicked)

        now[0] = 12_000 // +2000ms, past the window
        assertTrue(engine.onTree(pkg, skipButton(), config()) is SkipEngine.Result.Clicked)
    }

    @Test
    fun `debounce is per package`() {
        val now = longArrayOf(10_000)
        val engine = SkipEngine(debounceMs = 1500, clock = fixedClock(now))

        engine.onTree(pkg, skipButton(), config())
        // A different package is not blocked by Netflix's recent action.
        val prime = "com.amazon.avod.thirdpartyclient"
        val result = engine.onTree(prime, skipButton(), config().copy(packageName = prime))
        assertTrue(result is SkipEngine.Result.Clicked)
    }

    @Test
    fun `retainPackages evicts debounce state for removed packages`() {
        val now = longArrayOf(10_000)
        val engine = SkipEngine(debounceMs = 1500, clock = fixedClock(now))

        assertTrue(engine.onTree(pkg, skipButton(), config()) is SkipEngine.Result.Clicked)

        // Package removed from scope: its debounce entry must not linger.
        engine.retainPackages(emptySet())
        assertTrue(engine.onTree(pkg, skipButton(), config()) is SkipEngine.Result.Clicked)
    }

    @Test
    fun `retainPackages keeps debounce state for retained packages`() {
        val now = longArrayOf(10_000)
        val engine = SkipEngine(debounceMs = 1500, clock = fixedClock(now))

        assertTrue(engine.onTree(pkg, skipButton(), config()) is SkipEngine.Result.Clicked)

        engine.retainPackages(setOf(pkg))
        now[0] = 11_000 // still inside the window
        assertEquals(SkipEngine.Result.Debounced, engine.onTree(pkg, skipButton(), config()))
    }

    @Test
    fun `disabled config is skipped`() {
        val engine = SkipEngine(clock = { 0L })
        assertEquals(SkipEngine.Result.Skipped, engine.onTree(pkg, skipButton(), config(enabled = false)))
    }

    @Test
    fun `null root is skipped`() {
        val engine = SkipEngine(clock = { 0L })
        assertEquals(SkipEngine.Result.Skipped, engine.onTree(pkg, null, config()))
    }

    @Test
    fun `no match returns NoMatch and does not arm debounce`() {
        val now = longArrayOf(10_000)
        val engine = SkipEngine(clock = fixedClock(now))
        val emptyTree = FakeNode(children = listOf(FakeNode(text = "Audio & Subtitles")))
        assertEquals(SkipEngine.Result.NoMatch, engine.onTree(pkg, emptyTree, config()))

        // Because no action was recorded, a subsequent real match clicks immediately.
        assertTrue(engine.onTree(pkg, skipButton(), config()) is SkipEngine.Result.Clicked)
    }

    @Test
    fun `match without clickable ancestor needs gesture at node center`() {
        // No clickable ancestor, but the matched node has on-screen bounds.
        val text = FakeNode(text = "SKIP INTRO", center = Point(120, 240))
        val root = FakeNode(children = listOf(text))
        val engine = SkipEngine(clock = { 5_000L })
        val result = engine.onTree(pkg, root, config())
        assertTrue(result is SkipEngine.Result.NeedsGesture)
        result as SkipEngine.Result.NeedsGesture
        assertEquals(SkipTarget.SKIP_INTRO, result.target)
        assertEquals(Point(120, 240), result.point)
    }

    @Test
    fun `gesture handoff arms the debounce`() {
        val now = longArrayOf(5_000)
        val engine = SkipEngine(debounceMs = 1500, clock = fixedClock(now))
        val gestureTree = FakeNode(children = listOf(FakeNode(text = "SKIP INTRO", center = Point(1, 2))))

        assertTrue(engine.onTree(pkg, gestureTree, config()) is SkipEngine.Result.NeedsGesture)
        now[0] = 5_800 // within window
        assertEquals(SkipEngine.Result.Debounced, engine.onTree(pkg, gestureTree, config()))
    }

    @Test
    fun `falls back to gesture when clickable ancestor rejects the click`() {
        // Clickable parent exists but performAction returns false -> tap its center.
        val text = FakeNode(text = "SKIP INTRO")
        val button = FakeNode(
            viewId = "skipCreditsButtonTestTag",
            isClickable = true,
            children = listOf(text),
            clickResult = false,
            center = Point(900, 100),
        )
        val root = FakeNode(children = listOf(button))
        val engine = SkipEngine(clock = { 5_000L })
        val result = engine.onTree(pkg, root, config())
        assertTrue(result is SkipEngine.Result.NeedsGesture)
        assertEquals(Point(900, 100), (result as SkipEngine.Result.NeedsGesture).point)
    }

    @Test
    fun `unactionable match with no bounds returns NoMatch`() {
        val text = FakeNode(text = "SKIP INTRO") // no clickable ancestor, no bounds
        val root = FakeNode(children = listOf(text))
        val engine = SkipEngine(clock = { 5_000L })
        assertEquals(SkipEngine.Result.NoMatch, engine.onTree(pkg, root, config()))
    }

    @Test
    fun `auto-next ignored when disabled`() {
        // Only a next-episode end-card present; auto-next off -> no match.
        val card = FakeNode(viewId = "NextEpisodeButtonTestTag", isClickable = true,
            children = listOf(FakeNode(text = "Next Episode")))
        val root = FakeNode(children = listOf(card))
        val engine = SkipEngine(clock = { 0L })
        assertEquals(SkipEngine.Result.NoMatch, engine.onTree(pkg, root, config(autoNext = false)))
    }

    @Test
    fun `auto-next matches the dynamic Prime next-up card by prefix`() {
        // Prime: clickable card container with no id/label, wrapping dynamic text.
        val text = FakeNode(text = "Next up: Matka King")
        val card = FakeNode(isClickable = true, children = listOf(text))
        val root = FakeNode(children = listOf(card))
        val base = config(autoNext = true)
        val primeConfig = base.copy(
            matchers = base.matchers +
                (SkipTarget.NEXT_EPISODE to MatchSpec(labelPrefixes = listOf("Next up:"))),
        )
        val engine = SkipEngine(clock = { 5_000L })
        assertEquals(
            SkipEngine.Result.Clicked(SkipTarget.NEXT_EPISODE, "NEXT_EPISODE"),
            engine.onTree(pkg, root, primeConfig),
        )
        assertTrue(card.clicked)
    }

    @Test
    fun `auto-next clicks end-card when enabled`() {
        val card = FakeNode(viewId = "NextEpisodeButtonTestTag", isClickable = true,
            children = listOf(FakeNode(text = "Next Episode")))
        val root = FakeNode(children = listOf(card))
        val engine = SkipEngine(clock = { 0L })
        assertEquals(
            SkipEngine.Result.Clicked(SkipTarget.NEXT_EPISODE, "NEXT_EPISODE"),
            engine.onTree(pkg, root, config(autoNext = true)),
        )
    }

    @Test
    fun `custom button config matches enabled button and reports CUSTOM target with correct name`() {
        val customButton = CustomButton(
            key = "x:id/dismiss",
            name = "Dismiss Rating",
            viewIds = listOf("x:id/dismiss"),
            labels = emptyList(),
            enabled = true,
        )
        val customConfig = config().copy(customButtons = listOf(customButton))
        val dismissNode = FakeNode(viewId = "x:id/dismiss", isClickable = true)
        val root = FakeNode(children = listOf(dismissNode))
        val engine = SkipEngine(clock = { 0L })
        val result = engine.onTree(pkg, root, customConfig)
        assertEquals(SkipEngine.Result.Clicked(SkipTarget.CUSTOM, "CUSTOM \"Dismiss Rating\""), result)
    }

    @Test
    fun `custom button with no clickable ancestor reports CUSTOM label on the gesture path`() {
        val customButton = CustomButton(
            key = "x:id/dismiss",
            name = "Dismiss Rating",
            viewIds = listOf("x:id/dismiss"),
            labels = emptyList(),
            enabled = true,
        )
        val customConfig = config().copy(customButtons = listOf(customButton))
        // Not clickable anywhere in the chain -> engine falls back to a gesture.
        val dismissNode = FakeNode(viewId = "x:id/dismiss", center = Point(42, 84))
        val root = FakeNode(children = listOf(dismissNode))
        val engine = SkipEngine(clock = { 0L })
        val result = engine.onTree(pkg, root, customConfig)
        assertTrue(result is SkipEngine.Result.NeedsGesture)
        result as SkipEngine.Result.NeedsGesture
        assertEquals(SkipTarget.CUSTOM, result.target)
        assertEquals("CUSTOM \"Dismiss Rating\"", result.displayLabel)
        assertEquals(Point(42, 84), result.point)
    }
}
