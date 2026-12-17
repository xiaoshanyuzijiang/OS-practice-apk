package com.zhuanjie.learnhelper.ui.screen

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.zhuanjie.learnhelper.data.BankManager
import com.zhuanjie.learnhelper.data.PreferenceManager
import com.zhuanjie.learnhelper.data.Question
import com.zhuanjie.learnhelper.data.QuestionBank
import com.zhuanjie.learnhelper.data.RelatedDataCount

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BankDetailScreen(
    bank: QuestionBank,
    bankManager: BankManager,
    prefManager: PreferenceManager,
    onBack: () -> Unit,
    onEditQuestion: (Question) -> Unit,
    onAddQuestion: (String) -> Unit
) {
    var refreshTrigger by remember { mutableIntStateOf(0) }
    var searchQuery by rememberSaveable { mutableStateOf("") }
    var selectedYear by rememberSaveable { mutableStateOf("全部") }
    var selectedType by rememberSaveable { mutableStateOf("全部") }
    var showDeleteDialog by remember { mutableStateOf<Question?>(null) }
    var deleteRelatedData by remember { mutableStateOf<RelatedDataCount?>(null) }
    var showExportDialog by remember { mutableStateOf(false) }
    var promptTargetQuestion by remember { mutableStateOf<Question?>(null) }

    val questions = remember(refreshTrigger) { bankManager.loadQuestions(bank.id) }
    val favoriteIds = remember(refreshTrigger) { bankManager.getFavoriteQuestionIds() }

    val searched = remember(refreshTrigger, searchQuery) {
        if (searchQuery.isBlank()) questions
        else bankManager.searchQuestions(bank.id, searchQuery)
    }
    val filtered = remember(searched, selectedYear, selectedType) {
        filterQuestionsByYearAndType(searched, selectedYear, selectedType)
    }

    BackHandler { onBack() }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(bank.name, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(
                            "显示 ${filtered.size} / ${questions.size} 题",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, "返回")
                    }
                },
                actions = {
                    IconButton(
                        onClick = { showExportDialog = true },
                        enabled = filtered.isNotEmpty()
                    ) {
                        Icon(Icons.Default.Share, "导出当前筛选题目")
                    }
                }
            )
        },
        floatingActionButton = {
            FloatingActionButton(onClick = { onAddQuestion(bank.id) }) {
                Icon(Icons.Default.Add, "新建题目")
            }
        }
    ) { padding ->
        Column(modifier = Modifier.fillMaxSize().padding(padding)) {
            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 6.dp),
                placeholder = { Text("搜索题干、年份、标签、解析...") },
                leadingIcon = { Icon(Icons.Default.Search, null) },
                singleLine = true,
                shape = MaterialTheme.shapes.large
            )

            YearTypeFilterBar(
                allQuestions = questions,
                selectedYear = selectedYear,
                selectedType = selectedType,
                onYearSelected = { selectedYear = it },
                onTypeSelected = { selectedType = it },
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp)
            )

            if (filtered.isEmpty()) {
                Column(
                    modifier = Modifier.fillMaxSize().padding(32.dp),
                    verticalArrangement = Arrangement.Center,
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        if (searchQuery.isNotBlank() || selectedYear != "全部" || selectedType != "全部") "没有匹配的题目" else "题库为空",
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            } else {
                LazyColumn(
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 80.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    items(filtered, key = { it.dbId }) { question ->
                        val isFav = question.dbId in favoriteIds
                        QuestionListItem(
                            question = question,
                            isFavorite = isFav,
                            onToggleFavorite = {
                                bankManager.toggleFavorite(question.dbId)
                                refreshTrigger++
                            },
                            onOpenPrompt = { promptTargetQuestion = question },
                            onEdit = { onEditQuestion(question) },
                            onDelete = {
                                deleteRelatedData = bankManager.getRelatedDataCount(question.dbId)
                                showDeleteDialog = question
                            }
                        )
                    }
                }
            }
        }
    }

    if (showExportDialog) {
        val customNotes = remember(filtered) {
            bankManager.getCustomExplanationMap(filtered.map { it.dbId })
        }
        val subtitle = buildString {
            append(bank.name)
            if (selectedYear != "全部") append("_$selectedYear")
            if (selectedType != "全部") append("_$selectedType")
        }
        ExportQuestionsDialog(
            title = subtitle,
            defaultFileBaseName = subtitle,
            questions = filtered,
            customExplanations = customNotes,
            onDismiss = { showExportDialog = false }
        )
    }

    promptTargetQuestion?.let { q ->
        val note = bankManager.getCustomExplanationMap(listOf(q.dbId))[q.dbId] ?: ""
        AiPromptDialog(
            question = q,
            prefManager = prefManager,
            customNote = note,
            onDismiss = { promptTargetQuestion = null }
        )
    }

    showDeleteDialog?.let { question ->
        val related = deleteRelatedData
        val relatedInfo = if (related != null && related.hasAny) {
            val parts = mutableListOf<String>()
            if (related.favoriteCount > 0) parts.add("收藏标记")
            if (related.chatCount > 0) parts.add("${related.chatCount} 条对话记录")
            if (related.wrongCount > 0) parts.add("错题标记")
            if (related.explanationCount > 0) parts.add("AI 解析")
            "\n\n该题目有 ${parts.joinToString("、")}，删除后将一并清除。"
        } else ""

        AlertDialog(
            onDismissRequest = { showDeleteDialog = null; deleteRelatedData = null },
            title = { Text("删除题目") },
            text = {
                Text("确定删除?\n\n${question.question.take(80)}${if (question.question.length > 80) "..." else ""}$relatedInfo")
            },
            confirmButton = {
                TextButton(onClick = {
                    bankManager.deleteQuestion(question.dbId)
                    refreshTrigger++
                    showDeleteDialog = null
                    deleteRelatedData = null
                }) {
                    Text("删除", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteDialog = null; deleteRelatedData = null }) { Text("取消") }
            }
        )
    }
}

@Composable
private fun QuestionListItem(
    question: Question,
    isFavorite: Boolean,
    onToggleFavorite: () -> Unit,
    onOpenPrompt: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(start = 12.dp, top = 8.dp, bottom = 4.dp, end = 4.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            question.yearLabel,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.secondary,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            question.typeLabel,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.tertiary
                        )
                        if (question.displayTag.isNotBlank()) {
                            Text(
                                question.displayTag,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        if (question.number > 0) {
                            Text(
                                "#${question.number}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    Text(
                        question.question,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        style = MaterialTheme.typography.bodyMedium
                    )
                    Text(
                        "答案: ${question.answer.ifBlank { "暂无" }}",
                        style = MaterialTheme.typography.bodySmall,
                        color = if (question.hasStandardAnswer) Color(0xFF4CAF50) else MaterialTheme.colorScheme.onSurfaceVariant,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                IconButton(onClick = onToggleFavorite) {
                    Icon(
                        Icons.Default.Star,
                        "收藏",
                        tint = if (isFavorite) Color(0xFFFFB300) else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.45f)
                    )
                }
                IconButton(onClick = onOpenPrompt) {
                    Icon(Icons.Default.Share, "AI Prompt", modifier = Modifier.size(20.dp), tint = MaterialTheme.colorScheme.primary)
                }
                IconButton(onClick = onEdit) {
                    Icon(Icons.Default.Edit, "编辑", modifier = Modifier.size(20.dp), tint = MaterialTheme.colorScheme.primary)
                }
                IconButton(onClick = onDelete) {
                    Icon(Icons.Default.Delete, "删除", modifier = Modifier.size(20.dp), tint = MaterialTheme.colorScheme.error)
                }
            }
        }
    }
}
