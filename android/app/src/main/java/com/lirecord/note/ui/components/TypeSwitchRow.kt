package com.lirecord.note.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.lirecord.note.domain.model.RecordType
import com.lirecord.note.ui.theme.LocalLiColors

/**
 * 图片 / 视频二选一切换。作品页与编辑页共用同一视觉语言。
 */
@Composable
fun TypeSwitchRow(
    selected: RecordType,
    onSelect: (RecordType) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    selectedLabelSuffix: String = "",
) {
    val colors = LocalLiColors.current
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(colors.soft)
            .padding(4.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        listOf(
            RecordType.IMAGE to Icons.Filled.Image,
            RecordType.VIDEO to Icons.Filled.Videocam,
        ).forEach { (option, icon) ->
            val isSelected = selected == option
            Row(
                modifier = Modifier
                    .weight(1f)
                    .height(42.dp)
                    .clip(RoundedCornerShape(11.dp))
                    .background(if (isSelected) colors.surface else Color.Transparent)
                    .clickable(enabled = enabled) { onSelect(option) },
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center,
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = when {
                        isSelected -> colors.primary
                        enabled -> colors.textSecondary
                        else -> colors.textFaint
                    },
                    modifier = Modifier.size(18.dp),
                )
                Spacer(Modifier.width(7.dp))
                Text(
                    text = option.displayName + selectedLabelSuffix,
                    style = MaterialTheme.typography.labelMedium,
                    color = when {
                        isSelected -> colors.textPrimary
                        enabled -> colors.textSecondary
                        else -> colors.textFaint
                    },
                    fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium,
                )
            }
        }
    }
}
