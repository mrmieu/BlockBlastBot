package com.blockbot.app.ui.glass

import android.os.Build
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.asComposeRenderEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.blockbot.app.ui.theme.GlassPalette
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

enum class AppTab(val labelVi: String, val icon: ImageVector) {
    HOME("Trang chủ", Icons.Rounded.Home),
    ACTIVITY("Hoạt động", Icons.Rounded.History),
    SETTINGS("Cài đặt", Icons.Rounded.Settings),
    APPEARANCE("Giao diện", Icons.Rounded.Palette)
}

/**
 * Floating Liquid Glass pill navigation bar + adjacent circular Search button.
 *
 * Features:
 * - Spring-driven "glass droplet" that stretches & bulges proportionally to velocity.
 * - Directly draggable horizontally with smooth snap-to-tab spring physics.
 * - Refracts & magnifies tab icons/labels underneath (AGSL RuntimeShader on Android 13+,
 *   lightweight frosted glass + scale transform on Android 11–12).
 * - Rainbow chromatic dispersion rim along the droplet edge.
 * - Liquid metaball merge bridge when the droplet approaches the circular Search button!
 * - Clicking Search morphs the circle into a full search bar, collapses the pill menu, and shows
 *   a close button.
 * - Automatically disables heavy AGSL shader passes when [lowPowerMode] is true (e.g. bot running).
 */
@Composable
fun LiquidGlassDock(
    selectedTab: AppTab,
    onSelectTab: (AppTab) -> Unit,
    searchExpanded: Boolean,
    searchQuery: String,
    onSearchExpandedChange: (Boolean) -> Unit,
    onSearchQueryChange: (String) -> Unit,
    glassIntensity: Float,
    chromaticStrength: Float,
    lowPowerMode: Boolean,
    modifier: Modifier = Modifier
) {
    val tabs = AppTab.entries
    val scope = rememberCoroutineScope()
    val density = LocalDensity.current

    val useAgsl = Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && !lowPowerMode && glassIntensity > 0.05f

    // Continuous droplet tab index [0..3.65] (allows overshooting past tab 3 toward search orb!)
    val dropPos = remember { Animatable(selectedTab.ordinal.toFloat()) }
    var isDragging by remember { mutableStateOf(false) }
    var dragVelocity by remember { mutableFloatStateOf(0f) }
    var dockWidthPx by remember { mutableFloatStateOf(0f) }
    var dockHeightPx by remember { mutableFloatStateOf(with(density) { 64.dp.toPx() }) }

    // Sync droplet when tab changes from tap
    LaunchedEffect(selectedTab, isDragging) {
        if (!isDragging) {
            dropPos.animateTo(
                targetValue = selectedTab.ordinal.toFloat(),
                animationSpec = spring(
                    dampingRatio = 0.62f,
                    stiffness = Spring.StiffnessMediumLow
                )
            )
        }
    }

    // Track velocity for liquid stretch & bulge
    val speed = remember(dropPos.value, dropPos.velocity, dragVelocity, isDragging) {
        if (isDragging) abs(dragVelocity) else abs(dropPos.velocity)
    }
    val stretchX by animateFloatAsState(
        targetValue = (1f + (speed * 0.085f).coerceAtMost(0.36f)),
        animationSpec = spring(dampingRatio = 0.55f, stiffness = Spring.StiffnessMedium),
        label = "stretchX"
    )
    val bulgeY by animateFloatAsState(
        targetValue = if (speed > 0.25f) (1f + (speed * 0.025f).coerceAtMost(0.11f)) else 1f,
        animationSpec = spring(dampingRatio = 0.58f, stiffness = Spring.StiffnessMedium),
        label = "bulgeY"
    )

    val gapPx = with(density) { 12.dp.toPx() }
    val searchOrbSizeDp = 60.dp
    val searchOrbSizePx = with(density) { searchOrbSizeDp.toPx() }
    val pillHeightDp = 64.dp
    val pillPadPx = with(density) { 5.dp.toPx() }

    val pillWidthPx = max(dockWidthPx - searchOrbSizePx - gapPx, 1f)
    val innerPillW = max(pillWidthPx - pillPadPx * 2f, 1f)
    val tabSlotW = innerPillW / tabs.size.toFloat()

    // Current droplet center & dimensions in full-dock coordinate space
    val dropCenterX = pillPadPx + (dropPos.value + 0.5f) * tabSlotW
    val dropCenterY = dockHeightPx * 0.5f
    val dropHalfW = (tabSlotW * 0.51f) * stretchX
    val dropHalfH = ((dockHeightPx - pillPadPx * 2f) * 0.5f) * bulgeY
    val dropRadius = min(dropHalfW, dropHalfH)

    // Search orb center in full-dock coordinate space
    val searchCenterX = dockWidthPx - searchOrbSizePx * 0.5f
    val searchCenterY = dockHeightPx * 0.5f
    val searchRadius = searchOrbSizePx * 0.5f

    // Metaball proximity factor [0..1] when droplet approaches search button
    val edgeGap = (searchCenterX - searchRadius) - (dropCenterX + dropHalfW)
    val mergeSmoothPx = if (edgeGap < with(density) { 42.dp.toPx() } && !searchExpanded) {
        val proximity = (1f - (edgeGap / with(density) { 42.dp.toPx() })).coerceIn(0f, 1.35f)
        proximity * with(density) { 30.dp.toPx() }
    } else 0f

    val metaballShader = remember(useAgsl) {
        if (useAgsl && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            LiquidGlassShaders.createMetaballShader()
        } else null
    }

    val searchBarFraction by animateFloatAsState(
        targetValue = if (searchExpanded) 1f else 0f,
        animationSpec = spring(dampingRatio = 0.72f, stiffness = Spring.StiffnessMediumLow),
        label = "searchMorph"
    )

    val rainbowColors = remember {
        listOf(
            Color(0xB8FF5CA8),
            Color(0xB8FFB84D),
            Color(0xB84CE0B3),
            Color(0xB84DA6FF),
            Color(0xB8A67BFF),
            Color(0xB8FF5CA8)
        )
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(pillHeightDp)
            .onSizeChanged {
                dockWidthPx = it.width.toFloat()
                dockHeightPx = it.height.toFloat()
            }
    ) {
        // 1. Collapsed translucent floating pill background
        val pillAlpha = (1f - searchBarFraction * 1.15f).coerceIn(0f, 1f)
        if (pillAlpha > 0.01f) {
            Box(
                modifier = Modifier
                    .width(with(density) { pillWidthPx.toDp() } * (1f - searchBarFraction * 0.25f))
                    .height(pillHeightDp)
                    .align(Alignment.CenterStart)
                    .graphicsLayer {
                        alpha = pillAlpha
                        scaleX = 1f - searchBarFraction * 0.16f
                        scaleY = 1f - searchBarFraction * 0.12f
                    }
                    .shadow(
                        elevation = if (lowPowerMode) 6.dp else 18.dp,
                        shape = RoundedCornerShape(999.dp),
                        ambientColor = Color(0x330F172A),
                        spotColor = Color(0x280F172A)
                    )
                    .clip(RoundedCornerShape(999.dp))
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(
                                Color.White.copy(alpha = 0.84f),
                                Color(0xFFF1F5FD).copy(alpha = 0.78f)
                            )
                        )
                    )
                    .border(
                        width = 1.dp,
                        brush = Brush.verticalGradient(
                            listOf(
                                Color.White.copy(alpha = 0.95f),
                                Color(0xFFD5E1F2).copy(alpha = 0.6f)
                            )
                        ),
                        shape = RoundedCornerShape(999.dp)
                    )
            )
        }

        // 2. Liquid Glass Droplet + Search Orb metaball layer (AGSL API 33+ or Canvas fallback API 30-32)
        if (dockWidthPx > 10f && pillAlpha > 0.01f) {
            Canvas(
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer { alpha = pillAlpha }
            ) {
                if (useAgsl && metaballShader != null && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    metaballShader.setFloatUniform("uResolution", size.width, size.height)
                    metaballShader.setFloatUniform("uDropCenter", dropCenterX, dropCenterY)
                    metaballShader.setFloatUniform("uDropHalfSize", dropHalfW, dropHalfH)
                    metaballShader.setFloatUniform("uDropRadius", dropRadius)
                    metaballShader.setFloatUniform("uSearchCenter", searchCenterX, searchCenterY)
                    metaballShader.setFloatUniform("uSearchRadius", searchRadius)
                    metaballShader.setFloatUniform("uMergeSmooth", mergeSmoothPx)
                    metaballShader.setFloatUniform("uIntensity", glassIntensity)
                    metaballShader.setFloatUniform("uChromatic", chromaticStrength)
                    metaballShader.setFloatUniform("uVelocityX", dragVelocity)
                    metaballShader.setFloatUniform("uTime", 0f)
                    drawRect(brush = ShaderBrush(metaballShader))
                } else {
                    // Android 11–12 & low-power fallback: frosted droplet + chromatic border + metaball neck bridge
                    val dropTopLeft = Offset(dropCenterX - dropHalfW, dropCenterY - dropHalfH)
                    val dropSize = Size(dropHalfW * 2f, dropHalfH * 2f)

                    // Draw liquid neck bridge when near the search button
                    if (mergeSmoothPx > 1f) {
                        val bridgeX1 = dropCenterX + dropHalfW * 0.55f
                        val bridgeX2 = searchCenterX - searchRadius * 0.55f
                        val midX = (bridgeX1 + bridgeX2) * 0.5f
                        val neckHalf = (mergeSmoothPx * 0.65f).coerceIn(4f, searchRadius * 0.62f)
                        val neckPath = Path().apply {
                            moveTo(bridgeX1, dropCenterY - dropHalfH * 0.62f)
                            quadraticTo(midX, dropCenterY - neckHalf * 0.35f, bridgeX2, searchCenterY - searchRadius * 0.62f)
                            lineTo(bridgeX2, searchCenterY + searchRadius * 0.62f)
                            quadraticTo(midX, dropCenterY + neckHalf * 0.35f, bridgeX1, dropCenterY + dropHalfH * 0.62f)
                            close()
                        }
                        drawPath(neckPath, Color.White.copy(alpha = 0.72f * glassIntensity))
                    }

                    // Droplet frosted fill
                    drawRoundRect(
                        brush = Brush.verticalGradient(
                            colors = listOf(
                                Color.White.copy(alpha = 0.88f),
                                Color(0xFFE9F2FF).copy(alpha = 0.66f)
                            ),
                            startY = dropTopLeft.y,
                            endY = dropTopLeft.y + dropSize.height
                        ),
                        topLeft = dropTopLeft,
                        size = dropSize,
                        cornerRadius = CornerRadius(dropRadius, dropRadius)
                    )

                    // Rainbow chromatic dispersion border
                    if (chromaticStrength > 0.05f && !lowPowerMode) {
                        drawRoundRect(
                            brush = Brush.sweepGradient(
                                colors = rainbowColors,
                                center = Offset(dropCenterX, dropCenterY)
                            ),
                            topLeft = dropTopLeft,
                            size = dropSize,
                            cornerRadius = CornerRadius(dropRadius, dropRadius),
                            style = Stroke(width = with(density) { 1.8.dp.toPx() }),
                            alpha = 0.75f * chromaticStrength
                        )
                    } else {
                        drawRoundRect(
                            color = GlassPalette.AccentBlue.copy(alpha = 0.25f),
                            topLeft = dropTopLeft,
                            size = dropSize,
                            cornerRadius = CornerRadius(dropRadius, dropRadius),
                            style = Stroke(width = with(density) { 1.2.dp.toPx() })
                        )
                    }

                    // Search orb frosted circle
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(
                                Color.White.copy(alpha = 0.94f),
                                Color(0xFFEBF2FC).copy(alpha = 0.78f)
                            ),
                            center = Offset(searchCenterX - searchRadius * 0.25f, searchCenterY - searchRadius * 0.25f),
                            radius = searchRadius * 1.4f
                        ),
                        radius = searchRadius,
                        center = Offset(searchCenterX, searchCenterY)
                    )
                    drawCircle(
                        color = Color.White.copy(alpha = 0.92f),
                        radius = searchRadius - 0.5f,
                        center = Offset(searchCenterX, searchCenterY),
                        style = Stroke(width = with(density) { 1.2.dp.toPx() })
                    )
                }
            }
        }

        // 3. Tab icons & labels (with real AGSL lens refraction + magnification on Android 13+!)
        if (pillAlpha > 0.01f) {
            Row(
                modifier = Modifier
                    .width(with(density) { pillWidthPx.toDp() })
                    .height(pillHeightDp)
                    .align(Alignment.CenterStart)
                    .padding(horizontal = 5.dp)
                    .graphicsLayer {
                        alpha = pillAlpha
                        if (useAgsl && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                            renderEffect = LiquidGlassShaders.createRefractionEffect(
                                centerX = dropCenterX - pillPadPx,
                                centerY = dropCenterY,
                                halfW = dropHalfW,
                                halfH = dropHalfH,
                                radius = dropRadius,
                                magnify = if (isDragging) 1.2f else 0.85f,
                                chromatic = chromaticStrength
                            ).asComposeRenderEffect()
                        }
                    }
                    .pointerInput(tabSlotW, tabs.size) {
                        detectHorizontalDragGestures(
                            onDragStart = { offset ->
                                isDragging = true
                                dragVelocity = 0f
                                val idx = ((offset.x / tabSlotW) - 0.5f).coerceIn(0f, 3.65f)
                                scope.launch { dropPos.snapTo(idx) }
                            },
                            onHorizontalDrag = { change, dragAmount ->
                                change.consume()
                                val deltaIdx = dragAmount / tabSlotW
                                dragVelocity = deltaIdx * 18f
                                val next = (dropPos.value + deltaIdx).coerceIn(-0.08f, 3.72f)
                                scope.launch { dropPos.snapTo(next) }
                            },
                            onDragEnd = {
                                val snapped = dropPos.value.roundToInt().coerceIn(0, tabs.lastIndex)
                                isDragging = false
                                dragVelocity = 0f
                                onSelectTab(tabs[snapped])
                                scope.launch {
                                    dropPos.animateTo(
                                        targetValue = snapped.toFloat(),
                                        animationSpec = spring(
                                            dampingRatio = 0.58f,
                                            stiffness = Spring.StiffnessMediumLow
                                        )
                                    )
                                }
                            },
                            onDragCancel = {
                                isDragging = false
                                dragVelocity = 0f
                                scope.launch {
                                    dropPos.animateTo(
                                        selectedTab.ordinal.toFloat(),
                                        spring(dampingRatio = 0.65f, stiffness = Spring.StiffnessMediumLow)
                                    )
                                }
                            }
                        )
                    },
                verticalAlignment = Alignment.CenterVertically
            ) {
                tabs.forEachIndexed { idx, tab ->
                    val dist = abs(dropPos.value - idx)
                    val focus = (1f - dist).coerceIn(0f, 1f)
                    val iconScale = 1f + focus * 0.14f
                    val tint = if (focus > 0.45f) GlassPalette.AccentBlue else GlassPalette.TextPrimary.copy(alpha = 0.72f)

                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .clip(RoundedCornerShape(999.dp))
                            .clickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null
                            ) { onSelectTab(tab) },
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        Icon(
                            imageVector = tab.icon,
                            contentDescription = tab.labelVi,
                            tint = tint,
                            modifier = Modifier
                                .size(22.dp)
                                .graphicsLayer {
                                    scaleX = iconScale
                                    scaleY = iconScale
                                }
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = tab.labelVi,
                            fontSize = 10.5.sp,
                            fontWeight = if (focus > 0.5f) FontWeight.SemiBold else FontWeight.Medium,
                            color = tint,
                            maxLines = 1,
                            modifier = Modifier.graphicsLayer {
                                scaleX = 1f + focus * 0.06f
                                scaleY = 1f + focus * 0.06f
                            }
                        )
                    }
                }
            }
        }

        // 4. Morphing Search Orb → Full Search Bar with Close Button
        val morphedWidthDp = with(density) {
            val w = searchOrbSizePx + (dockWidthPx - searchOrbSizePx) * searchBarFraction
            max(w, searchOrbSizePx).toDp()
        }

        Box(
            modifier = Modifier
                .align(Alignment.CenterEnd)
                .width(morphedWidthDp)
                .height(if (searchExpanded) pillHeightDp else searchOrbSizeDp)
                .then(
                    if (searchExpanded) {
                        Modifier
                            .shadow(16.dp, RoundedCornerShape(999.dp), ambientColor = Color(0x330F172A))
                            .clip(RoundedCornerShape(999.dp))
                            .background(Color.White.copy(alpha = 0.94f))
                            .border(1.dp, Color.White, RoundedCornerShape(999.dp))
                    } else {
                        Modifier
                            .clip(CircleShape)
                            .clickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null
                            ) { onSearchExpandedChange(true) }
                    }
                ),
            contentAlignment = Alignment.Center
        ) {
            if (!searchExpanded) {
                Icon(
                    imageVector = Icons.Rounded.Search,
                    contentDescription = "Tìm kiếm",
                    tint = GlassPalette.TextPrimary,
                    modifier = Modifier.size(24.dp)
                )
            } else {
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 18.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Search,
                        contentDescription = null,
                        tint = GlassPalette.AccentBlue,
                        modifier = Modifier.size(22.dp)
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
                        if (searchQuery.isEmpty()) {
                            Text(
                                text = "Tìm cài đặt, log, canh toạ độ...",
                                color = GlassPalette.TextMuted,
                                fontSize = 14.sp
                            )
                        }
                        BasicTextField(
                            value = searchQuery,
                            onValueChange = onSearchQueryChange,
                            singleLine = true,
                            textStyle = TextStyle(
                                color = GlassPalette.TextPrimary,
                                fontSize = 15.sp,
                                fontWeight = FontWeight.Medium
                            ),
                            cursorBrush = SolidColor(GlassPalette.AccentBlue),
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    Box(
                        modifier = Modifier
                            .size(34.dp)
                            .clip(CircleShape)
                            .background(Color(0xFFEFF3F9))
                            .clickable {
                                onSearchQueryChange("")
                                onSearchExpandedChange(false)
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = "Đóng tìm kiếm",
                            tint = GlassPalette.TextPrimary,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }
        }
    }
}
