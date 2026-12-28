package com.blockbot.app.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CropFree
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.blockbot.app.bot.BotStateHolder
import com.blockbot.app.ui.theme.GlassPalette
import kotlin.math.roundToInt

@Composable
fun SettingsScreen(
    maxSolveMs: Long,
    rolloutSets: Int,
    animationDelayMs: Long,
    dragDurationMs: Long,
    autoCalibrateOffset: Boolean,
    onOpenCalibration: () -> Unit
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 18.dp, end = 18.dp, top = 22.dp, bottom = 112.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Column {
                Text(
                    text = "Cài đặt Bot",
                    fontSize = 26.sp,
                    fontWeight = FontWeight.Bold,
                    color = GlassPalette.TextPrimary
                )
                Text(
                    text = "Tinh chỉnh tốc độ giải, thao tác kéo thả và canh toạ độ",
                    fontSize = 13.sp,
                    color = GlassPalette.TextSecondary
                )
            }
        }

        item {
            WhiteCard {
                Text(
                    text = "Bộ giải BlockSolver",
                    fontSize = 16.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = GlassPalette.TextPrimary
                )
                Spacer(modifier = Modifier.height(12.dp))
                SettingSliderRow(
                    title = "Giới hạn thời gian mỗi lượt",
                    valueLabel = "$maxSolveMs ms",
                    value = maxSolveMs.toFloat(),
                    valueRange = 200f..1000f,
                    onValueChange = { BotStateHolder.setMaxSolveMs((it / 50f).roundToInt() * 50L) }
                )
                Spacer(modifier = Modifier.height(8.dp))
                SettingSliderRow(
                    title = "Số bộ khối ngẫu nhiên thử trước",
                    valueLabel = "$rolloutSets bộ",
                    value = rolloutSets.toFloat(),
                    valueRange = 0f..80f,
                    onValueChange = { BotStateHolder.setRolloutSets(it.roundToInt()) }
                )
            }
        }

        item {
            WhiteCard {
                Text(
                    text = "Cử chỉ & Kiểm tra",
                    fontSize = 16.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = GlassPalette.TextPrimary
                )
                Spacer(modifier = Modifier.height(12.dp))
                SettingSliderRow(
                    title = "Chờ hiệu ứng xoá hàng/cột",
                    valueLabel = "$animationDelayMs ms",
                    value = animationDelayMs.toFloat(),
                    valueRange = 200f..1200f,
                    onValueChange = { BotStateHolder.setAnimationDelayMs((it / 20f).roundToInt() * 20L) }
                )
                Spacer(modifier = Modifier.height(8.dp))
                SettingSliderRow(
                    title = "Thời gian kéo thả khối",
                    valueLabel = "$dragDurationMs ms",
                    value = dragDurationMs.toFloat(),
                    valueRange = 140f..650f,
                    onValueChange = { BotStateHolder.setDragDurationMs((it / 20f).roundToInt() * 20L) }
                )
                Spacer(modifier = Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Tự hiệu chỉnh độ lệch ngón–khối",
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Medium,
                            color = GlassPalette.TextPrimary
                        )
                        Text(
                            text = "Tự tính lại offset khi khối rơi lệch 1–3 ô",
                            fontSize = 12.sp,
                            color = GlassPalette.TextSecondary
                        )
                    }
                    Switch(
                        checked = autoCalibrateOffset,
                        onCheckedChange = { BotStateHolder.setAutoCalibrateOffset(it) },
                        colors = SwitchDefaults.colors(checkedTrackColor = GlassPalette.AccentBlue)
                    )
                }
            }
        }

        item {
            WhiteCard {
                Text(
                    text = "Canh toạ độ màn hình",
                    fontSize = 16.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = GlassPalette.TextPrimary
                )
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "Tự co theo độ phân giải. Nếu máy của bạn có viền hoặc notch đặc biệt, mở màn hình canh toạ độ để chỉnh tay.",
                    fontSize = 13.sp,
                    color = GlassPalette.TextSecondary
                )
                Spacer(modifier = Modifier.height(14.dp))
                Button(
                    onClick = onOpenCalibration,
                    modifier = Modifier.fillMaxWidth().height(48.dp),
                    shape = RoundedCornerShape(16.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = GlassPalette.AccentBlue)
                ) {
                    Icon(Icons.Rounded.CropFree, contentDescription = null)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Mở màn hình Canh toạ độ", fontWeight = FontWeight.SemiBold)
                }
            }
        }
    }
}
