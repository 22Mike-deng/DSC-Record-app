package com.lirecord.note

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.lirecord.note.ui.components.LocalMessenger
import com.lirecord.note.ui.components.Messenger
import com.lirecord.note.ui.components.ToastHost
import com.lirecord.note.ui.navigation.LiBottomBar
import com.lirecord.note.ui.navigation.LiRecordNavHost
import com.lirecord.note.ui.navigation.Routes
import com.lirecord.note.ui.navigation.navigateToTab
import com.lirecord.note.ui.theme.LiRecordTheme
import com.lirecord.note.ui.theme.LocalLiColors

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
            LiRecordTheme {
                CompositionLocalProvider(LocalMessenger provides messenger) {
                    LiRecordApp()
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
    val backStackEntry by navController.currentBackStackEntryAsState()
    val route = backStackEntry?.destination?.route

    val showBottomBar = route == Routes.HOME ||
        route == Routes.RECORDS ||
        route == Routes.LIBRARY ||
        route == Routes.WORD_CLOUD ||
        route == Routes.TOOLS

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
        }
    }
}
