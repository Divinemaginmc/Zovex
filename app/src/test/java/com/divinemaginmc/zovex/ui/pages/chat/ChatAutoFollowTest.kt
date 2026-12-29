package com.divinemaginmc.zovex.ui.pages.chat

import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * Decision table for auto-follow-to-bottom. Pure logic; runs in CI and local tooling.
 *
 * The key case is `a quick flick is never dragged back to the bottom`: it locks in the core of this fix —
 * the frame where the drag has ended but the fling has not yet started (the list is still near the bottom, but the user has taken over scrolling) must do nothing.
 */
class ChatAutoFollowTest {

    private fun sample(
        scrolling: Boolean = false,
        canScrollForward: Boolean = false,
        itemCount: Int = 10,
        loading: Boolean = true,
    ) = AutoFollowSample(
        scrolling = scrolling,
        canScrollForward = canScrollForward,
        itemCount = itemCount,
        loading = loading,
    )

    @Test
    fun `streaming at the bottom keeps following`() {
        // New content arrived at the end: scrollable headroom reappears below while we follow ⇒ keep following
        assertEquals(
            AutoFollowAction.FOLLOW,
            autoFollowAction(sample(canScrollForward = true), following = true),
        )
    }

    @Test
    fun `the first touch pauses the follow even though the list is still at the bottom`() {
        // At the moment the user touches the list it is still at the bottom, but scrolling has begun ⇒ must pause first
        assertEquals(
            AutoFollowAction.PAUSE,
            autoFollowAction(sample(scrolling = true), following = true),
        )
    }

    @Test
    fun `a quick flick is never dragged back to the bottom`() {
        // The frame after the drag ends but before the fling starts: no scroll is running, and the viewport is only slightly off bottom
        // (the drag distance is short in a quick flick). The old implementation used "near bottom" as its criterion and would FOLLOW this frame —
         // requestScrollToItem then yanked the list back to the bottom and cancelled the same-priority fling.
        val gapFrame = sample(scrolling = false, canScrollForward = true)
        assertEquals(AutoFollowAction.NONE, autoFollowAction(gapFrame, following = false))
    }

    @Test
    fun `the frame between drag and fling is only unsafe if the drag was never observed`() {
        // The previous frame was safe because a drag is always observed (a real finger swipe must cross at least one
        // snapshot apply), so PAUSE already set following=false. If the whole drag landed within one frame —
        // requiring press -> past touch slop -> lift within <16ms, impossible for a real gesture; A11y-injected
        // swipes also have a 50ms floor — that sample is informationally indistinguishable from "new content at the bottom", so keep following conservatively.
        // This is a known edge, not a regression.
        assertEquals(
            AutoFollowAction.FOLLOW,
            autoFollowAction(sample(scrolling = false, canScrollForward = true), following = true),
        )
    }

    @Test
    fun `scrolling away and stopping does not re-follow`() {
        // After pausing: fling in progress -> PAUSE; fling stopped midway -> NONE
        assertEquals(
            AutoFollowAction.PAUSE,
            autoFollowAction(sample(scrolling = true, canScrollForward = true), following = false),
        )
        assertEquals(
            AutoFollowAction.NONE,
            autoFollowAction(sample(canScrollForward = true), following = false),
        )
    }

    @Test
    fun `returning to the bottom resumes the follow`() {
        assertEquals(
            AutoFollowAction.RESUME,
            autoFollowAction(sample(canScrollForward = false), following = false),
        )
        // The next frame after resuming follows the delta as usual
        assertEquals(
            AutoFollowAction.FOLLOW,
            autoFollowAction(sample(canScrollForward = true), following = true),
        )
    }

    @Test
    fun `an unmeasured list is not a bottom`() {
        // Before the first measurement canScrollForward is always false; don't read it as "already at bottom"
        assertEquals(
            AutoFollowAction.NONE,
            autoFollowAction(sample(canScrollForward = false, itemCount = 0), following = false),
        )
    }

    @Test
    fun `nothing happens once the reply is done`() {
        // After generation ends there is no action even with content below
        assertEquals(
            AutoFollowAction.NONE,
            autoFollowAction(sample(canScrollForward = true, loading = false), following = true),
        )
    }

    @Test
    fun `a settled conversation at the bottom resumes without scrolling`() {
        // Idle and parked at the bottom: just restore follow state; no scrolling needed
        assertEquals(
            AutoFollowAction.RESUME,
            autoFollowAction(sample(canScrollForward = false, loading = false), following = false),
        )
    }
}
