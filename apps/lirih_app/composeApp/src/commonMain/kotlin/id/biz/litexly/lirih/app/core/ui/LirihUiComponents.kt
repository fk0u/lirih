package id.biz.litexly.lirih.app.core.ui

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import id.biz.litexly.lirih.app.core.theme.LocalLirihColors

/** Soft ambient top wash using official Lirih lavender + mint tokens. */
@Composable
fun LirihAmbientSurface(
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    val ext = LocalLirihColors.current
    val base = MaterialTheme.colorScheme.surface
    Box(
        modifier = modifier.fillMaxSize().background(base),
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            drawRect(
                brush =
                    Brush.radialGradient(
                        colors = listOf(ext.ambientLavender.copy(alpha = 0.72f), Color.Transparent),
                        center = Offset(size.width * 0.22f, 0f),
                        radius = size.width * 0.85f,
                    ),
            )
            drawRect(
                brush =
                    Brush.radialGradient(
                        colors = listOf(ext.ambientMint.copy(alpha = 0.55f), Color.Transparent),
                        center = Offset(size.width * 0.85f, size.height * 0.08f),
                        radius = size.width * 0.58f,
                    ),
            )
        }
        content()
    }
}

/** Crisp 44dp circular hairline icon button used across top bars. */
@Composable
fun CircleIconButton(
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    size: Dp = 44.dp,
    icon: @Composable () -> Unit,
) {
    val ext = LocalLirihColors.current
    Surface(
        onClick = onClick,
        shape = CircleShape,
        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.92f),
        border = BorderStroke(1.dp, ext.hairline),
        modifier = modifier.size(size).semantics { this.contentDescription = contentDescription },
    ) {
        Box(contentAlignment = Alignment.Center) {
            icon()
        }
    }
}

/**
 * Animated Lirih brand orb/seal recreated from `assets/brand/app-icon.svg` and
 * `assets/brand/logo-mark.svg`, optimized for **60 fps zero-allocation rendering**:
 * - Scalloped seal path is cached once inside `Box`/`Canvas` (zero per-frame Path churn)
 * - Rotation & breathing pulse run purely on GPU `graphicsLayer`
 * - Floating orbital halo ring & sparkle dots give expressive kinetic feel
 */
@Composable
fun LirihOrb(
    size: Dp,
    modifier: Modifier = Modifier,
) {
    val ext = LocalLirihColors.current
    val infinite = rememberInfiniteTransition(label = "lirih-orb")
    val spin by infinite.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec =
            infiniteRepeatable(
                animation = tween(durationMillis = 16000, easing = LinearEasing),
                repeatMode = RepeatMode.Restart,
            ),
        label = "orb-spin",
    )
    val pulse by infinite.animateFloat(
        initialValue = 0.94f,
        targetValue = 1.06f,
        animationSpec =
            infiniteRepeatable(
                animation = tween(durationMillis = 2400, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Reverse,
            ),
        label = "orb-pulse",
    )
    val cachedSealPath = remember { Path() }

    Box(modifier = modifier.size(size), contentAlignment = Alignment.Center) {
        // GPU-accelerated soft lavender breathing halo + orbital ring
        Canvas(
            modifier =
                Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        scaleX = pulse
                        scaleY = pulse
                        rotationZ = -spin * 0.5f
                    },
        ) {
            val cx = this.size.width / 2f
            val cy = this.size.height / 2f
            val r = minOf(this.size.width, this.size.height) * 0.49f
            drawCircle(
                brush =
                    Brush.radialGradient(
                        colors = listOf(ext.orbLight.copy(alpha = 0.50f), Color.Transparent),
                        center = Offset(cx, cy),
                        radius = r,
                    ),
                radius = r,
                center = Offset(cx, cy),
            )
            // Subtle floating orbital sparkle dots
            drawCircle(
                color = ext.orbLight,
                radius = r * 0.08f,
                center = Offset(cx + r * 0.88f, cy - r * 0.10f),
            )
            drawCircle(
                color = ext.ambientMint.copy(alpha = 0.95f),
                radius = r * 0.06f,
                center = Offset(cx - r * 0.85f, cy + r * 0.25f),
            )
        }

        // GPU-rotated 12-lobe scalloped brand seal (path built only once per size change)
        Canvas(
            modifier =
                Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        rotationZ = spin
                        scaleX = 0.96f + (pulse - 0.94f) * 0.35f
                        scaleY = 0.96f + (pulse - 0.94f) * 0.35f
                    },
        ) {
            val w = this.size.width
            val h = this.size.height
            val cx = w / 2f
            val cy = h / 2f
            val baseR = minOf(w, h) * 0.41f
            cachedSealPath.reset()
            val steps = 72
            val lobes = 12.0
            for (i in 0..steps) {
                val theta = (i.toDouble() / steps.toDouble()) * 2.0 * kotlin.math.PI
                val wobble = kotlin.math.cos(lobes * theta).toFloat()
                val rad = baseR * (1.0f + 0.08f * wobble)
                val px = cx + kotlin.math.cos(theta).toFloat() * rad
                val py = cy + kotlin.math.sin(theta).toFloat() * rad
                if (i == 0) cachedSealPath.moveTo(px, py) else cachedSealPath.lineTo(px, py)
            }
            cachedSealPath.close()

            clipPath(cachedSealPath) {
                drawRect(
                    brush =
                        Brush.linearGradient(
                            colors = listOf(ext.orbLight, ext.orbMid, ext.orbDeep),
                            start = Offset(0f, 0f),
                            end = Offset(w, h),
                        ),
                )
                drawCircle(
                    brush =
                        Brush.radialGradient(
                            colors = listOf(Color.White.copy(alpha = 0.34f), Color.Transparent),
                            center = Offset(w * 0.34f, h * 0.24f),
                            radius = baseR * 0.92f,
                        ),
                )
            }
        }

        // Upright stationary official Lirih speech-bubble + keyhole emblem centered inside
        Canvas(modifier = Modifier.size(size * 0.48f)) {
            drawLirihMarkPaths(
                left = 0f,
                top = 0f,
                size = this.size.minDimension,
                bubbleColor = Color.White,
                keyholeColor = ext.orbMid,
            )
        }
    }
}

/** Exact vector paths from `assets/brand/logo-mark.svg` (96×96 viewBox). */
private fun androidx.compose.ui.graphics.drawscope.DrawScope.drawLirihMarkPaths(
    left: Float,
    top: Float,
    size: Float,
    bubbleColor: Color,
    keyholeColor: Color,
) {
    fun x(v: Float): Float = left + (v / 96f) * size

    fun y(v: Float): Float = top + (v / 96f) * size

    val bubble =
        Path().apply {
            moveTo(x(48f), y(8f))
            cubicTo(x(70.1f), y(8f), x(88f), y(24.1f), x(88f), y(44f))
            cubicTo(x(88f), y(63.9f), x(70.1f), y(80f), x(48f), y(80f))
            cubicTo(x(42.4f), y(80f), x(37.1f), y(79f), x(32.3f), y(77.1f))
            lineTo(x(14.6f), y(85.6f))
            cubicTo(x(12.5f), y(86.6f), x(10.3f), y(84.5f), x(11.2f), y(82.4f))
            lineTo(x(17.3f), y(67.8f))
            cubicTo(x(11.8f), y(61.4f), x(8f), y(53.1f), x(8f), y(44f))
            cubicTo(x(8f), y(24.1f), x(25.9f), y(8f), x(48f), y(8f))
            close()
        }
    drawPath(bubble, color = bubbleColor)

    val keyholeHeadR = (11.5f / 96f) * size
    drawCircle(
        color = keyholeColor,
        radius = keyholeHeadR,
        center = Offset(x(48f), y(38f)),
    )
    val keyholeStem =
        Path().apply {
            moveTo(x(41.7f), y(44f))
            lineTo(x(54.3f), y(44f))
            lineTo(x(56.1f), y(61f))
            cubicTo(x(56.1f), y(62.7f), x(55f), y(64f), x(53.5f), y(64f))
            lineTo(x(42.5f), y(64f))
            cubicTo(x(41f), y(64f), x(39.9f), y(62.7f), x(39.9f), y(61f))
            close()
        }
    drawPath(keyholeStem, color = keyholeColor)
}

/**
 * Interactive animated Vault Insights card with:
 * - Spring-animated activity bar graph (7 buckets)
 * - Tappable animated smart-folder distribution bars (filters Home grid)
 */
@Composable
fun VaultInsightsCard(
    folderCounts: Map<String, Int>,
    selectedFolder: String?,
    activityBars: List<Int>,
    topTopics: List<String> = emptyList(),
    insightCaption: String? = null,
    onSelectFolder: (String?) -> Unit,
    onAutoSort: (() -> Unit)? = null,
    onSelectTopic: ((String) -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    val ext = LocalLirihColors.current
    var revealed by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { revealed = true }

    val totalNotes = folderCounts.values.sum()
    val maxBar = (activityBars.maxOrNull() ?: 1).coerceAtLeast(1)
    val maxFolder = (folderCounts.values.maxOrNull() ?: 1).coerceAtLeast(1)
    val palette =
        listOf(
            Color(0xFF5B3CC4), // Primary violet
            Color(0xFF1E6A3F), // Success forest
            Color(0xFF9A4523), // Tertiary terracotta
            Color(0xFF7B61D9), // Soft violet
            Color(0xFF5F5C71), // Secondary slate
            Color(0xFF4520AC), // Deep violet
            Color(0xFF79757F), // Outline neutral
        )

    HairlineCard(backgroundColor = MaterialTheme.colorScheme.surface, modifier = modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column {
                    Text("Vault Insights", style = MaterialTheme.typography.titleSmall)
                    Text(
                        text = insightCaption ?: "$totalNotes notes across ${folderCounts.size} smart folders",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    if (onAutoSort != null && totalNotes > 0) {
                        Text(
                            text = "Auto-Sort",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.primary,
                            modifier =
                                Modifier
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(MaterialTheme.colorScheme.primaryContainer)
                                    .clickable(onClick = onAutoSort)
                                    .padding(horizontal = 10.dp, vertical = 6.dp),
                        )
                    }
                    if (selectedFolder != null) {
                        Text(
                            text = "Clear",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.secondary,
                            modifier = Modifier.clip(RoundedCornerShape(8.dp)).clickable { onSelectFolder(null) }.padding(6.dp),
                        )
                    }
                }
            }

            // Animated 7-bucket activity sparkbars
            Row(
                modifier = Modifier.fillMaxWidth().height(54.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.Bottom,
            ) {
                activityBars.forEachIndexed { idx, value ->
                    val target = if (revealed) (value.toFloat() / maxBar.toFloat()).coerceIn(0.14f, 1f) else 0.05f
                    val animatedHeight by animateFloatAsState(
                        targetValue = target,
                        animationSpec =
                            spring(
                                dampingRatio = Spring.DampingRatioMediumBouncy,
                                stiffness = Spring.StiffnessLow,
                            ),
                        label = "activity-bar-$idx",
                    )
                    Box(
                        modifier =
                            Modifier
                                .weight(1f)
                                .height((50f * animatedHeight).dp)
                                .clip(RoundedCornerShape(6.dp))
                                .background(
                                    if (idx == activityBars.lastIndex) {
                                        MaterialTheme.colorScheme.primary
                                    } else {
                                        MaterialTheme.colorScheme.primary.copy(alpha = 0.28f)
                                    },
                                ),
                    )
                }
            }

            // Animated tappable smart-folder distribution bars
            if (folderCounts.isNotEmpty()) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    folderCounts.entries.take(5).forEachIndexed { idx, (folder, count) ->
                        val isSelected = selectedFolder == folder
                        val target = if (revealed) (count.toFloat() / maxFolder.toFloat()).coerceIn(0.08f, 1f) else 0f
                        val animFrac by animateFloatAsState(
                            targetValue = target,
                            animationSpec =
                                tween(
                                    durationMillis = 520 + (idx * 90),
                                    easing = FastOutSlowInEasing,
                                ),
                            label = "folder-bar-$folder",
                        )
                        val barColor = palette[idx % palette.size]
                        Column(
                            modifier =
                                Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(if (isSelected) ext.ambientLavender.copy(alpha = 0.55f) else Color.Transparent)
                                    .clickable { onSelectFolder(if (isSelected) null else folder) }
                                    .padding(horizontal = 6.dp, vertical = 4.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Text(
                                    text = folder,
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                )
                                Text(
                                    text = "$count",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            Box(
                                modifier =
                                    Modifier
                                        .fillMaxWidth()
                                        .height(6.dp)
                                        .clip(RoundedCornerShape(3.dp))
                                        .background(ext.cardMuted),
                            ) {
                                Box(
                                    modifier =
                                        Modifier
                                            .fillMaxWidth(animFrac)
                                            .height(6.dp)
                                            .clip(RoundedCornerShape(3.dp))
                                            .background(barColor),
                                )
                            }
                        }
                    }
                }
            }

            // Trending local NLP topic chips (tap to search/filter locally)
            if (topTopics.isNotEmpty() && onSelectTopic != null) {
                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    topTopics.forEach { topic ->
                        Text(
                            text = "#$topic",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier =
                                Modifier
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.72f))
                                    .clickable { onSelectTopic(topic) }
                                    .padding(horizontal = 10.dp, vertical = 5.dp),
                        )
                    }
                }
            }
        }
    }
}

/**
 * Floating pill bottom navigation bar matching reference #1 & #2:
 * `Home` | centered blue glossy `LirihOrb` (Quick Hub / Search) | `Settings`.
 */
@Composable
fun FloatingPillNavBar(
    isHomeSelected: Boolean,
    onHomeClick: () -> Unit,
    onOrbClick: () -> Unit,
    onSettingsClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val ext = LocalLirihColors.current
    val activeColor = MaterialTheme.colorScheme.onSurface
    val inactiveColor = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.65f)

    Box(
        modifier = modifier.fillMaxWidth().padding(bottom = 12.dp),
        contentAlignment = Alignment.Center,
    ) {
        Surface(
            shape = RoundedCornerShape(38.dp),
            color = MaterialTheme.colorScheme.surface.copy(alpha = 0.96f),
            border = BorderStroke(1.dp, ext.hairline),
            modifier =
                Modifier
                    .shadow(
                        elevation = 16.dp,
                        shape = RoundedCornerShape(38.dp),
                        ambientColor = Color.Black.copy(alpha = 0.08f),
                        spotColor = Color.Black.copy(alpha = 0.10f),
                    ),
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 24.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(26.dp),
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier =
                        Modifier
                            .clip(RoundedCornerShape(16.dp))
                            .clickable(onClick = onHomeClick)
                            .padding(horizontal = 10.dp, vertical = 4.dp),
                ) {
                    LirihHomeIcon(
                        color = if (isHomeSelected) activeColor else inactiveColor,
                        filled = isHomeSelected,
                        modifier = Modifier.size(22.dp),
                    )
                    Spacer(modifier = Modifier.height(3.dp))
                    Text(
                        text = "Home",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = if (isHomeSelected) FontWeight.SemiBold else FontWeight.Medium,
                        color = if (isHomeSelected) activeColor else inactiveColor,
                    )
                }

                Box(
                    modifier =
                        Modifier
                            .size(50.dp)
                            .clip(CircleShape)
                            .clickable(onClick = onOrbClick)
                            .semantics { contentDescription = "Quick capture and search" },
                    contentAlignment = Alignment.Center,
                ) {
                    LirihOrb(size = 46.dp)
                }

                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier =
                        Modifier
                            .clip(RoundedCornerShape(16.dp))
                            .clickable(onClick = onSettingsClick)
                            .padding(horizontal = 10.dp, vertical = 4.dp),
                ) {
                    LirihSettingsIcon(
                        color = if (!isHomeSelected) activeColor else inactiveColor,
                        modifier = Modifier.size(22.dp),
                    )
                    Spacer(modifier = Modifier.height(3.dp))
                    Text(
                        text = "Settings",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = if (!isHomeSelected) FontWeight.SemiBold else FontWeight.Medium,
                        color = if (!isHomeSelected) activeColor else inactiveColor,
                    )
                }
            }
        }
    }
}

/** Official Lirih brand mark from `assets/brand/logo-mark.svg`. */
@Composable
fun LirihLogoMark(
    modifier: Modifier = Modifier,
    color: Color = MaterialTheme.colorScheme.primary,
) {
    val keyholeColor = MaterialTheme.colorScheme.onPrimary
    Canvas(modifier = modifier.size(22.dp)) {
        drawLirihMarkPaths(
            left = 0f,
            top = 0f,
            size = size.minDimension,
            bubbleColor = color,
            keyholeColor = keyholeColor,
        )
    }
}

@Composable
fun LirihHomeIcon(
    color: Color,
    filled: Boolean,
    modifier: Modifier = Modifier,
) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val house =
            Path().apply {
                moveTo(w * 0.14f, h * 0.44f)
                lineTo(w * 0.50f, h * 0.14f)
                lineTo(w * 0.86f, h * 0.44f)
                lineTo(w * 0.86f, h * 0.86f)
                lineTo(w * 0.14f, h * 0.86f)
                close()
            }
        if (filled) {
            drawPath(house, color = color)
            drawCircle(color = Color.White, radius = w * 0.10f, center = Offset(w * 0.50f, h * 0.58f))
        } else {
            drawPath(house, color = color, style = Stroke(width = w * 0.085f, join = StrokeJoin.Round, cap = StrokeCap.Round))
            drawCircle(color = color, radius = w * 0.08f, center = Offset(w * 0.50f, h * 0.60f))
        }
    }
}

@Composable
fun LirihSettingsIcon(
    color: Color,
    modifier: Modifier = Modifier,
) {
    Canvas(modifier = modifier) {
        val cx = size.width / 2f
        val cy = size.height / 2f
        val outerR = size.minDimension * 0.34f
        val stroke = Stroke(width = size.minDimension * 0.085f, cap = StrokeCap.Round)
        drawCircle(color = color, radius = outerR, style = stroke)
        drawCircle(color = color, radius = size.minDimension * 0.14f, style = stroke)
        for (i in 0 until 8) {
            val angle = i * (kotlin.math.PI / 4.0)
            val cos = kotlin.math.cos(angle).toFloat()
            val sin = kotlin.math.sin(angle).toFloat()
            drawLine(
                color = color,
                start = Offset(cx + cos * (outerR * 0.98f), cy + sin * (outerR * 0.98f)),
                end = Offset(cx + cos * (outerR * 1.32f), cy + sin * (outerR * 1.32f)),
                strokeWidth = size.minDimension * 0.095f,
                cap = StrokeCap.Round,
            )
        }
    }
}

@Composable
fun LirihBackIcon(
    color: Color = MaterialTheme.colorScheme.onSurface,
    modifier: Modifier = Modifier,
) {
    Canvas(modifier = modifier.size(18.dp)) {
        val path =
            Path().apply {
                moveTo(size.width * 0.66f, size.height * 0.18f)
                lineTo(size.width * 0.30f, size.height * 0.50f)
                lineTo(size.width * 0.66f, size.height * 0.82f)
            }
        drawPath(path, color = color, style = Stroke(width = size.minDimension * 0.11f, cap = StrokeCap.Round, join = StrokeJoin.Round))
    }
}

@Composable
fun LirihComposeIcon(
    color: Color = MaterialTheme.colorScheme.onSurface,
    modifier: Modifier = Modifier,
) {
    Canvas(modifier = modifier.size(19.dp)) {
        val s = size.minDimension
        val stroke = Stroke(width = s * 0.09f, cap = StrokeCap.Round, join = StrokeJoin.Round)
        drawLine(color, Offset(s * 0.24f, s * 0.76f), Offset(s * 0.76f, s * 0.24f), strokeWidth = s * 0.09f, cap = StrokeCap.Round)
        drawLine(color, Offset(s * 0.64f, s * 0.16f), Offset(s * 0.84f, s * 0.36f), strokeWidth = s * 0.09f, cap = StrokeCap.Round)
        val tip =
            Path().apply {
                moveTo(s * 0.16f, s * 0.84f)
                lineTo(s * 0.36f, s * 0.80f)
                lineTo(s * 0.20f, s * 0.64f)
                close()
            }
        drawPath(tip, color = color, style = stroke)
    }
}

@Composable
fun LirihDeviceIcon(
    color: Color = MaterialTheme.colorScheme.onSurface,
    modifier: Modifier = Modifier,
) {
    Canvas(modifier = modifier.size(19.dp)) {
        val s = size.minDimension
        drawRoundRect(
            color = color,
            topLeft = Offset(s * 0.24f, s * 0.12f),
            size = Size(s * 0.52f, s * 0.76f),
            cornerRadius = CornerRadius(s * 0.10f, s * 0.10f),
            style = Stroke(width = s * 0.09f),
        )
        drawCircle(color = color, radius = s * 0.05f, center = Offset(s * 0.50f, s * 0.74f))
    }
}

@Composable
fun LirihShareIcon(
    color: Color = MaterialTheme.colorScheme.onSurface,
    modifier: Modifier = Modifier,
) {
    Canvas(modifier = modifier.size(18.dp)) {
        val s = size.minDimension
        val stroke = Stroke(width = s * 0.095f, cap = StrokeCap.Round, join = StrokeJoin.Round)
        drawLine(color, Offset(s * 0.50f, s * 0.62f), Offset(s * 0.50f, s * 0.16f), strokeWidth = s * 0.095f, cap = StrokeCap.Round)
        val arrow =
            Path().apply {
                moveTo(s * 0.30f, s * 0.34f)
                lineTo(s * 0.50f, s * 0.14f)
                lineTo(s * 0.70f, s * 0.34f)
            }
        drawPath(arrow, color = color, style = stroke)
        val tray =
            Path().apply {
                moveTo(s * 0.18f, s * 0.56f)
                lineTo(s * 0.18f, s * 0.82f)
                lineTo(s * 0.82f, s * 0.82f)
                lineTo(s * 0.82f, s * 0.56f)
            }
        drawPath(tray, color = color, style = stroke)
    }
}

@Composable
fun LirihFolderBadge(
    title: String,
    countLabel: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val ext = LocalLirihColors.current
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(18.dp),
        color = if (selected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, if (selected) MaterialTheme.colorScheme.secondary else ext.hairline),
        modifier = modifier,
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Box(
                modifier =
                    Modifier
                        .size(28.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(if (selected) MaterialTheme.colorScheme.primary.copy(alpha = 0.14f) else ext.cardMuted),
                contentAlignment = Alignment.Center,
            ) {
                Canvas(modifier = Modifier.size(14.dp)) {
                    drawRoundRect(
                        color = if (selected) Color(0xFF5B3CC4) else Color(0xFF48454F),
                        topLeft = Offset(0f, size.height * 0.25f),
                        size = Size(size.width, size.height * 0.65f),
                        cornerRadius = CornerRadius(2f, 2f),
                        style = Stroke(width = 1.6f),
                    )
                    drawLine(
                        color = if (selected) Color(0xFF5B3CC4) else Color(0xFF48454F),
                        start = Offset(0f, size.height * 0.25f),
                        end = Offset(size.width * 0.45f, size.height * 0.25f),
                        strokeWidth = 2.6f,
                        cap = StrokeCap.Round,
                    )
                }
            }
            Column {
                Text(text = title, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurface)
                Text(text = countLabel, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

/** Crisp pill metadata chip used on the Note Detail screen. */
@Composable
fun MetadataChip(
    label: String,
    containerColor: Color,
    contentColor: Color,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier =
            modifier
                .clip(RoundedCornerShape(8.dp))
                .background(containerColor)
                .padding(horizontal = 8.dp, vertical = 4.dp),
    ) {
        Text(text = label, style = MaterialTheme.typography.labelSmall, color = contentColor)
    }
}

/** Circular back header row shared by Note Editor, Quick Hub, Settings, Pairing, etc. */
@Composable
fun SubScreenHeader(
    title: String,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    trailing: (@Composable () -> Unit)? = null,
) {
    Row(
        modifier = modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        CircleIconButton(contentDescription = "Back", onClick = onBack) {
            LirihBackIcon()
        }
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.weight(1f),
        )
        if (trailing != null) {
            trailing()
        } else {
            Spacer(modifier = Modifier.width(4.dp))
        }
    }
}

/** Hairline-bordered rounded card helper. */
@Composable
fun HairlineCard(
    modifier: Modifier = Modifier,
    backgroundColor: Color = MaterialTheme.colorScheme.surface,
    onClick: (() -> Unit)? = null,
    content: @Composable () -> Unit,
) {
    val ext = LocalLirihColors.current
    val shape = RoundedCornerShape(20.dp)
    if (onClick != null) {
        Surface(
            onClick = onClick,
            shape = shape,
            color = backgroundColor,
            border = BorderStroke(1.dp, ext.hairline),
            modifier = modifier,
            content = content,
        )
    } else {
        Box(
            modifier =
                modifier
                    .clip(shape)
                    .background(backgroundColor)
                    .border(1.dp, ext.hairline, shape),
        ) {
            content()
        }
    }
}
