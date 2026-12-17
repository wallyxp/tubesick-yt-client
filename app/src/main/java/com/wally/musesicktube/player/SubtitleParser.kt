package com.wally.musesicktube.player

data class SubtitleCue(
    val startMs: Long,
    val endMs: Long,
    val text: String
)

/**
 * Parses YouTube caption payloads (WebVTT, plus the XML timedtext variants returned by the
 * Android/legacy clients when `fmt=vtt` is ignored) into timestamped cues.
 */
object SubtitleParser {

    private val vttTimingLine = Regex(
        """((?:\d{1,2}:)?\d{1,2}:\d{2}[.,]\d{1,3})\s*-->\s*((?:\d{1,2}:)?\d{1,2}:\d{2}[.,]\d{1,3})"""
    )
    private val xmlCueTag = Regex(
        """<(?:text|p)\b([^>]*)>(.*?)</(?:text|p)>""",
        setOf(RegexOption.DOT_MATCHES_ALL, RegexOption.IGNORE_CASE)
    )
    private val attrStart = Regex("""\bstart\s*=\s*"([^"]+)"""")
    private val attrDur = Regex("""\bdur\s*=\s*"([^"]+)"""")
    private val attrT = Regex("""(?:^|\s)t\s*=\s*"([^"]+)"""")
    private val attrD = Regex("""(?:^|\s)d\s*=\s*"([^"]+)"""")
    private val htmlTag = Regex("""<[^>]*>""")
    private val whitespace = Regex("""[ \t]+""")
    private val numericEntity = Regex("""&#(x?[0-9a-fA-F]+);""")

    fun parse(raw: String): List<SubtitleCue> {
        val trimmed = raw.trim()
        if (trimmed.isEmpty()) return emptyList()

        val primary = if (trimmed.contains("WEBVTT", ignoreCase = true)) {
            parseVtt(trimmed)
        } else {
            parseXmlTimedText(trimmed)
        }
        val cues = primary.ifEmpty { parseXmlTimedText(trimmed) }
        return cues
            .filter { it.text.isNotBlank() && it.endMs > it.startMs }
            .sortedBy { it.startMs }
    }

    fun activeTextAt(cues: List<SubtitleCue>, positionMs: Long): String? {
        if (cues.isEmpty()) return null
        return cues.lastOrNull { positionMs >= it.startMs && positionMs < it.endMs }?.text
    }

    private fun parseVtt(raw: String): List<SubtitleCue> {
        val cues = mutableListOf<SubtitleCue>()
        val lines = raw.replace("\r\n", "\n").replace('\r', '\n').split('\n')
        var i = 0
        while (i < lines.size) {
            val timingMatch = vttTimingLine.find(lines[i])
            if (timingMatch == null) {
                i++
                continue
            }
            val startMs = parseTimestamp(timingMatch.groupValues[1])
            val endMs = parseTimestamp(timingMatch.groupValues[2])
            var j = i + 1
            val textLines = mutableListOf<String>()
            while (j < lines.size) {
                val line = lines[j]
                if (line.isBlank() || vttTimingLine.containsMatchIn(line)) break
                textLines.add(line)
                j++
            }
            val cueText = cleanCueText(textLines.joinToString("\n"))
            if (startMs >= 0L && endMs > startMs && cueText.isNotBlank()) {
                cues.add(SubtitleCue(startMs, endMs, cueText))
            }
            i = j
        }
        return cues
    }

    private fun parseXmlTimedText(raw: String): List<SubtitleCue> {
        val cues = mutableListOf<SubtitleCue>()
        for (match in xmlCueTag.findAll(raw)) {
            val attrs = match.groupValues[1]
            val body = match.groupValues[2]
            val tAttr = attrT.find(attrs)?.groupValues?.getOrNull(1)
            val dAttr = attrD.find(attrs)?.groupValues?.getOrNull(1)
            val startMs: Long
            val durMs: Long
            if (tAttr != null && dAttr != null) {
                // Android timedtext format 3: t/d are milliseconds.
                startMs = tAttr.trim().toDoubleOrNull()?.toLong() ?: continue
                durMs = dAttr.trim().toDoubleOrNull()?.toLong() ?: continue
            } else {
                // Legacy timedtext: start/dur are seconds (float).
                val s = attrStart.find(attrs)?.groupValues?.getOrNull(1)?.trim()?.toDoubleOrNull() ?: continue
                val dur = attrDur.find(attrs)?.groupValues?.getOrNull(1)?.trim()?.toDoubleOrNull() ?: continue
                startMs = (s * 1000.0).toLong()
                durMs = (dur * 1000.0).toLong()
            }
            val cueText = cleanCueText(body)
            if (durMs > 0L && cueText.isNotBlank()) {
                cues.add(SubtitleCue(startMs, startMs + durMs, cueText))
            }
        }
        return cues
    }

    private fun parseTimestamp(value: String): Long {
        val parts = value.trim().replace(',', '.').split(':')
        if (parts.isEmpty()) return -1L
        val seconds = parts.last().toDoubleOrNull() ?: return -1L
        val minutes = if (parts.size >= 2) parts[parts.size - 2].toLongOrNull() ?: 0L else 0L
        val hours = if (parts.size >= 3) parts[parts.size - 3].toLongOrNull() ?: 0L else 0L
        return ((hours * 3600.0 + minutes * 60.0) * 1000.0 + seconds * 1000.0).toLong()
    }

    private fun cleanCueText(input: String): String {
        var s = input
        s = s.replace(Regex("""(?i)<br\s*/?>"""), "\n")
        s = htmlTag.replace(s, "")
        s = decodeEntities(decodeEntities(s))
        s = s.replace('\u00A0', ' ')
        return s.split('\n')
            .map { whitespace.replace(it.trim(), " ") }
            .filter { it.isNotEmpty() }
            .joinToString("\n")
            .trim()
    }

    private fun decodeEntities(input: String): String {
        var s = input
            .replace("&nbsp;", " ")
            .replace("&lt;", "<")
            .replace("&gt;", ">")
            .replace("&quot;", "\"")
            .replace("&apos;", "'")
            .replace("&#39;", "'")
            .replace("&amp;", "&")
        s = numericEntity.replace(s) { m ->
            val token = m.groupValues[1]
            val code = if (token.startsWith("x", ignoreCase = true)) {
                token.drop(1).toIntOrNull(16)
            } else {
                token.toIntOrNull()
            }
            if (code != null && code > 0) {
                runCatching { String(Character.toChars(code)) }.getOrDefault(m.value)
            } else {
                m.value
            }
        }
        return s
    }
}
