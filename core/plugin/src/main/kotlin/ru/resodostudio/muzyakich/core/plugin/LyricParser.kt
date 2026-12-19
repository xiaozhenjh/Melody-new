package ru.resodostudio.muzyakich.core.plugin

import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.doubleOrNull
import ru.resodostudio.muzyakich.core.model.LyricSegment
import ru.resodostudio.muzyakich.core.model.LyricSource
import ru.resodostudio.muzyakich.core.model.LyricText
import ru.resodostudio.muzyakich.core.model.ParsedLyricLine
import kotlin.math.abs
import kotlin.math.roundToLong

object LyricParser {

    private val TIME_TAG_REGEX = Regex("""\[([0-9][0-9:.,~-]*)\]""")
    private val OFFSET_REGEX = Regex("""\[offset:\s*([+-]?\d+)\s*]""", RegexOption.IGNORE_CASE)
    private val METADATA_TAG_REGEX = Regex(
        """^\[(ti|ar|al|by|offset|re|ve|length|t_time|total|hash|sign|qq|id|kana|version)\s*:[^\]]*\]$""",
        RegexOption.IGNORE_CASE,
    )
    private val INLINE_ANGLE_TAG = Regex("""<([0-9][0-9:.]*)>""")
    private val INLINE_PAREN_TAG = Regex("""\(([0-9]+)\s*,\s*([0-9]+)(?:\s*,\s*[0-9]+)?\)""")
    private val SRT_ARROW_REGEX = Regex("""(\d{1,2}:\d{2}:\d{2}[,.]\d{1,3})\s*-->\s*(\d{1,2}:\d{2}:\d{2}[,.]\d{1,3})""")

    private const val MAX_LINES = 3000
    private const val MAX_SEGMENTS = 300
    private const val MERGE_TOLERANCE_MS = 300L

    fun parse(
        rawLrc: String? = null,
        translation: String? = null,
        romanization: String? = null,
        rawLinesJson: JsonElement? = null,
    ): LyricSource {
        val structured = parseStructuredLines(rawLinesJson)
        if (structured != null) {
            val hasInlineTranslation = structured.any { it.translation != null }
            val hasInlineRomanization = structured.any { it.romanization != null }

            val mergedWithTranslation = if (!hasInlineTranslation && !translation.isNullOrBlank()) {
                mergeTopLevelText(structured, translation, isTranslation = true)
            } else {
                structured
            }
            val mergedAll = if (!hasInlineRomanization && !romanization.isNullOrBlank()) {
                mergeTopLevelText(mergedWithTranslation, romanization, isTranslation = false)
            } else {
                mergedWithTranslation
            }
            return LyricSource(
                rawLrc = rawLrc,
                translation = translation,
                romanization = romanization,
                lines = mergedAll,
            )
        }

        // Line-level fallback
        val parsedLines = parseLineLevelLrc(rawLrc, translation, romanization)
        return LyricSource(
            rawLrc = rawLrc,
            translation = translation,
            romanization = romanization,
            lines = parsedLines,
        )
    }

    fun parseStructuredLines(rawLinesJson: JsonElement?): List<ParsedLyricLine>? {
        val array = when (rawLinesJson) {
            is JsonArray -> rawLinesJson
            is JsonObject -> {
                (rawLinesJson["lines"] as? JsonArray)
                    ?: (rawLinesJson["lrclist"] as? JsonArray)
                    ?: (rawLinesJson["data"] as? JsonArray)
            }
            else -> null
        } ?: return null
        if (array.isEmpty() || array.size > MAX_LINES) return null

        val result = ArrayList<ParsedLyricLine>(array.size)
        for (element in array) {
            val obj = element as? JsonObject ?: continue

            // Determine start time (support start, time, startTime, t)
            val startVal = (obj["start"] as? JsonPrimitive)?.doubleOrNull
                ?: (obj["time"] as? JsonPrimitive)?.doubleOrNull
                ?: (obj["startTime"] as? JsonPrimitive)?.doubleOrNull
                ?: (obj["t"] as? JsonPrimitive)?.doubleOrNull
                ?: (obj["time"] as? JsonPrimitive)?.contentOrNull?.let { parseTimestampMs(it)?.toDouble() }
                ?: (obj["start"] as? JsonPrimitive)?.contentOrNull?.let { parseTimestampMs(it)?.toDouble() }
                ?: continue
            if (!startVal.isFinite() || startVal < 0.0) continue

            // In Kuwo lrclist, time is in seconds (e.g. 14.2 -> 14200ms)
            val startMs = if (startVal > 0.0 && startVal < 600.0 && (obj.containsKey("time") || obj.containsKey("t"))) {
                (startVal * 1000.0).roundToLong()
            } else {
                startVal.roundToLong()
            }

            // Determine end time or duration
            val endVal = (obj["end"] as? JsonPrimitive)?.doubleOrNull
                ?: (obj["endTime"] as? JsonPrimitive)?.doubleOrNull
                ?: (obj["duration"] as? JsonPrimitive)?.doubleOrNull?.let { dur ->
                    val durMs = if (dur > 0.0 && dur < 600.0 && obj.containsKey("time")) (dur * 1000.0) else dur
                    startMs + durMs
                }
                ?: (obj["end"] as? JsonPrimitive)?.contentOrNull?.let { parseTimestampMs(it)?.toDouble() }
            val endMs = if (endVal != null && endVal.isFinite()) {
                val rounded = endVal.roundToLong()
                if (rounded >= startMs) rounded else null
            } else {
                null
            }

            // Extract original text
            val origElem = obj["original"]
                ?: obj["text"]
                ?: obj["lineLyric"]
                ?: obj["content"]
                ?: obj["lrc"]
                ?: continue
            val original = parseRawLyricText(origElem, startMs, endMs) ?: continue
            if (original.plainText.isBlank()) continue

            // Extract translation
            val transElem = obj["translation"] ?: obj["trans"] ?: obj["tlyric"]
            val trans = parseRawLyricText(transElem, startMs, endMs)?.takeIf { it.plainText.isNotEmpty() }

            // Extract romanization
            val romaElem = obj["romanization"] ?: obj["roma"] ?: obj["romalrc"]
            val roma = parseRawLyricText(romaElem, startMs, endMs)?.takeIf { it.plainText.isNotEmpty() }

            val voice = (obj["voice"] as? JsonPrimitive)?.takeIf { it.isString }?.contentOrNull
            val isBackground = (obj["isBackground"] as? JsonPrimitive)?.booleanOrNull == true

            result.add(
                ParsedLyricLine(
                    startMs = startMs,
                    endMs = endMs,
                    original = original,
                    translation = trans,
                    romanization = roma,
                    voice = voice,
                    isBackground = isBackground,
                ),
            )
        }
        if (result.isEmpty()) return null
        return result.sortedBy { it.startMs }
    }

    private fun parseRawLyricText(
        element: JsonElement?,
        lineStartMs: Long,
        lineEndMs: Long?,
    ): LyricText? {
        if (element == null) return null
        if (element is JsonPrimitive && element.isString) {
            val decoded = decodeHtmlEntities(element.content).trim()
            val (cleanText, segs) = parseInlineSegments(decoded, lineStartMs, lineEndMs)
            return LyricText(plainText = cleanText, segments = segs)
        }
        val array = element as? JsonArray ?: return null
        if (array.isEmpty() || array.size > MAX_SEGMENTS) return null

        val segments = ArrayList<LyricSegment>(array.size)
        val combinedText = StringBuilder()
        var timesValid = true
        var previousStart = Long.MIN_VALUE

        for (segElem in array) {
            val segObj = segElem as? JsonObject ?: return null
            val textPrim = segObj["text"] as? JsonPrimitive ?: return null
            if (!textPrim.isString) return null
            val text = decodeHtmlEntities(textPrim.content)
            combinedText.append(text)

            val segStartDouble = (segObj["start"] as? JsonPrimitive)?.doubleOrNull
            if (segStartDouble == null || !segStartDouble.isFinite() || segStartDouble < 0.0) {
                timesValid = false
                continue
            }
            val segStart = segStartDouble.roundToLong()
            if (segStart < lineStartMs || (lineEndMs != null && segStart > lineEndMs) || segStart < previousStart) {
                timesValid = false
            }
            previousStart = segStart

            val segEndDouble = (segObj["end"] as? JsonPrimitive)?.doubleOrNull
            val segEnd = if (segEndDouble != null && segEndDouble.isFinite()) {
                val rounded = segEndDouble.roundToLong()
                if (rounded >= segStart && (lineEndMs == null || rounded <= lineEndMs)) rounded else null
            } else {
                null
            }

            segments.add(LyricSegment(startMs = segStart, endMs = segEnd, text = text))
        }

        val fullText = combinedText.toString()
        return if (timesValid && segments.isNotEmpty()) {
            LyricText(plainText = fullText, segments = segments)
        } else {
            LyricText(plainText = fullText, segments = null)
        }
    }

    private fun mergeTopLevelText(
        lines: List<ParsedLyricLine>,
        rawText: String,
        isTranslation: Boolean,
    ): List<ParsedLyricLine> {
        val (timedItems, plainItems) = parseLrcEntries(rawText)
        val updated = lines.toMutableList()

        if (timedItems.isNotEmpty()) {
            val usedTransIndices = HashSet<Int>()
            for (i in updated.indices) {
                val line = updated[i]
                if (line.isBackground) continue
                var bestIdx = -1
                var bestDiff = Long.MAX_VALUE
                for (j in timedItems.indices) {
                    if (j in usedTransIndices) continue
                    val diff = abs(line.startMs - timedItems[j].startMs)
                    if (diff <= MERGE_TOLERANCE_MS && diff < bestDiff) {
                        bestDiff = diff
                        bestIdx = j
                    }
                }
                if (bestIdx != -1) {
                    usedTransIndices.add(bestIdx)
                    val lyricText = LyricText(plainText = timedItems[bestIdx].text, segments = timedItems[bestIdx].segments)
                    updated[i] = if (isTranslation) {
                        line.copy(translation = lyricText)
                    } else {
                        line.copy(romanization = lyricText)
                    }
                }
            }
        } else if (plainItems.isNotEmpty()) {
            var plainIdx = 0
            for (i in updated.indices) {
                val line = updated[i]
                if (line.isBackground) continue
                if (plainIdx >= plainItems.size) break
                val text = plainItems[plainIdx++]
                if (text.isNotBlank()) {
                    val lyricText = LyricText(plainText = text)
                    updated[i] = if (isTranslation) {
                        line.copy(translation = lyricText)
                    } else {
                        line.copy(romanization = lyricText)
                    }
                }
            }
        }
        return updated
    }

    private fun parseLineLevelLrc(
        rawLrc: String?,
        translation: String?,
        romanization: String?,
    ): List<ParsedLyricLine> {
        if (rawLrc.isNullOrBlank()) return emptyList()

        // Check for SRT / VTT format
        if (rawLrc.contains("-->")) {
            val srtLines = parseSrtFormat(rawLrc)
            if (srtLines.isNotEmpty()) {
                val withTrans = if (!translation.isNullOrBlank()) {
                    mergeTopLevelText(srtLines, translation, isTranslation = true)
                } else srtLines
                return if (!romanization.isNullOrBlank()) {
                    mergeTopLevelText(withTrans, romanization, isTranslation = false)
                } else withTrans
            }
        }

        val (timedOrig, plainOrig) = parseLrcEntries(rawLrc)
        val baseLines = if (timedOrig.isNotEmpty()) {
            buildTimedLines(timedOrig)
        } else {
            // Untimed plain lyrics use -1L startMs to prevent autoscroll jumping
            plainOrig.map { text ->
                ParsedLyricLine(
                    startMs = -1L,
                    original = LyricText(plainText = text),
                )
            }
        }
        if (baseLines.isEmpty()) return emptyList()

        val withTrans = if (!translation.isNullOrBlank()) {
            mergeTopLevelText(baseLines, translation, isTranslation = true)
        } else {
            baseLines
        }
        return if (!romanization.isNullOrBlank()) {
            mergeTopLevelText(withTrans, romanization, isTranslation = false)
        } else {
            withTrans
        }
    }

    private fun buildTimedLines(timedEntries: List<TimedEntry>): List<ParsedLyricLine> {
        val sorted = timedEntries.sortedWith(compareBy({ it.startMs }, { it.endMs ?: Long.MAX_VALUE }))
        val result = ArrayList<ParsedLyricLine>(sorted.size)
        var i = 0
        while (i < sorted.size) {
            val current = sorted[i]
            var transText: String? = null
            var romaText: String? = null

            // Pair interleaved translation line with exact or near identical timestamp
            if (i + 1 < sorted.size && abs(sorted[i + 1].startMs - current.startMs) <= 50L) {
                transText = sorted[i + 1].text
                i++
                if (i + 1 < sorted.size && abs(sorted[i + 1].startMs - current.startMs) <= 50L) {
                    romaText = sorted[i + 1].text
                    i++
                }
            }

            result.add(
                ParsedLyricLine(
                    startMs = current.startMs,
                    endMs = current.endMs,
                    original = LyricText(plainText = current.text, segments = current.segments),
                    translation = transText?.let { LyricText(plainText = it) },
                    romanization = romaText?.let { LyricText(plainText = it) },
                ),
            )
            i++
        }
        return result
    }

    private data class TimedEntry(
        val startMs: Long,
        val endMs: Long? = null,
        val text: String,
        val segments: List<LyricSegment>? = null,
    )

    private fun parseLrcEntries(raw: String): Pair<List<TimedEntry>, List<String>> {
        var offsetMs = 0L
        val timed = ArrayList<TimedEntry>()
        val plain = ArrayList<String>()

        val normalized = normalizeLrcText(raw)
        for (rawLine in normalized.lines()) {
            val offsetMatch = OFFSET_REGEX.find(rawLine)
            if (offsetMatch != null) {
                offsetMs = offsetMatch.groupValues[1].toLongOrNull() ?: 0L
                continue
            }
            val matches = TIME_TAG_REGEX.findAll(rawLine).toList()
            if (matches.isEmpty()) {
                val trimmed = rawLine.trim()
                if (trimmed.isNotEmpty() && !trimmed.matches(METADATA_TAG_REGEX)) {
                    plain.add(trimmed)
                }
                continue
            }

            val textWithoutTags = rawLine.replace(TIME_TAG_REGEX, "").trim()
            if (textWithoutTags.isEmpty()) continue

            // Parse time from first tag to anchor inline segments
            val firstTime = parseLineTimestamp(matches.first().groupValues[1], offsetMs)
            val (cleanText, segments) = parseInlineSegments(
                textWithoutTags,
                firstTime?.first ?: 0L,
                firstTime?.second,
            )
            if (cleanText.isEmpty()) continue

            for (m in matches) {
                val parsedTimes = parseLineTimestamp(m.groupValues[1], offsetMs) ?: continue
                val (startMs, endMs) = parsedTimes
                timed.add(
                    TimedEntry(
                        startMs = startMs,
                        endMs = endMs,
                        text = cleanText,
                        segments = segments,
                    ),
                )
            }
        }
        return timed to plain
    }

    private fun parseLineTimestamp(token: String, offsetMs: Long): Pair<Long, Long?>? {
        val clean = token.trim()
        if (clean.isEmpty()) return null
        if (clean.contains(',') || clean.contains('~')) {
            val parts = if (clean.contains(',')) clean.split(',') else clean.split('~')
            if (parts.size >= 2) {
                val part0 = parts[0].trim()
                val part1 = parts[1].trim()
                val start = if (!part0.contains(':') && !part0.contains('.')) {
                    part0.toLongOrNull()?.plus(offsetMs)?.coerceAtLeast(0L) ?: return null
                } else {
                    parseTimestampMs(part0)?.plus(offsetMs)?.coerceAtLeast(0L) ?: return null
                }

                val second = if (!part1.contains(':') && !part1.contains('.')) {
                    part1.toLongOrNull()
                } else {
                    parseTimestampMs(part1)
                }

                val end = if (second != null) {
                    if (second > start || part1.contains(':')) {
                        (second + offsetMs).coerceAtLeast(start)
                    } else {
                        start + second
                    }
                } else null
                return start to end
            }
        }
        val start = parseTimestampMs(clean)?.plus(offsetMs)?.coerceAtLeast(0L) ?: return null
        return start to null
    }

    /**
     * Universal timestamp parser supporting:
     * - hh:mm:ss.frac (e.g. 01:02:03.45 -> 3723450ms)
     * - mm:ss.frac (e.g. 01:23.45 -> 83450ms)
     * - mm:ss (e.g. 01:23 -> 83000ms)
     * - seconds with fraction (e.g. 14.2 -> 14200ms)
     * - integer seconds (e.g. 72 -> 72000ms)
     * - milliseconds (e.g. 14200 -> 14200ms)
     */
    fun parseTimestampMs(token: String): Long? {
        val clean = token.trim()
        if (clean.isEmpty()) return null
        if (clean.contains(':')) {
            val parts = clean.split(':')
            return when (parts.size) {
                2 -> {
                    val m = parts[0].toLongOrNull() ?: return null
                    val (s, ms) = parseSecAndFraction(parts[1]) ?: return null
                    m * 60_000L + s * 1000L + ms
                }
                3 -> {
                    val h = parts[0].toLongOrNull() ?: return null
                    val m = parts[1].toLongOrNull() ?: return null
                    val (s, ms) = parseSecAndFraction(parts[2]) ?: return null
                    h * 3_600_000L + m * 60_000L + s * 1000L + ms
                }
                else -> null
            }
        } else {
            if (clean.contains('.')) {
                val (s, ms) = parseSecAndFraction(clean) ?: return null
                return s * 1000L + ms
            }
            val num = clean.toLongOrNull() ?: return null
            return if (num > 600L) num else num * 1000L
        }
    }

    private fun parseSecAndFraction(str: String): Pair<Long, Long>? {
        val clean = str.trim()
        val dotIdx = clean.indexOf('.')
        if (dotIdx == -1) {
            val s = clean.toLongOrNull() ?: return null
            return s to 0L
        }
        val s = clean.substring(0, dotIdx).toLongOrNull() ?: return null
        val fracStr = clean.substring(dotIdx + 1)
        val ms = when {
            fracStr.isEmpty() -> 0L
            fracStr.length == 1 -> (fracStr.toLongOrNull() ?: 0L) * 100L
            fracStr.length == 2 -> (fracStr.toLongOrNull() ?: 0L) * 10L
            fracStr.length == 3 -> fracStr.toLongOrNull() ?: 0L
            else -> fracStr.take(3).toLongOrNull() ?: 0L
        }
        return s to ms
    }

    /**
     * Parses inline word tags like <00:10.00>word or (1000,500,0)word into LyricSegments,
     * and strips all raw timing syntax from the visible text.
     */
    private fun parseInlineSegments(
        text: String,
        lineStartMs: Long,
        lineEndMs: Long?,
    ): Pair<String, List<LyricSegment>?> {
        if (!text.contains('<') && !text.contains('(')) {
            return text to null
        }

        // 1. Try enhanced LRC angle bracket tags: <00:10.00>word1<00:10.50>word2
        val angleMatches = INLINE_ANGLE_TAG.findAll(text).toList()
        if (angleMatches.isNotEmpty()) {
            val segments = ArrayList<LyricSegment>()
            for (idx in angleMatches.indices) {
                val curMatch = angleMatches[idx]
                val segStart = parseTimestampMs(curMatch.groupValues[1]) ?: continue
                val textStart = curMatch.range.last + 1
                val textEnd = if (idx + 1 < angleMatches.size) {
                    angleMatches[idx + 1].range.first
                } else {
                    text.length
                }
                if (textStart < textEnd) {
                    val word = text.substring(textStart, textEnd)
                    val segEnd = if (idx + 1 < angleMatches.size) {
                        parseTimestampMs(angleMatches[idx + 1].groupValues[1])
                    } else {
                        lineEndMs
                    }
                    if (word.isNotEmpty()) {
                        segments.add(LyricSegment(startMs = segStart, endMs = segEnd, text = word))
                    }
                }
            }
            val clean = text.replace(INLINE_ANGLE_TAG, "").trim()
            return clean to (if (segments.isNotEmpty()) segments else null)
        }

        // 2. Try verbatim parenthesis tags: (1000,500,0)word1(1500,500,0)word2
        val parenMatches = INLINE_PAREN_TAG.findAll(text).toList()
        if (parenMatches.isNotEmpty()) {
            val segments = ArrayList<LyricSegment>()
            for (idx in parenMatches.indices) {
                val curMatch = parenMatches[idx]
                val rawStart = curMatch.groupValues[1].toLongOrNull() ?: continue
                val dur = curMatch.groupValues[2].toLongOrNull() ?: 0L
                val segStart = if (rawStart >= lineStartMs) rawStart else (lineStartMs + rawStart)
                val segEnd = segStart + dur
                val textStart = curMatch.range.last + 1
                val textEnd = if (idx + 1 < parenMatches.size) {
                    parenMatches[idx + 1].range.first
                } else {
                    text.length
                }
                if (textStart < textEnd) {
                    val word = text.substring(textStart, textEnd)
                    if (word.isNotEmpty()) {
                        segments.add(LyricSegment(startMs = segStart, endMs = segEnd, text = word))
                    }
                }
            }
            val clean = text.replace(INLINE_PAREN_TAG, "").trim()
            return clean to (if (segments.isNotEmpty()) segments else null)
        }

        // Strip any unmatched syntax
        val clean = text.replace(INLINE_ANGLE_TAG, "").replace(INLINE_PAREN_TAG, "").trim()
        return clean to null
    }

    private fun parseSrtFormat(raw: String): List<ParsedLyricLine> {
        val lines = ArrayList<ParsedLyricLine>()
        val blocks = raw.split(Regex("""\n\s*\n"""))
        for (block in blocks) {
            val blockLines = block.trim().lines().map { it.trim() }.filter { it.isNotEmpty() }
            val arrowLineIdx = blockLines.indexOfFirst { it.contains("-->") }
            if (arrowLineIdx == -1) continue
            val arrowLine = blockLines[arrowLineIdx]
            val arrowMatch = SRT_ARROW_REGEX.find(arrowLine) ?: continue
            val startMs = parseTimestampMs(arrowMatch.groupValues[1].replace(',', '.')) ?: continue
            val endMs = parseTimestampMs(arrowMatch.groupValues[2].replace(',', '.'))
            val textContent = blockLines.drop(arrowLineIdx + 1).joinToString("\n")
            val cleanText = decodeHtmlEntities(textContent).trim()
            if (cleanText.isNotEmpty()) {
                lines.add(
                    ParsedLyricLine(
                        startMs = startMs,
                        endMs = endMs,
                        original = LyricText(plainText = cleanText),
                    ),
                )
            }
        }
        return lines.sortedBy { it.startMs }
    }

    fun normalizeLrcText(raw: String): String {
        val withoutBom = raw.removePrefix("\uFEFF")
        val decoded = decodeHtmlEntities(withoutBom)
        val sb = StringBuilder(decoded.length)
        for (ch in decoded) {
            when (ch) {
                '［' -> sb.append('[')
                '］' -> sb.append(']')
                '（' -> sb.append('(')
                '）' -> sb.append(')')
                '＜' -> sb.append('<')
                '＞' -> sb.append('>')
                '：' -> sb.append(':')
                '．' -> sb.append('.')
                '，' -> sb.append(',')
                '\r' -> Unit
                else -> sb.append(ch)
            }
        }
        return sb.toString()
    }

    fun decodeHtmlEntities(input: String): String {
        if (!input.contains('&')) return input
        var s = input
            .replace("&amp;", "&")
            .replace("&lt;", "<")
            .replace("&gt;", ">")
            .replace("&quot;", "\"")
            .replace("&apos;", "'")
            .replace("&#39;", "'")
            .replace("&nbsp;", " ")
        if (s.contains("&#")) {
            s = Regex("""&#(\d+);""").replace(s) { match ->
                val code = match.groupValues[1].toIntOrNull()
                if (code != null && code in 1..0x10FFFF) String(Character.toChars(code)) else match.value
            }
            s = Regex("""&#x([0-9a-fA-F]+);""").replace(s) { match ->
                val code = match.groupValues[1].toIntOrNull(16)
                if (code != null && code in 1..0x10FFFF) String(Character.toChars(code)) else match.value
            }
        }
        return s
    }
}
