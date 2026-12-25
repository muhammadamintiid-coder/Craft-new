package com.muhammadamin.craft.pdf

/**
 * Pure text-layout helpers for the PDF writer.
 *
 * Keeping measurement injected makes wrapping and ellipsizing testable on the
 * JVM without Android Paint/Canvas.
 */
internal object PdfTextLayout {
    private const val ELLIPSIS = "…"

    /**
     * Wraps [text] so every returned line measures at most [maxWidth].
     * Explicit newlines are preserved. A single word wider than the available
     * width is broken by character instead of being allowed to overflow.
     */
    fun wrapText(
        text: String,
        maxWidth: Float,
        measure: (String) -> Float
    ): List<String> {
        require(maxWidth > 0f) { "maxWidth must be positive" }
        if (text.isEmpty()) return listOf("")

        val result = mutableListOf<String>()
        text.split('\n').forEach { paragraph ->
            val words = paragraph.trim().split(Regex("\\s+")).filter { it.isNotEmpty() }
            if (words.isEmpty()) {
                result += ""
                return@forEach
            }

            var line = ""
            fun flushLine() {
                if (line.isNotEmpty()) {
                    result += line
                    line = ""
                }
            }

            words.forEach { word ->
                val candidate = if (line.isEmpty()) word else "$line $word"
                when {
                    measure(candidate) <= maxWidth -> line = candidate
                    measure(word) <= maxWidth -> {
                        flushLine()
                        line = word
                    }
                    else -> {
                        flushLine()
                        val chunks = breakLongWord(word, maxWidth, measure)
                        chunks.dropLast(1).forEach { result += it }
                        line = chunks.last()
                    }
                }
            }
            flushLine()
        }
        return result.ifEmpty { listOf("") }
    }

    /**
     * Returns [text] unchanged when it fits; otherwise returns the longest
     * prefix that fits with a visible ellipsis appended.
     */
    fun ellipsize(
        text: String,
        maxWidth: Float,
        measure: (String) -> Float
    ): String {
        require(maxWidth > 0f) { "maxWidth must be positive" }
        if (measure(text) <= maxWidth) return text
        if (measure(ELLIPSIS) > maxWidth) return ELLIPSIS

        var low = 0
        var high = text.length
        while (low < high) {
            val mid = (low + high + 1) / 2
            val candidate = text.take(mid).trimEnd() + ELLIPSIS
            if (measure(candidate) <= maxWidth) {
                low = mid
            } else {
                high = mid - 1
            }
        }
        return text.take(low).trimEnd() + ELLIPSIS
    }

    private fun breakLongWord(
        word: String,
        maxWidth: Float,
        measure: (String) -> Float
    ): List<String> {
        val chunks = mutableListOf<String>()
        var start = 0
        while (start < word.length) {
            var end = start + 1
            // Always consume at least one character, even if a single glyph is
            // wider than the requested width; otherwise wrapping cannot finish.
            while (end < word.length && measure(word.substring(start, end + 1)) <= maxWidth) {
                end++
            }
            chunks += word.substring(start, end)
            start = end
        }
        return chunks
    }
}
