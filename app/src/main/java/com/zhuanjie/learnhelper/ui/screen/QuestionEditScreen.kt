package com.zhuanjie.learnhelper.ui.screen

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.zhuanjie.learnhelper.data.Question
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun QuestionEditScreen(
    question: Question?,  // null = new question
    onSave: (Question) -> Unit,
    onBack: () -> Unit
) {
    val isNew = question == null
    var year by remember { mutableStateOf(question?.year ?: "章节题库") }
    var tag by remember { mutableStateOf(question?.displayTag ?: "") }
    var number by remember { mutableStateOf(question?.number?.toString() ?: "") }
    var questionText by remember { mutableStateOf(question?.question ?: "") }
    var type by remember { mutableStateOf(question?.typeCode ?: "single") }
    var answer by remember { mutableStateOf(question?.answer ?: "") }
    var explanation by remember { mutableStateOf(question?.explanationText ?: "") }
    var options by remember {
        mutableStateOf(
            question?.options?.entries?.sortedBy { it.key }?.map { it.key to it.value }
                ?.takeIf { it.isNotEmpty() }
                ?: listOf("A" to "", "B" to "", "C" to "", "D" to "")
        )
    }

    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()

    BackHandler { onBack() }

    val typeChoices = listOf(
        "single" to "单选",
        "multi" to "多选",
        "judge" to "判断",
        "fill" to "填空",
        "essay" to "简答/计算"
    )

    fun validate(): String? {
        if (number.isNotBlank() && number.toIntOrNull() == null) return "题号必须为数字或留空"
        if (questionText.isBlank()) return "题目内容不能为空"
        if (type == "single" || type == "multi") {
            if (options.size < 2) return "至少需要 2 个选项"
            if (options.any { it.second.isBlank() }) return "选项内容不能为空"
            if (answer.isNotBlank()) {
                val validKeys = options.map { it.first }.toSet()
                val answerChars = answer.uppercase().map { it.toString() }
                if (answerChars.any { it !in validKeys }) return "答案包含无效选项: ${answerChars.filter { it !in validKeys }}"
                if (type == "single" && answerChars.size > 1) return "单选题只能有一个答案"
                if (type == "multi" && answerChars.size < 2) return "多选题至少选择 2 个答案"
            }
        } else if (type == "judge") {
            if (answer.isNotBlank() && answer.uppercase() !in setOf("A", "B")) {
                return "判断题答案应为 A(正确) 或 B(错误)，或留空"
            }
        }
        return null
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(if (isNew) "新建题目" else "编辑题目") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, "返回")
                    }
                }
            )
        },
        snackbarHost = { SnackbarHost(snackbarHostState) }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(16.dp)
        ) {
            Text("基本信息", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(8.dp))

            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = year, onValueChange = { year = it },
                    label = { Text("年份/分类") }, singleLine = true,
                    placeholder = { Text("如: 2025 / 章节题库") },
                    modifier = Modifier.weight(0.6f)
                )
                OutlinedTextField(
                    value = tag, onValueChange = { tag = it },
                    label = { Text("试卷/章节标签") }, singleLine = true,
                    placeholder = { Text("如: 2025年期末A卷") },
                    modifier = Modifier.weight(1f)
                )
                OutlinedTextField(
                    value = number, onValueChange = { number = it },
                    label = { Text("题号") }, singleLine = true,
                    modifier = Modifier.weight(0.35f)
                )
            }

            Spacer(Modifier.height(12.dp))

            Text("题型", style = MaterialTheme.typography.bodyMedium)
            Spacer(Modifier.height(4.dp))
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                typeChoices.forEach { (code, label) ->
                    FilterChip(
                        selected = type == code,
                        onClick = {
                            type = code
                            if (code == "judge") {
                                options = listOf("A" to "正确 (√)", "B" to "错误 (×)")
                            } else if ((code == "single" || code == "multi") && options.size < 2) {
                                options = listOf("A" to "", "B" to "", "C" to "", "D" to "")
                            }
                        },
                        label = { Text(label) }
                    )
                }
            }

            Spacer(Modifier.height(16.dp))
            HorizontalDivider()
            Spacer(Modifier.height(16.dp))

            Text("题目内容", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(8.dp))
            OutlinedTextField(
                value = questionText, onValueChange = { questionText = it },
                label = { Text("题目") },
                modifier = Modifier.fillMaxWidth(),
                minLines = 3, maxLines = 8
            )

            if (type == "single" || type == "multi") {
                Spacer(Modifier.height(16.dp))
                HorizontalDivider()
                Spacer(Modifier.height(16.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("选项", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                    if (options.size < 8) {
                        IconButton(onClick = {
                            val nextKey = ('A' + options.size).toString()
                            if (nextKey[0] <= 'H') {
                                options = options + (nextKey to "")
                            }
                        }) {
                            Icon(Icons.Default.Add, "添加选项")
                        }
                    }
                }

                options.forEachIndexed { index, (key, value) ->
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            "$key.",
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.width(28.dp)
                        )
                        OutlinedTextField(
                            value = value,
                            onValueChange = { newVal ->
                                options = options.toMutableList().also { it[index] = key to newVal }
                            },
                            modifier = Modifier.weight(1f),
                            singleLine = true,
                            placeholder = { Text("选项 $key 内容") }
                        )
                        if (options.size > 2) {
                            IconButton(onClick = {
                                options = options.toMutableList().also { it.removeAt(index) }
                                    .mapIndexed { i, (_, v) -> ('A' + i).toString() to v }
                            }) {
                                Icon(Icons.Default.Delete, "删除", tint = MaterialTheme.colorScheme.error)
                            }
                        }
                    }
                }
            }

            Spacer(Modifier.height(16.dp))

            if (type == "judge") {
                Text("答案（可留空）", style = MaterialTheme.typography.bodyMedium)
                Spacer(Modifier.height(4.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(selected = answer == "A", onClick = { answer = "A" }, label = { Text("A · 正确 (√)") })
                    FilterChip(selected = answer == "B", onClick = { answer = "B" }, label = { Text("B · 错误 (×)") })
                    FilterChip(selected = answer.isBlank(), onClick = { answer = "" }, label = { Text("暂留空") })
                }
            } else {
                OutlinedTextField(
                    value = answer,
                    onValueChange = {
                        answer = if (type == "single" || type == "multi") it.uppercase() else it
                    },
                    label = {
                        Text(
                            when (type) {
                                "multi" -> "答案 (如 BC，可留空)"
                                "single" -> "答案 (如 B，可留空)"
                                else -> "参考答案 (可留空)"
                            }
                        )
                    },
                    minLines = if (type == "essay") 3 else 1,
                    maxLines = if (type == "essay") 8 else 2,
                    modifier = Modifier.fillMaxWidth()
                )
            }

            Spacer(Modifier.height(16.dp))
            HorizontalDivider()
            Spacer(Modifier.height(16.dp))

            Text("解析", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(8.dp))
            OutlinedTextField(
                value = explanation, onValueChange = { explanation = it },
                label = { Text("解析 (可选)") },
                modifier = Modifier.fillMaxWidth(),
                minLines = 2, maxLines = 6
            )

            Spacer(Modifier.height(24.dp))

            Button(
                onClick = {
                    val error = validate()
                    if (error != null) {
                        scope.launch { snackbarHostState.showSnackbar(error) }
                        return@Button
                    }
                    val finalOptions = when (type) {
                        "judge" -> mapOf("A" to "正确 (√)", "B" to "错误 (×)")
                        "fill", "essay" -> emptyMap()
                        else -> options.associate { it.first to it.second.trim() }
                    }
                    val q = Question(
                        tag = tag.trim(),
                        year = year.trim().ifBlank { null },
                        number = number.trim().toIntOrNull() ?: 0,
                        question = questionText.trim(),
                        options = finalOptions,
                        answer = if (type == "single" || type == "multi" || type == "judge") answer.trim().uppercase() else answer.trim(),
                        explanation = explanation.trim().ifBlank { null },
                        type = type,
                        dbId = question?.dbId ?: 0L
                    )
                    onSave(q)
                },
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("保存")
            }

            Spacer(Modifier.height(32.dp))
        }
    }
}
