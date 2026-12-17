package com.zhuanjie.learnhelper.data

data class PromptTemplate(
    val id: String,
    val name: String,
    val instruction: String
)

object PromptHelper {
    val builtInTemplates = listOf(
        PromptTemplate(
            id = "plain",
            name = "通俗讲解版",
            instruction = "请结合《操作系统》核心原理，用通俗易懂的语言讲解这道题：1) 给出明确答案与判断依据；2) 逐项分析为什么正确/为什么错误；3) 补充期末考试容易混淆的对比点。"
        ),
        PromptTemplate(
            id = "calc",
            name = "计算/推导版",
            instruction = "请一步步写出这道操作系统题的完整推导与计算过程（如进程调度顺序/甘特图、PV信号量变化、银行家算法安全性检查序列、页面置换缺页过程或磁盘寻道距离计算），给出最终数值并提醒常见扣分点。"
        ),
        PromptTemplate(
            id = "variant",
            name = "考点+举一反三",
            instruction = "请先精炼解析本题，再总结本题对应的期末高频考点与记忆口诀，最后基于同一知识点出 2 道期末常见变式题（附简明答案）。"
        )
    )

    fun buildPrompt(
        question: Question,
        instruction: String,
        userAnswer: String = "",
        customNote: String = ""
    ): String = buildString {
        appendLine("我正在备考大学《操作系统》期末考试，请帮我解答下面这道题。")
        appendLine()
        appendLine("【题目信息】")
        appendLine("- 来源/标签：${question.yearLabel} / ${question.displayTag.ifBlank { "题库" }}")
        appendLine("- 题型：${question.typeLabel}")
        appendLine()
        appendLine("【题干】")
        appendLine(question.question)

        if (question.options.isNotEmpty()) {
            appendLine()
            appendLine("【选项】")
            question.options.entries.sortedBy { it.key }.forEach { (k, v) ->
                appendLine("$k. $v")
            }
        }

        if (userAnswer.isNotBlank()) {
            appendLine()
            appendLine("【我的作答】")
            appendLine(userAnswer)
        }

        appendLine()
        appendLine("【参考答案】")
        appendLine(question.answer.ifBlank { "（试卷暂未附标准答案，请帮我推导并给出参考答案）" })

        if (question.explanationText.isNotBlank()) {
            appendLine()
            appendLine("【已有解析】")
            appendLine(question.explanationText)
        }

        if (customNote.isNotBlank()) {
            appendLine()
            appendLine("【我的笔记】")
            appendLine(customNote)
        }

        appendLine()
        appendLine("【解答要求】")
        append(instruction.trim())
    }
}
