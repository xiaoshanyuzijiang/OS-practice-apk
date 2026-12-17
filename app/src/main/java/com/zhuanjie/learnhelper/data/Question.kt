package com.zhuanjie.learnhelper.data

import android.content.Context
import com.google.gson.Gson
import com.google.gson.reflect.TypeToken

data class Question(
    val tag: String? = null,
    val number: Int = 0,
    val question: String = "",
    val options: Map<String, String> = emptyMap(),
    val answer: String = "",
    val explanation: String? = null,
    val type: String? = null, // "single", "multi", "judge", "fill", "essay"
    // backward compat: old JSON uses year+month instead of tag
    val year: String? = null,
    val month: String? = null,
    @Transient val dbId: Long = 0 // Room auto-generated/snowflake ID, unique per question
) {
    /** Resolved tag: prefers explicit tag, falls back to year+month */
    val displayTag: String
        get() = tag ?: if (!year.isNullOrBlank() || !month.isNullOrBlank())
            "${year ?: ""}年${month ?: ""}月" else ""

    val yearLabel: String
        get() = year?.takeIf { it.isNotBlank() } ?: "未分类"

    /** Stable ID: uses same components so old wrong-answer / chat data is preserved */
    val id: String
        get() = if (tag != null) "${tag}_$number"
        else "${year ?: ""}_${month ?: ""}_$number"

    val title: String
        get() {
            val t = displayTag
            return if (t.isNotBlank()) "$t 第${number}题" else "第${number}题"
        }

    val typeCode: String
        get() = when (type) {
            "multi" -> "multi"
            "judge" -> "judge"
            "fill" -> "fill"
            "essay" -> "essay"
            else -> "single"
        }

    val typeLabel: String
        get() = when (typeCode) {
            "single" -> "单选题"
            "multi" -> "多选题"
            "judge" -> "判断题"
            "fill" -> "填空题"
            "essay" -> "简答/计算题"
            else -> "单选题"
        }

    val isMultiChoice: Boolean get() = typeCode == "multi"
    val isJudge: Boolean get() = typeCode == "judge"
    val isFill: Boolean get() = typeCode == "fill"
    val isEssay: Boolean get() = typeCode == "essay"
    val isSubjective: Boolean get() = isFill || isEssay
    val isObjective: Boolean get() = !isSubjective
    val hasStandardAnswer: Boolean get() = answer.isNotBlank()
    val explanationText: String get() = explanation ?: ""

    val correctAnswerSet: Set<String>
        get() = if (isObjective && answer.isNotBlank()) {
            answer.uppercase().filter { it in 'A'..'H' }.map { it.toString() }.toSortedSet()
        } else {
            emptySet()
        }
}

object QuestionLoader {
    private val gson = Gson()

    fun loadFromAssets(context: Context): List<Question> {
        val json = context.assets.open("questions.json").bufferedReader().use { it.readText() }
        return parseQuestions(json)
    }

    fun parseQuestions(json: String): List<Question> {
        val type = object : TypeToken<List<Question>>() {}.type
        val questions: List<Question> = gson.fromJson(json, type) ?: emptyList()
        return questions.sortedWith(compareBy({ it.yearLabel }, { it.displayTag }, { it.number }))
    }
}
