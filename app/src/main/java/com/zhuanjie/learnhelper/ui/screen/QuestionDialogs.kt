package com.zhuanjie.learnhelper.ui.screen

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.zhuanjie.learnhelper.data.ExportFormat
import com.zhuanjie.learnhelper.data.ExportHelper
import com.zhuanjie.learnhelper.data.PreferenceManager
import com.zhuanjie.learnhelper.data.PromptHelper
import com.zhuanjie.learnhelper.data.Question

/**
 * Shared year + question-type filter bar used across Quiz, WrongBook/Favorites, and BankDetail screens.
 */
@Composable
fun YearTypeFilterBar(
    allQuestions: List<Question>,
    selectedYear: String,
    selectedType: String,
    onYearSelected: (String) -> Unit,
    onTypeSelected: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val years = remember(allQuestions) {
        val raw = allQuestions.map { it.yearLabel }.distinct()
        val ordered = raw.sortedWith(compareByDescending<String> { it.toIntOrNull() ?: -1 }.thenBy { it })
        listOf("全部") + ordered
    }
    val typeEntries = remember {
        listOf(
            "全部" to "全部题型",
            "single" to "单选",
            "multi" to "多选",
            "judge" to "判断",
            "fill" to "填空",
            "essay" to "简答/计算"
        )
    }

    Column(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("年份:", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            years.forEach { yr ->
                FilterChip(
                    selected = selectedYear == yr,
                    onClick = { onYearSelected(yr) },
                    label = { Text(yr, style = MaterialTheme.typography.labelSmall) }
                )
            }
        }
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("题型:", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            typeEntries.forEach { (code, label) ->
                FilterChip(
                    selected = selectedType == code,
                    onClick = { onTypeSelected(code) },
                    label = { Text(label, style = MaterialTheme.typography.labelSmall) }
                )
            }
        }
    }
}

fun filterQuestionsByYearAndType(
    questions: List<Question>,
    year: String,
    type: String
): List<Question> {
    return questions.filter { q ->
        (year == "全部" || q.yearLabel == year) &&
            (type == "全部" || q.typeCode == type)
    }
}

/**
 * Dialog to assemble, customize, copy, or share an AI-ready prompt for the given question.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AiPromptDialog(
    question: Question,
    prefManager: PreferenceManager,
    userAnswer: String = "",
    customNote: String = "",
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    var selectedTemplateId by remember { mutableStateOf(prefManager.selectedPromptTemplateId) }
    var customInstruction by remember { mutableStateOf(prefManager.customAiPromptTemplate) }

    val currentInstruction = remember(selectedTemplateId, customInstruction) {
        if (selectedTemplateId == "custom") {
            customInstruction
        } else {
            PromptHelper.builtInTemplates.find { it.id == selectedTemplateId }?.instruction
                ?: PromptHelper.builtInTemplates.first().instruction
        }
    }

    var promptText by remember {
        mutableStateOf(PromptHelper.buildPrompt(question, currentInstruction, userAnswer, customNote))
    }

    LaunchedEffect(question.dbId, selectedTemplateId, customInstruction, userAnswer, customNote) {
        promptText = PromptHelper.buildPrompt(question, currentInstruction, userAnswer, customNote)
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("发送给 AI 的解答 Prompt") },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    "选择提问模板，支持编辑后复制或直接分享给 DeepSeek / 豆包 / Kimi / ChatGPT：",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    PromptHelper.builtInTemplates.forEach { tpl ->
                        FilterChip(
                            selected = selectedTemplateId == tpl.id,
                            onClick = {
                                selectedTemplateId = tpl.id
                                prefManager.selectedPromptTemplateId = tpl.id
                            },
                            label = { Text(tpl.name, style = MaterialTheme.typography.labelSmall) }
                        )
                    }
                    FilterChip(
                        selected = selectedTemplateId == "custom",
                        onClick = {
                            selectedTemplateId = "custom"
                            prefManager.selectedPromptTemplateId = "custom"
                        },
                        label = { Text("自定义模板", style = MaterialTheme.typography.labelSmall) }
                    )
                }

                if (selectedTemplateId == "custom") {
                    OutlinedTextField(
                        value = customInstruction,
                        onValueChange = {
                            customInstruction = it
                            prefManager.customAiPromptTemplate = it
                        },
                        label = { Text("自定义提问指令（自动保存）") },
                        minLines = 2,
                        maxLines = 4,
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                HorizontalDivider()

                OutlinedTextField(
                    value = promptText,
                    onValueChange = { promptText = it },
                    label = { Text("Prompt 预览与微调") },
                    minLines = 6,
                    maxLines = 12,
                    textStyle = MaterialTheme.typography.bodySmall,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(
                    onClick = {
                        copyTextToClipboard(context, "AI Prompt", promptText)
                        Toast.makeText(context, "Prompt 已复制，去 AI 应用粘贴吧", Toast.LENGTH_SHORT).show()
                        onDismiss()
                    }
                ) {
                    Text("一键复制")
                }
                Button(
                    onClick = {
                        sharePlainText(context, promptText, "发送到 AI 助手")
                        onDismiss()
                    }
                ) {
                    Icon(Icons.Default.Share, contentDescription = null, modifier = Modifier.padding(end = 4.dp))
                    Text("分享给 AI")
                }
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("关闭") }
        }
    )
}

/**
 * Dialog to export a list of questions as Markdown, TXT, or JSON (save to file or share).
 */
@Composable
fun ExportQuestionsDialog(
    title: String,
    defaultFileBaseName: String,
    questions: List<Question>,
    customExplanations: Map<Long, String> = emptyMap(),
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    var selectedFormat by remember { mutableStateOf(ExportFormat.MARKDOWN) }

    val createDocumentLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("*/*")
    ) { uri ->
        if (uri != null) {
            try {
                val content = ExportHelper.formatQuestions(title, questions, selectedFormat, customExplanations)
                context.contentResolver.openOutputStream(uri)?.bufferedWriter()?.use {
                    it.write(content)
                }
                Toast.makeText(context, "已导出 ${questions.size} 道题目", Toast.LENGTH_SHORT).show()
                onDismiss()
            } catch (e: Exception) {
                Toast.makeText(context, "导出失败: ${e.message}", Toast.LENGTH_LONG).show()
            }
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("导出题目 (${questions.size} 题)") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    "导出范围：$title",
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.Bold
                )
                Text("选择导出格式：", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                ExportFormat.entries.forEach { fmt ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        RadioButton(
                            selected = selectedFormat == fmt,
                            onClick = { selectedFormat = fmt }
                        )
                        Spacer(Modifier.width(4.dp))
                        Text(fmt.label, style = MaterialTheme.typography.bodyMedium)
                    }
                }
            }
        },
        confirmButton = {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(
                    enabled = questions.isNotEmpty(),
                    onClick = {
                        val content = ExportHelper.formatQuestions(title, questions, selectedFormat, customExplanations)
                        sharePlainText(context, content, "分享导出内容")
                        onDismiss()
                    }
                ) {
                    Text("系统分享")
                }
                Button(
                    enabled = questions.isNotEmpty(),
                    onClick = {
                        createDocumentLauncher.launch("${defaultFileBaseName}.${selectedFormat.extension}")
                    }
                ) {
                    Text("保存文件")
                }
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("取消") }
        }
    )
}

/**
 * Dialog to pick or edit a favorite label/group for a question.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun FavoriteTagDialog(
    currentLabel: String,
    isAlreadyFavorite: Boolean,
    onSave: (String) -> Unit,
    onRemove: () -> Unit,
    onDismiss: () -> Unit
) {
    var label by remember { mutableStateOf(currentLabel.ifBlank { "默认收藏" }) }
    val presetLabels = listOf("默认收藏", "考前必背", "易混概念", "计算大题", "重点真题")

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (isAlreadyFavorite) "编辑收藏分组" else "收藏题目") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    presetLabels.forEach { preset ->
                        FilterChip(
                            selected = label == preset,
                            onClick = { label = preset },
                            label = { Text(preset, style = MaterialTheme.typography.labelSmall) }
                        )
                    }
                }
                OutlinedTextField(
                    value = label,
                    onValueChange = { label = it },
                    label = { Text("自定义分组标签") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (isAlreadyFavorite) {
                    TextButton(onClick = onRemove) {
                        Text("取消收藏", color = MaterialTheme.colorScheme.error)
                    }
                }
                Button(onClick = { onSave(label.trim().ifBlank { "默认收藏" }) }) {
                    Text("保存")
                }
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("关闭") }
        }
    )
}

fun copyTextToClipboard(context: Context, label: String, text: String) {
    val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
    clipboard.setPrimaryClip(ClipData.newPlainText(label, text))
}

fun sharePlainText(context: Context, text: String, chooserTitle: String) {
    val sendIntent = Intent(Intent.ACTION_SEND).apply {
        type = "text/plain"
        putExtra(Intent.EXTRA_TEXT, text)
    }
    val shareIntent = Intent.createChooser(sendIntent, chooserTitle)
    context.startActivity(shareIntent)
}
