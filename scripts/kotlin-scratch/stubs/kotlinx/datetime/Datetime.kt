package kotlinx.datetime

/** Minimal stubs of kotlinx.datetime — only what Message.kt's defaults touch. */
class LocalDateTime(val year: Int = 1970, val monthNumber: Int = 1, val dayOfMonth: Int = 1)

class TimeZone private constructor(val id: String) {
    companion object {
        fun currentSystemDefault(): TimeZone = TimeZone("UTC")
        val UTC: TimeZone = TimeZone("UTC")
    }
}

fun kotlin.time.Instant.toLocalDateTime(timeZone: TimeZone): LocalDateTime = LocalDateTime()
