package com.blockbot.app

import android.content.Intent
import android.os.Bundle
import android.provider.Settings
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.blockbot.app.bot.BotService
import com.blockbot.app.bot.BotStateHolder
import com.blockbot.app.ui.glass.AppTab
import com.blockbot.app.ui.glass.LiquidGlassDock
import com.blockbot.app.ui.screens.ActivityScreen
import com.blockbot.app.ui.screens.AppearanceScreen
import com.blockbot.app.ui.screens.CalibrationScreen
import com.blockbot.app.ui.screens.HomeScreen
import com.blockbot.app.ui.screens.SettingsScreen
import com.blockbot.app.ui.screens.WhiteCard
import com.blockbot.app.ui.theme.BlockBlastBotTheme
import com.blockbot.app.ui.theme.GlassPalette
import com.blockbot.app.vision.CalibrationStore

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        CalibrationStore.init(this)

        setContent {
            BlockBlastBotTheme {
                MainAppRoot(
                    onToggleBot = {
                        val svc = BotService.instance
                        if (svc == null) {
                            Toast.makeText(this, "Vui lòng bật Trợ năng cho BlockBot trước", Toast.LENGTH_SHORT).show()
                        } else {
                            svc.toggleBot()
                        }
                    },
                    onOpenAccessibility = {
                        startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
                    },
                    onLaunchBlockBlast = {
                        val launch = packageManager.getLaunchIntentForPackage("com.block.juggle")
                        if (launch != null) {
                            startActivity(launch)
                        } else {
                            Toast.makeText(this, "Chưa cài đặt Block Blast (com.block.juggle)", Toast.LENGTH_SHORT).show()
                        }
                    },
                    onSaveCalibration = { cal ->
                        CalibrationStore.update(this, cal)
                        BotStateHolder.update {
                            it.copy(dragOffsetXCells = cal.dragOffsetXCells, dragOffsetYCells = cal.dragOffsetYCells)
                        }
                        Toast.makeText(this, "Đã lưu toạ độ", Toast.LENGTH_SHORT).show()
                    },
                    onResetCalibration = {
                        CalibrationStore.reset(this)
                    }
                )
            }
        }
    }
}

private data class SearchEntry(val title: String, val subtitle: String, val targetTab: AppTab, val openCal: Boolean = false)

@Composable
private fun MainAppRoot(
    onToggleBot: () -> Unit,
    onOpenAccessibility: () -> Unit,
    onLaunchBlockBlast: () -> Unit,
    onSaveCalibration: (com.blockbot.app.vision.BoardCalibration) -> Unit,
    onResetCalibration: () -> Unit
) {
    val snapshot by BotStateHolder.state.collectAsState()
    val logs by BotStateHolder.logs.collectAsState()
    val calibration by CalibrationStore.calibration.collectAsState()

    val maxSolveMs by BotStateHolder.maxSolveMs.collectAsState()
    val rolloutSets by BotStateHolder.rolloutSets.collectAsState()
    val animationDelayMs by BotStateHolder.animationDelayMs.collectAsState()
    val dragDurationMs by BotStateHolder.dragDurationMs.collectAsState()
    val autoCalibrateOffset by BotStateHolder.autoCalibrateOffset.collectAsState()

    val glassIntensity by BotStateHolder.glassIntensity.collectAsState()
    val chromaticStrength by BotStateHolder.chromaticStrength.collectAsState()
    val disableEffectsWhenRunning by BotStateHolder.disableEffectsWhenRunning.collectAsState()

    var selectedTab by remember { mutableStateOf(AppTab.HOME) }
    var showCalibration by remember { mutableStateOf(false) }
    var searchExpanded by remember { mutableStateOf(false) }
    var searchQuery by remember { mutableStateOf("") }

    val lowPowerMode = disableEffectsWhenRunning && snapshot.isRunning

    val searchIndex = remember {
        listOf(
            SearchEntry("Bắt đầu / Dừng Bot", "Điều khiển tự chơi Block Blast offline", AppTab.HOME),
            SearchEntry("Canh toạ độ 8×8", "Chỉnh khung bàn cờ, khay khối và offset ngón tay", AppTab.SETTINGS, openCal = true),
            SearchEntry("Giới hạn thời gian giải", "Mặc định 1000 ms mỗi lượt (tối đa 1 giây)", AppTab.SETTINGS),
            SearchEntry("Thử bộ khối ngẫu nhiên", "Giữ 50 thế tốt nhất rồi chạy rollout", AppTab.SETTINGS),
            SearchEntry("Tự hiệu chỉnh offset", "Tự sửa độ lệch ngón–khối khi rơi lệch", AppTab.SETTINGS),
            SearchEntry("Nhật ký hoạt động", "Xem log và ảnh chụp khi phát hiện lệch bàn", AppTab.ACTIVITY),
            SearchEntry("Viền tán sắc cầu vồng", "Chỉnh hiệu ứng Liquid Glass / AGSL", AppTab.APPEARANCE),
            SearchEntry("Tắt shader khi bot chạy", "Giảm tải GPU/CPU khi tự chơi", AppTab.APPEARANCE)
        )
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(GlassPalette.BackgroundTop, GlassPalette.Background)
                )
            )
            .statusBarsPadding()
    ) {
        if (showCalibration) {
            CalibrationScreen(
                initial = calibration,
                onSave = {
                    onSaveCalibration(it)
                    showCalibration = false
                },
                onReset = onResetCalibration,
                onBack = { showCalibration = false }
            )
        } else {
            if (searchExpanded) {
                val filtered = searchIndex.filter {
                    searchQuery.isBlank() ||
                        it.title.contains(searchQuery, ignoreCase = true) ||
                        it.subtitle.contains(searchQuery, ignoreCase = true)
                }
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(start = 18.dp, end = 18.dp, top = 22.dp, bottom = 112.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    item {
                        Text(
                            text = "Tìm kiếm nhanh",
                            fontSize = 24.sp,
                            fontWeight = FontWeight.Bold,
                            color = GlassPalette.TextPrimary
                        )
                    }
                    items(filtered) { item ->
                        WhiteCard(
                            modifier = Modifier.clickable {
                                searchExpanded = false
                                searchQuery = ""
                                if (item.openCal) showCalibration = true else selectedTab = item.targetTab
                            }
                        ) {
                            Text(item.title, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = GlassPalette.TextPrimary)
                            Spacer(modifier = Modifier.height(3.dp))
                            Text(item.subtitle, fontSize = 13.sp, color = GlassPalette.TextSecondary)
                        }
                    }
                }
            } else {
                AnimatedContent(
                    targetState = selectedTab,
                    transitionSpec = { fadeIn() togetherWith fadeOut() },
                    label = "tabContent"
                ) { tab ->
                    when (tab) {
                        AppTab.HOME -> HomeScreen(
                            snapshot = snapshot,
                            onToggleBot = onToggleBot,
                            onOpenAccessibility = onOpenAccessibility,
                            onLaunchBlockBlast = onLaunchBlockBlast,
                            onOpenCalibration = { showCalibration = true }
                        )
                        AppTab.ACTIVITY -> ActivityScreen(
                            logs = logs,
                            onClearLogs = { BotStateHolder.clearLogs() }
                        )
                        AppTab.SETTINGS -> SettingsScreen(
                            maxSolveMs = maxSolveMs,
                            rolloutSets = rolloutSets,
                            animationDelayMs = animationDelayMs,
                            dragDurationMs = dragDurationMs,
                            autoCalibrateOffset = autoCalibrateOffset,
                            onOpenCalibration = { showCalibration = true }
                        )
                        AppTab.APPEARANCE -> AppearanceScreen(
                            glassIntensity = glassIntensity,
                            chromaticStrength = chromaticStrength,
                            disableEffectsWhenRunning = disableEffectsWhenRunning,
                            botIsRunning = snapshot.isRunning
                        )
                    }
                }
            }

            // Floating Liquid Glass Dock anchored at bottom
            LiquidGlassDock(
                selectedTab = selectedTab,
                onSelectTab = {
                    selectedTab = it
                    searchExpanded = false
                },
                searchExpanded = searchExpanded,
                searchQuery = searchQuery,
                onSearchExpandedChange = { searchExpanded = it },
                onSearchQueryChange = { searchQuery = it },
                glassIntensity = glassIntensity,
                chromaticStrength = chromaticStrength,
                lowPowerMode = lowPowerMode,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .navigationBarsPadding()
                    .padding(horizontal = 16.dp, vertical = 14.dp)
            )
        }
    }
}
