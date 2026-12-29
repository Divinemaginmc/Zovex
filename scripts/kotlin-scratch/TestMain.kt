import com.divinemaginmc.ai.core.MessageRole
import com.divinemaginmc.ai.ui.ToolApprovalState
import com.divinemaginmc.ai.ui.UIMessage
import com.divinemaginmc.ai.ui.UIMessagePart
import com.divinemaginmc.zovex.data.model.MiniAppAction
import com.divinemaginmc.zovex.data.model.miniAppActionLog

var failures = 0
fun check(name: String, actual: Any?, expected: Any?) {
    val ok = actual == expected
    if (!ok) failures++
    println("${if (ok) "PASS" else "FAIL"}  $name" + if (ok) "" else "  actual=$actual expected=$expected")
}

fun msg(vararg parts: UIMessagePart) = UIMessage(role = MessageRole.ASSISTANT, parts = parts.toList())

fun main() {
    // 1. done: tool with output
    val done = msg(UIMessagePart.Tool(toolCallId = "t1", toolName = "tap", input = "Open Play Store", output = listOf(UIMessagePart.Text("ok"))))
    var log = miniAppActionLog(listOf(done))
    check("done count", log.size, 1)
    check("done status", log[0].status, "done")
    check("done toolName", log[0].toolName, "tap")
    check("done summary", log[0].summary, "Open Play Store")

    // 2. pending: no output, never started
    val pending = msg(UIMessagePart.Tool(toolCallId = "t2", toolName = "swipe", input = "scroll down"))
    log = miniAppActionLog(listOf(pending))
    check("pending status", log[0].status, "pending")

    // 3. denied
    val denied = msg(UIMessagePart.Tool(toolCallId = "t3", toolName = "install", input = "com.mojang", approvalState = ToolApprovalState.Denied("no")))
    log = miniAppActionLog(listOf(denied))
    check("denied status", log[0].status, "denied")

    // 4. interrupted: started but no output
    val interrupted = msg(UIMessagePart.Tool(toolCallId = "t4", toolName = "type", input = "Minecraft", executionStartedAt = 123L))
    log = miniAppActionLog(listOf(interrupted))
    check("interrupted status", log[0].status, "interrupted")

    // 5. ToolCall fallback + dedup by toolCallId (Tool first, then its ToolCall twin)
    val dedup = msg(
        UIMessagePart.ToolCall(toolCallId = "t5", toolName = "tap", arguments = "{\"x\":1}"),
        UIMessagePart.Tool(toolCallId = "t5", toolName = "tap", input = "{\"x\":1}", output = listOf(UIMessagePart.Text("ok"))),
    )
    log = miniAppActionLog(listOf(dedup))
    check("dedup size", log.size, 1)
    check("dedup status (Tool wins)", log[0].status, "done")

    // 5b. lone ToolCall denied / pending
    log = miniAppActionLog(listOf(msg(UIMessagePart.ToolCall(toolCallId = "t6", toolName = "a", arguments = "x", approvalState = ToolApprovalState.Denied()))))
    check("ToolCall denied", log[0].status, "denied")
    log = miniAppActionLog(listOf(msg(UIMessagePart.ToolCall(toolCallId = "t7", toolName = "b", arguments = "y"))))
    check("ToolCall pending", log[0].status, "pending")

    // 6. summary: first non-blank line + truncation at 120
    val long = "a".repeat(130)
    log = miniAppActionLog(listOf(msg(UIMessagePart.Tool(toolCallId = "t8", toolName = "n", input = "\n  second line\n$long"))))
    check("summary first non-blank", log[0].summary, "second line")
    log = miniAppActionLog(listOf(msg(UIMessagePart.Tool(toolCallId = "t9", toolName = "n", input = long))))
    check("summary truncates to 120 + ellipsis", log[0].summary, "a".repeat(120) + "…")

    // 7. empty transcript -> empty log; non-tool parts ignored
    check("empty", miniAppActionLog(emptyList()).size, 0)
    check("text-only ignored", miniAppActionLog(listOf(msg(UIMessagePart.Text("hello")))).size, 0)

    // 8. ordering preserved
    log = miniAppActionLog(listOf(msg(
        UIMessagePart.ToolCall(toolCallId = "c1", toolName = "first", arguments = "1"),
        UIMessagePart.Text("middle"),
        UIMessagePart.Tool(toolCallId = "c2", toolName = "second", input = "2", output = listOf(UIMessagePart.Text("ok"))),
    )))
    check("order", log.map { it.toolName }, listOf("first", "second"))
    check("order statuses", log.map { it.status }, listOf("pending", "done"))


    // 9. order-independence of dedup: Tool first, ToolCall fragment after -> skipped
    log = miniAppActionLog(listOf(msg(
        UIMessagePart.Tool(toolCallId = "t10", toolName = "tap", input = "{}", output = listOf(UIMessagePart.Text("ok"))),
        UIMessagePart.ToolCall(toolCallId = "t10", toolName = "tap", arguments = "{}"),
    )))
    check("Tool-then-ToolCall dedup", log.size, 1)
    check("Tool-then-ToolCall status", log[0].status, "done")

    // 10. duplicate legacy ToolCall fragments (same id) -> one entry
    log = miniAppActionLog(listOf(msg(
        UIMessagePart.ToolCall(toolCallId = "t11", toolName = "type", arguments = "Mine"),
        UIMessagePart.ToolCall(toolCallId = "t11", toolName = "type", arguments = "craft"),
    )))
    check("fragment merge", log.size, 1)
    check("fragment summary merged-position pending", log[0].status, "pending")

    // 11. duplicate Tool parts (same id) -> one entry
    log = miniAppActionLog(listOf(msg(
        UIMessagePart.Tool(toolCallId = "t12", toolName = "tap", input = "{}", output = listOf(UIMessagePart.Text("ok"))),
        UIMessagePart.Tool(toolCallId = "t12", toolName = "tap", input = "{}", output = listOf(UIMessagePart.Text("ok"))),
    )))
    check("duplicate Tool dedup", log.size, 1)

    // 12. leading whitespace in summary is trimmed
    log = miniAppActionLog(listOf(msg(UIMessagePart.Tool(toolCallId = "t13", toolName = "n", input = "   padded"))))
    check("summary trims padding", log[0].summary, "padded")

    check("MiniAppAction is data class with 3 fields", MiniAppAction::class.java.declaredFields.size, 3)

    println(if (failures == 0) "ALL ${10} CHECKS PASSED" else "$failures CHECK(S) FAILED")
    if (failures > 0) kotlin.system.exitProcess(1)
}
