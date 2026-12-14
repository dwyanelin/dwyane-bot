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

    fun buildInstagramDmWorkflow(
        recipient: String,
        message: String?,
        autoSend: Boolean = true,
        nowEpochMs: Long = System.currentTimeMillis()
    ): MultiStepUiWorkflow {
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
                    description = "輸入訊息內容",
                    action = UiStepAction.INPUT_TEXT,
                    textHints = listOf("發送訊息", "訊息", "message"),
                    viewIdHints = listOf("row_thread_composer_edittext", "composer_edittext"),
                    textPayload = message,
                    settleDelayMs = 550L
                )
            )
            if (autoSend) {
                steps.add(
                    UiStepRule(
                        stepId = "ig_send_message",
                        description = "點擊傳送 IG 訊息",
                        action = UiStepAction.CLICK_NODE,
                        textHints = listOf("傳送", "送出", "send"),
                        descHints = listOf("傳送", "送出", "send"),
                        viewIdHints = listOf("row_thread_composer_button_send", "button_send"),
                        settleDelayMs = 400L
                    )
                )
            }
        }

        return MultiStepUiWorkflow(
            id = UUID.randomUUID().toString(),
            label = "IG 私訊 $recipient",
            targetPackage = PKG_INSTAGRAM,
            steps = steps,
            expiresAtEpochMs = nowEpochMs + WORKFLOW_TTL_MS
        )
    }

    fun buildLineMessageWorkflow(
        recipient: String,
        message: String?,
        autoSend: Boolean = true,
        nowEpochMs: Long = System.currentTimeMillis()
    ): MultiStepUiWorkflow {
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
                viewIdHints = listOf("search", "edit_text", "input"),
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
                    description = "輸入 LINE 訊息",
                    action = UiStepAction.INPUT_TEXT,
                    textHints = listOf("輸入訊息", "aa", "message"),
                    viewIdHints = listOf("chathistory_message_edit", "message_edit"),
                    textPayload = message,
                    settleDelayMs = 500L
                )
            )
            if (autoSend) {
                steps.add(
                    UiStepRule(
                        stepId = "line_send_message",
                        description = "點擊傳送 LINE 訊息",
                        action = UiStepAction.CLICK_NODE,
                        textHints = listOf("傳送", "送出", "send"),
                        descHints = listOf("傳送", "送出", "send"),
                        viewIdHints = listOf("chathistory_send_button", "send_button"),
                        settleDelayMs = 400L
                    )
                )
            }
        }

        return MultiStepUiWorkflow(
            id = UUID.randomUUID().toString(),
            label = "LINE 傳訊給 $recipient",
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
     * Multi-step search-and-play workflow for modded YouTube video clients (RVX / ReVanced)
     * that searches the query and taps the first video result while ignoring bottom mini-players.
     */
    fun buildYouTubeVideoSearchPlayWorkflow(
        packageName: String,
        query: String,
        nowEpochMs: Long = System.currentTimeMillis()
    ): MultiStepUiWorkflow {
        val steps = listOf(
            UiStepRule(
                stepId = "ytv_tap_search",
                description = "點開 RVX 搜尋欄",
                action = UiStepAction.CLICK_OPTIONAL,
                textHints = listOf("搜尋", "search"),
                descHints = listOf("搜尋", "search"),
                viewIdHints = listOf("menu_search", "search_button"),
                excludeViewIdHints = listOf("voice_search", "clear", "mini_player", "miniplayer", "floaty_bar"),
                settleDelayMs = 650L,
                maxWaitMs = 3_800L,
                optional = true
            ),
            UiStepRule(
                stepId = "ytv_type_query",
                description = "輸入影片關鍵字 $query",
                action = UiStepAction.INPUT_TEXT,
                textHints = listOf("搜尋 youtube", "搜尋", "search"),
                viewIdHints = listOf("search_edit_text", "search_src_text", "edit_text"),
                textPayload = query,
                settleDelayMs = 550L,
                maxWaitMs = 5_000L
            ),
            UiStepRule(
                stepId = "ytv_submit_search",
                description = "送出搜尋 $query",
                action = UiStepAction.SUBMIT_SEARCH,
                textHints = listOf(query, "搜尋", "search"),
                descHints = listOf("搜尋", "search"),
                settleDelayMs = 1_800L,
                maxWaitMs = 4_500L
            ),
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
                maxWaitMs = 6_000L
            )
        )
        return MultiStepUiWorkflow(
            id = UUID.randomUUID().toString(),
            label = "RVX 播放「$query」",
            targetPackage = packageName,
            steps = steps,
            expiresAtEpochMs = nowEpochMs + WORKFLOW_TTL_MS
        )
    }
}
