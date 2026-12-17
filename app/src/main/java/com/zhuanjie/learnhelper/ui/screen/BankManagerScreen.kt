package com.zhuanjie.learnhelper.ui.screen

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.zhuanjie.learnhelper.data.BankManager
import com.zhuanjie.learnhelper.data.QuestionBank
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BankManagerScreen(
    bankManager: BankManager,
    onBack: () -> Unit,
    onBankChanged: (String) -> Unit,
    onOpenBankDetail: (QuestionBank) -> Unit = {}
) {
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }

    var refreshTrigger by remember { mutableIntStateOf(0) }
    val banks = remember(refreshTrigger) { bankManager.getBanks() }
    var activeBankId by remember { mutableStateOf(bankManager.activeBankId) }

    var showDeleteDialog by remember { mutableStateOf<QuestionBank?>(null) }
    var showResetBuiltinDialog by remember { mutableStateOf(false) }
    var exportingBank by remember { mutableStateOf<QuestionBank?>(null) }

    BackHandler { onBack() }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("内置题库管理与导出") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, "返回")
                    }
                }
            )
        },
        snackbarHost = { SnackbarHost(snackbarHostState) }
    ) { padding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(padding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            item(key = "header") {
                Text(
                    "内置题库（点击右侧箭头可按年份与题型浏览/筛选/导出）",
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.primary
                )
                Spacer(Modifier.height(4.dp))
            }

            items(banks, key = { it.id }) { bank ->
                val isActive = bank.id == activeBankId
                Card(
                    onClick = {
                        activeBankId = bank.id
                        bankManager.activeBankId = bank.id
                        onBankChanged(bank.id)
                    },
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(
                        containerColor = if (isActive) MaterialTheme.colorScheme.primaryContainer
                        else MaterialTheme.colorScheme.surfaceVariant
                    )
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        RadioButton(
                            selected = isActive,
                            onClick = {
                                activeBankId = bank.id
                                bankManager.activeBankId = bank.id
                                onBankChanged(bank.id)
                            }
                        )
                        Column(modifier = Modifier.weight(1f).padding(start = 8.dp)) {
                            Text(bank.name, fontWeight = FontWeight.Bold)
                            Row {
                                Text(
                                    "${bank.questionCount} 题",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                if (bank.isBuiltin) {
                                    Text(
                                        " | 开发者内置",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                        IconButton(onClick = { exportingBank = bank }) {
                            Icon(Icons.Default.Share, contentDescription = "导出题目", tint = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        IconButton(onClick = { onOpenBankDetail(bank) }) {
                            Icon(
                                Icons.AutoMirrored.Filled.ArrowForward,
                                contentDescription = "查看题目",
                                tint = MaterialTheme.colorScheme.primary
                            )
                        }
                        if (!bank.isBuiltin) {
                            IconButton(onClick = { showDeleteDialog = bank }) {
                                Icon(
                                    Icons.Default.Delete,
                                    contentDescription = "删除",
                                    tint = MaterialTheme.colorScheme.error
                                )
                            }
                        }
                    }
                }
            }

            item(key = "actions") {
                Spacer(Modifier.height(16.dp))
                OutlinedButton(
                    onClick = { showResetBuiltinDialog = true },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("恢复默认内置题库（还原已删/修改的题目）")
                }

                Spacer(Modifier.height(12.dp))
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
                ) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        Text("关于题库来源", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                        Spacer(Modifier.height(4.dp))
                        Text(
                            "本题库已内置课程章节题库、复习题及历年（2018 / 2020 / 2023 / 2025）操作系统期末真题。\n" +
                                "进入题库详情可按年份与题型筛选、搜索、编辑、删除或导出为 Markdown / TXT / JSON。",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }

    exportingBank?.let { bank ->
        val questions = remember(bank.id, refreshTrigger) { bankManager.loadQuestions(bank.id) }
        val customNotes = remember(questions) {
            bankManager.getCustomExplanationMap(questions.map { it.dbId })
        }
        ExportQuestionsDialog(
            title = bank.name,
            defaultFileBaseName = bank.name,
            questions = questions,
            customExplanations = customNotes,
            onDismiss = { exportingBank = null }
        )
    }

    if (showResetBuiltinDialog) {
        AlertDialog(
            onDismissRequest = { showResetBuiltinDialog = false },
            title = { Text("恢复默认内置题库") },
            text = { Text("此操作会重新加载打包内置的操作系统题库，并清除内置题库中的错题、收藏和对话记录。确定继续吗？") },
            confirmButton = {
                TextButton(onClick = {
                    bankManager.resetBuiltin()
                    refreshTrigger++
                    onBankChanged(BankManager.BUILTIN_ID)
                    showResetBuiltinDialog = false
                    scope.launch { snackbarHostState.showSnackbar("已恢复默认内置题库") }
                }) { Text("恢复", color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = {
                TextButton(onClick = { showResetBuiltinDialog = false }) { Text("取消") }
            }
        )
    }

    showDeleteDialog?.let { bank ->
        AlertDialog(
            onDismissRequest = { showDeleteDialog = null },
            title = { Text("删除题库") },
            text = { Text("确定删除\"${bank.name}\"? 此操作不可恢复。") },
            confirmButton = {
                TextButton(onClick = {
                    bankManager.deleteBank(bank.id)
                    if (activeBankId == bank.id) {
                        activeBankId = BankManager.BUILTIN_ID
                        onBankChanged(BankManager.BUILTIN_ID)
                    }
                    refreshTrigger++
                    showDeleteDialog = null
                    scope.launch { snackbarHostState.showSnackbar("已删除") }
                }) { Text("删除", color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteDialog = null }) { Text("取消") }
            }
        )
    }
}
