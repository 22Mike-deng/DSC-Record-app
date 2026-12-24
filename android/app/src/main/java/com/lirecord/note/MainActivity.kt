package com.lirecord.note

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AddPhotoAlternate
import androidx.compose.material.icons.filled.Cloud
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.VideoLibrary
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.lirecord.note.domain.model.AppearanceSettings
import com.lirecord.note.domain.model.AppearanceStyle
import com.lirecord.note.domain.model.RecordType
import com.lirecord.note.ui.components.BallAction
import com.lirecord.note.ui.components.BallScrim
import com.lirecord.note.ui.components.FloatingBallMenu
import com.lirecord.note.ui.components.LocalMessenger
import com.lirecord.note.ui.components.Messenger
import com.lirecord.note.ui.components.ToastHost
import com.lirecord.note.ui.navigation.LiBottomBar
import com.lirecord.note.ui.navigation.LiRecordNavHost
import com.lirecord.note.ui.navigation.Routes
import com.lirecord.note.ui.navigation.navigateToTab
import com.lirecord.note.ui.theme.AppBackground
import com.lirecord.note.ui.theme.AppearanceColors
import com.lirecord.note.ui.theme.LiRecordTheme
import com.lirecord.note.ui.theme.LiStyles
import com.lirecord.note.ui.theme.LocalLiColors
import com.lirecord.note.ui.theme.ThemeStyleDecor

class MainActivity : ComponentActivity() {

    private val messenger = Messenger()

    /** 分析任务在后台跑时依赖通知可见，13 起需要用户授权。 */
    private val notificationPermission =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        requestNotificationPermissionIfNeeded()
        setContent {
            val container = (applicationContext as LiRecordApplication).container
            val appearance by container.appearanceStore.observe()
                .collectAsStateWithLifecycle(initialValue = AppearanceSettings())
            val systemDark = isSystemInDarkTheme()
            val hasMediaBackground = appearance.hasCustomBackground
            val styleTokens = remember(appearance.style) { LiStyles.of(appearance.style) }
            val basePalette = remember(
                appearance.mode,
                appearance.customColor,
                appearance.style,
                systemDark,
            ) {
                AppearanceColors.buildPalette(
                    mode = appearance.mode,
                    customColor = appearance.customColor,
                    systemDark = systemDark,
                    hasMediaBackground = false,
                    style = appearance.style,
                )
            }
            val palette = remember(basePalette, hasMediaBackground, appearance.style) {
                // 有自定义背景时：底色透明露出媒体层，卡片/输入底变半透明毛玻璃
                if (hasMediaBackground) {
                    basePalette.copy(
                        background = Color.Transparent,
                        surface = basePalette.surface.copy(alpha = 0.90f),
                        soft = basePalette.soft.copy(alpha = 0.80f),
                        line = basePalette.line.copy(alpha = 0.70f),
                    )
                } else {
                    basePalette
                }
            }
            val scrim = remember(
                appearance.mode,
                appearance.customColor,
                appearance.style,
                systemDark,
                hasMediaBackground,
            ) {
                AppearanceColors.scrimColor(appearance, systemDark)
            }
            LiRecordTheme(colors = palette, style = styleTokens) {
                CompositionLocalProvider(LocalMessenger provides messenger) {
                    Box(modifier = Modifier.fillMaxSize()) {
                        if (hasMediaBackground) {
                            AppBackground(
                                settings = appearance,
                                scrimColor = scrim,
                                baseColor = basePalette.background,
                                modifier = Modifier.matchParentSize(),
                            )
                        }
                        LiRecordApp()
                        // 节日装饰层叠在内容之上：低透明度、不消费手势，只做氛围
                        if (appearance.style != AppearanceStyle.DEFAULT) {
                            ThemeStyleDecor(
                                style = appearance.style,
                                modifier = Modifier.matchParentSize(),
                            )
                        }
                    }
                }
            }
        }
    }

    private fun requestNotificationPermissionIfNeeded() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return
        val granted = ContextCompat.checkSelfPermission(
            this,
            Manifest.permission.POST_NOTIFICATIONS,
        ) == PackageManager.PERMISSION_GRANTED
        if (!granted) {
            runCatching { notificationPermission.launch(Manifest.permission.POST_NOTIFICATIONS) }
        }
    }
}

@Composable
private fun LiRecordApp() {
    val colors = LocalLiColors.current
    val navController = rememberNavController()
    val context = LocalContext.current
    val backStackEntry by navController.currentBackStackEntryAsState()
    val route = backStackEntry?.destination?.route

    // 一级页面改首页 / 图片视频 / 工具 / Skills；分类专辑与词云库收进右下角悬浮球。
    // 悬浮球只在这几个旧页面出现，Skills 页有自己的加号按钮，不需要球。
    val showBottomBar = route == Routes.HOME ||
        route == Routes.RECORDS ||
        route == Routes.TOOLS ||
        route == Routes.SKILLS
    val showFloatingBall = route == Routes.HOME ||
        route == Routes.RECORDS ||
        route == Routes.TOOLS

    var ballExpanded by remember { mutableStateOf(false) }
    // 切页面或点遮罩都收起，避免展开状态跨页残留
    LaunchedEffect(route) { ballExpanded = false }

    Scaffold(
        containerColor = colors.background,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        bottomBar = {
            if (showBottomBar) {
                LiBottomBar(
                    currentRoute = route,
                    onNavigate = { target -> navController.navigateToTab(target) },
                )
            }
        },
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
        ) {
            LiRecordNavHost(navController = navController)
            ToastHost(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 88.dp),
            )

            if (showFloatingBall) {
                BallScrim(visible = ballExpanded, onDismiss = { ballExpanded = false })
                FloatingBallMenu(
                    expanded = ballExpanded,
                    onExpandedChange = { ballExpanded = it },
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(end = 20.dp, bottom = 18.dp),
                    actions = listOf(
                        BallAction(
                            label = "新增图片记录",
                            icon = Icons.Filled.AddPhotoAlternate,
                        ) {
                            // 顺手把作品页的分段切到对应类型，保存返回后能直接看到新记录
                            (context.applicationContext as LiRecordApplication)
                                .container.recordsSelection.set(RecordType.IMAGE)
                            navController.navigate(Routes.editor(RecordType.IMAGE))
                        },
                        BallAction(
                            label = "新增视频记录",
                            icon = Icons.Filled.VideoLibrary,
                        ) {
                            (context.applicationContext as LiRecordApplication)
                                .container.recordsSelection.set(RecordType.VIDEO)
                            navController.navigate(Routes.editor(RecordType.VIDEO))
                        },
                        BallAction(
                            label = "分类专辑",
                            icon = Icons.Filled.Folder,
                        ) { navController.navigate(Routes.LIBRARY) },
                        BallAction(
                            label = "词云库",
                            icon = Icons.Filled.Cloud,
                        ) { navController.navigate(Routes.WORD_CLOUD) },
                    ),
                )
            }
        }
    }
}
