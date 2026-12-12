package com.example.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp
import java.util.UUID

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}

enum class ChannelType(val code: String, val labelEn: String, val labelKm: String) {
    MESSENGER("MESSENGER", "Messenger", "Messenger"),
    INSTAGRAM("INSTAGRAM", "Instagram", "Instagram"),
    TELEGRAM("TELEGRAM", "Telegram", "Telegram"),
    WHATSAPP("WHATSAPP", "WhatsApp", "WhatsApp"),
    SMS("SMS", "SMS", "SMS"),
    OMNICHANNEL("OMNICHANNEL", "Omnichannel", "គ្រប់បណ្តាញ");

    companion object {
        fun fromCode(raw: String?): ChannelType =
            entries.firstOrNull { it.code == raw } ?: MESSENGER

        val contactChannels: List<ChannelType> =
            listOf(MESSENGER, INSTAGRAM, TELEGRAM, WHATSAPP, SMS)
    }
}

enum class TriggerType(val code: String, val labelEn: String, val labelKm: String) {
    KEYWORD("KEYWORD", "Keyword Reply", "ពាក្យគន្លឹះ (Keyword)"),
    IG_COMMENT("IG_COMMENT", "IG/FB Comment", "មតិយោបល់ (Comment)"),
    STORY_MENTION("STORY_MENTION", "Story Mention", "លើកឈ្មោះក្នុង Story"),
    WELCOME("WELCOME", "Welcome Message", "សារស្វាគមន៍ដំបូង"),
    LINK_CLICK("LINK_CLICK", "Ref URL / Link", "ចុចតំណភ្ជាប់ Ref URL");

    companion object {
        fun fromCode(raw: String?): TriggerType =
            entries.firstOrNull { it.code == raw } ?: KEYWORD
    }
}

enum class StepType(val code: String, val labelEn: String, val labelKm: String) {
    MESSAGE("MESSAGE", "Send Message", "ផ្ញើសារ"),
    DELAY("DELAY", "Smart Delay", "រង់ចាំ (Delay)"),
    TAG("TAG", "Add Tag", "បន្ថែម Tag"),
    CONDITION("CONDITION", "Condition Branch", "លក្ខខណ្ឌ If/Else"),
    AI_REPLY("AI_REPLY", "AI Smart Step", "ឆ្លើយតបដោយ AI");

    companion object {
        fun fromCode(raw: String?): StepType =
            entries.firstOrNull { it.code == raw } ?: MESSAGE
    }
}

@Keep
@IgnoreExtraProperties
data class UserWorkspace(
    @DocumentId val id: String = "",
    val userId: String = "",
    val displayName: String = "",
    val workspaceName: String = "FlowChat Studio",
    val channels: List<String> = listOf("MESSENGER", "INSTAGRAM", "TELEGRAM"),
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class FlowStep(
    val id: String = UUID.randomUUID().toString().take(8),
    val type: String = StepType.MESSAGE.code,
    val title: String = "",
    val content: String = "",
    val actionValue: String = ""
) {
    fun toFirestoreMap(): Map<String, Any> = mapOf(
        "id" to id.ifBlank { UUID.randomUUID().toString().take(8) }.take(32),
        "type" to StepType.fromCode(type).code,
        "title" to title.trim().take(80),
        "content" to content.trim().take(1000),
        "actionValue" to actionValue.trim().take(100)
    )

    companion object {
        fun fromRawMap(map: Map<*, *>): FlowStep = FlowStep(
            id = (map["id"] as? String)?.ifBlank { null } ?: UUID.randomUUID().toString().take(8),
            type = StepType.fromCode(map["type"] as? String).code,
            title = (map["title"] as? String).orEmpty(),
            content = (map["content"] as? String).orEmpty(),
            actionValue = (map["actionValue"] as? String).orEmpty()
        )
    }
}

@Keep
@IgnoreExtraProperties
data class AutomationFlow(
    @DocumentId val id: String = "",
    val userId: String = "",
    val name: String = "",
    val channel: String = ChannelType.MESSENGER.code,
    val triggerType: String = TriggerType.KEYWORD.code,
    val triggerKeyword: String = "",
    val active: Boolean = true,
    val runsCount: Long = 0L,
    val ctrPercent: Long = 0L,
    val steps: List<Map<String, Any>> = emptyList(),
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun parsedSteps(): List<FlowStep> = steps.map { FlowStep.fromRawMap(it) }
}

@Keep
@IgnoreExtraProperties
data class Contact(
    @DocumentId val id: String = "",
    val userId: String = "",
    val name: String = "",
    val handle: String = "",
    val channel: String = ChannelType.MESSENGER.code,
    val subscribed: Boolean = true,
    val automationPaused: Boolean = false,
    val conversationStatus: String = "OPEN",
    val tags: List<String> = emptyList(),
    val notes: String = "",
    val lastMessage: String = "",
    val unreadCount: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class ChatMessage(
    @DocumentId val id: String = "",
    val userId: String = "",
    val contactId: String = "",
    val senderType: String = "AGENT",
    val text: String = "",
    val flowName: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class BroadcastCampaign(
    @DocumentId val id: String = "",
    val userId: String = "",
    val title: String = "",
    val channel: String = ChannelType.OMNICHANNEL.code,
    val targetTag: String = "",
    val messageBody: String = "",
    val status: String = "DRAFT",
    val recipientCount: Long = 0L,
    val openRatePercent: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

data class FlowTemplate(
    val id: String,
    val nameEn: String,
    val nameKm: String,
    val descEn: String,
    val descKm: String,
    val channel: ChannelType,
    val triggerType: TriggerType,
    val triggerKeyword: String,
    val steps: List<FlowStep>
)

object StarterTemplates {
    val all: List<FlowTemplate> = listOf(
        FlowTemplate(
            id = "tpl_ig_comment",
            nameEn = "IG Comment-to-DM Promo",
            nameKm = "ឆ្លើយ Comment ទៅ DM ស្វ័យប្រវត្តិ",
            descEn = "Auto-DM a discount code whenever followers comment 'PROMO'.",
            descKm = "ផ្ញើកូដបញ្ចុះតម្លៃចូលប្រអប់សារភ្លាម ពេលអតិថិជន Comment ពាក្យ PROMO។",
            channel = ChannelType.INSTAGRAM,
            triggerType = TriggerType.IG_COMMENT,
            triggerKeyword = "PROMO",
            steps = listOf(
                FlowStep(
                    id = "s1",
                    type = StepType.MESSAGE.code,
                    title = "Instant DM Promo",
                    content = "សួស្តី! អរគុណសម្រាប់ការ Comment! នេះជាកូដបញ្ចុះតម្លៃ 20% របស់អ្នក៖ FLOW20",
                    actionValue = "ប្រើកូដឥឡូវនេះ"
                ),
                FlowStep(
                    id = "s2",
                    type = StepType.TAG.code,
                    title = "Segment Lead",
                    content = "បន្ថែម Tag សម្រាប់តាមដានអតិថិជនចាប់អារម្មណ៍ប្រូម៉ូសិន",
                    actionValue = "PromoLead"
                ),
                FlowStep(
                    id = "s3",
                    type = StepType.DELAY.code,
                    title = "Follow-up Wait",
                    content = "រង់ចាំមុនផ្ញើសាររំលឹក",
                    actionValue = "30 min"
                ),
                FlowStep(
                    id = "s4",
                    type = StepType.MESSAGE.code,
                    title = "Gentle Reminder",
                    content = "តើអ្នកត្រូវការជំនួយជ្រើសរើសទំនិញដែរឬទេ? ឆ្លើយតបមកវិញបានគ្រប់ពេល!",
                    actionValue = "ជជែកជាមួយក្រុមការងារ"
                )
            )
        ),
        FlowTemplate(
            id = "tpl_messenger_shop",
            nameEn = "24/7 Messenger Order Bot",
            nameKm = "Bot ទទួលការកម្ម៉ង់ 24/7 លើ Messenger",
            descEn = "Greet shoppers, show menu highlights, tag VIPs, and answer with AI.",
            descKm = "ស្វាគមន៍អតិថិជន បង្ហាញម៉ឺនុយ និងប្រើ AI ឆ្លើយសំណួរអំពីទំនិញ។",
            channel = ChannelType.MESSENGER,
            triggerType = TriggerType.KEYWORD,
            triggerKeyword = "menu",
            steps = listOf(
                FlowStep(
                    id = "m1",
                    type = StepType.MESSAGE.code,
                    title = "Welcome & Menu",
                    content = "សួស្តី! ស្វាគមន៍មកកាន់ហាងយើងខ្ញុំ។ សូមជ្រើសរើសប្រភេទទំនិញ ឬសួរតម្លៃបានភ្លាម!",
                    actionValue = "មើលបញ្ជីតម្លៃ"
                ),
                FlowStep(
                    id = "m2",
                    type = StepType.TAG.code,
                    title = "Tag Shopper",
                    content = "កត់ត្រាជាអតិថិជនសកម្ម",
                    actionValue = "MessengerShopper"
                ),
                FlowStep(
                    id = "m3",
                    type = StepType.AI_REPLY.code,
                    title = "AI Sales Assistant",
                    content = "ឆ្លើយតបសំណួរអតិថិជនយ៉ាងរួសរាយជាភាសាខ្មែរ អំពីតម្លៃ ការដឹកជញ្ជូន និងណែនាំផលិតផល។",
                    actionValue = "Friendly Khmer Sales Tone"
                )
            )
        ),
        FlowTemplate(
            id = "tpl_telegram_vip",
            nameEn = "Telegram Lead Capture",
            nameKm = "ប្រមូលទិន្នន័យអតិថិជនលើ Telegram",
            descEn = "Qualify new subscribers on Telegram and route VIP buyers.",
            descKm = "ស្វាគមន៍សមាជិកថ្មី ចាត់ថ្នាក់ VIP និងផ្ញើព័ត៌មានពិសេស។",
            channel = ChannelType.TELEGRAM,
            triggerType = TriggerType.WELCOME,
            triggerKeyword = "/start",
            steps = listOf(
                FlowStep(
                    id = "t1",
                    type = StepType.MESSAGE.code,
                    title = "Telegram Welcome",
                    content = "សួស្តី! សូមស្វាគមន៍មកកាន់ Telegram Bot ផ្លូវការរបស់យើង។",
                    actionValue = "ចុះឈ្មោះ VIP"
                ),
                FlowStep(
                    id = "t2",
                    type = StepType.CONDITION.code,
                    title = "Check VIP Status",
                    content = "ពិនិត្យថាតើអតិថិជនមាន Tag VIP ឬអត់",
                    actionValue = "has_tag:VIP"
                ),
                FlowStep(
                    id = "t3",
                    type = StepType.TAG.code,
                    title = "Mark Subscribed",
                    content = "បន្ថែមចូលបញ្ជី Telegram",
                    actionValue = "TelegramVIP"
                )
            )
        ),
        FlowTemplate(
            id = "tpl_whatsapp_support",
            nameEn = "WhatsApp Instant Support",
            nameKm = "ជំនួយអតិថិជនរហ័សលើ WhatsApp",
            descEn = "Resolve FAQs automatically with AI before escalating to Live Chat.",
            descKm = "ប្រើ AI ឆ្លើយសំណួរញឹកញាប់ដោយស្វ័យប្រវត្តិ មុនបញ្ជូនទៅបុគ្គលិក។",
            channel = ChannelType.WHATSAPP,
            triggerType = TriggerType.KEYWORD,
            triggerKeyword = "help",
            steps = listOf(
                FlowStep(
                    id = "w1",
                    type = StepType.MESSAGE.code,
                    title = "Support Triage",
                    content = "សួស្តី! តើយើងអាចជួយអ្នកអ្វីបានដែរថ្ងៃនេះ? សូមប្រាប់បញ្ហារបស់អ្នក។",
                    actionValue = "តាមដានការដឹកជញ្ជូន"
                ),
                FlowStep(
                    id = "w2",
                    type = StepType.AI_REPLY.code,
                    title = "AI FAQ Resolver",
                    content = "ជួយដោះស្រាយបញ្ហាអតិថិជនយ៉ាងច្បាស់លាស់ និងសួរបញ្ជាក់លេខកម្ម៉ង់ប្រសិនបើចាំបាច់។",
                    actionValue = "Concise Support Agent"
                )
            )
        )
    )
}
