package com.lirecord.note.ui.tools

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Build
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.lirecord.note.ui.components.LiTopBar
import com.lirecord.note.ui.components.PlaceholderState

/**
 * 工具页占位。
 *
 * 目前没有任何可用小工具，所以只给空状态，不放会点不动的假按钮。
 */
@Composable
fun ToolsScreen(modifier: Modifier = Modifier) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .statusBarsPadding(),
    ) {
        LiTopBar(
            title = "工具",
            subtitle = "顺手的小工具都会放在这里",
        )
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState()),
        ) {
            PlaceholderState(
                icon = Icons.Filled.Build,
                title = "小工具正在打磨中",
                description = "后续会陆续上线图片处理、批量整理等工具",
                modifier = Modifier.padding(top = 24.dp),
            )
        }
    }
}
