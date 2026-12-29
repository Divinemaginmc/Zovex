package com.divinemaginmc.zovex.ui.components.message

/** Cap for the settings' "steps visible when collapsed"; the slider's numeric range is 0..this, with one more stop for "all". */
internal const val THINKING_STEPS_VISIBLE_MAX = 10

/** Storage sentinel: never collapse, show all steps. */
internal const val THINKING_STEPS_VISIBLE_ALL = -1

/**
 * How many steps stay visible at the tail of a collapsed thinking/tool group.
 *
 * [setting] comes from DisplaySetting.thinkingStepsVisibleCount, default 2 — the original behavior.
 * 0 leaves only the "N steps executed" title. The last group keeps at least one step while generating,
 * or the UI would show no progress while tools run; after generation it collapses per the setting.
 * [THINKING_STEPS_VISIBLE_ALL] returns Int.MAX_VALUE: the count never exceeds it, so ChainOfThought never collapses.
 */
internal fun thinkingStepsCollapsedVisibleCount(setting: Int, isStreamingTail: Boolean): Int {
    if (setting == THINKING_STEPS_VISIBLE_ALL) return Int.MAX_VALUE
    val count = setting.coerceIn(0, THINKING_STEPS_VISIBLE_MAX)
    return if (isStreamingTail) count.coerceAtLeast(1) else count
}

/** Slider position (0..MAX+1, top stop = "all") -> stored value. */
internal fun thinkingStepsVisibleFromSlider(position: Int): Int =
    if (position > THINKING_STEPS_VISIBLE_MAX) THINKING_STEPS_VISIBLE_ALL
    else position.coerceIn(0, THINKING_STEPS_VISIBLE_MAX)

/** Stored value -> slider position. */
internal fun thinkingStepsVisibleToSlider(setting: Int): Int =
    if (setting == THINKING_STEPS_VISIBLE_ALL) THINKING_STEPS_VISIBLE_MAX + 1
    else setting.coerceIn(0, THINKING_STEPS_VISIBLE_MAX)
