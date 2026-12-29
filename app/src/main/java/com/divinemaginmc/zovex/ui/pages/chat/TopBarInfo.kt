package com.divinemaginmc.zovex.ui.pages.chat

import com.divinemaginmc.zovex.costguards.TokenBudgetTracker
import com.divinemaginmc.zovex.data.model.Conversation
import com.divinemaginmc.zovex.data.usage.TurnFooter
import com.divinemaginmc.zovex.ui.pages.stats.formatCompactTokens

/**
 * Conversation token consumption shown in the chat top bars (regular and clean layout), summed
 * across all turns and tool calls. The usage ledger ([turnFooters]) is the ground truth (it
 * includes every tool-loop step); [TokenBudgetTracker] is the fallback for legacy or imported
 * conversations without ledger rows.
 */
internal fun conversationUsedTokens(turnFooters: Map<String, TurnFooter>, conversation: Conversation): Long =
    usedTokensOrFallback(
        ledgerTokens = turnFooters.values.mapNotNull { it.usage }.sumOf { it.inputTokens + it.outputTokens },
        fallback = { TokenBudgetTracker.aggregate(conversation).totalTokens },
    )

/** Ledger total when there is one, else the [fallback] estimate. */
internal fun usedTokensOrFallback(ledgerTokens: Long, fallback: () -> Long): Long =
    if (ledgerTokens > 0L) ledgerTokens else fallback()

/** The part of the regular subtitle that may ellipsize: "Assistant / Model". */
internal fun topBarSubtitleName(assistantName: String, modelName: String): String =
    "$assistantName / $modelName"

/**
 * The part of the regular subtitle that must stay whole: " / N token(s)".
 * The regular bar draws this as its own text so ellipsis on the name cannot clip the count.
 * Unlike [cleanTopBarTokenText], this keeps the raw number — the regular bar's existing format.
 */
internal fun topBarTokenSuffix(usedTokens: Long): String =
    " / $usedTokens ${tokenUnit(usedTokens)}"

/**
 * "Assistant / Model / N tokens", the subtitle line of the regular chat top bar.
 * Equal to [topBarSubtitleName] + [topBarTokenSuffix]. The bar renders those two pieces
 * separately so a long assistant or model name cannot ellipsize the count away.
 */
internal fun topBarSubtitle(assistantName: String, modelName: String, usedTokens: Long): String =
    topBarSubtitleName(assistantName, modelName) + topBarTokenSuffix(usedTokens)

/**
 * The unit word after a token count: "token" for exactly one, "tokens" otherwise (0, 2, and
 * every K / M value). The word stays English in every locale, as before.
 */
internal fun tokenUnit(count: Long): String = if (count == 1L) "token" else "tokens"

/**
 * Token part of the clean-layout subtitle, " / N tokens", kept as its own text so a long model
 * name cannot ellipsize the count away. Uses the compact K / M form of the statistics page
 * ([formatCompactTokens]).
 */
internal fun cleanTopBarTokenText(usedTokens: Long): String =
    " / ${formatCompactTokens(usedTokens)} ${tokenUnit(usedTokens)}"
