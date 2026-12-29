package com.dwyanelin.voiceshortcuts.domain

import com.dwyanelin.voiceshortcuts.domain.automation.AppWorkflowRecipes
import com.dwyanelin.voiceshortcuts.domain.automation.UiStepAction
import com.dwyanelin.voiceshortcuts.domain.model.CommandActionType
import com.dwyanelin.voiceshortcuts.domain.model.ContactAlias
import com.dwyanelin.voiceshortcuts.domain.model.SafetyRiskLevel
import com.dwyanelin.voiceshortcuts.domain.nlu.CompoundCommandPlanner
import com.dwyanelin.voiceshortcuts.domain.nlu.ExtendedIntentMatchers
import com.dwyanelin.voiceshortcuts.domain.nlu.LocalIntentParser
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class V21WorkflowTest {

    @Test
    fun `parses Instagram DM with contact alias mapping and builds 5-step draft-only workflow`() {
        val aliases = listOf(
            ContactAlias(
                id = "c1",
                spokenName = "Stacy",
                instagramHandle = "stacy_chen99",
                lineDisplayName = "Stacy Lin"
            )
        )
        val cmd = LocalIntentParser.parse(
            rawTranscript = "打開ig跟stacy說我快到了",
            contactAliases = aliases
        )
        assertEquals(CommandActionType.SEND_MESSAGE, cmd.actionType)
        assertEquals(AppWorkflowRecipes.PKG_INSTAGRAM, cmd.targetPackage)
        assertEquals("stacy_chen99", cmd.recipient)
        assertEquals("我快到了", cmd.messageBody)
        assertEquals(SafetyRiskLevel.SAFE, cmd.riskLevel)

        val wf = AppWorkflowRecipes.buildInstagramDmWorkflow(
            recipient = cmd.recipient!!,
            message = cmd.messageBody
        )
        assertEquals(5, wf.steps.size)
        assertEquals(UiStepAction.CLICK_OPTIONAL, wf.steps.first().action)
        assertEquals("stacy_chen99", wf.steps[2].textPayload)
        assertEquals("我快到了", wf.steps[4].textPayload)
        assertTrue(wf.steps.none { it.stepId.contains("send") })
    }

    @Test
    fun `parses LINE message with contact alias mapping and builds 4-step draft-only workflow`() {
        val aliases = listOf(
            ContactAlias(id = "c1", spokenName = "Stacy", lineDisplayName = "Stacy Lin")
        )
        val cmd = LocalIntentParser.parse(
            rawTranscript = "打開LINE跟Stacy說我快到了",
            contactAliases = aliases
        )
        assertEquals(CommandActionType.SEND_MESSAGE, cmd.actionType)
        assertEquals(AppWorkflowRecipes.PKG_LINE, cmd.targetPackage)
        assertEquals("Stacy Lin", cmd.recipient)
        assertEquals("我快到了", cmd.messageBody)
        assertEquals(SafetyRiskLevel.SAFE, cmd.riskLevel)

        val wf = AppWorkflowRecipes.buildLineMessageWorkflow(
            recipient = cmd.recipient!!,
            message = cmd.messageBody
        )
        assertEquals(4, wf.steps.size)
        assertEquals("Stacy Lin", wf.steps[1].textPayload)
        assertEquals("我快到了", wf.steps[3].textPayload)
        assertTrue(wf.steps.none { it.stepId.contains("send") })
    }

    @Test
    fun `parses IG and LINE drafts cleanly even when ASR emits Simplified Chinese verbs`() {
        val aliases = listOf(
            ContactAlias(
                id = "c1",
                spokenName = "Stacy",
                instagramHandle = "stacy_chen99",
                lineDisplayName = "Stacy Lin"
            )
        )
        val igCmd = LocalIntentParser.parse(
            rawTranscript = "打開 IG 跟 Stacy 说雨也太大了吧",
            contactAliases = aliases
        )
        assertEquals(CommandActionType.SEND_MESSAGE, igCmd.actionType)
        assertEquals(AppWorkflowRecipes.PKG_INSTAGRAM, igCmd.targetPackage)
        assertEquals("stacy_chen99", igCmd.recipient)
        assertEquals("雨也太大了吧", igCmd.messageBody)

        val lineCmd = LocalIntentParser.parse(
            rawTranscript = "打开 LINE 跟 Stacy 说我快到了",
            contactAliases = aliases
        )
        assertEquals(CommandActionType.SEND_MESSAGE, lineCmd.actionType)
        assertEquals(AppWorkflowRecipes.PKG_LINE, lineCmd.targetPackage)
        assertEquals("Stacy Lin", lineCmd.recipient)
        assertEquals("我快到了", lineCmd.messageBody)

        val directMsgCmd = LocalIntentParser.parse(
            rawTranscript = "密 Stacy 说等一下见",
            contactAliases = aliases
        )
        assertEquals(CommandActionType.SEND_MESSAGE, directMsgCmd.actionType)
        assertEquals("Stacy Lin", directMsgCmd.recipient)
        assertEquals("等一下見", directMsgCmd.messageBody)
    }

    @Test
    fun `parses Shopee top-sales search without splitting sort clause and builds 4-step workflow`() {
        val planned = CompoundCommandPlanner.plan("蝦皮搜尋無線耳機並使用月銷熱賣排序")
        assertEquals(1, planned.size)
        val cmd = planned.first().command
        assertEquals(CommandActionType.OPEN_APP, cmd.actionType)
        assertEquals(AppWorkflowRecipes.PKG_SHOPEE, cmd.targetPackage)
        assertEquals(ExtendedIntentMatchers.TAG_SHOPEE_TOP_SALES, cmd.targetAppName)
        assertEquals("無線耳機", cmd.query)

        val plannedThen = CompoundCommandPlanner.plan("蝦皮搜尋機械鍵盤然後照月銷熱賣排序")
        assertEquals(1, plannedThen.size)
        assertEquals("機械鍵盤", plannedThen.first().command.query)
        assertEquals(ExtendedIntentMatchers.TAG_SHOPEE_TOP_SALES, plannedThen.first().command.targetAppName)

        // Default sort is top sales even without explicit sort suffix
        val defaultShopee = LocalIntentParser.parse("蝦皮搜尋微波氣炸烤箱三合一")
        assertEquals("微波氣炸烤箱三合一", defaultShopee.query)
        assertEquals(ExtendedIntentMatchers.TAG_SHOPEE_TOP_SALES, defaultShopee.targetAppName)

        // Optional explicit sort overrides
        val latest = LocalIntentParser.parse("蝦皮搜尋藍牙耳機最新排序")
        assertEquals("藍牙耳機", latest.query)
        assertEquals(ExtendedIntentMatchers.TAG_SHOPEE_LATEST, latest.targetAppName)

        val cheapest = LocalIntentParser.parse("蝦皮搜尋藍牙耳機價格低到高")
        assertEquals("藍牙耳機", cheapest.query)
        assertEquals(ExtendedIntentMatchers.TAG_SHOPEE_PRICE_ASC, cheapest.targetAppName)

        val highToLow = LocalIntentParser.parse("蝦皮搜尋藍牙耳機價格高到低")
        assertEquals("藍牙耳機", highToLow.query)
        assertEquals(ExtendedIntentMatchers.TAG_SHOPEE_PRICE_DESC, highToLow.targetAppName)

        val relevancy = LocalIntentParser.parse("蝦皮搜尋藍牙耳機綜合排名")
        assertEquals("藍牙耳機", relevancy.query)
        assertEquals(ExtendedIntentMatchers.TAG_SHOPEE_RELEVANCY, relevancy.targetAppName)

        val wf = AppWorkflowRecipes.buildShopeeSearchWorkflow("無線耳機", sortByTopSales = true)
        assertEquals(4, wf.steps.size)
        assertTrue(wf.steps.last().textHints.contains("最熱銷"))

        // Structural DRE overlay sort workflow (post deep-link)
        assertEquals(2, AppWorkflowRecipes.shopeeSortRowIndex(ExtendedIntentMatchers.TAG_SHOPEE_TOP_SALES))
        assertEquals(1, AppWorkflowRecipes.shopeeSortRowIndex(ExtendedIntentMatchers.TAG_SHOPEE_LATEST))
        assertEquals(3, AppWorkflowRecipes.shopeeSortRowIndex(ExtendedIntentMatchers.TAG_SHOPEE_PRICE_DESC))
        assertEquals(4, AppWorkflowRecipes.shopeeSortRowIndex(ExtendedIntentMatchers.TAG_SHOPEE_PRICE_ASC))
        assertEquals(null, AppWorkflowRecipes.shopeeSortRowIndex(ExtendedIntentMatchers.TAG_SHOPEE_RELEVANCY))

        val sortWf = AppWorkflowRecipes.buildShopeeSortOverlayWorkflow(
            productQuery = "微波氣炸烤箱",
            sortTag = ExtendedIntentMatchers.TAG_SHOPEE_TOP_SALES
        )!!
        assertEquals(2, sortWf.steps.size)
        assertEquals(UiStepAction.CLICK_TOP_RIGHT_HEADER_BUTTON, sortWf.steps[0].action)
        assertEquals(UiStepAction.CLICK_OVERLAY_ROW, sortWf.steps[1].action)
        assertEquals("2", sortWf.steps[1].textPayload)
        assertEquals(0, sortWf.maxBackRecoveries)
        assertEquals(
            null,
            AppWorkflowRecipes.buildShopeeSortOverlayWorkflow("微波氣炸烤箱", ExtendedIntentMatchers.TAG_SHOPEE_RELEVANCY)
        )
    }

    @Test
    fun `parses Uber Eats store search and never includes checkout or payment steps`() {
        val cmd = LocalIntentParser.parse("打開 Uber Eats 搜尋麥當勞")
        assertEquals(CommandActionType.OPEN_APP, cmd.actionType)
        assertEquals(AppWorkflowRecipes.PKG_UBER_EATS, cmd.targetPackage)
        assertEquals("麥當勞", cmd.query)

        val wf = AppWorkflowRecipes.buildUberEatsSearchWorkflow("麥當勞")
        assertEquals(3, wf.steps.size)
        assertTrue(wf.steps.none { it.stepId.contains("checkout") || it.stepId.contains("pay") })
    }
}
