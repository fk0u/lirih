package id.biz.litexly.lirih.app.core.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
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
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import id.biz.litexly.lirih.app.core.theme.LocalLirihColors

/** Soft ambient top wash matching the reference screenshots (mint + sky blue). */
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
                        colors = listOf(ext.ambientMint, Color.Transparent),
                        center = Offset(size.width * 0.58f, 0f),
                        radius = size.width * 0.85f,
                    ),
            )
            drawRect(
                brush =
                    Brush.radialGradient(
                        colors = listOf(ext.ambientBlue, Color.Transparent),
                        center = Offset(size.width * 0.15f, size.height * 0.08f),
                        radius = size.width * 0.55f,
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

/** Glossy layered blue wave orb inspired by the reference center action button. */
@Composable
fun LirihOrb(
    size: Dp,
    modifier: Modifier = Modifier,
) {
    val ext = LocalLirihColors.current
    Canvas(modifier = modifier.size(size)) {
        val w = this.size.width
        val h = this.size.height
        val r = minOf(w, h) / 2f
        val circlePath =
            Path().apply {
                addOval(
                    androidx.compose.ui.geometry
                        .Rect(0f, 0f, w, h),
                )
            }
        clipPath(circlePath) {
            drawRect(
                brush =
                    Brush.linearGradient(
                        colors = listOf(ext.orbLight, ext.orbMid, ext.orbDeep),
                        start = Offset(0f, 0f),
                        end = Offset(w, h),
                    ),
            )
            val wave1 =
                Path().apply {
                    moveTo(-w * 0.1f, h * 0.62f)
                    cubicTo(w * 0.25f, h * 0.20f, w * 0.58f, h * 0.85f, w * 1.1f, h * 0.36f)
                    lineTo(w * 1.1f, h * 1.1f)
                    lineTo(-w * 0.1f, h * 1.1f)
                    close()
                }
            drawPath(
                path = wave1,
                brush =
                    Brush.verticalGradient(
                        colors = listOf(Color.White.copy(alpha = 0.72f), ext.orbDeep.copy(alpha = 0.85f)),
                    ),
            )
            val wave2 =
                Path().apply {
                    moveTo(-w * 0.1f, h * 0.34f)
                    cubicTo(w * 0.32f, h * 0.08f, w * 0.55f, h * 0.72f, w * 1.1f, h * 0.58f)
                    lineTo(w * 1.1f, -h * 0.1f)
                    lineTo(-w * 0.1f, -h * 0.1f)
                    close()
                }
            drawPath(
                path = wave2,
                brush =
                    Brush.radialGradient(
                        colors = listOf(Color.White.copy(alpha = 0.65f), ext.orbMid.copy(alpha = 0.15f)),
                        center = Offset(w * 0.35f, h * 0.22f),
                        radius = r * 1.2f,
                    ),
            )
            // Soft inner specular rim
            drawCircle(
                color = Color.White.copy(alpha = 0.35f),
                radius = r * 0.94f,
                style = Stroke(width = w * 0.04f),
            )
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

/** Brand mark: crisp minimalist geometric leaf/dot representing Lirih. */
@Composable
fun LirihLogoMark(
    modifier: Modifier = Modifier,
    color: Color = MaterialTheme.colorScheme.onSurface,
) {
    Canvas(modifier = modifier.size(22.dp)) {
        val w = size.width
        val h = size.height
        val path =
            Path().apply {
                moveTo(w * 0.22f, h * 0.14f)
                lineTo(w * 0.50f, h * 0.14f)
                lineTo(w * 0.50f, h * 0.68f)
                lineTo(w * 0.84f, h * 0.68f)
                lineTo(w * 0.84f, h * 0.88f)
                lineTo(w * 0.22f, h * 0.88f)
                close()
            }
        drawPath(path, color = color)
        drawCircle(color = Color(0xFF2F7CF6), radius = w * 0.13f, center = Offset(w * 0.72f, h * 0.30f))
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
                        .background(if (selected) MaterialTheme.colorScheme.secondary.copy(alpha = 0.15f) else ext.cardMuted),
                contentAlignment = Alignment.Center,
            ) {
                Canvas(modifier = Modifier.size(14.dp)) {
                    drawRoundRect(
                        color = if (selected) Color(0xFF2F7CF6) else Color(0xFF3E4047),
                        topLeft = Offset(0f, size.height * 0.25f),
                        size = Size(size.width, size.height * 0.65f),
                        cornerRadius = CornerRadius(2f, 2f),
                        style = Stroke(width = 1.6f),
                    )
                    drawLine(
                        color = if (selected) Color(0xFF2F7CF6) else Color(0xFF3E4047),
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
