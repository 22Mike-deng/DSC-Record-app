package com.lirecord.note.ui.wordcloud

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Cloud
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.lirecord.note.ui.components.LiTopBar
import com.lirecord.note.ui.components.PlaceholderState

/**
 * 词云库占位。
 *
 * 还没有生成过词云时只给空状态，避免出现无法使用的假入口。
 */
@Composable
fun WordCloudScreen(modifier: Modifier = Modifier) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .statusBarsPadding(),
    ) {
        LiTopBar(
            title = "词云库",
            subtitle = "从提示词里看见自己的偏好",
        )
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState()),
        ) {
            PlaceholderState(
                icon = Icons.Filled.Cloud,
                title = "词云库还是空的",
                description = "以后这里会按提示词里的高频词生成词云",
                modifier = Modifier.padding(top = 24.dp),
            )
        }
    }
}
