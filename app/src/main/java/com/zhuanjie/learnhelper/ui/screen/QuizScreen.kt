package com.zhuanjie.learnhelper.ui.screen

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.zhuanjie.learnhelper.data.AnswerRecord
import com.zhuanjie.learnhelper.data.BankManager
import com.zhuanjie.learnhelper.data.PreferenceManager
import com.zhuanjie.learnhelper.data.Question
import com.zhuanjie.learnhelper.data.QuestionBank
import com.zhuanjie.learnhelper.data.QuizResult
import com.zhuanjie.learnhelper.data.db.AppDatabase
import com.zhuanjie.learnhelper.ui.theme.LearnHelperTheme
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun QuizScreen(
    questions: List<Question>,
    prefManager: PreferenceManager,
    isReviewMode: Boolean = false,
    reviewTitle: String = "错题复习",
    removeWrongOnCorrect: Boolean = isReviewMode,
    bankManager: BankManager? = null,
    onOpenAiChat: (Question) -> Unit,
    onBack: (() -> Unit)? = null,
    onFinish: ((QuizResult) -> Unit)? = null,
    onEditQuestion: ((Question) -> Unit)? = null,
    onDeleteQuestion: ((Question) -> Unit)? = null,
    banks: List<QuestionBank> = emptyList(),
    activeBankId: String = "",
    onSwitchBank: ((String) -> Unit)? = null
) {
    val context = LocalContext.current
    val resolvedBankManager = bankManager ?: remember { BankManager(context) }
    val db = remember { AppDatabase.getInstance(context) }
    val customExplanationDao = remember { db.customExplanationDao() }
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()

    var selectedYear by rememberSaveable {
        mutableStateOf(if (isReviewMode) "全部" else prefManager.quizYearFilter)
    }
    var selectedType by rememberSaveable {
        mutableStateOf(if (isReviewMode) "全部" else prefManager.quizTypeFilter)
    }
    var showFilterBar by rememberSaveable { mutableStateOf(false) }

    val filteredQuestions = remember(questions, selectedYear, selectedType) {
        filterQuestionsByYearAndType(questions, selectedYear, selectedType)
    }

    var isRandomMode by rememberSaveable { mutableStateOf(if (isReviewMode) false else prefManager.quizIsRandomMode) }
    var isReciteMode by rememberSaveable { mutableStateOf(if (isReviewMode) false else prefManager.quizIsReciteMode) }
    var randomSeed by rememberSaveable { mutableStateOf(prefManager.quizRandomSeed) }

    val activeBankName = when {
        isReviewMode -> reviewTitle
        activeBankId == BankManager.MIXED_ID -> "混合题库"
        else -> banks.find { it.id == activeBankId }?.name ?: "操作系统刷题"
    }

    if (questions.isEmpty() || filteredQuestions.isEmpty()) {
        Scaffold(
            topBar = {
                TopAppBar(
                    title = { Text(activeBankName, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                    navigationIcon = {
                        if (isReviewMode && onBack != null) {
                            IconButton(onClick = onBack) {
                                Icon(Icons.AutoMirrored.Filled.ArrowBack, "返回")
                            }
                        }
                    }
                )
            }
        ) { padding ->
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding)
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                if (questions.isNotEmpty()) {
                    YearTypeFilterBar(
                        allQuestions = questions,
                        selectedYear = selectedYear,
                        selectedType = selectedType,
                        onYearSelected = {
                            selectedYear = it
                            if (!isReviewMode) prefManager.quizYearFilter = it
                        },
                        onTypeSelected = {
                            selectedType = it
                            if (!isReviewMode) prefManager.quizTypeFilter = it
                        }
                    )
                }
                Column(
                    modifier = Modifier.fillMaxSize(),
                    verticalArrangement = Arrangement.Center,
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        when {
                            questions.isEmpty() && isReviewMode -> "${reviewTitle}为空，继续加油!"
                            questions.isEmpty() -> "暂无题目"
                            else -> "当前筛选条件下没有题目"
                        },
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    if (questions.isNotEmpty()) {
                        Spacer(Modifier.height(12.dp))
                        Button(onClick = {
                            selectedYear = "全部"
                            selectedType = "全部"
                            if (!isReviewMode) {
                                prefManager.quizYearFilter = "全部"
                                prefManager.quizTypeFilter = "全部"
                            }
                        }) {
                            Text("查看全部题目")
                        }
                    }
                }
            }
        }
        return
    }

    var questionOrder by remember(randomSeed, isRandomMode, filteredQuestions) {
        mutableStateOf(
            if (isRandomMode) filteredQuestions.indices.toList().shuffled(kotlin.random.Random(randomSeed))
            else filteredQuestions.indices.toList()
        )
    }

    val isUnfiltered = (selectedYear == "全部" && selectedType == "全部")
    var currentIndex by rememberSaveable {
        mutableIntStateOf(
            if (isReviewMode || !isUnfiltered) 0
            else prefManager.quizProgress.coerceIn(0, filteredQuestions.size - 1)
        )
    }

    var showFinishDialog by remember { mutableStateOf(false) }
    var pendingSwitch by remember { mutableStateOf<String?>(null) }
    var showAnswerSheet by remember { mutableStateOf(false) }
    var showPromptDialogFor by remember { mutableStateOf<Question?>(null) }
    var showFavoriteTagFor by remember { mutableStateOf<Question?>(null) }

    var selectedOptions by remember { mutableStateOf<Set<String>>(emptySet()) }
    var hasSubmitted by remember { mutableStateOf(false) }
    var sessionAnswers by remember { mutableStateOf<Map<Long, String>>(emptyMap()) }
    // Track subjective self-evaluation: "mastered" | "wrong"
    var subjectiveEval by remember { mutableStateOf<Map<Long, String>>(emptyMap()) }

    val safeIndex = currentIndex.coerceIn(0, filteredQuestions.size - 1)
    val actualIndex = questionOrder.getOrElse(safeIndex) { 0 }.coerceIn(0, filteredQuestions.size - 1)
    val question = filteredQuestions[actualIndex]

    var customExplanation by remember { mutableStateOf<String?>(null) }
    var isInWrongBook by remember { mutableStateOf(false) }
    var isFavorite by remember { mutableStateOf(false) }
    var favoriteLabel by remember { mutableStateOf("默认收藏") }

    LaunchedEffect(question.dbId) {
        customExplanation = customExplanationDao.findByQuestionId(question.dbId)?.content
        isInWrongBook = resolvedBankManager.isWrong(question.dbId)
        val fav = resolvedBankManager.getFavoriteEntity(question.dbId)
        isFavorite = fav != null
        favoriteLabel = fav?.label ?: "默认收藏"
    }

    LaunchedEffect(question.dbId) {
        val prev = sessionAnswers[question.dbId]
        if (prev != null) {
            selectedOptions = if (question.isObjective) prev.map { it.toString() }.toSet() else emptySet()
            hasSubmitted = true
        } else {
            selectedOptions = emptySet()
            hasSubmitted = false
        }
    }

    LaunchedEffect(safeIndex, isUnfiltered) {
        if (!isReviewMode && isUnfiltered) {
            prefManager.quizProgress = safeIndex
        }
    }

    fun userAnswerStr(): String = when {
        question.isObjective -> selectedOptions.sorted().joinToString("")
        subjectiveEval[question.dbId] == "mastered" -> "已掌握"
        subjectiveEval[question.dbId] == "wrong" -> "未掌握"
        else -> ""
    }

    fun isCorrectAnswer(): Boolean =
        question.isObjective && question.hasStandardAnswer &&
            userAnswerStr() == question.correctAnswerSet.joinToString("")

    fun submitObjectiveAnswer() {
        if (hasSubmitted || selectedOptions.isEmpty()) return
        hasSubmitted = true
        val ansStr = userAnswerStr()
        sessionAnswers = sessionAnswers + (question.dbId to ansStr)
        if (question.hasStandardAnswer) {
            if (!isCorrectAnswer()) {
                resolvedBankManager.recordWrong(question.dbId)
                isInWrongBook = true
            } else if (removeWrongOnCorrect) {
                resolvedBankManager.removeWrong(question.dbId)
                isInWrongBook = false
            }
        }
    }

    fun evaluateSubjective(mastered: Boolean) {
        hasSubmitted = true
        val status = if (mastered) "mastered" else "wrong"
        subjectiveEval = subjectiveEval + (question.dbId to status)
        sessionAnswers = sessionAnswers + (question.dbId to (if (mastered) "已掌握" else "未掌握"))
        if (!mastered) {
            resolvedBankManager.recordWrong(question.dbId)
            isInWrongBook = true
            scope.launch { snackbarHostState.showSnackbar("已加入错题本") }
        } else if (removeWrongOnCorrect) {
            resolvedBankManager.removeWrong(question.dbId)
            isInWrongBook = false
            scope.launch { snackbarHostState.showSnackbar("已掌握，已从错题本移除") }
        } else {
            scope.launch { snackbarHostState.showSnackbar("已标记为掌握") }
        }
    }

    fun goToQuestion(newIndex: Int) {
        currentIndex = newIndex.coerceIn(0, filteredQuestions.size - 1)
    }

    fun buildResult(): QuizResult {
        val records = sessionAnswers.mapNotNull { (qDbId, userAnswer) ->
            val q = filteredQuestions.find { it.dbId == qDbId } ?: return@mapNotNull null
            val correct = if (q.isSubjective) {
                userAnswer == "已掌握"
            } else if (!q.hasStandardAnswer) {
                true
            } else {
                userAnswer == q.correctAnswerSet.joinToString("")
            }
            AnswerRecord(q, userAnswer, correct)
        }
        return QuizResult(records)
    }

    fun doSwitchToRandom() {
        isRandomMode = true
        prefManager.quizIsRandomMode = true
        val newSeed = System.nanoTime()
        randomSeed = newSeed
        prefManager.quizRandomSeed = newSeed
        currentIndex = 0
        if (isUnfiltered) prefManager.quizProgress = 0
        sessionAnswers = emptyMap()
        subjectiveEval = emptyMap()
    }

    fun doSwitchToSequential() {
        isRandomMode = false
        prefManager.quizIsRandomMode = false
        currentIndex = 0
        if (isUnfiltered) prefManager.quizProgress = 0
        sessionAnswers = emptyMap()
        subjectiveEval = emptyMap()
    }

    fun trySwitch(target: String) {
        if (sessionAnswers.isNotEmpty()) {
            pendingSwitch = target
        } else {
            if (target == "random") doSwitchToRandom() else doSwitchToSequential()
        }
    }

    var showBankDropdown by remember { mutableStateOf(false) }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            TopAppBar(
                title = {
                    if (!isReviewMode && banks.size > 1 && onSwitchBank != null) {
                        Row(
                            modifier = Modifier.clickable { showBankDropdown = true },
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(activeBankName, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f, fill = false))
                            Icon(Icons.Default.ArrowDropDown, contentDescription = "切换题库")
                            DropdownMenu(
                                expanded = showBankDropdown,
                                onDismissRequest = { showBankDropdown = false }
                            ) {
                                banks.forEach { bank ->
                                    DropdownMenuItem(
                                        text = { Text(bank.name) },
                                        onClick = {
                                            showBankDropdown = false
                                            onSwitchBank(bank.id)
                                        },
                                        trailingIcon = {
                                            if (bank.id == activeBankId) Text("*", fontWeight = FontWeight.Bold)
                                        }
                                    )
                                }
                            }
                        }
                    } else {
                        Text(activeBankName, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                },
                navigationIcon = {
                    if (isReviewMode && onBack != null) {
                        IconButton(onClick = onBack) {
                            Icon(Icons.AutoMirrored.Filled.ArrowBack, "返回")
                        }
                    }
                },
                actions = {
                    TextButton(onClick = { showAnswerSheet = true }) {
                        Text("答题卡", style = MaterialTheme.typography.labelLarge)
                    }
                    if (!isReviewMode) {
                        var showOrderMenu by remember { mutableStateOf(false) }
                        TextButton(onClick = { showOrderMenu = true }) {
                            Text(if (isRandomMode) "随机" else "顺序", style = MaterialTheme.typography.labelLarge)
                            Icon(Icons.Default.ArrowDropDown, null, modifier = Modifier.size(18.dp))
                            DropdownMenu(expanded = showOrderMenu, onDismissRequest = { showOrderMenu = false }) {
                                DropdownMenuItem(
                                    text = { Text("随机") },
                                    onClick = {
                                        showOrderMenu = false
                                        if (!isRandomMode) trySwitch("random")
                                    },
                                    trailingIcon = { if (isRandomMode) Text("*", fontWeight = FontWeight.Bold) }
                                )
                                DropdownMenuItem(
                                    text = { Text("顺序") },
                                    onClick = {
                                        showOrderMenu = false
                                        if (isRandomMode) trySwitch("sequential")
                                    },
                                    trailingIcon = { if (!isRandomMode) Text("*", fontWeight = FontWeight.Bold) }
                                )
                            }
                        }

                        var showModeMenu by remember { mutableStateOf(false) }
                        TextButton(onClick = { showModeMenu = true }) {
                            Text(if (isReciteMode) "背诵" else "刷题", style = MaterialTheme.typography.labelLarge)
                            Icon(Icons.Default.ArrowDropDown, null, modifier = Modifier.size(18.dp))
                            DropdownMenu(expanded = showModeMenu, onDismissRequest = { showModeMenu = false }) {
                                DropdownMenuItem(
                                    text = { Text("刷题") },
                                    onClick = { showModeMenu = false; isReciteMode = false; prefManager.quizIsReciteMode = false },
                                    trailingIcon = { if (!isReciteMode) Text("*", fontWeight = FontWeight.Bold) }
                                )
                                DropdownMenuItem(
                                    text = { Text("背诵") },
                                    onClick = { showModeMenu = false; isReciteMode = true; prefManager.quizIsReciteMode = true },
                                    trailingIcon = { if (isReciteMode) Text("*", fontWeight = FontWeight.Bold) }
                                )
                            }
                        }
                    }
                }
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(16.dp)
        ) {
            // Filter toggle bar (Year + Type)
            val typeDisplayName = when (selectedType) {
                "single" -> "单选题"
                "multi" -> "多选题"
                "judge" -> "判断题"
                "fill" -> "填空题"
                "essay" -> "简答/计算"
                else -> "全部题型"
            }
            Card(
                onClick = { showFilterBar = !showFilterBar },
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        "筛选: $selectedYear · $typeDisplayName (${filteredQuestions.size} 题)",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.primary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    Text(
                        if (showFilterBar) "收起" else "切换年份/题型",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            if (showFilterBar) {
                Spacer(Modifier.height(6.dp))
                YearTypeFilterBar(
                    allQuestions = questions,
                    selectedYear = selectedYear,
                    selectedType = selectedType,
                    onYearSelected = {
                        selectedYear = it
                        currentIndex = 0
                        if (!isReviewMode) prefManager.quizYearFilter = it
                    },
                    onTypeSelected = {
                        selectedType = it
                        currentIndex = 0
                        if (!isReviewMode) prefManager.quizTypeFilter = it
                    }
                )
            }

            Spacer(Modifier.height(10.dp))

            // Progress + session stats
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    "第 ${safeIndex + 1} / ${filteredQuestions.size} 题",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                if (sessionAnswers.isNotEmpty()) {
                    val correct = sessionAnswers.count { (qDbId, ans) ->
                        val q = filteredQuestions.find { it.dbId == qDbId } ?: return@count false
                        if (q.isSubjective) ans == "已掌握"
                        else if (!q.hasStandardAnswer) true
                        else q.correctAnswerSet.joinToString("") == ans
                    }
                    Text(
                        "已答 ${sessionAnswers.size}  正确 $correct",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            LinearProgressIndicator(
                progress = { (safeIndex + 1).toFloat() / filteredQuestions.size },
                modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp)
            )

            // Question badges: year + type + tag + status
            Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                AssistChip(onClick = {}, label = { Text(question.yearLabel, style = MaterialTheme.typography.labelSmall) })
                AssistChip(onClick = {}, label = { Text(question.typeLabel, style = MaterialTheme.typography.labelSmall) })
                if (isInWrongBook) {
                    AssistChip(
                        onClick = {
                            resolvedBankManager.removeWrong(question.dbId)
                            isInWrongBook = false
                            scope.launch { snackbarHostState.showSnackbar("已从错题本移除") }
                        },
                        label = { Text("错题本中 (点击移出)", color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.labelSmall) }
                    )
                }
                if (isFavorite) {
                    AssistChip(
                        onClick = { showFavoriteTagFor = question },
                        label = { Text("已收藏 · $favoriteLabel", color = Color(0xFFD98200), style = MaterialTheme.typography.labelSmall) }
                    )
                }
            }

            Spacer(Modifier.height(4.dp))
            Text(
                question.title,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )

            Spacer(Modifier.height(8.dp))
            Text(question.question, style = MaterialTheme.typography.bodyLarge)
            Spacer(Modifier.height(16.dp))

            val showAnswer = hasSubmitted || isReciteMode

            if (question.isObjective) {
                val sortedOptions = question.options.entries.sortedBy { it.key }
                sortedOptions.forEach { (key, value) ->
                    val isCorrectOption = key in question.correctAnswerSet
                    val isSelected = key in selectedOptions

                    val containerColor = when {
                        !question.hasStandardAnswer && (hasSubmitted || isSelected) && isSelected ->
                            MaterialTheme.colorScheme.primaryContainer
                        !question.hasStandardAnswer -> MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f)
                        isReciteMode && isCorrectOption -> Color(0xFF4CAF50).copy(alpha = 0.15f)
                        isReciteMode -> MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
                        !hasSubmitted && isSelected -> MaterialTheme.colorScheme.primaryContainer
                        !hasSubmitted -> MaterialTheme.colorScheme.surfaceVariant
                        isCorrectOption -> Color(0xFF4CAF50).copy(alpha = 0.15f)
                        isSelected -> Color(0xFFF44336).copy(alpha = 0.15f)
                        else -> MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
                    }

                    val borderColor = when {
                        !question.hasStandardAnswer && isSelected -> MaterialTheme.colorScheme.primary
                        !question.hasStandardAnswer -> MaterialTheme.colorScheme.outlineVariant
                        isReciteMode && isCorrectOption -> Color(0xFF4CAF50)
                        isReciteMode -> MaterialTheme.colorScheme.outlineVariant
                        !hasSubmitted && isSelected -> MaterialTheme.colorScheme.primary
                        hasSubmitted && isCorrectOption -> Color(0xFF4CAF50)
                        hasSubmitted && isSelected && !isCorrectOption -> Color(0xFFF44336)
                        else -> MaterialTheme.colorScheme.outlineVariant
                    }

                    OutlinedCard(
                        onClick = {
                            if (!isReciteMode && !hasSubmitted) {
                                if (question.isMultiChoice) {
                                    selectedOptions = if (isSelected) selectedOptions - key else selectedOptions + key
                                } else {
                                    selectedOptions = setOf(key)
                                    submitObjectiveAnswer()
                                }
                            }
                        },
                        modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                        colors = CardDefaults.outlinedCardColors(containerColor = containerColor),
                        border = BorderStroke(
                            if ((showAnswer && isCorrectOption) || isSelected) 2.dp else 1.dp,
                            borderColor
                        )
                    ) {
                        Row(modifier = Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                            Text("$key.", fontWeight = FontWeight.Bold, modifier = Modifier.width(28.dp))
                            Text(value, modifier = Modifier.weight(1f))
                            if (showAnswer && question.hasStandardAnswer && isCorrectOption) {
                                Text(" √", color = Color(0xFF4CAF50), fontWeight = FontWeight.Bold)
                            } else if (hasSubmitted && question.hasStandardAnswer && isSelected && !isCorrectOption) {
                                Text(" ×", color = Color(0xFFF44336), fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }

                if (!isReciteMode && question.isMultiChoice && !hasSubmitted && selectedOptions.isNotEmpty()) {
                    Spacer(Modifier.height(12.dp))
                    Button(
                        onClick = { submitObjectiveAnswer() },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("确认答案 (已选 ${selectedOptions.sorted().joinToString("")})")
                    }
                }
            } else {
                // Subjective: Fill / Essay
                if (!showAnswer) {
                    Button(
                        onClick = { hasSubmitted = true },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("查看参考答案与解析")
                    }
                }
            }

            // Quick Question Toolbar: 收藏 / 错题本 / AI Prompt / 删除
            Spacer(Modifier.height(14.dp))
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                OutlinedButton(
                    onClick = {
                        val nowFav = resolvedBankManager.toggleFavorite(question.dbId, favoriteLabel)
                        isFavorite = nowFav
                        scope.launch {
                            snackbarHostState.showSnackbar(if (nowFav) "已收藏 ($favoriteLabel)" else "已取消收藏")
                        }
                    },
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                ) {
                    Icon(
                        Icons.Default.Star,
                        contentDescription = null,
                        tint = if (isFavorite) Color(0xFFFFB300) else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(Modifier.width(4.dp))
                    Text(if (isFavorite) "已收藏" else "收藏")
                }

                if (isFavorite) {
                    OutlinedButton(
                        onClick = { showFavoriteTagFor = question },
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp)
                    ) {
                        Text("分组")
                    }
                }

                OutlinedButton(
                    onClick = {
                        val nowWrong = resolvedBankManager.toggleWrong(question.dbId)
                        isInWrongBook = nowWrong
                        scope.launch {
                            snackbarHostState.showSnackbar(if (nowWrong) "已加入错题本" else "已移出错题本")
                        }
                    },
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                    colors = if (isInWrongBook) ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error)
                    else ButtonDefaults.outlinedButtonColors()
                ) {
                    Text(if (isInWrongBook) "移出错题本" else "加入错题本")
                }

                OutlinedButton(
                    onClick = { showPromptDialogFor = question },
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                ) {
                    Icon(Icons.Default.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("AI 解答 Prompt")
                }

                if (onEditQuestion != null) {
                    OutlinedButton(
                        onClick = { onEditQuestion(question) },
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                    ) {
                        Icon(Icons.Default.Edit, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("编辑")
                    }
                }

                if (onDeleteQuestion != null) {
                    OutlinedButton(
                        onClick = { onDeleteQuestion(question) },
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error)
                    ) {
                        Icon(Icons.Default.Delete, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("删除题目")
                    }
                }
            }

            // Prev / Next navigation
            Spacer(Modifier.height(16.dp))
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Button(onClick = { goToQuestion(safeIndex - 1) }, enabled = safeIndex > 0) {
                    Text("上一题")
                }
                Button(onClick = { goToQuestion(safeIndex + 1) }, enabled = safeIndex < filteredQuestions.size - 1) {
                    Text("下一题")
                }
            }

            // Result & Explanation section
            if (showAnswer) {
                Spacer(Modifier.height(16.dp))

                if (question.isObjective) {
                    if (!question.hasStandardAnswer) {
                        Text(
                            if (isReciteMode) "试卷暂未附标准答案，可点击上方「AI 解答 Prompt」获取解析"
                            else "你选择了 ${userAnswerStr()}（试卷暂未附标准答案，可点击「AI 解答 Prompt」向 AI 求证）",
                            color = MaterialTheme.colorScheme.primary,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold
                        )
                    } else if (isReciteMode) {
                        val correctStr = question.correctAnswerSet.joinToString("")
                        Text(
                            "参考答案: $correctStr",
                            color = Color(0xFF4CAF50),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                    } else {
                        val correct = isCorrectAnswer()
                        val correctStr = question.correctAnswerSet.joinToString("")
                        Text(
                            if (correct) "回答正确!" else "回答错误，正确答案是 $correctStr",
                            color = if (correct) Color(0xFF4CAF50) else Color(0xFFF44336),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        if (removeWrongOnCorrect && correct) {
                            Text("已从错题本移除", style = MaterialTheme.typography.bodySmall, color = Color(0xFF4CAF50))
                        }
                    }
                } else {
                    // Subjective answer + self evaluation
                    Card(
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(12.dp)) {
                            Text("参考答案", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                            Spacer(Modifier.height(4.dp))
                            Text(
                                question.answer.ifBlank { "试卷暂未附标准答案，建议点击上方「AI 解答 Prompt」生成完整推导步骤并粘贴给你的 AI。" },
                                style = MaterialTheme.typography.bodyMedium
                            )
                        }
                    }

                    if (!isReciteMode) {
                        Spacer(Modifier.height(10.dp))
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedButton(
                                onClick = { evaluateSubjective(true) },
                                modifier = Modifier.weight(1f),
                                colors = ButtonDefaults.outlinedButtonColors(contentColor = Color(0xFF2E7D32))
                            ) {
                                Text("已掌握")
                            }
                            Button(
                                onClick = { evaluateSubjective(false) },
                                modifier = Modifier.weight(1f),
                                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                            ) {
                                Text("未掌握 · 加入错题")
                            }
                        }
                    }
                }

                Spacer(Modifier.height(12.dp))
                HorizontalDivider()
                Spacer(Modifier.height(12.dp))

                if (customExplanation != null) {
                    Text("AI / 自定义解析", style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.height(4.dp))
                    MarkdownText(text = customExplanation!!, style = MaterialTheme.typography.bodyMedium)
                    Spacer(Modifier.height(12.dp))
                }

                if (question.explanationText.isNotBlank()) {
                    Text(
                        if (customExplanation != null) "原始解析" else "题目解析",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(question.explanationText, style = MaterialTheme.typography.bodyMedium)
                } else if (customExplanation == null) {
                    Text(
                        "暂无内置解析，可使用「AI 解答 Prompt」发送给常用 AI，或点击下方「应用内 AI 答疑」。",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                Spacer(Modifier.height(12.dp))
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        onClick = { showPromptDialogFor = question },
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("发送给我的 AI (Prompt)")
                    }
                    OutlinedButton(
                        onClick = { onOpenAiChat(question) },
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("应用内 AI 答疑")
                    }
                }
            }

            if (sessionAnswers.isNotEmpty() && onFinish != null) {
                Spacer(Modifier.height(16.dp))
                OutlinedButton(onClick = { showFinishDialog = true }, modifier = Modifier.fillMaxWidth()) {
                    Text("结束本次刷题，查看统计")
                }
            }

            Spacer(Modifier.height(32.dp))
        }
    }

    // Answer sheet jump dialog
    if (showAnswerSheet) {
        AlertDialog(
            onDismissRequest = { showAnswerSheet = false },
            title = { Text("答题卡 (${filteredQuestions.size} 题)") },
            text = {
                Box(modifier = Modifier.fillMaxWidth().heightIn(max = 360.dp)) {
                    LazyVerticalGrid(
                        columns = GridCells.Fixed(5),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        itemsIndexed(questionOrder) { idx, qIdx ->
                            val q = filteredQuestions[qIdx]
                            val isCurrent = idx == safeIndex
                            val answered = sessionAnswers.containsKey(q.dbId)
                            OutlinedButton(
                                onClick = {
                                    showAnswerSheet = false
                                    goToQuestion(idx)
                                },
                                contentPadding = PaddingValues(0.dp),
                                border = if (isCurrent) BorderStroke(2.dp, MaterialTheme.colorScheme.primary)
                                else BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                colors = ButtonDefaults.outlinedButtonColors(
                                    containerColor = when {
                                        isCurrent -> MaterialTheme.colorScheme.primaryContainer
                                        answered -> MaterialTheme.colorScheme.secondaryContainer
                                        else -> Color.Transparent
                                    }
                                )
                            ) {
                                Text("${idx + 1}", style = MaterialTheme.typography.labelMedium)
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showAnswerSheet = false }) { Text("关闭") }
            }
        )
    }

    showPromptDialogFor?.let { q ->
        AiPromptDialog(
            question = q,
            prefManager = prefManager,
            userAnswer = if (q.dbId == question.dbId) userAnswerStr() else "",
            customNote = if (q.dbId == question.dbId) (customExplanation ?: "") else "",
            onDismiss = { showPromptDialogFor = null }
        )
    }

    showFavoriteTagFor?.let { q ->
        FavoriteTagDialog(
            currentLabel = favoriteLabel,
            isAlreadyFavorite = isFavorite,
            onSave = { newLabel ->
                resolvedBankManager.setFavoriteLabel(q.dbId, newLabel)
                isFavorite = true
                favoriteLabel = newLabel
                showFavoriteTagFor = null
                scope.launch { snackbarHostState.showSnackbar("收藏分组已更新: $newLabel") }
            },
            onRemove = {
                resolvedBankManager.toggleFavorite(q.dbId)
                isFavorite = false
                showFavoriteTagFor = null
                scope.launch { snackbarHostState.showSnackbar("已取消收藏") }
            },
            onDismiss = { showFavoriteTagFor = null }
        )
    }

    if (showFinishDialog) {
        val result = buildResult()
        AlertDialog(
            onDismissRequest = { showFinishDialog = false },
            title = { Text("结束刷题") },
            text = { Text("本次共作答 ${result.totalCount} 题，正确 ${result.correctCount} 题，错误 ${result.wrongCount} 题。\n\n确定结束并查看结果?") },
            confirmButton = {
                TextButton(onClick = { showFinishDialog = false; onFinish?.invoke(result) }) { Text("查看结果") }
            },
            dismissButton = {
                TextButton(onClick = { showFinishDialog = false }) { Text("继续刷题") }
            }
        )
    }

    if (pendingSwitch != null) {
        val result = buildResult()
        val targetName = if (pendingSwitch == "random") "随机" else "顺序"
        val accuracy = if (result.totalCount > 0) "%.0f".format(result.accuracy * 100) else "0"
        AlertDialog(
            onDismissRequest = { pendingSwitch = null },
            title = { Text("切换为${targetName}模式") },
            text = {
                Column {
                    Text("切换模式将重置进度，如何处理本次刷题?", style = MaterialTheme.typography.bodyMedium)
                    Spacer(Modifier.height(12.dp))
                    Card(
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(12.dp),
                            horizontalArrangement = Arrangement.SpaceEvenly
                        ) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Text("${result.totalCount}", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                Text("已答", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Text("${result.correctCount}", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = Color(0xFF4CAF50))
                                Text("正确", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Text("${result.wrongCount}", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = Color(0xFFF44336))
                                Text("错误", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Text("$accuracy%", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                                Text("正确率", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                }
            },
            confirmButton = {
                Column(modifier = Modifier.fillMaxWidth(), horizontalAlignment = Alignment.End) {
                    Button(onClick = {
                        val switch = pendingSwitch
                        pendingSwitch = null
                        onFinish?.invoke(result)
                        if (switch == "random") doSwitchToRandom() else doSwitchToSequential()
                    }, modifier = Modifier.fillMaxWidth()) { Text("结束并生成总结") }
                    Spacer(Modifier.height(4.dp))
                    OutlinedButton(onClick = {
                        val switch = pendingSwitch
                        pendingSwitch = null
                        if (switch == "random") doSwitchToRandom() else doSwitchToSequential()
                    }, modifier = Modifier.fillMaxWidth()) { Text("放弃本次记录") }
                    Spacer(Modifier.height(4.dp))
                    TextButton(onClick = { pendingSwitch = null }, modifier = Modifier.fillMaxWidth()) { Text("取消") }
                }
            },
            dismissButton = {}
        )
    }
}

@Preview(showBackground = true, showSystemUi = true)
@Composable
private fun QuizScreenPreview() {
    LearnHelperTheme {
        QuizScreen(
            questions = sampleQuestions,
            prefManager = PreferenceManager(LocalContext.current),
            onOpenAiChat = {},
            onFinish = {}
        )
    }
}
