package com.zhuanjie.learnhelper.ui.screen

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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.PrimaryScrollableTabRow
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Tab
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
import com.zhuanjie.learnhelper.data.BankManager
import com.zhuanjie.learnhelper.data.ChatMessage
import com.zhuanjie.learnhelper.data.ChatStorage
import com.zhuanjie.learnhelper.data.PreferenceManager
import com.zhuanjie.learnhelper.data.Question
import com.zhuanjie.learnhelper.data.QuizSummaryItem
import com.zhuanjie.learnhelper.data.SummaryManager
import com.zhuanjie.learnhelper.data.db.AppDatabase
import com.zhuanjie.learnhelper.network.QwenApi
import com.zhuanjie.learnhelper.ui.theme.LearnHelperTheme
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SummaryScreen(
    allQuestions: List<Question>,
    prefManager: PreferenceManager,
    chatStorage: ChatStorage,
    summaryManager: SummaryManager,
    qwenApi: QwenApi,
    isActive: Boolean = true,
    bankManager: BankManager? = null,
    onOpenAiChat: (Question) -> Unit,
    onStartReview: (List<Question>, String, Boolean) -> Unit,
    onEditQuestion: ((Question) -> Unit)? = null,
    onDeleteQuestion: ((Question) -> Unit)? = null
) {
    val context = LocalContext.current
    val resolvedBankManager = bankManager ?: remember { BankManager(context) }
    val db = remember { AppDatabase.getInstance(context) }
    val wrongAnswerDao = remember { db.wrongAnswerDao() }
    val customExplanationDao = remember { db.customExplanationDao() }

    var selectedTab by rememberSaveable { mutableIntStateOf(0) }
    var refreshTrigger by remember { mutableIntStateOf(0) }

    LaunchedEffect(isActive, allQuestions.size) {
        if (isActive) refreshTrigger++
    }

    val wrongEntities = remember(refreshTrigger) { wrongAnswerDao.getAll() }
    val wrongMap = remember(wrongEntities) { wrongEntities.associateBy { it.questionId } }
    val wrongQuestions = remember(refreshTrigger, allQuestions) {
        val ids = wrongMap.keys
        allQuestions.filter { it.dbId in ids }
    }

    val favoriteEntities = remember(refreshTrigger) { resolvedBankManager.getFavoriteEntities() }
    val favoriteMap = remember(favoriteEntities) { favoriteEntities.associateBy { it.questionId } }
    val favoriteQuestions = remember(refreshTrigger, allQuestions) {
        val ids = favoriteMap.keys
        allQuestions.filter { it.dbId in ids }
    }

    val chatQuestionIds = remember(refreshTrigger) { chatStorage.getAllChatQuestionIds().toSet() }
    val chatQuestions = remember(chatQuestionIds, allQuestions) {
        allQuestions.filter { it.dbId in chatQuestionIds }
    }
    val summaries = remember(refreshTrigger) { summaryManager.getAllSummaries() }

    // Filter state for Wrong Book & Favorites
    var wrongYearFilter by rememberSaveable { mutableStateOf("全部") }
    var wrongTypeFilter by rememberSaveable { mutableStateOf("全部") }
    val filteredWrongQuestions = remember(wrongQuestions, wrongYearFilter, wrongTypeFilter) {
        filterQuestionsByYearAndType(wrongQuestions, wrongYearFilter, wrongTypeFilter)
    }

    var favYearFilter by rememberSaveable { mutableStateOf("全部") }
    var favTypeFilter by rememberSaveable { mutableStateOf("全部") }
    var favLabelFilter by rememberSaveable { mutableStateOf("全部") }
    val filteredFavorites = remember(favoriteQuestions, favoriteMap, favYearFilter, favTypeFilter, favLabelFilter) {
        filterQuestionsByYearAndType(favoriteQuestions, favYearFilter, favTypeFilter).filter { q ->
            favLabelFilter == "全部" || favoriteMap[q.dbId]?.label == favLabelFilter
        }
    }

    // Dialog states
    var promptTargetQuestion by remember { mutableStateOf<Question?>(null) }
    var exportDialogInfo by remember { mutableStateOf<Triple<String, String, List<Question>>?>(null) }
    var editFavLabelQuestion by remember { mutableStateOf<Question?>(null) }

    Scaffold(
        topBar = {
            Column {
                TopAppBar(
                    title = { Text("错题与收藏") },
                    actions = {
                        if (selectedTab == 0 && filteredWrongQuestions.isNotEmpty()) {
                            IconButton(onClick = {
                                exportDialogInfo = Triple("操作系统错题本", "操作系统_错题本", filteredWrongQuestions)
                            }) {
                                Icon(Icons.Default.Share, "导出错题")
                            }
                        } else if (selectedTab == 1 && filteredFavorites.isNotEmpty()) {
                            IconButton(onClick = {
                                exportDialogInfo = Triple("操作系统收藏夹", "操作系统_收藏夹", filteredFavorites)
                            }) {
                                Icon(Icons.Default.Share, "导出收藏")
                            }
                        }
                    }
                )
                PrimaryScrollableTabRow(selectedTabIndex = selectedTab) {
                    Tab(
                        selected = selectedTab == 0,
                        onClick = { selectedTab = 0 },
                        text = { Text("错题本 (${wrongQuestions.size})") }
                    )
                    Tab(
                        selected = selectedTab == 1,
                        onClick = { selectedTab = 1 },
                        text = { Text("收藏夹 (${favoriteQuestions.size})") }
                    )
                    Tab(
                        selected = selectedTab == 2,
                        onClick = { selectedTab = 2 },
                        text = { Text("刷题记录 (${summaries.size})") }
                    )
                    Tab(
                        selected = selectedTab == 3,
                        onClick = { selectedTab = 3 },
                        text = { Text("AI 对话 (${chatQuestions.size})") }
                    )
                }
            }
        },
        floatingActionButton = {
            if (selectedTab == 0 && filteredWrongQuestions.isNotEmpty()) {
                ExtendedFloatingActionButton(
                    onClick = { onStartReview(filteredWrongQuestions, "错题本复习", true) },
                    icon = { Icon(Icons.Default.Refresh, null) },
                    text = { Text("复习错题 (${filteredWrongQuestions.size})") }
                )
            } else if (selectedTab == 1 && filteredFavorites.isNotEmpty()) {
                ExtendedFloatingActionButton(
                    onClick = { onStartReview(filteredFavorites, "收藏夹刷题", false) },
                    icon = { Icon(Icons.Default.Star, null) },
                    text = { Text("刷收藏题 (${filteredFavorites.size})") }
                )
            }
        }
    ) { padding ->
        when (selectedTab) {
            0 -> WrongQuestionsTab(
                allWrong = wrongQuestions,
                filteredWrong = filteredWrongQuestions,
                wrongMap = wrongMap,
                favoriteIds = favoriteMap.keys,
                selectedYear = wrongYearFilter,
                selectedType = wrongTypeFilter,
                onYearSelected = { wrongYearFilter = it },
                onTypeSelected = { wrongTypeFilter = it },
                customExplanationDao = customExplanationDao,
                onToggleFavorite = { q ->
                    resolvedBankManager.toggleFavorite(q.dbId)
                    refreshTrigger++
                },
                onOpenPrompt = { promptTargetQuestion = it },
                onOpenAiChat = onOpenAiChat,
                onEditQuestion = onEditQuestion,
                onDeleteQuestion = onDeleteQuestion,
                onRemoveWrong = {
                    wrongAnswerDao.deleteByQuestionId(it)
                    refreshTrigger++
                },
                onExport = {
                    exportDialogInfo = Triple("操作系统错题本", "操作系统_错题本", filteredWrongQuestions)
                },
                modifier = Modifier.padding(padding)
            )
            1 -> FavoritesTab(
                allFavorites = favoriteQuestions,
                filteredFavorites = filteredFavorites,
                favoriteMap = favoriteMap,
                wrongIds = wrongMap.keys,
                selectedYear = favYearFilter,
                selectedType = favTypeFilter,
                selectedLabel = favLabelFilter,
                onYearSelected = { favYearFilter = it },
                onTypeSelected = { favTypeFilter = it },
                onLabelSelected = { favLabelFilter = it },
                customExplanationDao = customExplanationDao,
                onEditFavLabel = { editFavLabelQuestion = it },
                onToggleWrong = { q ->
                    resolvedBankManager.toggleWrong(q.dbId)
                    refreshTrigger++
                },
                onOpenPrompt = { promptTargetQuestion = it },
                onOpenAiChat = onOpenAiChat,
                onEditQuestion = onEditQuestion,
                onDeleteQuestion = onDeleteQuestion,
                onRemoveFavorite = {
                    resolvedBankManager.toggleFavorite(it)
                    refreshTrigger++
                },
                onExport = {
                    exportDialogInfo = Triple("操作系统收藏夹", "操作系统_收藏夹", filteredFavorites)
                },
                modifier = Modifier.padding(padding)
            )
            2 -> QuizSummariesTab(
                summaries = summaries,
                summaryManager = summaryManager,
                qwenApi = qwenApi,
                prefManager = prefManager,
                onDelete = { summaryManager.deleteSummary(it); refreshTrigger++ },
                onUpdated = { refreshTrigger++ },
                modifier = Modifier.padding(padding)
            )
            3 -> AiChatHistoryTab(
                chatQuestions = chatQuestions,
                chatStorage = chatStorage,
                onOpenAiChat = onOpenAiChat,
                onDeleteChat = { chatStorage.deleteMessages(it); refreshTrigger++ },
                modifier = Modifier.padding(padding)
            )
        }
    }

    promptTargetQuestion?.let { q ->
        val note = customExplanationDao.findByQuestionId(q.dbId)?.content ?: ""
        AiPromptDialog(
            question = q,
            prefManager = prefManager,
            customNote = note,
            onDismiss = { promptTargetQuestion = null }
        )
    }

    exportDialogInfo?.let { (title, baseName, list) ->
        val customNotes = remember(list) {
            resolvedBankManager.getCustomExplanationMap(list.map { it.dbId })
        }
        ExportQuestionsDialog(
            title = title,
            defaultFileBaseName = baseName,
            questions = list,
            customExplanations = customNotes,
            onDismiss = { exportDialogInfo = null }
        )
    }

    editFavLabelQuestion?.let { q ->
        val currentLabel = favoriteMap[q.dbId]?.label ?: "默认收藏"
        FavoriteTagDialog(
            currentLabel = currentLabel,
            isAlreadyFavorite = true,
            onSave = { newLabel ->
                resolvedBankManager.setFavoriteLabel(q.dbId, newLabel)
                refreshTrigger++
                editFavLabelQuestion = null
            },
            onRemove = {
                resolvedBankManager.toggleFavorite(q.dbId)
                refreshTrigger++
                editFavLabelQuestion = null
            },
            onDismiss = { editFavLabelQuestion = null }
        )
    }
}

// ==================== Tab 0: Wrong Questions ====================

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun WrongQuestionsTab(
    allWrong: List<Question>,
    filteredWrong: List<Question>,
    wrongMap: Map<Long, com.zhuanjie.learnhelper.data.db.WrongAnswerEntity>,
    favoriteIds: Set<Long>,
    selectedYear: String,
    selectedType: String,
    onYearSelected: (String) -> Unit,
    onTypeSelected: (String) -> Unit,
    customExplanationDao: com.zhuanjie.learnhelper.data.db.CustomExplanationDao,
    onToggleFavorite: (Question) -> Unit,
    onOpenPrompt: (Question) -> Unit,
    onOpenAiChat: (Question) -> Unit,
    onEditQuestion: ((Question) -> Unit)?,
    onDeleteQuestion: ((Question) -> Unit)?,
    onRemoveWrong: (Long) -> Unit,
    onExport: () -> Unit,
    modifier: Modifier
) {
    if (allWrong.isEmpty()) {
        EmptyState("暂无错题", "答错的题目或手动加入的错题会收录到这里", modifier)
        return
    }

    Column(modifier = modifier.fillMaxSize()) {
        YearTypeFilterBar(
            allQuestions = allWrong,
            selectedYear = selectedYear,
            selectedType = selectedType,
            onYearSelected = onYearSelected,
            onTypeSelected = onTypeSelected,
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp)
        )
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                "共 ${filteredWrong.size} 道错题",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            TextButton(onClick = onExport, enabled = filteredWrong.isNotEmpty()) {
                Text("导出当前错题")
            }
        }

        if (filteredWrong.isEmpty()) {
            EmptyState("当前筛选下无错题", "可切换年份或题型查看", Modifier.weight(1f))
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 84.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(filteredWrong, key = { it.dbId }) { question ->
                    val wrongCount = wrongMap[question.dbId]?.wrongCount ?: 1
                    val isFav = question.dbId in favoriteIds
                    var expanded by rememberSaveable(question.dbId) { mutableStateOf(false) }

                    Card(onClick = { expanded = !expanded }, modifier = Modifier.fillMaxWidth()) {
                        Column(modifier = Modifier.padding(14.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    "[${question.yearLabel} · ${question.typeLabel}] ${question.title}",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.primary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f)
                                )
                                Text(
                                    "错 $wrongCount 次",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.error,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                            Spacer(Modifier.height(4.dp))
                            Text(
                                question.question,
                                maxLines = if (expanded) Int.MAX_VALUE else 2,
                                overflow = TextOverflow.Ellipsis,
                                style = MaterialTheme.typography.bodyMedium
                            )
                            if (expanded) {
                                Spacer(Modifier.height(10.dp))
                                question.options.entries.sortedBy { it.key }.forEach { (k, v) ->
                                    val isCorrect = k in question.correctAnswerSet
                                    Text(
                                        "$k. $v",
                                        color = if (isCorrect) Color(0xFF4CAF50) else MaterialTheme.colorScheme.onSurface,
                                        fontWeight = if (isCorrect) FontWeight.Bold else FontWeight.Normal,
                                        style = MaterialTheme.typography.bodyMedium
                                    )
                                }
                                Spacer(Modifier.height(6.dp))
                                Text(
                                    "参考答案: ${question.answer.ifBlank { "暂无标准答案" }}",
                                    fontWeight = FontWeight.Bold,
                                    color = if (question.hasStandardAnswer) Color(0xFF4CAF50) else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                if (question.explanationText.isNotBlank()) {
                                    Spacer(Modifier.height(6.dp))
                                    Text("解析: ${question.explanationText}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                                val custom = remember(question.dbId) { customExplanationDao.findByQuestionId(question.dbId)?.content }
                                if (custom != null) {
                                    Spacer(Modifier.height(6.dp))
                                    Text("AI / 自定义解析:", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                                    MarkdownText(text = custom, style = MaterialTheme.typography.bodySmall)
                                }
                                Spacer(Modifier.height(8.dp))
                                FlowRow(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    TextButton(onClick = { onToggleFavorite(question) }) {
                                        Text(if (isFav) "已收藏" else "收藏")
                                    }
                                    TextButton(onClick = { onOpenPrompt(question) }) { Text("AI Prompt") }
                                    TextButton(onClick = { onOpenAiChat(question) }) { Text("问 AI") }
                                    if (onEditQuestion != null) TextButton(onClick = { onEditQuestion(question) }) { Text("编辑") }
                                    if (onDeleteQuestion != null) {
                                        TextButton(onClick = { onDeleteQuestion(question) }) {
                                            Text("删题", color = MaterialTheme.colorScheme.error)
                                        }
                                    }
                                    TextButton(onClick = { onRemoveWrong(question.dbId) }) {
                                        Text("移出错题", color = MaterialTheme.colorScheme.error)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

// ==================== Tab 1: Favorites ====================

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun FavoritesTab(
    allFavorites: List<Question>,
    filteredFavorites: List<Question>,
    favoriteMap: Map<Long, com.zhuanjie.learnhelper.data.db.FavoriteEntity>,
    wrongIds: Set<Long>,
    selectedYear: String,
    selectedType: String,
    selectedLabel: String,
    onYearSelected: (String) -> Unit,
    onTypeSelected: (String) -> Unit,
    onLabelSelected: (String) -> Unit,
    customExplanationDao: com.zhuanjie.learnhelper.data.db.CustomExplanationDao,
    onEditFavLabel: (Question) -> Unit,
    onToggleWrong: (Question) -> Unit,
    onOpenPrompt: (Question) -> Unit,
    onOpenAiChat: (Question) -> Unit,
    onEditQuestion: ((Question) -> Unit)?,
    onDeleteQuestion: ((Question) -> Unit)?,
    onRemoveFavorite: (Long) -> Unit,
    onExport: () -> Unit,
    modifier: Modifier
) {
    if (allFavorites.isEmpty()) {
        EmptyState("暂无收藏题目", "刷题或浏览题库时点击星标即可收藏", modifier)
        return
    }

    val labelOptions = remember(favoriteMap) {
        listOf("全部") + favoriteMap.values.map { it.label }.distinct().sorted()
    }

    Column(modifier = modifier.fillMaxSize()) {
        YearTypeFilterBar(
            allQuestions = allFavorites,
            selectedYear = selectedYear,
            selectedType = selectedType,
            onYearSelected = onYearSelected,
            onTypeSelected = onTypeSelected,
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp)
        )
        if (labelOptions.size > 2) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("分组:", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                labelOptions.forEach { lbl ->
                    FilterChip(
                        selected = selectedLabel == lbl,
                        onClick = { onLabelSelected(lbl) },
                        label = { Text(lbl, style = MaterialTheme.typography.labelSmall) }
                    )
                }
            }
        }
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                "共 ${filteredFavorites.size} 道收藏",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            TextButton(onClick = onExport, enabled = filteredFavorites.isNotEmpty()) {
                Text("导出当前收藏")
            }
        }

        if (filteredFavorites.isEmpty()) {
            EmptyState("当前筛选下无收藏", "可切换筛选条件查看", Modifier.weight(1f))
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 84.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(filteredFavorites, key = { it.dbId }) { question ->
                    val favLabel = favoriteMap[question.dbId]?.label ?: "默认收藏"
                    val isWrong = question.dbId in wrongIds
                    var expanded by rememberSaveable(question.dbId) { mutableStateOf(false) }

                    Card(onClick = { expanded = !expanded }, modifier = Modifier.fillMaxWidth()) {
                        Column(modifier = Modifier.padding(14.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    "[${question.yearLabel} · ${question.typeLabel}] ${question.title}",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.primary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f)
                                )
                                Text(
                                    favLabel,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Color(0xFFD98200),
                                    fontWeight = FontWeight.Bold
                                )
                            }
                            Spacer(Modifier.height(4.dp))
                            Text(
                                question.question,
                                maxLines = if (expanded) Int.MAX_VALUE else 2,
                                overflow = TextOverflow.Ellipsis,
                                style = MaterialTheme.typography.bodyMedium
                            )
                            if (expanded) {
                                Spacer(Modifier.height(10.dp))
                                question.options.entries.sortedBy { it.key }.forEach { (k, v) ->
                                    val isCorrect = k in question.correctAnswerSet
                                    Text(
                                        "$k. $v",
                                        color = if (isCorrect) Color(0xFF4CAF50) else MaterialTheme.colorScheme.onSurface,
                                        fontWeight = if (isCorrect) FontWeight.Bold else FontWeight.Normal,
                                        style = MaterialTheme.typography.bodyMedium
                                    )
                                }
                                Spacer(Modifier.height(6.dp))
                                Text(
                                    "参考答案: ${question.answer.ifBlank { "暂无标准答案" }}",
                                    fontWeight = FontWeight.Bold,
                                    color = if (question.hasStandardAnswer) Color(0xFF4CAF50) else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                if (question.explanationText.isNotBlank()) {
                                    Spacer(Modifier.height(6.dp))
                                    Text("解析: ${question.explanationText}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                                val custom = remember(question.dbId) { customExplanationDao.findByQuestionId(question.dbId)?.content }
                                if (custom != null) {
                                    Spacer(Modifier.height(6.dp))
                                    Text("AI / 自定义解析:", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                                    MarkdownText(text = custom, style = MaterialTheme.typography.bodySmall)
                                }
                                Spacer(Modifier.height(8.dp))
                                FlowRow(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    TextButton(onClick = { onEditFavLabel(question) }) { Text("改分组") }
                                    TextButton(onClick = { onToggleWrong(question) }) {
                                        Text(if (isWrong) "移出错题本" else "加入错题本")
                                    }
                                    TextButton(onClick = { onOpenPrompt(question) }) { Text("AI Prompt") }
                                    TextButton(onClick = { onOpenAiChat(question) }) { Text("问 AI") }
                                    if (onEditQuestion != null) TextButton(onClick = { onEditQuestion(question) }) { Text("编辑") }
                                    if (onDeleteQuestion != null) {
                                        TextButton(onClick = { onDeleteQuestion(question) }) {
                                            Text("删题", color = MaterialTheme.colorScheme.error)
                                        }
                                    }
                                    TextButton(onClick = { onRemoveFavorite(question.dbId) }) {
                                        Text("取消收藏", color = MaterialTheme.colorScheme.error)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

// ==================== Tab 2: Quiz Summaries ====================

@Composable
private fun QuizSummariesTab(
    summaries: List<QuizSummaryItem>,
    summaryManager: SummaryManager,
    qwenApi: QwenApi,
    prefManager: PreferenceManager,
    onDelete: (Long) -> Unit,
    onUpdated: () -> Unit,
    modifier: Modifier
) {
    var detailSummaryId by rememberSaveable { mutableStateOf<Long?>(null) }

    if (detailSummaryId != null) {
        val summary = summaries.find { it.id == detailSummaryId }
        if (summary != null) {
            SummaryDetailView(
                summary = summary,
                summaryManager = summaryManager,
                qwenApi = qwenApi,
                prefManager = prefManager,
                onBack = { detailSummaryId = null; onUpdated() },
                onDelete = { onDelete(summary.id); detailSummaryId = null },
                modifier = modifier
            )
            return
        } else {
            detailSummaryId = null
        }
    }

    if (summaries.isEmpty()) {
        EmptyState("暂无刷题记录", "完成一次刷题后记录会自动保存", modifier)
    } else {
        LazyColumn(
            modifier = modifier.fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items(summaries, key = { it.id }) { summary ->
                val dateStr = remember(summary.timestamp) {
                    SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.getDefault()).format(Date(summary.timestamp))
                }
                val accuracyColor = when {
                    summary.accuracy >= 0.8f -> Color(0xFF4CAF50)
                    summary.accuracy >= 0.6f -> Color(0xFFFF9800)
                    else -> Color(0xFFF44336)
                }

                Card(onClick = { detailSummaryId = summary.id }, modifier = Modifier.fillMaxWidth()) {
                    Row(modifier = Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(dateStr, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                            Text(
                                "共 ${summary.totalCount} 题  对 ${summary.correctCount}  错 ${summary.wrongCount}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            if (summary.aiAnalysis != null) {
                                Text("已生成 AI 分析", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                            }
                        }
                        Text(
                            "${"%.0f".format(summary.accuracy * 100)}%",
                            style = MaterialTheme.typography.headlineSmall,
                            fontWeight = FontWeight.Bold,
                            color = accuracyColor
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SummaryDetailView(
    summary: QuizSummaryItem,
    summaryManager: SummaryManager,
    qwenApi: QwenApi,
    prefManager: PreferenceManager,
    onBack: () -> Unit,
    onDelete: () -> Unit,
    modifier: Modifier = Modifier
) {
    val scope = rememberCoroutineScope()
    var aiAnalysis by remember { mutableStateOf(summary.aiAnalysis) }
    var streamingAnalysis by remember { mutableStateOf("") }
    var isAnalyzing by remember { mutableStateOf(false) }
    var analyzeError by remember { mutableStateOf<String?>(null) }

    val dateStr = remember(summary.timestamp) {
        SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.getDefault()).format(Date(summary.timestamp))
    }
    val accuracyColor = when {
        summary.accuracy >= 0.8f -> Color(0xFF4CAF50)
        summary.accuracy >= 0.6f -> Color(0xFFFF9800)
        else -> Color(0xFFF44336)
    }

    fun generateAiAnalysis() {
        if (isAnalyzing) return
        isAnalyzing = true
        analyzeError = null
        streamingAnalysis = ""

        val prompt = buildString {
            append("刷题结果: ${summary.totalCount}题 对${summary.correctCount} 错${summary.wrongCount} 正确率${"%.0f".format(summary.accuracy * 100)}%\n\n")
            if (summary.wrongDetails.isNotEmpty()) {
                append("错题:\n")
                summary.wrongDetails.forEachIndexed { i, d ->
                    append("${i + 1}. ${d.question}\n")
                    d.options.entries.sortedBy { it.key }.forEach { (k, v) ->
                        append("  $k. $v\n")
                    }
                    append("  我选: ${d.userAnswer}  正确: ${d.correctAnswer}\n")
                    if (!d.explanation.isNullOrBlank()) append("  解析: ${d.explanation}\n")
                    append("\n")
                }
            }
            append("请简洁分析:\n1. 一句话总评\n2. 每道错题涉及的知识点(一句话)\n3. 针对性复习建议(2-3条)")
        }

        scope.launch {
            try {
                val config = prefManager.getActiveLlmConfig() ?: throw Exception("请先配置大模型")
                val params = prefManager.analysisPromptParams
                val messages = listOf(
                    ChatMessage("system", prefManager.analysisSystemPrompt),
                    ChatMessage("user", prompt)
                )
                val sb = StringBuilder()
                qwenApi.chatStream(messages, config, params).collect { delta ->
                    sb.append(delta)
                    streamingAnalysis = sb.toString()
                }
                qwenApi.lastUsage?.let { prefManager.addTokenUsage(config, it) }
                aiAnalysis = sb.toString()
                summaryManager.updateAiAnalysis(summary.id, sb.toString())
                streamingAnalysis = ""
            } catch (e: Exception) {
                analyzeError = e.message ?: "分析失败"
                streamingAnalysis = ""
            } finally {
                isAnalyzing = false
            }
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp)
    ) {
        TextButton(onClick = onBack) { Text("< 返回列表") }
        Spacer(Modifier.height(8.dp))

        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer)
        ) {
            Column(modifier = Modifier.padding(20.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Text(dateStr, style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.height(8.dp))
                Text(
                    "${"%.1f".format(summary.accuracy * 100)}%",
                    style = MaterialTheme.typography.displayMedium,
                    fontWeight = FontWeight.Bold,
                    color = accuracyColor
                )
                Text("正确率", style = MaterialTheme.typography.bodyMedium)
                Spacer(Modifier.height(12.dp))
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text("${summary.totalCount}", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                        Text("总计", style = MaterialTheme.typography.bodySmall)
                    }
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text("${summary.correctCount}", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold, color = Color(0xFF4CAF50))
                        Text("正确", style = MaterialTheme.typography.bodySmall)
                    }
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text("${summary.wrongCount}", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold, color = Color(0xFFF44336))
                        Text("错误", style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
        }

        if (summary.wrongDetails.isNotEmpty()) {
            Spacer(Modifier.height(16.dp))
            Text("错题详情 (${summary.wrongDetails.size})", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(8.dp))
            summary.wrongDetails.forEachIndexed { index, detail ->
                Card(modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        Text("${index + 1}. ${detail.question}", style = MaterialTheme.typography.bodyMedium)
                        Spacer(Modifier.height(4.dp))
                        detail.options.entries.sortedBy { it.key }.forEach { (k, v) ->
                            val isCorrect = k in detail.correctAnswer
                            val isUser = k in detail.userAnswer
                            val color = when {
                                isCorrect -> Color(0xFF4CAF50)
                                isUser -> Color(0xFFF44336)
                                else -> MaterialTheme.colorScheme.onSurfaceVariant
                            }
                            Text(
                                "$k. $v${if (isUser && !isCorrect) " [你的答案]" else ""}${if (isCorrect) " [正确]" else ""}",
                                style = MaterialTheme.typography.bodySmall,
                                color = color,
                                fontWeight = if (isCorrect || isUser) FontWeight.Bold else FontWeight.Normal
                            )
                        }
                        if (!detail.explanation.isNullOrBlank()) {
                            Spacer(Modifier.height(4.dp))
                            Text("解析: ${detail.explanation}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }
        }

        Spacer(Modifier.height(16.dp))
        HorizontalDivider()
        Spacer(Modifier.height(16.dp))

        val displayAnalysis = aiAnalysis ?: streamingAnalysis.ifEmpty { null }
        if (displayAnalysis != null) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("AI 分析", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary, modifier = Modifier.weight(1f))
                if (isAnalyzing) CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
            }
            Spacer(Modifier.height(8.dp))
            if (isAnalyzing) StreamingMarkdownText(text = displayAnalysis, style = MaterialTheme.typography.bodyMedium)
            else MarkdownText(text = displayAnalysis, style = MaterialTheme.typography.bodyMedium)
            if (!isAnalyzing) {
                Spacer(Modifier.height(8.dp))
                OutlinedButton(onClick = { generateAiAnalysis() }, modifier = Modifier.fillMaxWidth()) {
                    Text("重新生成 AI 分析")
                }
            }
        } else if (isAnalyzing) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                Spacer(Modifier.width(8.dp))
                Text("AI 正在分析...", style = MaterialTheme.typography.bodyMedium)
            }
        } else {
            Button(onClick = { generateAiAnalysis() }, modifier = Modifier.fillMaxWidth()) {
                Text("生成 AI 分析")
            }
        }

        if (analyzeError != null) {
            Spacer(Modifier.height(8.dp))
            Text(analyzeError!!, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
            OutlinedButton(onClick = { generateAiAnalysis() }) { Text("重试") }
        }

        Spacer(Modifier.height(24.dp))
        OutlinedButton(
            onClick = onDelete,
            modifier = Modifier.fillMaxWidth(),
            colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error)
        ) {
            Text("删除此记录")
        }
        Spacer(Modifier.height(32.dp))
    }
}

// ==================== Tab 3: AI Chat History ====================

@Composable
private fun AiChatHistoryTab(
    chatQuestions: List<Question>,
    chatStorage: ChatStorage,
    onOpenAiChat: (Question) -> Unit,
    onDeleteChat: (Long) -> Unit,
    modifier: Modifier
) {
    if (chatQuestions.isEmpty()) {
        EmptyState("暂无应用内问答记录", "刷题时点击\"应用内 AI 答疑\"开始对话", modifier)
    } else {
        LazyColumn(
            modifier = modifier.fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items(chatQuestions, key = { "chat_${it.dbId}" }) { question ->
                val lastMsg = remember(question.dbId) { chatStorage.getLastMessage(question.dbId) }
                val msgCount = remember(question.dbId) { chatStorage.getMessageCount(question.dbId) }
                Card(onClick = { onOpenAiChat(question) }, modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier.padding(start = 16.dp, top = 12.dp, bottom = 12.dp, end = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(question.title.ifBlank { "题目" }, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(question.question, maxLines = 1, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            if (lastMsg != null) {
                                Spacer(Modifier.height(4.dp))
                                Text("${if (lastMsg.role == "user") "你" else "AI"}: ${lastMsg.content.take(60).replace('\n', ' ')}", maxLines = 1, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
                            }
                            Text("$msgCount 条对话", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        IconButton(onClick = { onDeleteChat(question.dbId) }) {
                            Icon(Icons.Default.Delete, "删除记录", tint = MaterialTheme.colorScheme.error)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun EmptyState(title: String, subtitle: String, modifier: Modifier) {
    Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.padding(24.dp)) {
            Text(title, style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(Modifier.height(8.dp))
            Text(subtitle, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Preview(showBackground = true, showSystemUi = true)
@Composable
private fun SummaryScreenPreview() {
    val ctx = LocalContext.current
    LearnHelperTheme {
        SummaryScreen(
            allQuestions = sampleQuestions,
            prefManager = PreferenceManager(ctx),
            chatStorage = ChatStorage(ctx),
            summaryManager = SummaryManager(ctx),
            qwenApi = QwenApi(),
            onOpenAiChat = {},
            onStartReview = { _, _, _ -> }
        )
    }
}
