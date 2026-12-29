package com.divinemaginmc.common.http

import java.util.Locale

/**
 * Utility for building Accept-Language header values.
 *
 * Main features:
 * 1) Reads system languages on both Android and JVM.
 * 2) Can expand "zh-CN" into ["zh-CN", "zh"] (configurable).
 * 3) Deduplicates and generates q parameters with descending priority (IETF RFC 7231).
 * 4) Output looks like: "zh-CN, zh;q=0.9, en-US;q=0.8, en;q=0.7"
 */
class AcceptLanguageBuilder private constructor(
    private val localesInPreference: List<Locale>,
    private val options: Options
) {

    data class Options(
        /** Max number of language tags involved (truncated after dedup). */
        val maxLanguages: Int = 6,
        /** The step each subsequent entry's q decreases by from 1.0 (0 < step <= 1). */
        val qStep: Double = 0.1,
        /** The q floor (inclusive); values below it are clamped. */
        val minQ: Double = 0.1,
        /** Whether to add the generic language code for regionalized tags, e.g. "zh-CN" also gets "zh". */
        val includeGenericLanguage: Boolean = true,
        /** Whether to deduplicate tags (keeping first-occurrence order). */
        val deduplicate: Boolean = true
    )

    companion object {
        /** Create straight from the JVM (desktop/server) system environment. */
        fun fromJvmSystem(options: Options = Options()): AcceptLanguageBuilder {
            val primary = Locale.getDefault()
            // The JVM usually exposes a single primary Locale; pass withLocales yourself if you need a custom list.
            return AcceptLanguageBuilder(listOf(primary), options)
        }

        /**
         * Create from the Android system environment.
         * @param context pass the app or current context to read the user's in-app/system language preference list
         */
        fun fromAndroid(context: android.content.Context, options: Options = Options()): AcceptLanguageBuilder {
            val locales = systemLocalesAndroid(context)
            return AcceptLanguageBuilder(locales, options)
        }

        /** Create with a caller-supplied Locale list (in priority order). */
        fun withLocales(locales: List<Locale>, options: Options = Options()): AcceptLanguageBuilder {
            return AcceptLanguageBuilder(locales, options)
        }

        // Read Android's system Locale list
        private fun systemLocalesAndroid(context: android.content.Context): List<Locale> {
            val cfg = context.resources.configuration
            return if (android.os.Build.VERSION.SDK_INT >= 24) {
                val list = cfg.locales
                (0 until list.size()).map { idx -> list[idx] }
            } else {
                @Suppress("DEPRECATION")
                listOf(cfg.locale)
            }
        }
    }

    /** Build the final Accept-Language value (without the "Accept-Language:" prefix). */
    fun build(): String {
        // 1) Convert Locales to language tags, expanding generic codes as needed
        val tags = mutableListOf<String>()
        for (loc in localesInPreference) {
            val full = toLanguageTagCompat(loc)
            if (full.isNotBlank()) tags += full

            if (options.includeGenericLanguage) {
                val generic = genericLanguageOf(full)
                if (generic != null) tags += generic
            }
        }

        // 2) Deduplicate (keeping first-occurrence order)
        val distinct = if (options.deduplicate) tags.distinct() else tags

        // 3) Truncate
        val limited = distinct.take(options.maxLanguages.coerceAtLeast(1))

        // 4) Assign q values: the first 1.0 gets no q; the rest decay by step down to minQ
        val parts = mutableListOf<String>()
        var q = 1.0
        for ((i, tag) in limited.withIndex()) {
            if (i == 0) {
                parts += tag
            } else {
                q = (1.0 - i * options.qStep).coerceAtLeast(options.minQ)
                parts += "$tag;q=${formatQ(q)}"
            }
        }

        return parts.joinToString(separator = ", ")
    }

    // --- Helpers ---

    private fun toLanguageTagCompat(locale: Locale): String {
        // JVM 7+ has Locale#toLanguageTag; hand-build as a fallback anyway
        val tag = locale.toLanguageTag()
        if (tag.isNotBlank()) return tag

        val language = locale.language ?: return ""
        val country = locale.country
        val variant = locale.variant

        return buildString {
            append(language)
            if (!country.isNullOrBlank()) append("-").append(country)
            if (!variant.isNullOrBlank()) append("-").append(variant)
        }
    }

    /** "zh-CN" -> "zh"; "en" returns null (no more generic level). */
    private fun genericLanguageOf(tag: String): String? {
        val idx = tag.indexOf('-')
        if (idx <= 0) return null
        val head = tag.substring(0, idx)
        // Ignore more complex cases like "zh-Hans-CN"; only fall back one level
        return if (head.isNotBlank()) head else null
    }

    /** q format: at most 3 decimals, trimming extra zeros and the decimal point. */
    private fun formatQ(value: Double): String {
        val s = String.format(java.util.Locale.ROOT, "%.3f", value)
        return s.trimEnd('0').trimEnd('.')
    }
}

fun main() {
    val builder = AcceptLanguageBuilder.fromJvmSystem()
    println(builder.build())
}
