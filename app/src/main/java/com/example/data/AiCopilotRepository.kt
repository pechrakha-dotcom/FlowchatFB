package com.example.data

import android.util.Log
import com.example.model.ChannelType
import com.example.model.ChatMessage
import com.example.model.FlowStep
import com.example.model.StepType
import com.example.model.TriggerType
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withTimeout
import org.json.JSONObject
import java.util.UUID

private const val TAG = "AiCopilotRepo"
private const val PRIMARY_TIMEOUT_MS = 25_000L
private const val FALLBACK_TIMEOUT_MS = 35_000L

private val TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:429|503|504)\\b")
private val NON_TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:400|401|403)\\b")
private val TRANSIENT_SERVER_ERROR_PHRASES = listOf(
    "unavailable",
    "overloaded",
    "high demand",
    "resource exhausted",
    "resource_exhausted",
    "quota",
    "rate limit",
    "too many requests",
    "deadline exceeded"
)

data class GeneratedFlowDraft(
    val name: String,
    val channel: ChannelType,
    val triggerType: TriggerType,
    val triggerKeyword: String,
    val steps: List<FlowStep>
)

class AiCopilotRepository {

    // --- 1. STRUCTURED FLOW GENERATOR SCHEMA ---
    private val flowSchema = Schema.obj(
        properties = mapOf(
            "name" to Schema.string(description = "Short descriptive name for the automation flow"),
            "channel" to Schema.enumeration(
                values = listOf("MESSENGER", "INSTAGRAM", "TELEGRAM", "WHATSAPP", "SMS", "OMNICHANNEL"),
                description = "Primary channel for the flow"
            ),
            "triggerType" to Schema.enumeration(
                values = listOf("KEYWORD", "IG_COMMENT", "STORY_MENTION", "WELCOME", "LINK_CLICK"),
                description = "How the automation is triggered"
            ),
            "triggerKeyword" to Schema.string(description = "Short trigger keyword or phrase"),
            "steps" to Schema.array(
                items = Schema.obj(
                    properties = mapOf(
                        "type" to Schema.enumeration(
                            values = listOf("MESSAGE", "DELAY", "TAG", "CONDITION", "AI_REPLY"),
                            description = "Step node type"
                        ),
                        "title" to Schema.string(description = "Short step card title"),
                        "content" to Schema.string(description = "Message copy, condition detail, or AI instruction"),
                        "actionValue" to Schema.string(description = "Quick reply button label, tag name, delay duration, or condition expression")
                    )
                ),
                description = "3 to 5 sequential chat marketing automation steps"
            )
        )
    )

    private fun flowModelConfig(level: ThinkingLevel) = generationConfig {
        responseMimeType = "application/json"
        responseSchema = flowSchema
        maxOutputTokens = 4096
        thinkingConfig = thinkingConfig {
            thinkingLevel = level
        }
    }

    private val primaryFlowModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-4-hydrogen",
            generationConfig = flowModelConfig(ThinkingLevel.LOW),
            systemInstruction = content {
                text(
                    "You are an expert chat marketing architect like ManyChat. " +
                        "Design concise, high-converting chat automation flows with 3 to 5 steps. " +
                        "Match the user's language (Khmer if the prompt is in Khmer, English if in English)."
                )
            }
        )
    }

    private val fallbackFlowModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-3.5-flash-lite",
            generationConfig = flowModelConfig(ThinkingLevel.MINIMAL),
            systemInstruction = content {
                text(
                    "You are an expert chat marketing architect like ManyChat. " +
                        "Design concise, high-converting chat automation flows with 3 to 5 steps. " +
                        "Match the user's language (Khmer if the prompt is in Khmer, English if in English)."
                )
            }
        )
    }

    // --- 2. STRUCTURED SMART REPLY SCHEMA ---
    private val smartReplySchema = Schema.obj(
        properties = mapOf(
            "suggestions" to Schema.array(
                items = Schema.string(description = "Short, friendly live-chat reply message"),
                description = "Exactly 3 distinct reply options"
            )
        )
    )

    private fun replyModelConfig(level: ThinkingLevel) = generationConfig {
        responseMimeType = "application/json"
        responseSchema = smartReplySchema
        maxOutputTokens = 2048
        thinkingConfig = thinkingConfig {
            thinkingLevel = level
        }
    }

    private val primaryReplyModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-4-hydrogen",
            generationConfig = replyModelConfig(ThinkingLevel.LOW)
        )
    }

    private val fallbackReplyModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-3.5-flash-lite",
            generationConfig = replyModelConfig(ThinkingLevel.MINIMAL)
        )
    }

    // --- 3. STREAMING AI STEP BOT MODEL ---
    private fun botStepConfig(level: ThinkingLevel) = generationConfig {
        maxOutputTokens = 1024
        thinkingConfig = thinkingConfig {
            thinkingLevel = level
        }
    }

    private val primaryBotModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-4-hydrogen",
            generationConfig = botStepConfig(ThinkingLevel.LOW)
        )
    }

    private val fallbackBotModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-3.5-flash-lite",
            generationConfig = botStepConfig(ThinkingLevel.MINIMAL)
        )
    }

    private fun isTransientAiFailure(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) {
            return true
        }
        if (e is ServerException) {
            val message = e.message.orEmpty().lowercase()
            if ("app check" in message || NON_TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message)) {
                return false
            }
            return TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message) ||
                TRANSIENT_SERVER_ERROR_PHRASES.any { phrase -> phrase in message }
        }
        return false
    }

    private suspend fun <T> runWithFallback(
        primary: GenerativeModel,
        fallback: GenerativeModel,
        block: suspend (GenerativeModel) -> T
    ): T {
        try {
            return withTimeout(PRIMARY_TIMEOUT_MS) { block(primary) }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary model timed out after ${PRIMARY_TIMEOUT_MS}ms; falling back", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientAiFailure(e)) {
                throw e
            }
            Log.w(TAG, "Primary model hit transient error; falling back", e)
        }
        return withTimeout(FALLBACK_TIMEOUT_MS) { block(fallback) }
    }

    suspend fun generateFlowFromPrompt(prompt: String, preferKhmer: Boolean): GeneratedFlowDraft {
        val langHint = if (preferKhmer) {
            "Respond in natural Khmer unless the user prompt is strictly in English."
        } else {
            "Respond in the same language as the user prompt."
        }
        val fullPrompt = "Build a complete chat marketing automation flow for this business goal:\n$prompt\n\n$langHint"

        val jsonString = runWithFallback(primaryFlowModel, fallbackFlowModel) { model ->
            val buffer = StringBuilder()
            model.generateContentStream(fullPrompt).collect { chunk ->
                buffer.append(chunk.text.orEmpty())
            }
            buffer.toString()
        }

        require(jsonString.isNotBlank()) { "AI returned an empty flow response." }

        val root = JSONObject(jsonString)
        val name = root.optString("name", "AI Automation Flow").trim().take(100).ifBlank { "AI Automation Flow" }
        val channel = ChannelType.fromCode(root.optString("channel", "MESSENGER"))
        val triggerType = TriggerType.fromCode(root.optString("triggerType", "KEYWORD"))
        val triggerKeyword = root.optString("triggerKeyword", "info").trim().take(100)
        val stepsArray = root.optJSONArray("steps")
        val steps = buildList {
            if (stepsArray != null) {
                for (i in 0 until stepsArray.length().coerceAtMost(12)) {
                    val obj = stepsArray.optJSONObject(i) ?: continue
                    add(
                        FlowStep(
                            id = UUID.randomUUID().toString().take(8),
                            type = StepType.fromCode(obj.optString("type", "MESSAGE")).code,
                            title = obj.optString("title", "Step ${i + 1}").take(80),
                            content = obj.optString("content", "").take(1000),
                            actionValue = obj.optString("actionValue", "").take(100)
                        )
                    )
                }
            }
        }
        require(steps.isNotEmpty()) { "AI did not generate any automation steps." }
        return GeneratedFlowDraft(
            name = name,
            channel = channel,
            triggerType = triggerType,
            triggerKeyword = triggerKeyword,
            steps = steps
        )
    }

    suspend fun generateSmartReplies(
        contactName: String,
        recentMessages: List<ChatMessage>,
        preferKhmer: Boolean
    ): List<String> {
        val transcript = if (recentMessages.isEmpty()) {
            "Customer $contactName just opened a chat."
        } else {
            recentMessages.takeLast(8).joinToString("\n") { msg ->
                "${msg.senderType}: ${msg.text}"
            }
        }
        val langHint = if (preferKhmer) {
            "Write the 3 suggested agent replies in natural polite Khmer (or match the customer's language if English)."
        } else {
            "Match the customer's language."
        }
        val prompt = "You are a helpful live chat agent inside a chat marketing platform. " +
            "Suggest 3 short, friendly, actionable replies for $contactName based on this chat:\n$transcript\n\n$langHint"

        val jsonString = runWithFallback(primaryReplyModel, fallbackReplyModel) { model ->
            val buffer = StringBuilder()
            model.generateContentStream(prompt).collect { chunk ->
                buffer.append(chunk.text.orEmpty())
            }
            buffer.toString()
        }

        require(jsonString.isNotBlank()) { "AI returned an empty reply list." }
        val root = JSONObject(jsonString)
        val arr = root.optJSONArray("suggestions")
        return buildList {
            if (arr != null) {
                for (i in 0 until arr.length().coerceAtMost(3)) {
                    val text = arr.optString(i, "").trim()
                    if (text.isNotEmpty()) add(text)
                }
            }
        }
    }

    suspend fun runAiBotStep(
        instruction: String,
        customerMessage: String,
        contactName: String,
        preferKhmer: Boolean
    ): String {
        val langHint = if (preferKhmer) "Reply in Khmer unless the customer wrote in English." else "Match the customer's language."
        val prompt = "You are an automated chat assistant replying to $contactName.\n" +
            "Bot instruction: $instruction\n" +
            "Customer message: $customerMessage\n" +
            "Keep your reply concise (1-3 sentences), warm, and ready to send in a chat bubble. $langHint"

        val reply = runWithFallback(primaryBotModel, fallbackBotModel) { model ->
            val buffer = StringBuilder()
            model.generateContentStream(prompt).collect { chunk ->
                buffer.append(chunk.text.orEmpty())
            }
            buffer.toString().trim()
        }
        require(reply.isNotBlank()) { "AI returned an empty bot step reply." }
        return reply
    }
}
