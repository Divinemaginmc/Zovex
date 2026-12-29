package com.divinemaginmc.zovex.ui.pages.setting

import androidx.annotation.StringRes
import com.divinemaginmc.zovex.R
import com.divinemaginmc.zovex.Screen

/**
 * Stable id for one hub row. Icons live in [SettingCategoryPage]; this catalog only owns
 * grouping + copy so the hub and the category pages cannot drift apart on routes.
 */
enum class SettingsHubItemId {
    THEME,
    UI,
    GENERAL,
    NOTIF_PREFS,
    MODELS,
    PROVIDERS,
    SEARCH,
    SPEECH,
    NETWORK,
    ASSISTANT,
    EXTENSIONS,
    SUB_AGENTS,
    MCP,
    WORKFLOWS,
    SCHEDULED,
    TOOL_APPROVALS,
    ACCESSIBILITY,
    FLOATING_BALL,
    NOTIF_ACCESS,
    PERMISSIONS,
    SHIZUKU,
    TERMUX,
    SSH,
    SECRETS,
    WEB,
    TELEGRAM,
    BROWSER,
    BACKUP,
    FILES,
    DOCTOR,
    LOGS,
    ABOUT,
}

enum class SettingsHubSectionId {
    APPEARANCE,
    MODELS,
    ASSISTANT,
    DEVICE,
    CONNECTIONS,
    DATA,
    ABOUT,
}

data class SettingsHubItemCopy(
    @param:StringRes val titleRes: Int,
    @param:StringRes val descriptionRes: Int? = null,
)

/** One navigable hub row. */
data class SettingsHubItemDef(
    val id: SettingsHubItemId,
    val route: Screen?,
    val copy: SettingsHubItemCopy,
)

data class SettingsHubSectionDef(
    val id: SettingsHubSectionId,
    @param:StringRes val titleRes: Int,
    val items: List<SettingsHubItemId>,
)

/** All hub rows keyed by id. */
val settingsHubItems: Map<SettingsHubItemId, SettingsHubItemDef> = listOf(
    SettingsHubItemDef(
        id = SettingsHubItemId.THEME,
        route = Screen.SettingPreferencesTheme,
        copy = SettingsHubItemCopy(R.string.setting_page_preferences_theme, R.string.setting_page_preferences_theme_desc),
    ),
    SettingsHubItemDef(
        id = SettingsHubItemId.UI,
        route = Screen.SettingPreferencesUI,
        copy = SettingsHubItemCopy(R.string.setting_page_hub_chat_display, R.string.setting_page_hub_chat_display_desc),
    ),
    SettingsHubItemDef(
        id = SettingsHubItemId.GENERAL,
        route = Screen.SettingPreferencesGeneral,
        copy = SettingsHubItemCopy(R.string.setting_page_hub_chat_actions, R.string.setting_page_hub_chat_actions_desc),
    ),
    SettingsHubItemDef(
        id = SettingsHubItemId.NOTIF_PREFS,
        route = Screen.SettingPreferencesNotification,
        copy = SettingsHubItemCopy(R.string.setting_page_hub_app_alerts, R.string.setting_page_hub_app_alerts_desc),
    ),
    SettingsHubItemDef(
        id = SettingsHubItemId.MODELS,
        route = Screen.SettingModels,
        copy = SettingsHubItemCopy(R.string.setting_model_page_title, R.string.setting_page_default_model_desc),
    ),
    SettingsHubItemDef(
        id = SettingsHubItemId.PROVIDERS,
        route = Screen.SettingProvider,
        copy = SettingsHubItemCopy(R.string.setting_page_providers, R.string.setting_page_providers_desc),
    ),
    SettingsHubItemDef(
        id = SettingsHubItemId.SEARCH,
        route = Screen.SettingSearch,
        copy = SettingsHubItemCopy(R.string.setting_page_search_service, R.string.setting_page_search_service_desc),
    ),
    SettingsHubItemDef(
        id = SettingsHubItemId.SPEECH,
        route = Screen.SettingSpeech,
        copy = SettingsHubItemCopy(R.string.setting_page_tts_service, R.string.setting_page_tts_service_desc),
    ),
    SettingsHubItemDef(
        id = SettingsHubItemId.NETWORK,
        route = Screen.SettingPreferencesNetwork,
        copy = SettingsHubItemCopy(R.string.setting_page_preferences_network, R.string.setting_page_hub_network_desc),
    ),
    SettingsHubItemDef(
        id = SettingsHubItemId.ASSISTANT,
        route = Screen.Assistant,
        copy = SettingsHubItemCopy(R.string.setting_page_assistant, R.string.setting_page_assistant_desc),
    ),
    SettingsHubItemDef(
        id = SettingsHubItemId.EXTENSIONS,
        route = Screen.Extensions,
        copy = SettingsHubItemCopy(R.string.setting_page_extensions, R.string.setting_page_extensions_desc),
    ),
    SettingsHubItemDef(
        id = SettingsHubItemId.SUB_AGENTS,
        route = Screen.SettingSubAgents,
        copy = SettingsHubItemCopy(R.string.setting_page_sub_agents, R.string.setting_page_sub_agents_desc),
    ),
    SettingsHubItemDef(
        id = SettingsHubItemId.MCP,
        route = Screen.SettingMcp,
        copy = SettingsHubItemCopy(R.string.setting_page_mcp, R.string.setting_page_mcp_desc),
    ),
    SettingsHubItemDef(
        id = SettingsHubItemId.WORKFLOWS,
        route = Screen.SettingWorkflows,
        copy = SettingsHubItemCopy(R.string.setting_page_workflows, R.string.setting_page_workflows_desc),
    ),
    SettingsHubItemDef(
        id = SettingsHubItemId.SCHEDULED,
        route = Screen.SettingScheduledJobs,
        copy = SettingsHubItemCopy(R.string.setting_page_scheduled_jobs, R.string.setting_page_scheduled_jobs_desc),
    ),
    SettingsHubItemDef(
        id = SettingsHubItemId.TOOL_APPROVALS,
        route = Screen.SettingToolApprovals,
        copy = SettingsHubItemCopy(R.string.setting_page_tool_approvals, R.string.setting_page_tool_approvals_desc),
    ),
    SettingsHubItemDef(
        id = SettingsHubItemId.ACCESSIBILITY,
        route = Screen.SettingAccessibility,
        copy = SettingsHubItemCopy(R.string.setting_page_accessibility, R.string.setting_page_accessibility_desc),
    ),
    SettingsHubItemDef(
        id = SettingsHubItemId.FLOATING_BALL,
        route = Screen.SettingFloatingBall,
        copy = SettingsHubItemCopy(R.string.setting_page_floating_ball, R.string.setting_page_floating_ball_desc),
    ),
    SettingsHubItemDef(
        id = SettingsHubItemId.NOTIF_ACCESS,
        route = Screen.SettingNotifications,
        copy = SettingsHubItemCopy(R.string.setting_page_hub_notif_access, R.string.setting_page_hub_notif_access_desc),
    ),
    SettingsHubItemDef(
        id = SettingsHubItemId.PERMISSIONS,
        route = Screen.SettingPermissions,
        copy = SettingsHubItemCopy(R.string.setting_page_permissions, R.string.setting_page_permissions_desc),
    ),
    SettingsHubItemDef(
        id = SettingsHubItemId.SHIZUKU,
        route = Screen.SettingShizuku,
        copy = SettingsHubItemCopy(R.string.setting_page_shizuku, R.string.setting_page_shizuku_desc),
    ),
    SettingsHubItemDef(
        id = SettingsHubItemId.TERMUX,
        route = Screen.SettingTermux,
        copy = SettingsHubItemCopy(R.string.setting_page_termux, R.string.setting_page_termux_desc),
    ),
    SettingsHubItemDef(
        id = SettingsHubItemId.SSH,
        route = Screen.SettingSsh,
        copy = SettingsHubItemCopy(R.string.setting_page_ssh, R.string.setting_page_ssh_desc),
    ),
    SettingsHubItemDef(
        id = SettingsHubItemId.SECRETS,
        route = Screen.SettingSecrets,
        copy = SettingsHubItemCopy(R.string.setting_page_secrets, R.string.setting_page_secrets_desc),
    ),
    SettingsHubItemDef(
        id = SettingsHubItemId.WEB,
        route = Screen.SettingWeb,
        copy = SettingsHubItemCopy(R.string.setting_page_web_server, R.string.setting_page_web_server_desc),
    ),
    SettingsHubItemDef(
        id = SettingsHubItemId.TELEGRAM,
        route = Screen.SettingTelegram,
        copy = SettingsHubItemCopy(R.string.setting_page_telegram, R.string.setting_page_telegram_desc),
    ),
    SettingsHubItemDef(
        id = SettingsHubItemId.BROWSER,
        route = Screen.SettingBrowser,
        copy = SettingsHubItemCopy(R.string.setting_page_browser, R.string.setting_page_browser_desc),
    ),
    SettingsHubItemDef(
        id = SettingsHubItemId.BACKUP,
        route = Screen.Backup,
        copy = SettingsHubItemCopy(R.string.setting_page_data_backup, R.string.setting_page_data_backup_desc),
    ),
    SettingsHubItemDef(
        id = SettingsHubItemId.FILES,
        route = Screen.SettingFiles,
        copy = SettingsHubItemCopy(R.string.setting_files_page_title, null),
    ),
    SettingsHubItemDef(
        id = SettingsHubItemId.DOCTOR,
        route = Screen.SettingDoctor,
        copy = SettingsHubItemCopy(R.string.setting_page_doctor, R.string.setting_page_doctor_desc),
    ),
    SettingsHubItemDef(
        id = SettingsHubItemId.LOGS,
        route = Screen.Log,
        copy = SettingsHubItemCopy(R.string.setting_page_request_logs, R.string.setting_page_request_logs_desc),
    ),
    SettingsHubItemDef(
        id = SettingsHubItemId.ABOUT,
        route = Screen.SettingAbout,
        copy = SettingsHubItemCopy(R.string.setting_page_about, R.string.setting_page_about_desc),
    ),
).associateBy { it.id }

/**
 * The settings home shows one row per section; each section renders its rows on a
 * [SettingCategoryPage]. Same shape as the chat apps: a short top list, details inside.
 */
private val sections: List<SettingsHubSectionDef> = listOf(
    SettingsHubSectionDef(
        id = SettingsHubSectionId.APPEARANCE,
        titleRes = R.string.setting_page_group_appearance_reorg,
        items = listOf(
            SettingsHubItemId.THEME,
            SettingsHubItemId.UI,
            SettingsHubItemId.GENERAL,
            SettingsHubItemId.NOTIF_PREFS,
        ),
    ),
    SettingsHubSectionDef(
        id = SettingsHubSectionId.MODELS,
        titleRes = R.string.setting_page_group_models,
        items = listOf(
            SettingsHubItemId.MODELS,
            SettingsHubItemId.PROVIDERS,
            SettingsHubItemId.SEARCH,
            SettingsHubItemId.SPEECH,
        ),
    ),
    SettingsHubSectionDef(
        id = SettingsHubSectionId.ASSISTANT,
        titleRes = R.string.setting_page_group_assistant,
        items = listOf(
            SettingsHubItemId.ASSISTANT,
            SettingsHubItemId.EXTENSIONS,
            SettingsHubItemId.SUB_AGENTS,
            SettingsHubItemId.MCP,
            SettingsHubItemId.WORKFLOWS,
            SettingsHubItemId.SCHEDULED,
            SettingsHubItemId.TOOL_APPROVALS,
        ),
    ),
    SettingsHubSectionDef(
        id = SettingsHubSectionId.DEVICE,
        titleRes = R.string.setting_page_group_device,
        items = listOf(
            SettingsHubItemId.ACCESSIBILITY,
            SettingsHubItemId.FLOATING_BALL,
            SettingsHubItemId.NOTIF_ACCESS,
            SettingsHubItemId.PERMISSIONS,
            SettingsHubItemId.SHIZUKU,
            SettingsHubItemId.TERMUX,
        ),
    ),
    SettingsHubSectionDef(
        id = SettingsHubSectionId.CONNECTIONS,
        titleRes = R.string.setting_page_group_connections_reorg,
        items = listOf(
            SettingsHubItemId.NETWORK,
            SettingsHubItemId.SSH,
            SettingsHubItemId.SECRETS,
            SettingsHubItemId.WEB,
            SettingsHubItemId.TELEGRAM,
            SettingsHubItemId.BROWSER,
        ),
    ),
    SettingsHubSectionDef(
        id = SettingsHubSectionId.DATA,
        titleRes = R.string.setting_page_group_data,
        items = listOf(SettingsHubItemId.BACKUP, SettingsHubItemId.FILES),
    ),
    SettingsHubSectionDef(
        id = SettingsHubSectionId.ABOUT,
        titleRes = R.string.setting_page_group_about,
        items = listOf(
            SettingsHubItemId.DOCTOR,
            SettingsHubItemId.LOGS,
            SettingsHubItemId.ABOUT,
        ),
    ),
)

fun settingsHubSections(): List<SettingsHubSectionDef> = sections

/** Hub rows for search index (one entry per destination). */
fun settingsHubSearchRows(): List<Triple<SettingsHubItemDef, SettingsHubItemCopy, Int>> {
    val out = mutableListOf<Triple<SettingsHubItemDef, SettingsHubItemCopy, Int>>()
    for (section in sections) {
        val groupRes = section.titleRes
        for (id in section.items) {
            val def = settingsHubItems.getValue(id)
            if (def.route == null) continue
            out += Triple(def, def.copy, groupRes)
        }
    }
    return out
}
