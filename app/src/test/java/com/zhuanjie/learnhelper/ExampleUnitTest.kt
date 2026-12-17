package com.zhuanjie.learnhelper

import com.zhuanjie.learnhelper.data.ExportFormat
import com.zhuanjie.learnhelper.data.ExportHelper
import com.zhuanjie.learnhelper.data.PromptHelper
import com.zhuanjie.learnhelper.data.Question
import com.zhuanjie.learnhelper.data.QuestionLoader
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ExampleUnitTest {
    @Test
    fun question_helpers_work_for_all_types() {
        val judgeQ = Question(
            tag = "2025年期末A卷",
            year = "2025",
            number = 1,
            question = "批处理系统允许用户随时干预自己程序的执行。",
            options = mapOf("A" to "正确 (√)", "B" to "错误 (×)"),
            answer = "B",
            type = "judge"
        )
        assertTrue(judgeQ.isJudge)
        assertTrue(judgeQ.isObjective)
        assertEquals("判断题", judgeQ.typeLabel)
        assertEquals("2025", judgeQ.yearLabel)
        assertEquals(setOf("B"), judgeQ.correctAnswerSet)

        val essayQ = Question(
            tag = "2025年期末A卷",
            year = "2025",
            number = 31,
            question = "画出进程三种基本状态转换图。",
            options = emptyMap(),
            answer = "",
            type = "essay"
        )
        assertTrue(essayQ.isSubjective)
        assertFalse(essayQ.hasStandardAnswer)
        assertEquals("简答/计算题", essayQ.typeLabel)
    }

    @Test
    fun prompt_and_export_helpers_format_cleanly() {
        val q = Question(
            tag = "题库·第一章",
            year = "章节题库",
            number = 1,
            question = "操作系统的两个最基本特征是（ ）。",
            options = mapOf("A" to "并发和共享", "B" to "虚拟和异步"),
            answer = "A",
            explanation = "并发性和共享性互为存在条件。",
            type = "single"
        )
        val prompt = PromptHelper.buildPrompt(q, "请通俗解释", userAnswer = "B")
        assertTrue(prompt.contains("章节题库"))
        assertTrue(prompt.contains("我的作答"))
        assertTrue(prompt.contains("B"))
        assertTrue(prompt.contains("请通俗解释"))

        val md = ExportHelper.formatQuestions("测试导出", listOf(q), ExportFormat.MARKDOWN)
        assertTrue(md.contains("# 测试导出"))
        assertTrue(md.contains("参考答案"))

        val parsed = QuestionLoader.parseQuestions(ExportHelper.formatQuestions("JSON", listOf(q), ExportFormat.JSON))
        assertEquals(1, parsed.size)
        assertEquals("章节题库", parsed[0].year)
    }
}
