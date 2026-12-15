package com.anmol.echofy.services.ai

import kotlinx.coroutines.withTimeoutOrNull

enum class PlayKind { TRACK, ARTIST, ALBUM, PLAYLIST }

enum class ControlAction { PAUSE, RESUME, NEXT, PREVIOUS, SEEK_FORWARD, SEEK_BACK, SHUFFLE, REPEAT }

enum class QueueAction { ADD, PLAY_NEXT, CLEAR }

enum class LibraryAction { LIKE, UNLIKE, SAVE }

sealed interface Intent {
    data class Play(val query: String, val kind: PlayKind? = null) : Intent
    data class PlayMood(
        val mood: String? = null,
        val activity: String? = null,
        val era: String? = null,
        val language: String? = null,
    ) : Intent
    data class Control(val action: ControlAction) : Intent
    data class Volume(val delta: Int? = null, val level: Int? = null) : Intent
    data class Queue(val action: QueueAction, val query: String? = null) : Intent
    data class Library(val action: LibraryAction) : Intent
    data class Search(val query: String) : Intent
    data class Unknown(val raw: String) : Intent
}

enum class IntentParseTier { RULE, LLM, FALLBACK_SEARCH }

data class ParsedIntentResult(
    val intent: Intent,
    val tier: IntentParseTier,
    val confidence: Float,
    val interpretedLabel: String,
)

/**
 * Two-tier intent parser:
 * 1) Fast offline rule/grammar parser (< 50 ms, English + Hinglish)
 * 2) LLM proxy tier via [AIProxyClient] with strict schema validation
 * 3) Safe fallback to plain keyword [Intent.Search]
 */
class IntentParser(
    private val aiProxyClient: AIProxyClient? = null,
) {
    fun parseRuleOnly(rawUtterance: String): Intent {
        val text = rawUtterance.trim()
        if (text.isEmpty()) return Intent.Unknown(rawUtterance)
        val lower = text.lowercase()

        return when {
            lower in setOf("pause", "stop", "rok do", "ruko") -> Intent.Control(ControlAction.PAUSE)
            lower in setOf("resume", "continue", "chalu karo") -> Intent.Control(ControlAction.RESUME)
            lower in setOf("next", "next song", "skip", "agla", "agla gaana") -> Intent.Control(ControlAction.NEXT)
            lower in setOf("previous", "prev", "previous song", "pichla", "pichla gaana") -> Intent.Control(ControlAction.PREVIOUS)
            lower in setOf("shuffle", "shuffle on") -> Intent.Control(ControlAction.SHUFFLE)
            lower in setOf("repeat", "loop") -> Intent.Control(ControlAction.REPEAT)
            lower in setOf("like", "like this", "pasand") -> Intent.Library(LibraryAction.LIKE)
            lower in setOf("unlike", "remove like") -> Intent.Library(LibraryAction.UNLIKE)
            lower in setOf("save", "save to library") -> Intent.Library(LibraryAction.SAVE)
            lower in setOf("clear queue", "queue clear") -> Intent.Queue(QueueAction.CLEAR)
            lower in setOf("volume up", "louder", "awaaz badhao") -> Intent.Volume(delta = +10)
            lower in setOf("volume down", "quieter", "awaaz kam karo") -> Intent.Volume(delta = -10)
            lower.startsWith("play next ") -> Intent.Queue(QueueAction.PLAY_NEXT, text.substring(10).trim())
            lower.startsWith("add to queue ") -> Intent.Queue(QueueAction.ADD, text.substring(13).trim())
            lower.startsWith("play ") -> Intent.Play(text.substring(5).trim())
            lower.endsWith(" chala do") -> Intent.Play(text.dropLast(9).trim())
            else -> Intent.Unknown(rawUtterance)
        }
    }

    suspend fun parse(
        rawUtterance: String,
        isOnline: Boolean,
        tasteSummary: String? = null,
    ): ParsedIntentResult {
        val ruleIntent = parseRuleOnly(rawUtterance)
        if (ruleIntent !is Intent.Unknown) {
            return ParsedIntentResult(
                intent = ruleIntent,
                tier = IntentParseTier.RULE,
                confidence = 0.95f,
                interpretedLabel = describeIntent(ruleIntent),
            )
        }

        if (isOnline && aiProxyClient != null) {
            val llmResult = withTimeoutOrNull(6_000L) {
                aiProxyClient.parseIntent(rawUtterance, tasteSummary)
            }?.getOrNull()

            if (llmResult != null && llmResult !is Intent.Unknown) {
                return ParsedIntentResult(
                    intent = llmResult,
                    tier = IntentParseTier.LLM,
                    confidence = 0.85f,
                    interpretedLabel = describeIntent(llmResult),
                )
            }
        }

        val fallback = Intent.Search(rawUtterance.trim())
        return ParsedIntentResult(
            intent = fallback,
            tier = IntentParseTier.FALLBACK_SEARCH,
            confidence = 0.5f,
            interpretedLabel = "Search: ${fallback.query}",
        )
    }

    private fun describeIntent(intent: Intent): String = when (intent) {
        is Intent.Play -> "Play ${intent.query}"
        is Intent.PlayMood -> listOfNotNull(intent.mood, intent.activity, intent.era, intent.language)
            .joinToString(" • ").ifEmpty { "Mood mix" }
        is Intent.Control -> "Control: ${intent.action.name.lowercase()}"
        is Intent.Volume -> if (intent.delta != null) "Volume ${if (intent.delta > 0) "+" else ""}${intent.delta}%" else "Volume ${intent.level}%"
        is Intent.Queue -> "Queue ${intent.action.name.lowercase()}"
        is Intent.Library -> "Library: ${intent.action.name.lowercase()}"
        is Intent.Search -> "Search: ${intent.query}"
        is Intent.Unknown -> intent.raw
    }
}
