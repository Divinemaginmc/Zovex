package com.divinemaginmc.zovex.ui.pages.chat

/**
 * Pure-logic state machine for "auto-follow the bottom while streaming".
 *
 * Why "near the bottom" cannot be the test: Compose's drag and fling are separate scroll sessions
 * (fling launches via `coroutineScope.launch` inside `onDragStopped`), so between finger-up and fling-start
 * there is a frame with `isScrollInProgress == false`. A quick fling's drag is short, so that frame still has the list
 * near the bottom => the "near bottom" test passes and `requestScrollToItem` fires;
 * its internal `scroll {}` (same priority as fling) cancels the in-flight scroll =>
 * **it yanks the list to the bottom and kills the whole fling** — the user sees a quick flick snapped back.
 *
 * The test must therefore be "we were already following AND the user never took over": any observed scroll
 * (drag / fling / programmatic) pauses following; it resumes only when the list truly rests at the end.
 */
internal data class AutoFollowSample(
    /** A scroll is being driven: drag, fling, `scrollToItem`, volume-key paging, IME pushing all count. */
    val scrolling: Boolean,
    /** Whether content remains below (via `LazyListState.canScrollForward`). */
    val canScrollForward: Boolean,
    /** Item count: rules out the always-false `canScrollForward` before first measurement. */
    val itemCount: Int,
    /** Whether a streaming reply is being generated. */
    val loading: Boolean,
)

internal enum class AutoFollowAction {
    /** Do nothing. */
    NONE,

    /** Pause following: the user took over scrolling. */
    PAUSE,

    /** Resume following: the list truly returned to the end. */
    RESUME,

    /** Keep following: new content arrived at the bottom. */
    FOLLOW,
}

internal fun autoFollowAction(sample: AutoFollowSample, following: Boolean): AutoFollowAction = when {
    // 1) Pause following the moment any scroll starts. Must precede the at-bottom check: the list is still at the bottom when the user first touches it.
    sample.scrolling -> AutoFollowAction.PAUSE
    // 2) Resume only when truly resting at the end (and measured at least once).
    !sample.canScrollForward && sample.itemCount > 0 -> AutoFollowAction.RESUME
    // 3) Already following and new content lands at the bottom (stream deltas, new messages, error cards...) => keep following.
    following && sample.loading -> AutoFollowAction.FOLLOW
    else -> AutoFollowAction.NONE
}
