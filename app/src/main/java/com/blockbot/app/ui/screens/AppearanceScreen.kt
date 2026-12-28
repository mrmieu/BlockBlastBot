package com.blockbot.app.ui.screens

import android.os.Build
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.lazy.LazyColumn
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
fun AppearanceScreen(
    glassIntensity: Float,
    chromaticStrength: Float,
    disableEffectsWhenRunning: Boolean,
    botIsRunning: Boolean
) {
    val apiSupportsAgsl = Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 18.dp, end = 18.dp, top = 22.dp, bottom = 112.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Column {
                Text(
                    text = "Giao diện Liquid Glass",
                    fontSize = 26.sp,
                    fontWeight = FontWeight.Bold,
                    color = GlassPalette.TextPrimary
                )
                Text(
                    text = "Tối ưu mượt mà và tiết kiệm pin khi bot đang chạy",
                    fontSize = 13.sp,
                    color = GlassPalette.TextSecondary
                )
            }
        }

        item {
            WhiteCard {
                Text(
                    text = "Chế độ kết xuất trên máy này",
                    fontSize = 16.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = GlassPalette.TextPrimary
                )
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = if (apiSupportsAgsl) {
                        "Android ${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT}) — Dùng AGSL RuntimeShader (khúc xạ, phóng to icon, tán sắc cầu vồng & metaball thật)."
                    } else {
                        "Android ${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT}) — Dùng kính mờ nhẹ dự phòng cho Android 11–12."
                    },
                    fontSize = 13.5.sp,
                    color = GlassPalette.TextSecondary
                )
                if (botIsRunning && disableEffectsWhenRunning) {
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = "Bot đang chạy → Đã tạm tắt hiệu ứng shader nặng.",
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = GlassPalette.AccentBlue
                    )
                }
            }
        }

        item {
            WhiteCard {
                SettingSliderRow(
                    title = "Độ trong & phản xạ giọt kính",
                    valueLabel = "${(glassIntensity * 100).roundToInt()}%",
                    value = glassIntensity,
                    valueRange = 0.2f..1f,
                    onValueChange = { BotStateHolder.setGlassIntensity(it) }
                )
                Spacer(modifier = Modifier.height(8.dp))
                SettingSliderRow(
                    title = "Viền tán sắc cầu vồng",
                    valueLabel = "${(chromaticStrength * 100).roundToInt()}%",
                    value = chromaticStrength,
                    valueRange = 0f..1f,
                    onValueChange = { BotStateHolder.setChromaticStrength(it) }
                )
                Spacer(modifier = Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Tắt hiệu ứng nặng khi bot chạy",
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Medium,
                            color = GlassPalette.TextPrimary
                        )
                        Text(
                            text = "Ưu tiên CPU/GPU cho bộ giải và thao tác mượt",
                            fontSize = 12.sp,
                            color = GlassPalette.TextSecondary
                        )
                    }
                    Switch(
                        checked = disableEffectsWhenRunning,
                        onCheckedChange = { BotStateHolder.setDisableEffectsWhenRunning(it) },
                        colors = SwitchDefaults.colors(checkedTrackColor = GlassPalette.AccentBlue)
                    )
                }
            }
        }
    }
}
