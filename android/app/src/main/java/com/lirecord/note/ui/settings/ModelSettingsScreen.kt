package com.lirecord.note.ui.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.lirecord.note.ui.components.InlineNote
import com.lirecord.note.ui.components.LiTextField
import com.lirecord.note.ui.components.LiTopBar
import com.lirecord.note.ui.components.PrimaryButton
import com.lirecord.note.ui.theme.LocalLiColors

/**
 * 标题优化模型的配置页。
 *
 * 兼容 OpenAI 的 `/chat/completions` 协议，因此只暴露 Base URL、模型名与 API Key 三项。
 */
@Composable
fun ModelSettingsScreen(
    onBack: () -> Unit,
    viewModel: ModelSettingsViewModel = viewModel(factory = ModelSettingsViewModel.Factory),
) {
    val colors = LocalLiColors.current
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val savedCount by viewModel.saved.collectAsStateWithLifecycle()

    LaunchedEffect(savedCount) {
        if (savedCount > 0) onBack()
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 20.dp),
    ) {
        LiTopBar(
            title = "模型设置",
            subtitle = "用于「优化标题」，不联网时不发起任何请求",
            onBack = onBack,
        )

        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            LiTextField(
                value = state.baseUrl,
                onValueChange = viewModel::onBaseUrlChange,
                placeholder = "https://api.deepseek.com/v1",
                label = "Base URL",
                helper = "填到 /v1 为止，兼容 OpenAI 格式的服务都能用",
            )

            LiTextField(
                value = state.modelName,
                onValueChange = viewModel::onModelNameChange,
                placeholder = "deepseek-chat",
                label = "模型名称",
                helper = "例如 deepseek-chat、qwen-plus、moonshot-v1-8k",
            )

            LiTextField(
                value = state.apiKey,
                onValueChange = viewModel::onApiKeyChange,
                placeholder = "sk-...",
                label = "API Key",
                helper = "只保存在本机，不写入备份文件，也不会上传",
                visualTransformation = PasswordVisualTransformation(),
                singleLine = true,
            )

            InlineNote(
                icon = Icons.Filled.AutoAwesome,
                text = "模型只做一件事：读取你填写的提示词，总结成一条标题。作品内容不会被上传，" +
                    "只有提示词文本会发送到你配置的服务商。",
            )

            PrimaryButton(
                text = "保存设置",
                onClick = viewModel::save,
                enabled = state.canSave,
                loading = state.saving,
                modifier = Modifier.fillMaxWidth(),
            )
            Spacer(Modifier.height(24.dp))
        }
    }
}
