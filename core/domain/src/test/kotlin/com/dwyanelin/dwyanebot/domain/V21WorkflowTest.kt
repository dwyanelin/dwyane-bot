package com.dwyanelin.dwyanebot.domain

import com.dwyanelin.dwyanebot.domain.automation.AppWorkflowRecipes
import com.dwyanelin.dwyanebot.domain.automation.UiStepAction
import com.dwyanelin.dwyanebot.domain.model.CommandActionType
import com.dwyanelin.dwyanebot.domain.model.ContactAlias
import com.dwyanelin.dwyanebot.domain.model.SafetyRiskLevel
import com.dwyanelin.dwyanebot.domain.nlu.CompoundCommandPlanner
import com.dwyanelin.dwyanebot.domain.nlu.ExtendedIntentMatchers
import com.dwyanelin.dwyanebot.domain.nlu.LocalIntentParser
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

        val wf = AppWorkflowRecipes.buildShopeeSearchWorkflow("無線耳機", sortByTopSales = true)
        assertEquals(4, wf.steps.size)
        assertTrue(wf.steps.last().textHints.contains("最熱銷"))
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
