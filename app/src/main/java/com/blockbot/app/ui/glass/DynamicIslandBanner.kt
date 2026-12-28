package com.blockbot.app.ui.glass

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.blockbot.app.bot.BotSnapshot
import com.blockbot.app.bot.BotStatus
import com.blockbot.app.ui.theme.GlassPalette
import com.blockbot.solver.Bitboard

/**
 * Expandable black Dynamic Island banner for the Home screen displaying real-time bot status
 * (Đang chờ / Đang tính / Đang đặt) and expanding with spring physics to reveal a live mini 8x8 board.
 */
@Composable
fun DynamicIslandBanner(
    snapshot: BotSnapshot,
    modifier: Modifier = Modifier
) {
    var expanded by remember { mutableStateOf(false) }

    val targetWidth by animateDpAsState(
        targetValue = when {
            expanded -> 332.dp
            snapshot.status == BotStatus.IDLE -> 182.dp
            else -> 236.dp
        },
        animationSpec = spring(dampingRatio = 0.68f, stiffness = Spring.StiffnessMediumLow),
        label = "islandWidth"
    )

    val targetCorner by animateDpAsState(
        targetValue = if (expanded) 34.dp else 999.dp,
        animationSpec = spring(dampingRatio = 0.72f, stiffness = Spring.StiffnessMediumLow),
        label = "islandCorner"
    )

    val indicatorColor = when (snapshot.status) {
        BotStatus.IDLE -> GlassPalette.AccentBlue
        BotStatus.THINKING -> GlassPalette.WarningAmber
        BotStatus.PLACING -> GlassPalette.SuccessGreen
        BotStatus.VERIFYING -> Color(0xFF38BDF8)
        BotStatus.STOPPED_MISMATCH, BotStatus.STOPPED_GAME_OVER -> GlassPalette.ErrorRed
    }

    val pulse = if (snapshot.isRunning) {
        val inf = rememberInfiniteTransition(label = "islandPulse")
        inf.animateFloat(
            initialValue = 0.85f,
            targetValue = 1.22f,
            animationSpec = infiniteRepeatable(tween(650), RepeatMode.Reverse),
            label = "dotScale"
        ).value
    } else 1f

    Box(
        modifier = modifier
            .width(targetWidth)
            .shadow(20.dp, RoundedCornerShape(targetCorner), ambientColor = Color(0x55000000))
            .clip(RoundedCornerShape(targetCorner))
            .background(GlassPalette.IslandBlack)
            .border(1.dp, Color.White.copy(alpha = 0.12f), RoundedCornerShape(targetCorner))
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null
            ) { expanded = !expanded }
            .padding(
                horizontal = if (expanded) 20.dp else 16.dp,
                vertical = if (expanded) 16.dp else 11.dp
            )
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center
            ) {
                Box(
                    modifier = Modifier
                        .size(10.dp)
                        .scale(pulse)
                        .clip(CircleShape)
                        .background(indicatorColor)
                )
                Spacer(modifier = Modifier.width(10.dp))
                AnimatedContent(
                    targetState = snapshot.status.labelVi,
                    transitionSpec = { fadeIn() togetherWith fadeOut() },
                    label = "statusLabel"
                ) { text ->
                    Text(
                        text = text,
                        color = Color.White,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1
                    )
                }
                if (snapshot.isRunning && !expanded) {
                    Spacer(modifier = Modifier.width(10.dp))
                    Text(
                        text = "${snapshot.lastSolveMs}ms",
                        color = Color.White.copy(alpha = 0.65f),
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Medium
                    )
                }
            }

            AnimatedVisibility(visible = expanded) {
                Column(modifier = Modifier.padding(top = 14.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        MiniBitboardPreview(
                            board = snapshot.currentBoard,
                            modifier = Modifier.size(64.dp)
                        )
                        Spacer(modifier = Modifier.width(14.dp))
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            IslandStatRow("Lượt đã chơi", "${snapshot.turnsPlayed}")
                            IslandStatRow("Dòng đã xoá", "${snapshot.linesCleared}")
                            IslandStatRow("Combo hiện tại", "x${snapshot.currentCombo}")
                            IslandStatRow(
                                "Offset Y",
                                "%.2f ô".format(snapshot.dragOffsetYCells)
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = "Chạm để thu gọn • Chạy 100% offline",
                        color = Color.White.copy(alpha = 0.48f),
                        fontSize = 11.sp
                    )
                }
            }
        }
    }
}

@Composable
private fun IslandStatRow(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(label, color = Color.White.copy(alpha = 0.6f), fontSize = 12.sp)
        Text(value, color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
    }
}

@Composable
fun MiniBitboardPreview(
    board: ULong,
    modifier: Modifier = Modifier
) {
    Canvas(
        modifier = modifier
            .clip(RoundedCornerShape(10.dp))
            .background(Color(0xFF1A223A))
            .padding(4.dp)
    ) {
        val gap = 1.5.dp.toPx()
        val cell = (size.width - gap * 7f) / 8f
        for (r in 0..7) {
            for (c in 0..7) {
                val occ = Bitboard.isOccupied(board, r, c)
                drawRoundRect(
                    color = if (occ) Color(0xFF3B82F6) else Color(0xFF283352),
                    topLeft = Offset(c * (cell + gap), r * (cell + gap)),
                    size = Size(cell, cell),
                    cornerRadius = CornerRadius(2.dp.toPx(), 2.dp.toPx())
                )
            }
        }
    }
}
