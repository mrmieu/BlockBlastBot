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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccessibilityNew
import androidx.compose.material.icons.rounded.CropFree
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.SportsEsports
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.blockbot.app.bot.BotSnapshot
import com.blockbot.app.ui.glass.DynamicIslandBanner
import com.blockbot.app.ui.glass.MiniBitboardPreview
import com.blockbot.app.ui.theme.GlassPalette

@Composable
fun HomeScreen(
    snapshot: BotSnapshot,
    onToggleBot: () -> Unit,
    onOpenAccessibility: () -> Unit,
    onLaunchBlockBlast: () -> Unit,
    onOpenCalibration: () -> Unit
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 18.dp, end = 18.dp, top = 16.dp, bottom = 112.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item {
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                DynamicIslandBanner(snapshot = snapshot)
                Spacer(modifier = Modifier.height(14.dp))
                Text(
                    text = "BlockBot Offline",
                    fontSize = 26.sp,
                    fontWeight = FontWeight.Bold,
                    color = GlassPalette.TextPrimary
                )
                Spacer(modifier = Modifier.height(4.dp))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Shield,
                        contentDescription = null,
                        tint = GlassPalette.SuccessGreen,
                        modifier = Modifier.size(15.dp)
                    )
                    Text(
                        text = "Không quyền Internet • Chạy cục bộ 100%",
                        fontSize = 13.sp,
                        color = GlassPalette.TextSecondary
                    )
                }
            }
        }

        // Primary control card
        item {
            WhiteCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (snapshot.serviceConnected) "Trợ năng đã sẵn sàng" else "Chưa bật Trợ năng",
                            fontSize = 17.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = GlassPalette.TextPrimary
                        )
                        Spacer(modifier = Modifier.height(3.dp))
                        Text(
                            text = if (snapshot.serviceConnected)
                                "Nút nổi Bắt đầu/Dừng đang hiển thị trên Block Blast."
                            else
                                "Bật quyền AccessibilityService để bot chụp ảnh và kéo thả.",
                            fontSize = 13.sp,
                            color = GlassPalette.TextSecondary
                        )
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    Box(
                        modifier = Modifier
                            .size(44.dp)
                            .clip(CircleShape)
                            .background(
                                if (snapshot.serviceConnected) GlassPalette.SuccessGreen.copy(alpha = 0.14f)
                                else GlassPalette.AccentBlueSoft
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.AccessibilityNew,
                            contentDescription = null,
                            tint = if (snapshot.serviceConnected) GlassPalette.SuccessGreen else GlassPalette.AccentBlue
                        )
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))

                if (!snapshot.serviceConnected) {
                    Button(
                        onClick = onOpenAccessibility,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(50.dp),
                        shape = RoundedCornerShape(18.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = GlassPalette.AccentBlue)
                    ) {
                        Icon(Icons.Rounded.AccessibilityNew, contentDescription = null, modifier = Modifier.size(19.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Mở Cài đặt Trợ năng", fontWeight = FontWeight.SemiBold, fontSize = 15.sp)
                    }
                } else {
                    Button(
                        onClick = onToggleBot,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(50.dp),
                        shape = RoundedCornerShape(18.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (snapshot.isRunning) GlassPalette.ErrorRed else GlassPalette.AccentBlue
                        )
                    ) {
                        Icon(
                            if (snapshot.isRunning) Icons.Rounded.Stop else Icons.Rounded.PlayArrow,
                            contentDescription = null,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            if (snapshot.isRunning) "Dừng Bot" else "Bắt đầu Tự Chơi",
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 15.sp
                        )
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedButton(
                        onClick = onLaunchBlockBlast,
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(16.dp)
                    ) {
                        Icon(Icons.Rounded.SportsEsports, contentDescription = null, modifier = Modifier.size(17.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Mở Game", fontSize = 13.sp, maxLines = 1)
                    }
                    OutlinedButton(
                        onClick = onOpenCalibration,
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(16.dp)
                    ) {
                        Icon(Icons.Rounded.CropFree, contentDescription = null, modifier = Modifier.size(17.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Canh toạ độ", fontSize = 13.sp, maxLines = 1)
                    }
                }
            }
        }

        // Stats grid card
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                StatCard(
                    title = "Lượt đã chơi",
                    value = "${snapshot.turnsPlayed}",
                    subtitle = "${snapshot.movesPlaced} khối đã đặt",
                    modifier = Modifier.weight(1f)
                )
                StatCard(
                    title = "Dòng đã xoá",
                    value = "${snapshot.linesCleared}",
                    subtitle = "Combo x${snapshot.currentCombo}",
                    modifier = Modifier.weight(1f)
                )
            }
        }

        // Live board & calibration summary
        item {
            WhiteCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    MiniBitboardPreview(
                        board = snapshot.currentBoard,
                        modifier = Modifier.size(88.dp)
                    )
                    Spacer(modifier = Modifier.width(16.dp))
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                        Text(
                            text = "Trạng thái bàn 8×8",
                            fontSize = 16.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = GlassPalette.TextPrimary
                        )
                        Text(
                            text = "Giải gần nhất: ${snapshot.lastSolveMs} ms",
                            fontSize = 13.sp,
                            color = GlassPalette.TextSecondary
                        )
                        Text(
                            text = "Offset ngón–khối: (${"%.2f".format(snapshot.dragOffsetXCells)}, ${"%.2f".format(snapshot.dragOffsetYCells)}) ô",
                            fontSize = 13.sp,
                            color = GlassPalette.TextSecondary
                        )
                        Text(
                            text = "Số lần lệch bàn: ${snapshot.mismatchCount}",
                            fontSize = 13.sp,
                            color = if (snapshot.mismatchCount > 0) GlassPalette.ErrorRed else GlassPalette.SuccessGreen
                        )
                    }
                }
                if (snapshot.lastError != null) {
                    Spacer(modifier = Modifier.height(12.dp))
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(GlassPalette.ErrorRed.copy(alpha = 0.09f))
                            .padding(12.dp)
                    ) {
                        Text(
                            text = snapshot.lastError,
                            fontSize = 12.5.sp,
                            color = GlassPalette.ErrorRed,
                            fontWeight = FontWeight.Medium
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun StatCard(
    title: String,
    value: String,
    subtitle: String,
    modifier: Modifier = Modifier
) {
    WhiteCard(modifier = modifier) {
        Text(title, fontSize = 12.5.sp, color = GlassPalette.TextSecondary, fontWeight = FontWeight.Medium)
        Spacer(modifier = Modifier.height(6.dp))
        Text(value, fontSize = 28.sp, fontWeight = FontWeight.Bold, color = GlassPalette.TextPrimary)
        Spacer(modifier = Modifier.height(2.dp))
        Text(subtitle, fontSize = 12.sp, color = GlassPalette.AccentBlue, fontWeight = FontWeight.Medium)
    }
}
