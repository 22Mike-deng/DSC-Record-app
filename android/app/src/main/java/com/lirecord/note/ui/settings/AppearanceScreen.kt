package com.lirecord.note.ui.settings

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.Movie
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
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.lirecord.note.LiRecordApplication
import com.lirecord.note.domain.model.AppearanceMode
import com.lirecord.note.domain.model.AppearanceSettings
import com.lirecord.note.domain.model.AppearanceStyle
import com.lirecord.note.domain.model.BackgroundKind
import com.lirecord.note.domain.model.SystemBackgrounds
import com.lirecord.note.ui.components.LiTopBar
import com.lirecord.note.ui.components.LocalMessenger
import com.lirecord.note.ui.components.PrimaryButton
import com.lirecord.note.ui.components.SecondaryButton
import com.lirecord.note.ui.theme.AppearanceColors
import com.lirecord.note.ui.theme.DarkLiColors
import com.lirecord.note.ui.theme.EyeCareLiColors
import com.lirecord.note.ui.theme.LiColors
import com.lirecord.note.ui.theme.LiStyle
import com.lirecord.note.ui.theme.LiStyles
import com.lirecord.note.ui.theme.LightLiColors
import com.lirecord.note.ui.theme.LocalLiColors
import com.lirecord.note.ui.theme.liCardBorder
import com.lirecord.note.ui.theme.liCardShape
import com.lirecord.note.ui.theme.systemBackgroundDrawable
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

/**
 * 外观设置页：主题模式（跟随系统 / 白天 / 夜间 / 护眼）、内置节日样式、RGB 自定义主题色、
 * 自定义图片/视频背景。
 *
 * 页面按 4 个可收起/展开的模块卡片组织，默认只展开「主题模式」，
 * 其余模块收起时也能从头部摘要看到当前生效的值。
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
    val systemDark = isSystemInDarkTheme()

    // 模块展开状态：默认只展开「主题模式」，其余收起；旋转不丢，重新进入页面回到默认
    var modeExpanded by rememberSaveable { mutableStateOf(true) }
    var styleExpanded by rememberSaveable { mutableStateOf(false) }
    var colorExpanded by rememberSaveable { mutableStateOf(false) }
    var backgroundExpanded by rememberSaveable { mutableStateOf(false) }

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
            subtitle = "主题模式、内置样式、主题色与自定义背景，改动立即生效",
            onBack = onBack,
        )
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp),
        ) {
            Spacer(Modifier.height(6.dp))

            // ---- 模块 1：主题模式（默认展开） ----
            CollapsibleModule(
                title = "主题模式",
                summary = settings.mode.label,
                expanded = modeExpanded,
                onToggle = { modeExpanded = !modeExpanded },
            ) {
                AppearanceMode.entries.forEach { mode ->
                    val selected = settings.mode == mode
                    ModeCard(
                        mode = mode,
                        selected = selected,
                        onClick = { scope.launch { store.setMode(mode) } },
                    )
                    Spacer(Modifier.height(8.dp))
                }
            }

            Spacer(Modifier.height(12.dp))
            // ---- 模块 2：内置样式（节日主题，默认收起） ----
            CollapsibleModule(
                title = "内置样式（节日主题）",
                summary = settings.style.label,
                expanded = styleExpanded,
                onToggle = { styleExpanded = !styleExpanded },
            ) {
                AppearanceStyle.entries.forEach { style ->
                    StyleCard(
                        style = style,
                        selected = settings.style == style,
                        // 用当前模式/明暗算出的样式预览色，切换模式后预览跟着变
                        palette = AppearanceColors.buildPalette(
                            mode = settings.mode,
                            customColor = settings.customColor,
                            systemDark = systemDark,
                            hasMediaBackground = false,
                            style = style,
                        ),
                        tokens = LiStyles.of(style),
                        onClick = {
                            scope.launch { store.setStyle(style) }
                            messenger.show("已切换为「${style.label}」样式")
                        },
                    )
                    Spacer(Modifier.height(8.dp))
                }
            }

            Spacer(Modifier.height(12.dp))
            // ---- 模块 3：RGB 主题色（默认收起） ----
            CollapsibleModule(
                title = "主题色（RGB 自定义）",
                summary = if (settings.customColor != null) {
                    "自定义 ${AppearanceColors.argbToHex(previewArgb)}"
                } else {
                    "默认主题色"
                },
                expanded = colorExpanded,
                onToggle = { colorExpanded = !colorExpanded },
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

            Spacer(Modifier.height(12.dp))
            // ---- 模块 4：自定义背景（默认收起） ----
            CollapsibleModule(
                title = "自定义背景（图片或视频）",
                summary = when {
                    !settings.hasCustomBackground -> "未设置"
                    settings.systemBackgroundCode != null -> "系统背景 ${settings.systemBackgroundCode}"
                    settings.backgroundKind == BackgroundKind.VIDEO -> "视频背景"
                    else -> "图片背景"
                },
                expanded = backgroundExpanded,
                onToggle = { backgroundExpanded = !backgroundExpanded },
            ) {
                val bgUri = settings.backgroundUri?.let(Uri::parse)
                // 系统背景不是 content:// URI，预览直接读包内资源；其它情况保持原逻辑
                val systemCode = settings.systemBackgroundCode
                val systemRes = systemBackgroundDrawable(systemCode)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(width = 92.dp, height = 64.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(colors.soft),
                        contentAlignment = Alignment.Center,
                    ) {
                        when {
                            systemRes != null -> Image(
                                painter = painterResource(systemRes),
                                contentDescription = "系统背景预览",
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize(),
                            )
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
                                systemCode != null -> "当前：系统背景 $systemCode"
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
                // ---- 系统内置背景（5 张随包图片，点击即切换，不走系统选择器、不需要存储权限） ----
                Spacer(Modifier.height(14.dp))
                Text(
                    text = "系统背景",
                    style = MaterialTheme.typography.titleSmall,
                    color = colors.textPrimary,
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    text = "内置 5 张，点击切换；无需选图与存储权限，离线可用",
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.textSecondary,
                )
                Spacer(Modifier.height(8.dp))
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(SystemBackgrounds.codes) { code ->
                        val resId = systemBackgroundDrawable(code)
                        if (resId != null) {
                            val selected = settings.systemBackgroundCode == code
                            val thumbShape = RoundedCornerShape(10.dp)
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(12.dp))
                                    .clickable {
                                        scope.launch {
                                            store.setBackground(
                                                SystemBackgrounds.uriFor(code),
                                                BackgroundKind.IMAGE,
                                            )
                                        }
                                        messenger.show("已设置系统背景 $code")
                                    }
                                    .padding(2.dp),
                            ) {
                                Image(
                                    painter = painterResource(resId),
                                    contentDescription = "系统背景 $code",
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier
                                        .size(width = 56.dp, height = 76.dp)
                                        .clip(thumbShape)
                                        .border(
                                            width = if (selected) 2.dp else 1.dp,
                                            color = if (selected) colors.primary else colors.line,
                                            shape = thumbShape,
                                        ),
                                )
                                Spacer(Modifier.height(4.dp))
                                Text(
                                    text = code,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (selected) colors.primary else colors.textSecondary,
                                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                                )
                            }
                        }
                    }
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

/**
 * 可收起/展开的模块卡片：头部是标题 + 当前值摘要 + 展开箭头，点击整行切换。
 *
 * 圆角与描边跟随内置样式（[liCardShape] / [liCardBorder]），
 * 内容用 [AnimatedVisibility] 做垂直展开/收起 + 淡入淡出。
 */
@Composable
private fun CollapsibleModule(
    title: String,
    summary: String,
    expanded: Boolean,
    onToggle: () -> Unit,
    content: @Composable ColumnScope.() -> Unit,
) {
    val colors = LocalLiColors.current
    val shape = liCardShape()
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(colors.surface)
            .liCardBorder(shape),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable(onClick = onToggle)
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    color = colors.textPrimary,
                    fontWeight = FontWeight.SemiBold,
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    text = summary,
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.textSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Spacer(Modifier.width(10.dp))
            Icon(
                imageVector = if (expanded) Icons.Filled.KeyboardArrowUp else Icons.Filled.KeyboardArrowDown,
                contentDescription = if (expanded) "收起" else "展开",
                tint = colors.textSecondary,
                modifier = Modifier.size(22.dp),
            )
        }
        AnimatedVisibility(
            visible = expanded,
            enter = expandVertically() + fadeIn(),
            exit = shrinkVertically() + fadeOut(),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 14.dp, end = 14.dp, bottom = 14.dp),
                content = content,
            )
        }
    }
}

/** 模式卡片：左侧勾选圆点 + 名称与说明 + 右侧三色小圆点预览该模式的底色/主色。 */
@Composable
private fun ModeCard(
    mode: AppearanceMode,
    selected: Boolean,
    onClick: () -> Unit,
) {
    val colors = LocalLiColors.current
    val shape = liCardShape()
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
            .liCardBorder(shape, highlight = if (selected) colors.primary else null)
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

/**
 * 内置样式卡片：勾选圆点 + 名称与说明 + 迷你预览（色块 / 小胶囊按钮 / 小卡片描边）。
 *
 * 预览按该样式在当前模式下的配色与令牌画，切换样式前就能看出按钮圆角、描边与配色差异。
 */
@Composable
private fun StyleCard(
    style: AppearanceStyle,
    selected: Boolean,
    palette: LiColors,
    tokens: LiStyle,
    onClick: () -> Unit,
) {
    val colors = LocalLiColors.current
    val shape = liCardShape()
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(colors.surface)
            .liCardBorder(shape, highlight = if (selected) colors.primary else null)
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 12.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(
                imageVector = if (selected) Icons.Filled.CheckCircle else Icons.Filled.RadioButtonUnchecked,
                contentDescription = if (selected) "已选中" else null,
                tint = if (selected) colors.primary else colors.textFaint,
                modifier = Modifier.size(22.dp),
            )
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = style.label,
                    style = MaterialTheme.typography.titleMedium,
                    color = colors.textPrimary,
                    fontWeight = FontWeight.Medium,
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    text = style.description,
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.textSecondary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        Spacer(Modifier.height(10.dp))
        // 迷你预览：底色/卡片色/主色三个色点 + 按该样式圆角描边画的小按钮与小卡片
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(-4.dp)) {
                listOf(palette.background, palette.surface, palette.primary).forEach { swatch ->
                    Box(
                        modifier = Modifier
                            .size(16.dp)
                            .clip(CircleShape)
                            .background(swatch)
                            .border(1.dp, colors.line, CircleShape),
                    )
                }
            }
            Box(
                modifier = Modifier
                    .size(width = 46.dp, height = 20.dp)
                    .clip(RoundedCornerShape(tokens.primaryButtonRadius.dp))
                    .background(palette.primary)
                    .liCardBorder(
                        shape = RoundedCornerShape(tokens.primaryButtonRadius.dp),
                        highlight = tokens.buttonBorderColor,
                        highlightWidth = tokens.buttonBorderWidth.dp,
                    ),
            )
            Box(
                modifier = Modifier
                    .size(width = 34.dp, height = 22.dp)
                    .clip(RoundedCornerShape(tokens.cardRadius.dp))
                    .background(palette.background)
                    .liCardBorder(
                        shape = RoundedCornerShape(tokens.cardRadius.dp),
                        highlight = tokens.cardBorderColor ?: colors.line,
                        highlightWidth = tokens.cardBorderWidth.dp,
                    ),
            )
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
