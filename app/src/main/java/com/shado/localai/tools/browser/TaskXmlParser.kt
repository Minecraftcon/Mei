package com.shado.localai.tools.browser

data class ParsedTaskUi(
    val cleanMarkdown: String,
    val tasks: List<TaskStep>,
    val buttons: List<ActionButtonDef>
)

object TaskXmlParser {
    private val taskBlockRegex = Regex("<task>([\\s\\S]*?)</task>", RegexOption.IGNORE_CASE)
    private val buttonRegex = Regex(
        "<button(?:\\s+action\\s*=\\s*\"([^\"]*)\")?\\s*>(.*?)</button>",
        setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL)
    )
    private val numberedStepRegex = Regex("^\\s*(\\d+)[.)]\\s+(.+)$")
    private val subtaskRegex = Regex("^\\s*(?:[-*•]|\\d+[a-z][.)]|[a-z][.)])\\s+(.+)$")

    fun parseMessage(raw: String): ParsedTaskUi {
        val tasks = mutableListOf<TaskStep>()
        val buttons = mutableListOf<ActionButtonDef>()

        taskBlockRegex.findAll(raw).forEach { match ->
            tasks.addAll(parseTaskSteps(match.groupValues[1]))
        }

        buttonRegex.findAll(raw).forEach { match ->
            val action = match.groupValues[1].trim()
            val label = match.groupValues[2].trim()
            if (label.isNotEmpty()) {
                buttons.add(ActionButtonDef(label = label, action = action.ifEmpty { label }))
            }
        }

        val cleaned = raw
            .replace(taskBlockRegex, "")
            .replace(buttonRegex, "")
            .replace(Regex("\n{3,}"), "\n\n")
            .trim()

        return ParsedTaskUi(
            cleanMarkdown = cleaned,
            tasks = tasks,
            buttons = buttons
        )
    }

    fun parseTaskSteps(body: String): List<TaskStep> {
        val steps = mutableListOf<TaskStep>()
        var currentStep: TaskStep? = null
        var autoIndex = 1

        body.lineSequence().forEach { rawLine ->
            val trimmed = rawLine.trim()
            if (trimmed.isEmpty()) return@forEach

            val numbered = numberedStepRegex.matchEntire(rawLine)
            if (numbered != null) {
                currentStep?.let { steps.add(it) }
                val idx = numbered.groupValues[1].toIntOrNull() ?: autoIndex
                autoIndex = idx + 1
                val (done, title) = extractDoneMarker(numbered.groupValues[2].trim())
                currentStep = TaskStep(
                    id = "step_$idx",
                    index = idx,
                    title = title,
                    done = done
                )
                return@forEach
            }

            val sub = subtaskRegex.matchEntire(rawLine)
            if (sub != null && currentStep != null) {
                val (done, title) = extractDoneMarker(sub.groupValues[1].trim())
                val subIdx = currentStep!!.subtasks.size + 1
                val subStep = TaskSubStep(
                    id = "${currentStep!!.id}_sub_$subIdx",
                    title = title,
                    done = done
                )
                currentStep = currentStep!!.copy(subtasks = currentStep!!.subtasks + subStep)
                return@forEach
            }

            if (currentStep == null) {
                val idx = autoIndex++
                val (done, title) = extractDoneMarker(trimmed)
                currentStep = TaskStep(
                    id = "step_$idx",
                    index = idx,
                    title = title,
                    done = done
                )
            } else {
                val (done, title) = extractDoneMarker(trimmed)
                val subIdx = currentStep!!.subtasks.size + 1
                currentStep = currentStep!!.copy(
                    subtasks = currentStep!!.subtasks + TaskSubStep(
                        id = "${currentStep!!.id}_sub_$subIdx",
                        title = title,
                        done = done
                    )
                )
            }
        }
        currentStep?.let { steps.add(it) }
        return steps
    }

    private fun extractDoneMarker(text: String): Pair<Boolean, String> {
        return when {
            text.startsWith("[x] ", ignoreCase = true) -> true to text.drop(4).trim()
            text.startsWith("[ ] ") -> false to text.drop(4).trim()
            else -> false to text
        }
    }
}
