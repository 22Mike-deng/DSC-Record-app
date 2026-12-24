package com.lirecord.note.ui.settings

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.RadioButtonUnchecked
import androidx.compose.material.icons.filled.RestartAlt
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.lirecord.note.LiRecordApplication
import com.lirecord.note.domain.model.AppearanceMode
import com.lirecord.note.domain.model.AppearanceSettings
import com.lirecord.note.domain.model.BackgroundKind
import com.lirecord.note.ui.components.LiTopBar
import com.lirecord.note.ui.components.LocalMessenger
import com.lirecord.note.ui.components.PrimaryButton
import com.lirecord.note.ui.components.SecondaryButton
import com.lirecord.note.ui.theme.AppearanceColors
import com.lirecord.note.ui.theme.DarkLiColors
import com.lirecord.note.ui.theme.EyeCareLiColors
import com.lirecord.note.ui.theme.LightLiColors
import com.lirecord.note.ui.theme.LocalLiColors
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

/**
 * 外观设置页：主题模式（跟随系统 / 白天 / 夜间 / 护眼）、RGB 自定义主题色、自定义图片/视频背景。
 *
 * 改动即时生效并持久化到 [com.lirecord.note.data.local.datastore.AppearanceStore]；
 * 根布局（MainActivity）统一监听并重建配色，所以所有页面同步变化，无需重启。
 */
@Composable
fun AppearanceScreen(onBack: () -> Unit) {
    val colors = LocalLiColors.current
    val context = LocalContext.current
    val messenger = LocalMessenger.current
    val scope = rememberCoroutineScope()
    val store = remember(context) {
        (context.applicationContext as LiRecordApplication).container.appearanceStore
    }
    val settings by store.observe().collectAsStateWithLifecycle(initialValue = AppearanceSettings())

    // RGB 滑块：拖动时本地实时预览，松手才落盘，避免拖动过程频繁写 DataStore
    var red by remember { mutableStateOf(AppearanceColors.redOf(settings.customColor ?: AppearanceColors.DEFAULT_RGB)) }
    var green by remember { mutableStateOf(AppearanceColors.greenOf(settings.customColor ?: AppearanceColors.DEFAULT_RGB)) }
    var blue by remember { mutableStateOf(AppearanceColors.blueOf(settings.customColor ?: AppearanceColors.DEFAULT_RGB)) }
    LaunchedEffect(settings.customColor) {
        val c = settings.customColor
        if (c != null) {
            red = AppearanceColors.redOf(c)
            green = AppearanceColors.greenOf(c)
            blue = AppearanceColors.blueOf(c)
        }
    }
    val previewArgb = AppearanceColors.rgbToArgb(red, green, blue)

    // 背景透明度/模糊度：同样拖动时本地实时预览，松手落盘
    var opacity by remember { mutableStateOf(settings.backgroundOpacity) }
    var blur by remember { mutableStateOf(settings.backgroundBlur) }
    LaunchedEffect(settings.backgroundOpacity) { opacity = settings.backgroundOpacity }
    LaunchedEffect(settings.backgroundBlur) { blur = settings.backgroundBlur }

    val imagePicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            persistReadPermission(context, uri)
            scope.launch { store.setBackground(uri.toString(), BackgroundKind.IMAGE) }
            messenger.show("已设置图片背景")
        }
    }
    val videoPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            persistReadPermission(context, uri)
            scope.launch { store.setBackground(uri.toString(), BackgroundKind.VIDEO) }
            messenger.show("已设置视频背景（静音循环播放）")
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding(),
    ) {
        LiTopBar(
            title = "外观",
            subtitle = "主题模式、主题色与自定义背景，改动立即生效",
            onBack = onBack,
        )
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp),
        ) {
            // ---- 主题模式 ----
            SectionLabel("主题模式")
            AppearanceMode.entries.forEach { mode ->
                val selected = settings.mode == mode
                ModeCard(
                    mode = mode,
                    selected = selected,
                    onClick = { scope.launch { store.setMode(mode) } },
                )
                Spacer(Modifier.height(8.dp))
            }

            Spacer(Modifier.height(16.dp))
            // ---- RGB 主题色 ----
            SectionLabel("主题色（RGB 自定义）")
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(colors.surface)
                    .border(1.dp, colors.line, RoundedCornerShape(16.dp))
                    .padding(14.dp),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(44.dp)
                            .clip(CircleShape)
                            .background(Color(previewArgb))
                            .border(1.dp, colors.line, CircleShape),
                    )
                    Spacer(Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (settings.customColor != null) {
                                "自定义 ${AppearanceColors.argbToHex(previewArgb)}"
                            } else {
                                "默认主题色"
                            },
                            style = MaterialTheme.typography.titleMedium,
                            color = colors.textPrimary,
                        )
                        Spacer(Modifier.height(2.dp))
                        Text(
                            text = "作为按钮与强调色，并给背景、卡片轻微上色；护眼模式保留纸面底色",
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.textSecondary,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
                Spacer(Modifier.height(10.dp))
                RgbSlider(
                    label = "R",
                    value = red,
                    tint = Color(0xFFE05A5A),
                    onValueChange = { red = it },
                    onFinished = { scope.launch { store.setCustomColor(previewArgb) } },
                )
                RgbSlider(
                    label = "G",
                    value = green,
                    tint = Color(0xFF4FAE6A),
                    onValueChange = { green = it },
                    onFinished = { scope.launch { store.setCustomColor(previewArgb) } },
                )
                RgbSlider(
                    label = "B",
                    value = blue,
                    tint = Color(0xFF4F7DF3),
                    onValueChange = { blue = it },
                    onFinished = { scope.launch { store.setCustomColor(previewArgb) } },
                )
                if (settings.customColor != null) {
                    Spacer(Modifier.height(8.dp))
                    SecondaryButton(
                        text = "恢复默认主题色",
                        icon = Icons.Filled.RestartAlt,
                        onClick = {
                            red = AppearanceColors.redOf(AppearanceColors.DEFAULT_RGB)
                            green = AppearanceColors.greenOf(AppearanceColors.DEFAULT_RGB)
                            blue = AppearanceColors.blueOf(AppearanceColors.DEFAULT_RGB)
                            scope.launch { store.clearCustomColor() }
                            messenger.show("已恢复默认主题色")
                        },
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }

            Spacer(Modifier.height(16.dp))
            // ---- 自定义背景 ----
            SectionLabel("自定义背景（图片或视频）")
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(colors.surface)
                    .border(1.dp, colors.line, RoundedCornerShape(16.dp))
                    .padding(14.dp),
            ) {
                val bgUri = settings.backgroundUri?.let(Uri::parse)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(width = 92.dp, height = 64.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(colors.soft),
                        contentAlignment = Alignment.Center,
                    ) {
                        when {
                            bgUri == null -> Icon(
                                imageVector = Icons.Filled.Image,
                                contentDescription = null,
                                tint = colors.textFaint,
                                modifier = Modifier.size(24.dp),
                            )
                            settings.backgroundKind == BackgroundKind.VIDEO -> Icon(
                                imageVector = Icons.Filled.Movie,
                                contentDescription = "视频背景",
                                tint = colors.primary,
                                modifier = Modifier.size(26.dp),
                            )
                            else -> AsyncImage(
                                model = bgUri,
                                contentDescription = "图片背景预览",
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize(),
                            )
                        }
                    }
                    Spacer(Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = when {
                                bgUri == null -> "未设置自定义背景"
                                settings.backgroundKind == BackgroundKind.VIDEO -> "当前：视频背景"
                                else -> "当前：图片背景"
                            },
                            style = MaterialTheme.typography.titleMedium,
                            color = colors.textPrimary,
                        )
                        Spacer(Modifier.height(2.dp))
                        Text(
                            text = "所有页面透出背景，上面自动叠一层半透明遮罩，卡片与导航栏半透明",
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.textSecondary,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
                Spacer(Modifier.height(12.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    SecondaryButton(
                        text = "选择图片",
                        icon = Icons.Filled.Image,
                        onClick = { imagePicker.launch(arrayOf("image/*")) },
                        modifier = Modifier.weight(1f),
                    )
                    SecondaryButton(
                        text = "选择视频",
                        icon = Icons.Filled.Movie,
                        onClick = { videoPicker.launch(arrayOf("video/*")) },
                        modifier = Modifier.weight(1f),
                    )
                }
                if (settings.hasCustomBackground) {
                    Spacer(Modifier.height(12.dp))
                    BackgroundParamSlider(
                        title = "背景透明度",
                        hint = "越低越透明，0% 只剩主题底色；当前 ${opacity}%",
                        value = opacity,
                        valueRange = AppearanceSettings.OPACITY_MIN.toFloat()..AppearanceSettings.OPACITY_MAX.toFloat(),
                        onValueChange = { opacity = it.roundToInt() },
                        onFinished = { scope.launch { store.setBackgroundOpacity(opacity) } },
                    )
                    Spacer(Modifier.height(4.dp))
                    BackgroundParamSlider(
                        title = "背景模糊度",
                        hint = "数值越大越朦胧（视频模糊需 Android 12 及以上）；当前 ${blur}dp",
                        value = blur,
                        valueRange = AppearanceSettings.BLUR_MIN.toFloat()..AppearanceSettings.BLUR_MAX.toFloat(),
                        onValueChange = { blur = it.roundToInt() },
                        onFinished = { scope.launch { store.setBackgroundBlur(blur) } },
                    )
                    Spacer(Modifier.height(8.dp))
                    SecondaryButton(
                        text = "移除自定义背景",
                        icon = Icons.Filled.RestartAlt,
                        onClick = {
                            scope.launch { store.clearBackground() }
                            messenger.show("已移除自定义背景")
                        },
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }

            Spacer(Modifier.height(18.dp))
            Text(
                text = "提示：视频背景为静音循环播放，退到后台会自动暂停；所选媒体仅保存在本机，不会上传。",
                style = MaterialTheme.typography.bodySmall,
                color = colors.textFaint,
            )
            Spacer(Modifier.height(28.dp))
        }
    }
}

@Composable
private fun SectionLabel(text: String) {
    val colors = LocalLiColors.current
    Text(
        text = text,
        style = MaterialTheme.typography.labelLarge,
        color = colors.textSecondary,
        modifier = Modifier.padding(top = 8.dp, bottom = 8.dp),
    )
}

/** 模式卡片：左侧勾选圆点 + 名称与说明 + 右侧三色小圆点预览该模式的底色/主色。 */
@Composable
private fun ModeCard(
    mode: AppearanceMode,
    selected: Boolean,
    onClick: () -> Unit,
) {
    val colors = LocalLiColors.current
    val shape = RoundedCornerShape(16.dp)
    val palette = when (mode) {
        AppearanceMode.SYSTEM -> colors
        AppearanceMode.LIGHT -> LightLiColors
        AppearanceMode.DARK -> DarkLiColors
        AppearanceMode.EYE_CARE -> EyeCareLiColors
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(colors.surface)
            .border(if (selected) 1.5.dp else 1.dp, if (selected) colors.primary else colors.line, shape)
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            imageVector = if (selected) Icons.Filled.CheckCircle else Icons.Filled.RadioButtonUnchecked,
            contentDescription = if (selected) "已选中" else null,
            tint = if (selected) colors.primary else colors.textFaint,
            modifier = Modifier.size(22.dp),
        )
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = mode.label,
                style = MaterialTheme.typography.titleMedium,
                color = colors.textPrimary,
                fontWeight = FontWeight.Medium,
            )
            Spacer(Modifier.height(2.dp))
            Text(
                text = mode.description,
                style = MaterialTheme.typography.bodySmall,
                color = colors.textSecondary,
            )
        }
        Spacer(Modifier.width(10.dp))
        // 配色预览：底色 / 卡片色 / 主色
        Row(horizontalArrangement = Arrangement.spacedBy(-4.dp)) {
            listOf(palette.background, palette.surface, palette.primary).forEach { swatch ->
                Box(
                    modifier = Modifier
                        .size(18.dp)
                        .clip(CircleShape)
                        .background(swatch)
                        .border(1.dp, colors.line, CircleShape),
                )
            }
        }
    }
}

@Composable
private fun RgbSlider(
    label: String,
    value: Int,
    tint: Color,
    onValueChange: (Int) -> Unit,
    onFinished: () -> Unit,
) {
    val colors = LocalLiColors.current
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge,
            color = tint,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.width(20.dp),
        )
        Slider(
            value = value.toFloat(),
            onValueChange = { onValueChange(it.roundToInt().coerceIn(0, 255)) },
            onValueChangeFinished = onFinished,
            valueRange = 0f..255f,
            colors = SliderDefaults.colors(
                thumbColor = tint,
                activeTrackColor = tint.copy(alpha = 0.65f),
                inactiveTrackColor = colors.soft,
            ),
            modifier = Modifier.weight(1f),
        )
        Spacer(Modifier.width(8.dp))
        Text(
            text = value.toString().padStart(3, ' '),
            style = MaterialTheme.typography.bodySmall,
            color = colors.textSecondary,
            modifier = Modifier.width(30.dp),
        )
    }
}

@Composable
private fun BackgroundParamSlider(
    title: String,
    hint: String,
    value: Int,
    valueRange: ClosedFloatingPointRange<Float>,
    onValueChange: (Float) -> Unit,
    onFinished: () -> Unit,
) {
    val colors = LocalLiColors.current
    Column(modifier = Modifier.fillMaxWidth()) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleSmall,
            color = colors.textPrimary,
        )
        Spacer(Modifier.height(2.dp))
        Text(
            text = hint,
            style = MaterialTheme.typography.bodySmall,
            color = colors.textSecondary,
        )
        Slider(
            value = value.toFloat(),
            onValueChange = onValueChange,
            onValueChangeFinished = onFinished,
            valueRange = valueRange,
            colors = SliderDefaults.colors(
                thumbColor = colors.primary,
                activeTrackColor = colors.primary,
                inactiveTrackColor = colors.soft,
            ),
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

/** OpenDocument 拿到的 URI 默认仅本次会话有效，申请持久读权限后重启仍可使用。 */
private fun persistReadPermission(context: Context, uri: Uri) {
    runCatching {
        context.contentResolver.takePersistableUriPermission(
            uri,
            Intent.FLAG_GRANT_READ_URI_PERMISSION,
        )
    }
}
