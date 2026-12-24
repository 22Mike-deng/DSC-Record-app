package com.lirecord.note.ui.settings

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.FileDownload
import androidx.compose.material.icons.filled.FileUpload
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.lirecord.note.ui.components.BrandMark
import com.lirecord.note.ui.components.ConfirmDialog
import com.lirecord.note.ui.components.InlineNote
import com.lirecord.note.ui.components.LiTopBar
import com.lirecord.note.ui.components.LocalMessenger
import com.lirecord.note.domain.model.AppChangelog
import com.lirecord.note.ui.theme.LocalLiColors
import com.lirecord.note.ui.theme.liCardBorder
import com.lirecord.note.ui.theme.liCardShape

/** 版本号直接读应用清单，避免与 build.gradle 里的 versionName 脱节。 */
@Suppress("DEPRECATION")
private fun appVersionName(context: android.content.Context): String = runCatching {
    context.packageManager.getPackageInfo(context.packageName, 0).versionName
}.getOrNull().orEmpty()

@Composable
fun SettingsScreen(
    onBack: () -> Unit,
    onOpenModelSettings: () -> Unit,
    onOpenAppearance: () -> Unit,
    viewModel: SettingsViewModel = viewModel(factory = SettingsViewModel.Factory),
) {
    val colors = LocalLiColors.current
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val messenger = LocalMessenger.current
    val context = LocalContext.current
    val versionName = remember(context) { appVersionName(context) }
    var showChangelog by remember { mutableStateOf(false) }

    val exportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json"),
    ) { uri ->
        if (uri != null) viewModel.export(uri)
    }

    val importLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
    ) { uri ->
        if (uri != null) viewModel.onImportPicked(uri)
    }

    LaunchedEffect(viewModel) {
        viewModel.messages.collect { messenger.show(it) }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding(),
    ) {
        LiTopBar(title = "设置", subtitle = "本地优先，简单安心", onBack = onBack)

        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                BrandMark(size = 54.dp)
                Spacer(Modifier.width(12.dp))
                Column {
                    Text(
                        text = "DSC-Record",
                        style = MaterialTheme.typography.titleLarge,
                        color = colors.textPrimary,
                    )
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = "版本 $versionName · Android",
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.textFaint,
                    )
                }
            }

            Spacer(Modifier.height(10.dp))
            val privacyShape = liCardShape()
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(privacyShape)
                    .background(colors.surface)
                    .liCardBorder(privacyShape)
                    .padding(14.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(colors.successSoft),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Filled.Lock,
                        contentDescription = null,
                        tint = colors.success,
                        modifier = Modifier.size(21.dp),
                    )
                }
                Spacer(Modifier.width(12.dp))
                Column {
                    Text(
                        text = "你的创作，只属于你",
                        style = MaterialTheme.typography.titleMedium,
                        color = colors.textPrimary,
                    )
                    Spacer(Modifier.height(3.dp))
                    Text(
                        text = "记录保存在此设备，不上传服务器，不需要注册账号。",
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.textSecondary,
                    )
                }
            }

            Spacer(Modifier.height(20.dp))
            GroupTitle("数据与备份")
            SettingsRow(
                icon = Icons.Filled.FileDownload,
                title = "导出备份",
                subtitle = "保存全部记录、分类、专辑、Skills 与提示词为 JSON 文件",
                onClick = {
                    exportLauncher.launch("DSC-Record_备份.lirecord.json")
                },
                busy = state.exporting,
            )
            Spacer(Modifier.height(8.dp))
            SettingsRow(
                icon = Icons.Filled.FileUpload,
                title = "导入备份",
                subtitle = "从本地 JSON 文件恢复，不覆盖现有记录",
                onClick = { importLauncher.launch(arrayOf("*/*")) },
                busy = state.importing,
            )

            Spacer(Modifier.height(20.dp))
            GroupTitle("外观")
            SettingsRow(
                icon = Icons.Filled.Palette,
                title = "主题与背景",
                subtitle = "白天 / 夜间 / 护眼模式、节日内置样式、RGB 主题色、自定义图片或视频背景",
                onClick = onOpenAppearance,
            )

            Spacer(Modifier.height(20.dp))
            GroupTitle("模型")
            SettingsRow(
                icon = Icons.Filled.AutoAwesome,
                title = "标题优化模型",
                subtitle = "配置 API Key，用提示词自动生成标题",
                onClick = onOpenModelSettings,
            )

            Spacer(Modifier.height(20.dp))
            GroupTitle("关于")
            SettingsRow(
                icon = Icons.Filled.Lock,
                title = "隐私说明",
                subtitle = "仅访问你主动填写的作品链接",
                onClick = { messenger.show("不收集账号、通讯录、位置与相册数据") },
            )
            Spacer(Modifier.height(8.dp))
            SettingsRow(
                icon = Icons.Filled.History,
                title = "更新记录",
                subtitle = "按版本查看历史变更",
                onClick = { showChangelog = true },
            )
            Spacer(Modifier.height(8.dp))
            SettingsRow(
                icon = Icons.Filled.Info,
                title = "关于 DSC-Record",
                subtitle = "轻量级 AIGC 创作记录工具",
                onClick = { messenger.show("DSC-Record · 让灵感有迹可循") },
            )

            Spacer(Modifier.height(18.dp))
            InlineNote(
                icon = Icons.Filled.Info,
                text = "备份文件不包含图片或视频源文件，只包含链接、文字、Skills 与提示词。",
            )

            Spacer(Modifier.height(26.dp))
            Text(
                text = "DSC-Record\n记录灵感，留住创作。",
                style = MaterialTheme.typography.bodySmall,
                color = colors.textFaint,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth(),
            )
            Spacer(Modifier.height(30.dp))
        }
    }

    state.pendingImportUri?.let { _ ->
        ConfirmDialog(
            title = "导入这个备份文件？",
            message = "导入前会校验文件结构、版本和外键引用。导入不会覆盖或删除现有记录。",
            confirmLabel = "导入备份",
            onConfirm = viewModel::confirmImport,
            onDismiss = viewModel::cancelImport,
        )
    }

    if (showChangelog) {
        ChangelogDialog(
            entries = AppChangelog.entries,
            currentVersion = versionName,
            onDismiss = { showChangelog = false },
        )
    }
}

@Composable
private fun GroupTitle(text: String) {
    val colors = LocalLiColors.current
    Text(
        text = text,
        style = MaterialTheme.typography.labelSmall,
        color = colors.textFaint,
        modifier = Modifier.padding(start = 4.dp, bottom = 8.dp),
    )
}

@Composable
private fun SettingsRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    onClick: () -> Unit,
    busy: Boolean = false,
) {
    val colors = LocalLiColors.current
    val shape = liCardShape()
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(colors.surface)
            .liCardBorder(shape)
            .clickable(enabled = !busy, onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 13.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(11.dp),
    ) {
        Box(
            modifier = Modifier
                .size(36.dp)
                .clip(RoundedCornerShape(11.dp))
                .background(colors.primarySoft),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = colors.primary,
                modifier = Modifier.size(18.dp),
            )
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                color = colors.textPrimary,
            )
            Spacer(Modifier.height(2.dp))
            Text(
                text = if (busy) "处理中…" else subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = colors.textFaint,
            )
        }
        if (busy) {
            androidx.compose.material3.CircularProgressIndicator(
                modifier = Modifier.size(16.dp),
                strokeWidth = 2.dp,
                color = colors.primary,
            )
        } else {
            Box(
                modifier = Modifier
                    .size(6.dp)
                    .clip(CircleShape)
                    .background(colors.line),
            )
            Icon(
                imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                contentDescription = null,
                tint = colors.textFaint,
                modifier = Modifier.size(17.dp),
            )
        }
    }
}
