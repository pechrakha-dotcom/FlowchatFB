package com.example.ui.strings

data class AppCopy(
    val isKhmer: Boolean
) {
    fun t(km: String, en: String): String = if (isKhmer) km else en

    val navHome get() = t("ទំព័រដើម", "Home")
    val navFlows get() = t("ស្វ័យប្រវត្តិ", "Flows")
    val navContacts get() = t("អតិថិជន", "Contacts")
    val navLiveChat get() = t("Live Chat", "Live Chat")
    val navBroadcasts get() = t("ផ្សព្វផ្សាយ", "Broadcasts")

    val signInTitle get() = t("គ្រប់គ្រង Chat Marketing ដោយស្វ័យប្រវត្តិ", "Automate Every Customer Conversation")
    val signInSubtitle get() = t(
        "បង្កើត Visual Bot Flows, ឆ្លើយតប Comment-to-DM, ប្រអប់សារ Live Chat រួមតែមួយ និងផ្ញើ Broadcast ជាមួយ AI ជំនួយការ។",
        "Build visual chat flows, comment-to-DM triggers, omnichannel live chat, and AI-powered broadcasts synced to the cloud."
    )
    val signInButton get() = t("ចូលប្រើប្រាស់ដោយ Google", "Sign in with Google")

    val totalContacts get() = t("អតិថិជនសរុប", "Contacts")
    val activeFlows get() = t("Flows កំពុងដំណើរការ", "Active Flows")
    val totalRuns get() = t("ការឆ្លើយតបសរុប", "Total Runs")
    val openChats get() = t("សារកំពុងបើក", "Open Chats")

    val connectedChannels get() = t("បណ្តាញដែលបានភ្ជាប់", "Connected Channels")
    val quickTemplates get() = t("គំរូ Automation ស្រាប់", "Quick-Start Templates")
    val useTemplate get() = t("ប្រើគំរូនេះ", "Use Template")
    val aiBuilderTitle get() = t("បង្កើត Flow ដោយ AI", "AI Flow Builder")
    val aiBuilderSubtitle get() = t(
        "ប្រាប់គោលដៅអាជីវកម្មរបស់អ្នក ហើយ AI នឹងសង់ Trigger + ជំហានឆ្លើយតបស្វ័យប្រវត្តិភ្លាមៗ។",
        "Describe your business goal and let AI assemble triggers, messages, tags, and smart steps."
    )
    val generateWithAi get() = t("បង្កើតជាមួយ AI", "Generate with AI")
    val newFlow get() = t("បង្កើត Flow ថ្មី", "New Flow")
    val testFlow get() = t("សាកល្បង Bot", "Preview Bot")
    val saveChanges get() = t("រក្សាទុក", "Save")
    val addStep get() = t("បន្ថែមជំហាន", "Add Step")
    val activeLabel get() = t("ដំណើរការ", "Live")
    val pausedLabel get() = t("ផ្អាក", "Paused")
    val searchContacts get() = t("ស្វែងរកឈ្មោះ ឬ Tag...", "Search name, handle, or tag...")
    val addContact get() = t("បន្ថែមអតិថិជន", "Add Contact")
    val humanTakeover get() = t("បុគ្គលិកគ្រប់គ្រង", "Human Active")
    val botActive get() = t("Bot កំពុងសកម្ម", "Bot Active")
    val aiSmartReply get() = t("AI ណែនាំចម្លើយ", "AI Smart Reply")
    val triggerFlow get() = t("ផ្ញើ Flow", "Send Flow")
    val simulateIncoming get() = t("សាកសារអតិថិជន", "Test Incoming")
    val newBroadcast get() = t("បង្កើត Broadcast", "New Broadcast")
    val sendNow get() = t("ផ្ញើឥឡូវនេះ", "Send Now")
    val saveDraft get() = t("រក្សាទុកព្រាង", "Save Draft")
    val workspaceSettings get() = t("ការកំណត់ Workspace", "Workspace Settings")
    val signOut get() = t("ចាកចេញ", "Sign Out")
}
