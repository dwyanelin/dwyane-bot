package com.dwyanelin.dwyanebot.domain.automation

import java.util.UUID

/**
 * Deterministic local multi-step Accessibility UI workflows for closed Android apps
 * that do not expose official public APIs (Instagram DM, LINE, Shopee, Uber Eats).
 */
object AppWorkflowRecipes {

    const val PKG_INSTAGRAM = "com.instagram.android"
    const val PKG_LINE = "jp.naver.line.android"
    const val PKG_SHOPEE = "com.shopee.tw"
    const val PKG_UBER_EATS = "com.ubercab.eats"
    const val PKG_RVX_MUSIC = "app.rvx.android.apps.youtube.music"
    const val PKG_REVANCED_MUSIC = "app.revanced.android.apps.youtube.music"
    const val PKG_RVX_VIDEO = "app.rvx.android.youtube"
    const val PKG_REVANCED_VIDEO = "app.revanced.android.youtube"
    private const val PKG_STOCK_YT_MUSIC = "com.google.android.apps.youtube.music"
    private const val PKG_STOCK_YT_VIDEO = "com.google.android.youtube"
    private const val WORKFLOW_TTL_MS = 28_000L
    private val igHandleRegex = Regex("""^[A-Za-z0-9._]{1,30}$""")

    fun isValidInstagramHandle(candidate: String): Boolean {
        val cleaned = candidate.trim().removePrefix("@")
        return cleaned.isNotEmpty() && igHandleRegex.matches(cleaned)
    }

    fun isModdedYouTubeMusicPackage(packageName: String): Boolean {
        val lower = packageName.lowercase()
        return lower == PKG_RVX_MUSIC ||
            lower == PKG_REVANCED_MUSIC ||
            (lower.contains("youtube.music") && lower != PKG_STOCK_YT_MUSIC)
    }

    fun isModdedYouTubeVideoPackage(packageName: String): Boolean {
        val lower = packageName.lowercase()
        return lower == PKG_RVX_VIDEO ||
            lower == PKG_REVANCED_VIDEO ||
            (!lower.contains("music") && lower.contains("youtube") && lower != PKG_STOCK_YT_VIDEO)
    }

    fun buildInstagramDmWorkflow(recipient: String, message: String?, nowEpochMs: Long = System.currentTimeMillis()): MultiStepUiWorkflow {
        val steps = mutableListOf(
            UiStepRule(
                stepId = "ig_open_inbox",
                description = "進入 IG 私訊收件匣",
                action = UiStepAction.CLICK_OPTIONAL,
                descHints = listOf("訊息", "私訊", "direct", "messenger", "發送訊息", "聊天室"),
                viewIdHints = listOf("action_bar_inbox_button", "inbox_button", "direct_inbox"),
                settleDelayMs = 800L,
                maxWaitMs = 3_500L,
                optional = true
            ),
            UiStepRule(
                stepId = "ig_tap_search",
                description = "點開私訊搜尋欄",
                action = UiStepAction.CLICK_NODE,
                textHints = listOf("搜尋", "search", "問 meta ai 或搜尋"),
                descHints = listOf("搜尋", "search"),
                viewIdHints = listOf("search_edit_text", "row_search_edit_text", "search_bar"),
                settleDelayMs = 600L
            ),
            UiStepRule(
                stepId = "ig_type_recipient",
                description = "搜尋聯絡人 $recipient",
                action = UiStepAction.INPUT_TEXT,
                viewIdHints = listOf("search_edit_text", "row_search_edit_text", "search"),
                textPayload = recipient,
                settleDelayMs = 1_100L
            ),
            UiStepRule(
                stepId = "ig_pick_recipient",
                description = "點進與 $recipient 的對話",
                action = UiStepAction.CLICK_RESULT_TEXT,
                textPayload = recipient,
                settleDelayMs = 850L
            )
        )

        if (!message.isNullOrBlank()) {
            steps.add(
                UiStepRule(
                    stepId = "ig_type_message",
                    description = "輸入草稿訊息（請手動按送出）",
                    action = UiStepAction.INPUT_TEXT,
                    textHints = listOf("發送訊息", "訊息", "message"),
                    viewIdHints = listOf("row_thread_composer_edittext", "composer_edittext"),
                    textPayload = message,
                    settleDelayMs = 550L
                )
            )
        }

        return MultiStepUiWorkflow(
            id = UUID.randomUUID().toString(),
            label = "IG 草稿給 $recipient（待手動送出）",
            targetPackage = PKG_INSTAGRAM,
            steps = steps,
            expiresAtEpochMs = nowEpochMs + WORKFLOW_TTL_MS
        )
    }

    /**
     * Minimal draft-only workflow used after launching Instagram via the official
     * `https://ig.me/m/<handle>` deep link (which routes directly to the DM thread from any screen).
     * Returns null when no draft text needs to be typed.
     */
    fun buildInstagramDirectDraftWorkflow(
        recipient: String,
        message: String?,
        nowEpochMs: Long = System.currentTimeMillis()
    ): MultiStepUiWorkflow? {
        if (message.isNullOrBlank()) return null
        val steps = listOf(
            UiStepRule(
                stepId = "ig_profile_tap_message",
                description = "進入 $recipient 私訊對話框",
                action = UiStepAction.CLICK_OPTIONAL,
                textHints = listOf("發送訊息", "訊息", "message"),
                descHints = listOf("發送訊息", "訊息", "message"),
                settleDelayMs = 700L,
                maxWaitMs = 1_800L,
                optional = true
            ),
            UiStepRule(
                stepId = "ig_type_message",
                description = "輸入草稿訊息（請手動按送出）",
                action = UiStepAction.INPUT_TEXT,
                textHints = listOf("發送訊息", "訊息", "message"),
                viewIdHints = listOf("row_thread_composer_edittext", "composer_edittext"),
                textPayload = message,
                settleDelayMs = 550L
            )
        )
        return MultiStepUiWorkflow(
            id = UUID.randomUUID().toString(),
            label = "IG 草稿給 $recipient（待手動送出）",
            targetPackage = PKG_INSTAGRAM,
            steps = steps,
            expiresAtEpochMs = nowEpochMs + WORKFLOW_TTL_MS,
            maxBackRecoveries = 0
        )
    }

    fun buildLineMessageWorkflow(recipient: String, message: String?, nowEpochMs: Long = System.currentTimeMillis()): MultiStepUiWorkflow {
        val steps = mutableListOf(
            UiStepRule(
                stepId = "line_tap_search",
                description = "點開 LINE 搜尋欄",
                action = UiStepAction.CLICK_NODE,
                textHints = listOf("搜尋", "search"),
                descHints = listOf("搜尋", "search"),
                viewIdHints = listOf("search_button", "header_search", "search_bar", "search_edit"),
                settleDelayMs = 700L
            ),
            UiStepRule(
                stepId = "line_type_recipient",
                description = "搜尋聯絡人 $recipient",
                action = UiStepAction.INPUT_TEXT,
                viewIdHints = listOf("search_edit", "search_src_text", "search_input", "search"),
                textPayload = recipient,
                settleDelayMs = 1_000L
            ),
            UiStepRule(
                stepId = "line_pick_recipient",
                description = "進入 $recipient 的 LINE 聊天室",
                action = UiStepAction.CLICK_RESULT_TEXT,
                textPayload = recipient,
                settleDelayMs = 850L
            )
        )

        if (!message.isNullOrBlank()) {
            steps.add(
                UiStepRule(
                    stepId = "line_type_message",
                    description = "輸入 LINE 草稿訊息（請手動按送出）",
                    action = UiStepAction.INPUT_TEXT,
                    textHints = listOf("輸入訊息", "aa", "message"),
                    viewIdHints = listOf("chathistory_message_edit", "message_edit"),
                    textPayload = message,
                    settleDelayMs = 500L
                )
            )
        }

        return MultiStepUiWorkflow(
            id = UUID.randomUUID().toString(),
            label = "LINE 草稿給 $recipient（待手動送出）",
            targetPackage = PKG_LINE,
            steps = steps,
            expiresAtEpochMs = nowEpochMs + WORKFLOW_TTL_MS
        )
    }

    fun buildShopeeSearchWorkflow(
        productQuery: String,
        sortByTopSales: Boolean,
        nowEpochMs: Long = System.currentTimeMillis()
    ): MultiStepUiWorkflow {
        val steps = mutableListOf(
            UiStepRule(
                stepId = "shopee_tap_search",
                description = "點開蝦皮搜尋欄",
                action = UiStepAction.CLICK_NODE,
                textHints = listOf("搜尋", "蝦皮", "search"),
                descHints = listOf("搜尋", "search"),
                viewIdHints = listOf("search", "tv_search", "search_bar", "search_input"),
                settleDelayMs = 700L
            ),
            UiStepRule(
                stepId = "shopee_type_query",
                description = "輸入商品關鍵字 $productQuery",
                action = UiStepAction.INPUT_TEXT,
                viewIdHints = listOf("search", "edit", "input"),
                textPayload = productQuery,
                settleDelayMs = 500L
            ),
            UiStepRule(
                stepId = "shopee_submit_search",
                description = "送出蝦皮商品搜尋",
                action = UiStepAction.SUBMIT_SEARCH,
                textHints = listOf("搜尋", "search"),
                descHints = listOf("搜尋", "search"),
                viewIdHints = listOf("btn_search", "search_button", "iv_search"),
                settleDelayMs = 1_300L
            )
        )

        if (sortByTopSales) {
            steps.add(
                UiStepRule(
                    stepId = "shopee_sort_top_sales",
                    description = "切換為月銷最熱銷排序",
                    action = UiStepAction.CLICK_NODE,
                    textHints = listOf("最熱銷", "銷量", "月銷", "熱銷", "top sales"),
                    descHints = listOf("最熱銷", "銷量", "top sales"),
                    settleDelayMs = 500L
                )
            )
        }

        return MultiStepUiWorkflow(
            id = UUID.randomUUID().toString(),
            label = if (sortByTopSales) "蝦皮搜尋「$productQuery」並切最熱銷" else "蝦皮搜尋「$productQuery」",
            targetPackage = PKG_SHOPEE,
            steps = steps,
            expiresAtEpochMs = nowEpochMs + WORKFLOW_TTL_MS
        )
    }

    /**
     * Maps Shopee sort tags to their exact 0-based row index inside Shopee TW's
     * DRE search sort dropdown (0=綜合排名, 1=最新, 2=月銷熱賣, 3=價格高到低, 4=價格低到高).
     * Returns null when no sort switch is needed (relevancy is Shopee's default).
     */
    fun shopeeSortRowIndex(sortTag: String?): Int? = when (sortTag) {
        "SHOPEE_RELEVANCY" -> null
        "SHOPEE_LATEST" -> 1
        "SHOPEE_PRICE_DESC" -> 3
        "SHOPEE_PRICE_ASC" -> 4
        else -> 2
    }

    /**
     * Two-step structural sort workflow executed after Shopee's deep link lands directly on
     * DRESinglePageActivity (whose custom DRE canvas views omit Android text/desc labels).
     */
    fun buildShopeeSortOverlayWorkflow(
        productQuery: String,
        sortTag: String?,
        nowEpochMs: Long = System.currentTimeMillis()
    ): MultiStepUiWorkflow? {
        val rowIndex = shopeeSortRowIndex(sortTag) ?: return null
        val sortLabel = when (rowIndex) {
            1 -> "最新排序"
            3 -> "價格高到低"
            4 -> "價格低到高"
            else -> "月銷熱賣"
        }
        val steps = listOf(
            UiStepRule(
                stepId = "shopee_open_sort_menu",
                description = "點擊蝦皮右上角排序按鈕",
                action = UiStepAction.CLICK_TOP_RIGHT_HEADER_BUTTON,
                viewIdHints = listOf("hummer_container"),
                settleDelayMs = 700L,
                maxWaitMs = 8_000L
            ),
            UiStepRule(
                stepId = "shopee_pick_sort_row",
                description = "切換為「$sortLabel」",
                action = UiStepAction.CLICK_OVERLAY_ROW,
                textPayload = rowIndex.toString(),
                settleDelayMs = 500L,
                maxWaitMs = 5_000L
            )
        )
        return MultiStepUiWorkflow(
            id = UUID.randomUUID().toString(),
            label = "蝦皮搜尋「$productQuery」並切$sortLabel",
            targetPackage = PKG_SHOPEE,
            steps = steps,
            expiresAtEpochMs = nowEpochMs + WORKFLOW_TTL_MS,
            maxBackRecoveries = 0
        )
    }

    fun buildUberEatsSearchWorkflow(storeQuery: String, nowEpochMs: Long = System.currentTimeMillis()): MultiStepUiWorkflow {
        val steps = listOf(
            UiStepRule(
                stepId = "ubereats_tap_search",
                description = "點開 Uber Eats 搜尋欄",
                action = UiStepAction.CLICK_NODE,
                textHints = listOf("搜尋 uber eats", "搜尋", "search uber eats", "search", "瀏覽"),
                descHints = listOf("搜尋", "search", "瀏覽", "browse"),
                viewIdHints = listOf("search", "ub__search"),
                settleDelayMs = 750L
            ),
            UiStepRule(
                stepId = "ubereats_type_store",
                description = "輸入店家名稱 $storeQuery",
                action = UiStepAction.INPUT_TEXT,
                viewIdHints = listOf("search", "edit", "input"),
                textPayload = storeQuery,
                settleDelayMs = 600L
            ),
            UiStepRule(
                stepId = "ubereats_submit_search",
                description = "搜尋店家 $storeQuery",
                action = UiStepAction.SUBMIT_SEARCH,
                textHints = listOf("搜尋", "search"),
                descHints = listOf("搜尋", "search"),
                settleDelayMs = 900L
            )
        )
        return MultiStepUiWorkflow(
            id = UUID.randomUUID().toString(),
            label = "Uber Eats 搜尋「$storeQuery」",
            targetPackage = PKG_UBER_EATS,
            steps = steps,
            expiresAtEpochMs = nowEpochMs + WORKFLOW_TTL_MS
        )
    }

    /**
     * Multi-step search-and-play workflow for modded YouTube Music clients (RVX Music / ReVanced Music)
     * that drop SearchManager.QUERY extras on cold MEDIA_PLAY_FROM_SEARCH intents.
     */
    fun buildYouTubeMusicSearchPlayWorkflow(
        packageName: String,
        query: String,
        nowEpochMs: Long = System.currentTimeMillis()
    ): MultiStepUiWorkflow {
        val steps = listOf(
            UiStepRule(
                stepId = "ytm_tap_search",
                description = "點開 RVX Music 搜尋欄",
                action = UiStepAction.CLICK_OPTIONAL,
                textHints = listOf("搜尋", "search"),
                descHints = listOf("搜尋", "search"),
                viewIdHints = listOf("action_search_button", "menu_search", "search_button"),
                excludeViewIdHints = listOf("voice_search", "sound_search", "search_clear", "mini_player", "miniplayer"),
                settleDelayMs = 650L,
                maxWaitMs = 3_800L,
                optional = true
            ),
            UiStepRule(
                stepId = "ytm_type_query",
                description = "輸入音樂關鍵字 $query",
                action = UiStepAction.INPUT_TEXT,
                textHints = listOf("搜尋歌曲", "搜尋", "search"),
                viewIdHints = listOf("search_edit_text", "search_src_text", "search_box", "edit_text"),
                textPayload = query,
                settleDelayMs = 550L,
                maxWaitMs = 5_000L
            ),
            UiStepRule(
                stepId = "ytm_submit_search",
                description = "送出搜尋 $query",
                action = UiStepAction.SUBMIT_SEARCH,
                textHints = listOf(query, "搜尋", "search"),
                descHints = listOf("搜尋", "search"),
                settleDelayMs = 1_800L,
                maxWaitMs = 4_500L
            ),
            UiStepRule(
                stepId = "ytm_tap_play",
                description = "點擊播放「$query」",
                action = UiStepAction.CLICK_NODE,
                textHints = listOf("播放", "隨機播放", "play", "shuffle", "全部播放", "play all"),
                descHints = listOf("播放", "隨機播放", "play", "shuffle", "全部播放", "play all"),
                // Never use substring "play_button" (matches mini_player_play_pause_replay_button);
                // skip the entire mini_player subtree so we never resume the previously paused track.
                excludeViewIdHints = listOf("mini_player", "miniplayer", "play_pause", "player_control"),
                textPayload = query,
                settleDelayMs = 500L,
                maxWaitMs = 6_000L
            )
        )
        return MultiStepUiWorkflow(
            id = UUID.randomUUID().toString(),
            label = "RVX Music 播放「$query」",
            targetPackage = packageName,
            steps = steps,
            expiresAtEpochMs = nowEpochMs + WORKFLOW_TTL_MS
        )
    }

    /**
     * Deep-link-paired single-step playback workflow for modded YouTube video clients (RVX / ReVanced).
     * IntentDispatcher jumps directly to `https://www.youtube.com/results?search_query=...` from any screen,
     * and this workflow taps the first video result while ignoring bottom mini-players and navigation chrome.
     */
    fun buildYouTubeVideoSearchPlayWorkflow(
        packageName: String,
        query: String,
        nowEpochMs: Long = System.currentTimeMillis()
    ): MultiStepUiWorkflow {
        val steps = listOf(
            UiStepRule(
                stepId = "ytv_tap_first_video",
                description = "點擊播放第一部「$query」影片",
                action = UiStepAction.CLICK_NODE,
                textHints = listOf("觀看次數", "views"),
                descHints = listOf("觀看次數", "views", "播放影片", "play video"),
                excludeViewIdHints = listOf(
                    "mini_player",
                    "miniplayer",
                    "floaty_bar",
                    "player_control",
                    "play_pause",
                    "watch_fragment",
                    "toolbar",
                    "chip_cloud",
                    "pivot_bar"
                ),
                textPayload = query,
                settleDelayMs = 500L,
                maxWaitMs = 7_500L
            )
        )
        return MultiStepUiWorkflow(
            id = UUID.randomUUID().toString(),
            label = "RVX 播放「$query」",
            targetPackage = packageName,
            steps = steps,
            expiresAtEpochMs = nowEpochMs + WORKFLOW_TTL_MS,
            maxBackRecoveries = 0
        )
    }
}
