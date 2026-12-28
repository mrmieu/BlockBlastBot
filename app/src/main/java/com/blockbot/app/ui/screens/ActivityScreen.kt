package com.blockbot.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.blockbot.app.bot.LogEntry
import com.blockbot.app.ui.theme.GlassPalette
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun ActivityScreen(
    logs: List<LogEntry>,
    onClearLogs: () -> Unit
) {
    val timeFmt = remember { SimpleDateFormat("HH:mm:ss", Locale.US) }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 18.dp, end = 18.dp, top = 22.dp, bottom = 112.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = "Hoạt động",
                        fontSize = 26.sp,
                        fontWeight = FontWeight.Bold,
                        color = GlassPalette.TextPrimary
                    )
                    Text(
                        text = "Nhật ký cục bộ & ảnh chụp khi lệch bàn",
                        fontSize = 13.sp,
                        color = GlassPalette.TextSecondary
                    )
                }
                if (logs.isNotEmpty()) {
                    TextButton(onClick = onClearLogs) {
                        Icon(Icons.Rounded.DeleteOutline, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Xoá log")
                    }
                }
            }
        }

        if (logs.isEmpty()) {
            item {
                WhiteCard {
                    Text(
                        text = "Chưa có hoạt động nào",
                        fontSize = 16.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = GlassPalette.TextPrimary
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "Khi bạn bật AccessibilityService và bấm Bắt đầu, mọi bước giải, độ lệch offset và ảnh lỗi sẽ được lưu tại đây.",
                        fontSize = 13.5.sp,
                        color = GlassPalette.TextSecondary
                    )
                }
            }
        } else {
            items(logs) { entry ->
                val badgeColor = when (entry.level) {
                    LogEntry.Level.INFO -> GlassPalette.AccentBlue
                    LogEntry.Level.WARN -> GlassPalette.WarningAmber
                    LogEntry.Level.ERROR -> GlassPalette.ErrorRed
                }
                WhiteCard {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(
                                modifier = Modifier
                                    .size(8.dp)
                                    .clip(CircleShape)
                                    .background(badgeColor)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = entry.tag,
                                fontSize = 12.5.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = badgeColor
                            )
                        }
                        Text(
                            text = timeFmt.format(Date(entry.timestampMs)),
                            fontSize = 11.5.sp,
                            color = GlassPalette.TextMuted
                        )
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = entry.message,
                        fontSize = 13.5.sp,
                        color = GlassPalette.TextPrimary
                    )
                    if (entry.screenshotPath != null) {
                        Spacer(modifier = Modifier.height(6.dp))
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .background(GlassPalette.CardSubtle)
                                .padding(horizontal = 10.dp, vertical = 6.dp)
                        ) {
                            Text(
                                text = "Đã lưu: ${entry.screenshotPath}",
                                fontSize = 11.sp,
                                color = GlassPalette.TextSecondary
                            )
                        }
                    }
                }
            }
        }
    }
}
