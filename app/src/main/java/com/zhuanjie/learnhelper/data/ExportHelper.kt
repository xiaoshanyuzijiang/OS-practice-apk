package com.zhuanjie.learnhelper.data

import com.google.gson.GsonBuilder

enum class ExportFormat(
    val label: String,
    val extension: String,
    val mimeType: String
) {
    MARKDOWN("Markdown (.md)", "md", "text/markdown"),
    TXT("纯文本 (.txt)", "txt", "text/plain"),
    JSON("JSON (.json)", "json", "application/json")
}

object ExportHelper {
    private val prettyGson = GsonBuilder().setPrettyPrinting().disableHtmlEscaping().create()

    fun formatQuestions(
        title: String,
        questions: List<Question>,
        format: ExportFormat,
        customExplanations: Map<Long, String> = emptyMap()
    ): String {
        return when (format) {
            ExportFormat.MARKDOWN -> formatAsMarkdown(title, questions, customExplanations)
            ExportFormat.TXT -> formatAsText(title, questions, customExplanations)
            ExportFormat.JSON -> formatAsJson(questions)
        }
    }

    fun formatAsMarkdown(
        title: String,
        questions: List<Question>,
        customExplanations: Map<Long, String> = emptyMap()
    ): String = buildString {
        appendLine("# $title")
        appendLine()
        appendLine("共 ${questions.size} 题")
        appendLine()

        questions.forEachIndexed { idx, q ->
            appendLine("---")
            appendLine()
            appendLine("### ${idx + 1}. [${q.yearLabel} · ${q.typeLabel}] ${q.displayTag}")
            appendLine()
            appendLine(q.question)
            appendLine()
            if (q.options.isNotEmpty()) {
                q.options.entries.sortedBy { it.key }.forEach { (k, v) ->
                    appendLine("- **$k.** $v")
                }
                appendLine()
            }
            val ansText = q.answer.ifBlank { "暂无标准答案" }
            appendLine("**参考答案**：$ansText")
            if (q.explanationText.isNotBlank()) {
                appendLine()
                appendLine("**题目解析**：${q.explanationText}")
            }
            val customExp = customExplanations[q.dbId]
            if (!customExp.isNullOrBlank()) {
                appendLine()
                appendLine("**个人/AI笔记**：")
                appendLine(customExp)
            }
            appendLine()
        }
    }

    fun formatAsText(
        title: String,
        questions: List<Question>,
        customExplanations: Map<Long, String> = emptyMap()
    ): String = buildString {
        appendLine("========== $title (共 ${questions.size} 题) ==========")
        appendLine()

        questions.forEachIndexed { idx, q ->
            appendLine("${idx + 1}. [${q.yearLabel} | ${q.typeLabel}] ${q.displayTag}")
            appendLine(q.question)
            if (q.options.isNotEmpty()) {
                q.options.entries.sortedBy { it.key }.forEach { (k, v) ->
                    appendLine("  $k. $v")
                }
            }
            appendLine("参考答案: ${q.answer.ifBlank { "暂无标准答案" }}")
            if (q.explanationText.isNotBlank()) {
                appendLine("题目解析: ${q.explanationText}")
            }
            val customExp = customExplanations[q.dbId]
            if (!customExp.isNullOrBlank()) {
                appendLine("个人/AI笔记: $customExp")
            }
            appendLine("----------------------------------------")
        }
    }

    fun formatAsJson(questions: List<Question>): String {
        return prettyGson.toJson(questions)
    }
}
