package com.zhuanjie.learnhelper.data

import android.content.Context
import com.google.gson.Gson
import com.google.gson.reflect.TypeToken
import com.zhuanjie.learnhelper.data.db.AppDatabase
import com.zhuanjie.learnhelper.data.db.FavoriteEntity
import com.zhuanjie.learnhelper.data.db.QuestionBankEntity
import com.zhuanjie.learnhelper.data.db.QuestionEntity
import com.zhuanjie.learnhelper.data.db.WrongAnswerEntity

data class QuestionBank(
    val id: String,
    val name: String,
    val questionCount: Int,
    val hasMultiChoice: Boolean = false,
    val isBuiltin: Boolean = false
)

data class RelatedDataCount(
    val chatCount: Int,
    val wrongCount: Int,
    val explanationCount: Int,
    val favoriteCount: Int = 0
) {
    val hasAny: Boolean get() = chatCount > 0 || wrongCount > 0 || explanationCount > 0 || favoriteCount > 0
}

class BankManager(private val context: Context) {
    private val gson = Gson()
    private val db = AppDatabase.getInstance(context)
    private val questionDao = db.questionDao()
    private val bankDao = db.bankDao()
    private val chatMessageDao = db.chatMessageDao()
    private val wrongAnswerDao = db.wrongAnswerDao()
    private val favoriteDao = db.favoriteDao()
    private val customExplanationDao = db.customExplanationDao()
    private val prefs = context.getSharedPreferences("bank_manager", Context.MODE_PRIVATE)

    companion object {
        const val BUILTIN_ID = "builtin_os_final"
        const val MIXED_ID = "_mixed_all_"
        private const val BUILTIN_NAME = "操作系统期末题库"
    }

    init {
        ensureBuiltinImported()
    }

    /** Import builtin OS exam bank from assets on first launch */
    private fun ensureBuiltinImported() {
        if (!bankDao.exists(BUILTIN_ID)) {
            bankDao.insert(QuestionBankEntity(BUILTIN_ID, BUILTIN_NAME, isBuiltin = true))
            val questions = QuestionLoader.loadFromAssets(context).map { q ->
                if (q.type == null && q.answer.length > 1) q.copy(type = "multi") else q
            }
            questionDao.insertAll(questions.map { it.toEntity(BUILTIN_ID) })
        }
    }

    fun getBanks(): List<QuestionBank> {
        return bankDao.getAll().map { entity ->
            val count = questionDao.countByBank(entity.id)
            val hasMulti = questionDao.countMultiByBank(entity.id) > 0
            QuestionBank(entity.id, entity.name, count, hasMulti, entity.isBuiltin)
        }
    }

    var activeBankId: String
        get() {
            val saved = prefs.getString("active_bank_id", BUILTIN_ID) ?: BUILTIN_ID
            return if (saved == MIXED_ID || bankDao.exists(saved)) saved else BUILTIN_ID
        }
        set(value) = prefs.edit().putString("active_bank_id", value).apply()

    fun loadQuestions(bankId: String): List<Question> {
        if (bankId == MIXED_ID) return loadAllQuestions()
        return questionDao.getByBank(bankId).map { it.toQuestion() }
    }

    fun loadAllQuestions(): List<Question> {
        return questionDao.getAll().map { it.toQuestion() }
    }

    fun loadActiveQuestions(): List<Question> = loadQuestions(activeBankId)

    fun searchQuestions(bankId: String, query: String): List<Question> {
        return if (bankId == MIXED_ID) {
            questionDao.searchAll(query).map { it.toQuestion() }
        } else {
            questionDao.search(bankId, query).map { it.toQuestion() }
        }
    }

    // --- Mutation ---

    fun addQuestion(bankId: String, question: Question) {
        questionDao.insert(question.toEntity(bankId))
    }

    fun updateQuestion(bankId: String, question: Question) {
        val realBankId = if (bankId == MIXED_ID) questionDao.findBankById(question.dbId) ?: return else bankId
        val entity = questionDao.findById(question.dbId) ?: return
        questionDao.update(question.toEntity(realBankId, entity.id))
    }

    fun deleteQuestion(questionDbId: Long) {
        // Cascade delete related data
        chatMessageDao.deleteByQuestion(questionDbId)
        wrongAnswerDao.deleteByQuestionId(questionDbId)
        favoriteDao.deleteByQuestionId(questionDbId)
        customExplanationDao.deleteByQuestionId(questionDbId)
        questionDao.deleteById(questionDbId)
    }

    fun getRelatedDataCount(questionDbId: Long): RelatedDataCount {
        return RelatedDataCount(
            chatCount = chatMessageDao.countByQuestion(questionDbId),
            wrongCount = wrongAnswerDao.countByQuestionId(questionDbId),
            explanationCount = customExplanationDao.countByQuestionId(questionDbId),
            favoriteCount = favoriteDao.countByQuestionId(questionDbId)
        )
    }

    fun findBankIdForQuestion(questionDbId: Long): String? {
        return questionDao.findBankById(questionDbId)
    }

    // --- Favorites ---

    fun isFavorite(questionDbId: Long): Boolean = favoriteDao.exists(questionDbId)

    fun getFavoriteEntity(questionDbId: Long): FavoriteEntity? = favoriteDao.findByQuestionId(questionDbId)

    fun getFavoriteEntities(): List<FavoriteEntity> = favoriteDao.getAll()

    fun getFavoriteQuestionIds(): Set<Long> = favoriteDao.getAllQuestionIds().toSet()

    fun toggleFavorite(questionDbId: Long, label: String = "默认收藏"): Boolean {
        return if (favoriteDao.exists(questionDbId)) {
            favoriteDao.deleteByQuestionId(questionDbId)
            false
        } else {
            favoriteDao.insert(FavoriteEntity(questionId = questionDbId, label = label.ifBlank { "默认收藏" }))
            true
        }
    }

    fun setFavoriteLabel(questionDbId: Long, label: String) {
        val clean = label.trim().ifBlank { "默认收藏" }
        if (favoriteDao.exists(questionDbId)) {
            favoriteDao.updateLabel(questionDbId, clean)
        } else {
            favoriteDao.insert(FavoriteEntity(questionId = questionDbId, label = clean))
        }
    }

    // --- Wrong Book ---

    fun isWrong(questionDbId: Long): Boolean = wrongAnswerDao.exists(questionDbId)

    fun getWrongCount(questionDbId: Long): Int = wrongAnswerDao.findByQuestionId(questionDbId)?.wrongCount ?: 0

    fun recordWrong(questionDbId: Long) {
        val existing = wrongAnswerDao.findByQuestionId(questionDbId)
        if (existing == null) {
            wrongAnswerDao.insert(WrongAnswerEntity(id = SnowflakeId.next(), questionId = questionDbId, wrongCount = 1))
        } else {
            wrongAnswerDao.update(
                existing.copy(
                    wrongCount = existing.wrongCount + 1,
                    timestamp = System.currentTimeMillis()
                )
            )
        }
    }

    fun removeWrong(questionDbId: Long) {
        wrongAnswerDao.deleteByQuestionId(questionDbId)
    }

    fun toggleWrong(questionDbId: Long): Boolean {
        return if (wrongAnswerDao.exists(questionDbId)) {
            wrongAnswerDao.deleteByQuestionId(questionDbId)
            false
        } else {
            recordWrong(questionDbId)
            true
        }
    }

    // --- Custom Explanations / Notes ---

    fun getCustomExplanationMap(questionIds: List<Long>): Map<Long, String> {
        val result = mutableMapOf<Long, String>()
        questionIds.forEach { id ->
            customExplanationDao.findByQuestionId(id)?.content?.let { result[id] = it }
        }
        return result
    }

    // --- Bank Delete / Reset / Export ---

    fun deleteBank(bankId: String) {
        if (bankId == BUILTIN_ID) return
        val questions = questionDao.getByBank(bankId)
        questions.forEach { q ->
            chatMessageDao.deleteByQuestion(q.id)
            wrongAnswerDao.deleteByQuestionId(q.id)
            favoriteDao.deleteByQuestionId(q.id)
            customExplanationDao.deleteByQuestionId(q.id)
        }
        questionDao.deleteAllByBank(bankId)
        bankDao.deleteById(bankId)
        if (activeBankId == bankId) {
            activeBankId = BUILTIN_ID
        }
    }

    fun resetBuiltin() {
        val questions = questionDao.getByBank(BUILTIN_ID)
        questions.forEach { q ->
            chatMessageDao.deleteByQuestion(q.id)
            wrongAnswerDao.deleteByQuestionId(q.id)
            favoriteDao.deleteByQuestionId(q.id)
            customExplanationDao.deleteByQuestionId(q.id)
        }
        questionDao.deleteAllByBank(BUILTIN_ID)
        val newQuestions = QuestionLoader.loadFromAssets(context)
        questionDao.insertAll(newQuestions.map { it.toEntity(BUILTIN_ID) })
    }

    fun exportBankJson(bankId: String): String {
        val questions = loadQuestions(bankId)
        return gson.toJson(questions)
    }

    // --- Conversion helpers ---

    private fun Question.toEntity(bankId: String, existingId: Long = 0): QuestionEntity {
        return QuestionEntity(
            id = if (existingId != 0L) existingId else SnowflakeId.next(),
            bankId = bankId,
            stringId = this.id,
            tag = tag,
            number = number,
            questionText = question,
            optionsJson = gson.toJson(options),
            answer = answer,
            explanation = explanation,
            type = type,
            year = year,
            month = month
        )
    }

    private fun QuestionEntity.toQuestion(): Question {
        val optionsType = object : TypeToken<Map<String, String>>() {}.type
        val opts: Map<String, String> = try {
            gson.fromJson(optionsJson, optionsType) ?: emptyMap()
        } catch (_: Exception) { emptyMap() }

        return Question(
            tag = tag,
            number = number,
            question = questionText,
            options = opts,
            answer = answer,
            explanation = explanation,
            type = type,
            year = year,
            month = month,
            dbId = id
        )
    }
}
