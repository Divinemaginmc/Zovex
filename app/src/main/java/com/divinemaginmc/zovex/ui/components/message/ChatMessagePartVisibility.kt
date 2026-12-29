package com.divinemaginmc.zovex.ui.components.message

import com.divinemaginmc.ai.ui.UIMessagePart

/**
 * Whether this Text part renders nothing at all in the UI.
 *
 * While streaming, TextStart inserts an empty Text first; retry flaps, model handoffs or the model emitting
 * a bare "\n" before a tool call can leave such blank Text stuck between tool steps. It renders as an empty bubble and
 * splits consecutive tool steps into small groups of two or three, killing the collapse headers.
 *
 * It is only UI-transparent — the data stays: metadata such as Gemini's thought signature may hang off
 * the empty Text and must be replayed in later requests. Text tagged `zovex.webview` renders as a card and is not blank.
 */
internal fun UIMessagePart.Text.isVisuallyBlank(): Boolean =
    text.isBlank() && metadata?.containsKey("zovex.webview") != true
