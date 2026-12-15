package com.shado.localai.tools.browser

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class TaskXmlParserTest {
    @Test
    fun parsesTasksSubtasksAndButtons() {
        val raw = """
            Here is the plan:
            <task>
            1. Open CAPTCHA demo page
              - Load URL in tab_1
              - [x] Verify page title
            2. Solve challenge
              - Inspect checkbox
            </task>
            <button>Start</button>
            <button action="Review current browser state">Review</button>
        """.trimIndent()

        val parsed = TaskXmlParser.parseMessage(raw)
        assertEquals("Here is the plan:", parsed.cleanMarkdown)
        assertEquals(2, parsed.tasks.size)
        assertEquals(1, parsed.tasks[0].index)
        assertEquals("Open CAPTCHA demo page", parsed.tasks[0].title)
        assertEquals(2, parsed.tasks[0].subtasks.size)
        assertFalse(parsed.tasks[0].subtasks[0].done)
        assertTrue(parsed.tasks[0].subtasks[1].done)
        assertEquals("Verify page title", parsed.tasks[0].subtasks[1].title)

        assertEquals(2, parsed.buttons.size)
        assertEquals("Start", parsed.buttons[0].label)
        assertEquals("Start", parsed.buttons[0].action)
        assertEquals("Review", parsed.buttons[1].label)
        assertEquals("Review current browser state", parsed.buttons[1].action)
    }
}
