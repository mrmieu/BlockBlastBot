package com.blockbot.app.ui.screens

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.blockbot.app.ui.theme.GlassPalette
import com.blockbot.app.vision.BoardCalibration

/**
 * Interactive coordinate calibration screen allowing users to fine-tune the normalized
 * 8x8 board box, 3-slot piece tray area, color thresholds, and finger-to-piece offset.
 */
@Composable
fun CalibrationScreen(
    initial: BoardCalibration,
    onSave: (BoardCalibration) -> Unit,
    onReset: () -> Unit,
    onBack: () -> Unit
) {
    var cal by remember(initial) { mutableStateOf(initial) }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(GlassPalette.Background),
        contentPadding = PaddingValues(start = 18.dp, end = 18.dp, top = 16.dp, bottom = 36.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = onBack) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Quay lại", tint = GlassPalette.TextPrimary)
                }
                Column {
                    Text(
                        text = "Canh toạ độ 8×8",
                        fontSize = 22.sp,
                        fontWeight = FontWeight.Bold,
                        color = GlassPalette.TextPrimary
                    )
                    Text(
                        text = "Tự co tỉ lệ theo mọi độ phân giải màn hình",
                        fontSize = 12.5.sp,
                        color = GlassPalette.TextSecondary
                    )
                }
            }
        }

        // Visual phone preview showing normalized board 8x8 grid and 3 tray slots
        item {
            WhiteCard {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .aspectRatio(9f / 16f)
                        .clip(RoundedCornerShape(22.dp))
                        .background(Color(0xFF2C4075))
                ) {
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        val bLeft = cal.boardLeft * size.width
                        val bTop = cal.boardTop * size.height
                        val bRight = cal.boardRight * size.width
                        val bBottom = cal.boardBottom * size.height
                        val bw = (bRight - bLeft).coerceAtLeast(10f)
                        val bh = (bBottom - bTop).coerceAtLeast(10f)

                        // Board backdrop
                        drawRect(
                            color = Color(0xFF1D2345),
                            topLeft = Offset(bLeft, bTop),
                            size = Size(bw, bh)
                        )
                        // 8x8 grid lines
                        val cw = bw / 8f
                        val ch = bh / 8f
                        for (i in 0..8) {
                            drawLine(
                                color = Color(0xFF38BDF8).copy(alpha = 0.65f),
                                start = Offset(bLeft + i * cw, bTop),
                                end = Offset(bLeft + i * cw, bBottom),
                                strokeWidth = if (i == 0 || i == 8) 3f else 1.2f
                            )
                            drawLine(
                                color = Color(0xFF38BDF8).copy(alpha = 0.65f),
                                start = Offset(bLeft, bTop + i * ch),
                                end = Offset(bRight, bTop + i * ch),
                                strokeWidth = if (i == 0 || i == 8) 3f else 1.2f
                            )
                        }

                        // Tray area & 3 slot dividers
                        val tLeft = cal.trayLeft * size.width
                        val tTop = cal.trayTop * size.height
                        val tRight = cal.trayRight * size.width
                        val tBottom = cal.trayBottom * size.height
                        val tw = (tRight - tLeft).coerceAtLeast(10f)
                        val th = (tBottom - tTop).coerceAtLeast(10f)
                        drawRect(
                            color = Color(0xFFF59E0B).copy(alpha = 0.16f),
                            topLeft = Offset(tLeft, tTop),
                            size = Size(tw, th)
                        )
                        drawRect(
                            color = Color(0xFFF59E0B),
                            topLeft = Offset(tLeft, tTop),
                            size = Size(tw, th),
                            style = Stroke(width = 2.5f)
                        )
                        for (s in 1..2) {
                            val sx = tLeft + s * tw / 3f
                            drawLine(
                                color = Color(0xFFF59E0B).copy(alpha = 0.7f),
                                start = Offset(sx, tTop),
                                end = Offset(sx, tBottom),
                                strokeWidth = 1.5f
                            )
                        }

                        // Show finger-to-piece offset vector example from center cell
                        val pieceX = bLeft + 4f * cw
                        val pieceY = bTop + 4f * ch
                        val fingerX = pieceX - cal.dragOffsetXCells * cw
                        val fingerY = pieceY - cal.dragOffsetYCells * ch
                        drawCircle(Color(0xFF10B981), radius = 8f, center = Offset(pieceX, pieceY))
                        drawCircle(Color(0xFFEF4444), radius = 7f, center = Offset(fingerX, fingerY))
                        drawLine(
                            color = Color.White,
                            start = Offset(fingerX, fingerY),
                            end = Offset(pieceX, pieceY),
                            strokeWidth = 2f
                        )
                    }
                }
            }
        }

        item {
            WhiteCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Tự động dò khung bàn cờ",
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Medium,
                        color = GlassPalette.TextPrimary
                    )
                    Switch(
                        checked = cal.autoDetectBoard,
                        onCheckedChange = { cal = cal.copy(autoDetectBoard = it) },
                        colors = SwitchDefaults.colors(checkedTrackColor = GlassPalette.AccentBlue)
                    )
                }
                Spacer(modifier = Modifier.height(10.dp))
                SettingSliderRow("Biên trái bàn", "%.3f".format(cal.boardLeft), cal.boardLeft, 0.0f..0.2f) {
                    cal = cal.copy(boardLeft = it, boardRight = (1f - it).coerceAtLeast(it + 0.5f))
                }
                SettingSliderRow("Biên trên bàn", "%.3f".format(cal.boardTop), cal.boardTop, 0.12f..0.38f) {
                    val h = cal.boardBottom - cal.boardTop
                    cal = cal.copy(boardTop = it, boardBottom = (it + h).coerceAtMost(0.76f))
                }
                SettingSliderRow("Biên dưới bàn", "%.3f".format(cal.boardBottom), cal.boardBottom, 0.50f..0.76f) {
                    cal = cal.copy(boardBottom = it.coerceAtLeast(cal.boardTop + 0.25f))
                }
                SettingSliderRow("Vùng khay khối trên", "%.3f".format(cal.trayTop), cal.trayTop, 0.60f..0.82f) {
                    cal = cal.copy(trayTop = it)
                }
                SettingSliderRow("Vùng khay khối dưới", "%.3f".format(cal.trayBottom), cal.trayBottom, 0.76f..0.95f) {
                    cal = cal.copy(trayBottom = it.coerceAtLeast(cal.trayTop + 0.08f))
                }
                SettingSliderRow("Offset nâng dọc (Y)", "%.2f ô".format(cal.dragOffsetYCells), cal.dragOffsetYCells, -4.5f..0.5f) {
                    cal = cal.copy(dragOffsetYCells = it)
                }
                SettingSliderRow("Offset ngang (X)", "%.2f ô".format(cal.dragOffsetXCells), cal.dragOffsetXCells, -1.5f..1.5f) {
                    cal = cal.copy(dragOffsetXCells = it)
                }
                SettingSliderRow("Ngưỡng màu ô đầy", "%.0f".format(cal.cellFillThreshold), cal.cellFillThreshold, 18f..75f) {
                    cal = cal.copy(cellFillThreshold = it)
                }
            }
        }

        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedButton(
                    onClick = {
                        onReset()
                        cal = BoardCalibration()
                    },
                    modifier = Modifier.weight(1f).height(48.dp),
                    shape = RoundedCornerShape(16.dp)
                ) {
                    Icon(Icons.Rounded.RestartAlt, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Mặc định")
                }
                Button(
                    onClick = { onSave(cal) },
                    modifier = Modifier.weight(1f).height(48.dp),
                    shape = RoundedCornerShape(16.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = GlassPalette.AccentBlue)
                ) {
                    Icon(Icons.Rounded.Save, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Lưu toạ độ", fontWeight = FontWeight.SemiBold)
                }
            }
        }
    }
}
