/*
 * SPDX-FileCopyrightText: 2026 Fakhri Adi Saputra
 * SPDX-License-Identifier: Apache-2.0
 */

package com.fakhrads.zeroengine.ui.components

import android.view.HapticFeedbackConstants
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.isImeVisible
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.fakhrads.zeroengine.ui.theme.SereneTheme
import kotlinx.coroutines.delay
import kotlin.math.PI
import kotlin.math.roundToInt
import kotlin.math.sin

/** Haptic feedback through the view, which needs no permission. */
@Composable
fun rememberHaptic(): (Int) -> Unit {
    val view = LocalView.current
    return remember(view) { { type: Int -> view.performHapticFeedback(type) } }
}

object Haptic {
    const val CLICK = HapticFeedbackConstants.CONTEXT_CLICK
    const val TOGGLE_ON = HapticFeedbackConstants.TOGGLE_ON
    const val TOGGLE_OFF = HapticFeedbackConstants.TOGGLE_OFF
    const val TICK = HapticFeedbackConstants.CLOCK_TICK
    const val CONFIRM = HapticFeedbackConstants.CONFIRM
}

/** Shrinks a little while pressed, like the tiles in ZeroDolby. */
@Composable
fun Modifier.squishable(enabled: Boolean = true, scaleDown: Float = 0.94f): Modifier {
    var pressed by remember { mutableStateOf(false) }
    val scale by animateFloatAsState(
        targetValue = if (pressed && enabled) scaleDown else 1f,
        animationSpec = spring(Spring.DampingRatioMediumBouncy, Spring.StiffnessMedium),
        label = "squish"
    )
    return this
        .graphicsLayer {
            scaleX = scale
            scaleY = scale
        }
        .pointerInput(enabled) {
            if (!enabled) return@pointerInput
            awaitPointerEventScope {
                while (true) {
                    when (awaitPointerEvent().type) {
                        PointerEventType.Press -> pressed = true
                        PointerEventType.Release, PointerEventType.Exit -> pressed = false
                    }
                }
            }
        }
}

/** Soft circular orb action button used in top bars, matching ZeroDolby. */
@Composable
fun SereneOrbButton(
    icon: ImageVector,
    contentDescription: String?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    tint: Color = MaterialTheme.colorScheme.onSurfaceVariant,
    containerColor: Color = SereneTheme.palette.well
) {
    Surface(
        onClick = onClick,
        modifier = modifier
            .size(40.dp)
            .squishable(scaleDown = 0.92f),
        shape = CircleShape,
        color = containerColor
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(
                imageVector = icon,
                contentDescription = contentDescription,
                tint = tint,
                modifier = Modifier.size(19.dp)
            )
        }
    }
}

/**
 * Three-layer luminous silk ribbon backdrop shared with ZeroDolby.
 * Gently drifts when [active] is true, and settles calmly when inactive.
 */
@Composable
fun SilkWaveBackdrop(
    active: Boolean,
    accentColor: Color,
    modifier: Modifier = Modifier
) {
    val phase = if (active) {
        val transition = rememberInfiniteTransition(label = "silk_waves")
        transition.animateFloat(
            initialValue = 0f,
            targetValue = (2.0 * PI).toFloat(),
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 8500, easing = LinearEasing),
                repeatMode = RepeatMode.Restart
            ),
            label = "silk_phase"
        ).value
    } else {
        0f
    }

    val waveAlpha by animateFloatAsState(
        targetValue = if (active) 1f else 0.20f,
        animationSpec = tween(400),
        label = "silk_alpha"
    )

    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val drift1 = sin(phase) * h * 0.045f
        val drift2 = sin(phase + 2.1f) * h * 0.055f
        val drift3 = sin(phase + 4.2f) * h * 0.035f

        val strokeBrush1 = Brush.horizontalGradient(
            0f to Color.Transparent,
            0.5f to accentColor.copy(alpha = 0.34f * waveAlpha),
            1f to Color.Transparent
        )
        val strokeBrush2 = Brush.horizontalGradient(
            0f to Color.Transparent,
            0.5f to accentColor.copy(alpha = 0.24f * waveAlpha),
            1f to Color.Transparent
        )
        val veilBrush = Brush.horizontalGradient(
            0f to Color.Transparent,
            0.5f to accentColor.copy(alpha = 0.14f * waveAlpha),
            1f to Color.Transparent
        )

        val p1 = Path().apply {
            moveTo(-w * 0.06f, h * 0.50f + drift1)
            cubicTo(
                w * 0.17f, h * 0.25f - drift1,
                w * 0.36f, h * 0.72f + drift2,
                w * 0.56f, h * 0.46f - drift1 * 0.6f
            )
            cubicTo(
                w * 0.74f, h * 0.24f + drift2,
                w * 0.88f, h * 0.62f - drift1,
                w * 1.06f, h * 0.43f + drift1
            )
        }
        val p2 = Path().apply {
            moveTo(-w * 0.06f, h * 0.56f + drift2)
            cubicTo(
                w * 0.22f, h * 0.75f - drift2,
                w * 0.40f, h * 0.24f + drift1,
                w * 0.63f, h * 0.54f - drift2 * 0.7f
            )
            cubicTo(
                w * 0.79f, h * 0.74f + drift1,
                w * 0.92f, h * 0.37f - drift2,
                w * 1.06f, h * 0.52f + drift2
            )
        }
        val veil = Path().apply {
            moveTo(-w * 0.06f, h * 0.45f + drift3)
            cubicTo(
                w * 0.25f, h * 0.64f - drift3,
                w * 0.46f, h * 0.35f + drift1 * 0.7f,
                w * 0.68f, h * 0.59f - drift3
            )
            cubicTo(
                w * 0.83f, h * 0.73f + drift3,
                w * 0.94f, h * 0.46f - drift1 * 0.5f,
                w * 1.06f, h * 0.55f + drift3
            )
            lineTo(w * 1.06f, h)
            lineTo(-w * 0.06f, h)
            close()
        }

        drawPath(veil, brush = veilBrush)
        drawPath(p2, brush = strokeBrush2, style = Stroke(width = 1.6.dp.toPx(), cap = StrokeCap.Round))
        drawPath(p1, brush = strokeBrush1, style = Stroke(width = 2.2.dp.toPx(), cap = StrokeCap.Round))
    }
}

/** How long a switch shows what was tapped while its owner has not caught up. */
private const val TAPPED_MS = 2000L

@Stable
private class SwitchTap(private val enabled: Boolean) {
    var tapped by mutableStateOf<Boolean?>(null)

    fun shown(checked: Boolean) = tapped ?: checked

    fun tap(value: Boolean) {
        if (enabled) tapped = value
    }
}

@Composable
private fun rememberSwitchTap(checked: Boolean, optimistic: Boolean): SwitchTap {
    val tap = remember(optimistic) { SwitchTap(optimistic) }
    LaunchedEffect(checked) { tap.tapped = null }
    LaunchedEffect(tap.tapped) {
        if (tap.tapped != null) {
            delay(TAPPED_MS)
            tap.tapped = null
        }
    }
    return tap
}

/** A calm 28dp borderless editorial card with a circular tonal icon orb. */
@Composable
fun SettingsCard(
    title: String,
    icon: ImageVector,
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit
) {
    val colors = MaterialTheme.colorScheme
    val serene = SereneTheme.palette

    Card(
        modifier = modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.extraLarge,
        colors = CardDefaults.cardColors(containerColor = serene.card),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
    ) {
        Column(modifier = Modifier.padding(18.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.padding(bottom = 14.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .clip(CircleShape)
                        .background(serene.tonalActive),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = colors.primary,
                        modifier = Modifier.size(18.dp)
                    )
                }
                Spacer(modifier = Modifier.width(12.dp))
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = colors.onSurface
                )
            }
            Column(verticalArrangement = Arrangement.spacedBy(10.dp), content = content)
        }
    }
}

@Composable
fun SettingSwitch(
    title: String,
    subtitle: String?,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    icon: ImageVector? = null,
    optimistic: Boolean = true
) {
    val haptic = rememberHaptic()
    val colors = MaterialTheme.colorScheme
    val serene = SereneTheme.palette
    val tap = rememberSwitchTap(checked, optimistic)
    val shown = tap.shown(checked)
    val container by animateColorAsState(
        if (shown && enabled) serene.tonalActive else serene.well,
        label = "switch_row"
    )
    val toggle = { value: Boolean ->
        haptic(if (value) Haptic.TOGGLE_ON else Haptic.TOGGLE_OFF)
        tap.tap(value)
        onCheckedChange(value)
    }
    Surface(
        onClick = { toggle(!shown) },
        enabled = enabled,
        modifier = modifier
            .fillMaxWidth()
            .alpha(if (enabled) 1f else 0.5f),
        shape = RoundedCornerShape(20.dp),
        color = container
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            icon?.let {
                Icon(
                    imageVector = it,
                    contentDescription = null,
                    tint = if (shown) colors.primary else colors.onSurfaceVariant,
                    modifier = Modifier.size(20.dp)
                )
                Spacer(modifier = Modifier.width(12.dp))
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.bodyLarge,
                    fontWeight = FontWeight.Medium,
                    color = colors.onSurface
                )
                if (!subtitle.isNullOrEmpty()) {
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.onSurfaceVariant
                    )
                }
            }
            Spacer(modifier = Modifier.width(12.dp))
            Switch(
                checked = shown,
                enabled = enabled,
                onCheckedChange = toggle,
                thumbContent = {
                    Icon(
                        imageVector = if (shown) Icons.Rounded.Check else Icons.Rounded.Close,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                }
            )
        }
    }
}

/** A slider over whole numbers from [min] to [max] in steps of [step]. */
@Composable
fun SettingSlider(
    title: String,
    value: Int,
    min: Int,
    max: Int,
    onValueChange: (Int) -> Unit,
    modifier: Modifier = Modifier,
    step: Int = 1,
    enabled: Boolean = true,
    valueLabel: (Int) -> String = { it.toString() }
) {
    val haptic = rememberHaptic()
    val colors = MaterialTheme.colorScheme
    val serene = SereneTheme.palette
    var dragging by remember { mutableStateOf<Float?>(null) }
    val shown = dragging?.let { snap(it, min, step) } ?: value
    Column(
        modifier = modifier
            .fillMaxWidth()
            .alpha(if (enabled) 1f else 0.5f)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Medium,
                color = colors.onSurface,
                modifier = Modifier.weight(1f)
            )
            Surface(
                shape = CircleShape,
                color = serene.tonalActive
            ) {
                Text(
                    text = valueLabel(shown),
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = colors.primary,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                )
            }
        }
        Slider(
            value = dragging ?: value.toFloat(),
            enabled = enabled,
            onValueChange = { raw ->
                val before = shown
                dragging = raw
                val now = snap(raw, min, step)
                if (now != before) {
                    haptic(Haptic.TICK)
                    onValueChange(now)
                }
            },
            onValueChangeFinished = { dragging = null },
            valueRange = min.toFloat()..max.toFloat(),
            steps = ((max - min) / step - 1).coerceAtLeast(0),
            colors = SliderDefaults.colors(
                thumbColor = colors.primary,
                activeTrackColor = colors.primary,
                inactiveTrackColor = serene.wellElevated
            )
        )
    }
}

private fun snap(raw: Float, min: Int, step: Int) = min + ((raw - min) / step).roundToInt() * step

data class Choice<T>(
    val value: T,
    val title: String,
    val summary: String? = null,
    val icon: ImageVector? = null
)

/** Serene borderless selectable choice tiles. */
@Composable
fun <T> ChoiceList(
    choices: List<Choice<T>>,
    selected: T,
    onSelect: (T) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true
) {
    val haptic = rememberHaptic()
    val colors = MaterialTheme.colorScheme
    val serene = SereneTheme.palette

    Column(
        modifier = modifier
            .fillMaxWidth()
            .alpha(if (enabled) 1f else 0.5f),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        choices.forEach { choice ->
            val isSelected = choice.value == selected
            val container by animateColorAsState(
                if (isSelected) serene.tonalActive else serene.well,
                label = "choice"
            )
            val corner by animateDpAsState(
                if (isSelected) 24.dp else 18.dp,
                label = "choice_corner"
            )
            Surface(
                onClick = {
                    if (!isSelected) {
                        haptic(Haptic.CLICK)
                        onSelect(choice.value)
                    }
                },
                enabled = enabled,
                modifier = Modifier
                    .fillMaxWidth()
                    .squishable(enabled, scaleDown = 0.96f),
                shape = RoundedCornerShape(corner),
                color = container
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    choice.icon?.let {
                        Box(
                            modifier = Modifier
                                .size(36.dp)
                                .clip(CircleShape)
                                .background(
                                    if (isSelected) colors.primary
                                    else serene.wellElevated
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = it,
                                contentDescription = null,
                                tint = if (isSelected) colors.onPrimary else colors.onSurfaceVariant,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = choice.title,
                            style = MaterialTheme.typography.bodyLarge,
                            fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium,
                            color = colors.onSurface
                        )
                        if (!choice.summary.isNullOrEmpty()) {
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = choice.summary,
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.onSurfaceVariant
                            )
                        }
                    }
                    if (isSelected) {
                        Spacer(modifier = Modifier.width(8.dp))
                        Icon(
                            imageVector = Icons.Rounded.Check,
                            contentDescription = null,
                            tint = colors.primary,
                            modifier = Modifier.size(19.dp)
                        )
                    }
                }
            }
        }
    }
}

/** A calm row that opens another screen. */
@Composable
fun NavRow(
    title: String,
    summary: String?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    icon: ImageVector? = null,
    leading: (@Composable () -> Unit)? = null
) {
    val haptic = rememberHaptic()
    val colors = MaterialTheme.colorScheme
    val serene = SereneTheme.palette

    Surface(
        onClick = {
            haptic(Haptic.CLICK)
            onClick()
        },
        enabled = enabled,
        modifier = modifier
            .fillMaxWidth()
            .alpha(if (enabled) 1f else 0.5f)
            .squishable(enabled, scaleDown = 0.97f),
        shape = RoundedCornerShape(20.dp),
        color = serene.well
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            when {
                leading != null -> {
                    leading()
                    Spacer(modifier = Modifier.width(12.dp))
                }
                icon != null -> {
                    Box(
                        modifier = Modifier
                            .size(36.dp)
                            .clip(CircleShape)
                            .background(serene.wellElevated),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = icon,
                            contentDescription = null,
                            tint = colors.onSurfaceVariant,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                }
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.bodyLarge,
                    fontWeight = FontWeight.Medium,
                    color = colors.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (!summary.isNullOrEmpty()) {
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = summary,
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.onSurfaceVariant
                    )
                }
            }
            Icon(
                imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                contentDescription = null,
                tint = colors.onSurfaceVariant,
                modifier = Modifier.size(20.dp)
            )
        }
    }
}

/** Small print under a card's controls. */
@Composable
fun FooterText(text: String, modifier: Modifier = Modifier) {
    Text(
        text = text,
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = modifier.padding(horizontal = 4.dp)
    )
}

@Composable
fun StatusChip(icon: ImageVector, label: String, contentColor: Color) {
    val serene = SereneTheme.palette
    Surface(
        shape = CircleShape,
        color = serene.heroPillBg,
        contentColor = contentColor
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 11.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(imageVector = icon, contentDescription = null, modifier = Modifier.size(14.dp))
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Medium,
                maxLines = 1
            )
        }
    }
}

data class HeroStat(val label: String, val value: String)

/**
 * Serene Silk-Wave Hero Card matching ZeroDolby's approved v3 editorial design:
 * monotone Monet gradient + animated 3-layer silk ribbons + floating frosted center icon medallion
 * + optional top chips, bottom switch, and translucent glass telemetry stat boxes.
 */
@Composable
fun HeroCard(
    title: String,
    subtitle: String,
    icon: ImageVector,
    active: Boolean,
    modifier: Modifier = Modifier,
    stats: List<HeroStat> = emptyList(),
    chips: List<Pair<ImageVector, String>> = emptyList(),
    checked: Boolean? = null,
    switchEnabled: Boolean = true,
    onCheckedChange: (Boolean) -> Unit = {}
) {
    val haptic = rememberHaptic()
    val heroTap = rememberSwitchTap(checked ?: false, optimistic = true)
    val colors = MaterialTheme.colorScheme
    val serene = SereneTheme.palette

    val start by animateColorAsState(
        if (active) serene.heroStart else serene.heroOffStart,
        label = "hero_start"
    )
    val end by animateColorAsState(
        if (active) serene.heroEnd else serene.heroOffEnd,
        label = "hero_end"
    )
    val contentColor = if (active) serene.heroOnContent else colors.onSurfaceVariant
    val emblemTint = if (active) colors.primary else colors.onSurfaceVariant
    val emblemScale by animateFloatAsState(
        targetValue = if (active) 1f else 0.94f,
        animationSpec = tween(350),
        label = "hero_emblem_scale"
    )

    Card(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(32.dp),
        colors = CardDefaults.cardColors(containerColor = Color.Transparent),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(Brush.verticalGradient(listOf(start, end)))
        ) {
            SilkWaveBackdrop(
                active = active,
                accentColor = colors.primary,
                modifier = Modifier.matchParentSize()
            )

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(22.dp)
            ) {
                if (chips.isNotEmpty()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        chips.forEach { (chipIcon, label) -> StatusChip(chipIcon, label, contentColor) }
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                }

                // Centered frosted circular focal medallion with soft Monet moonlight glow
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 8.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Box(
                        modifier = Modifier
                            .size(88.dp)
                            .scale(emblemScale),
                        contentAlignment = Alignment.Center
                    ) {
                        if (active) {
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .background(
                                        Brush.radialGradient(
                                            0f to colors.primary.copy(alpha = 0.24f),
                                            0.65f to colors.primary.copy(alpha = 0.06f),
                                            1f to Color.Transparent
                                        )
                                    )
                            )
                        }
                        Box(
                            modifier = Modifier
                                .size(62.dp)
                                .clip(CircleShape)
                                .background(serene.heroEmblemBg),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = icon,
                                contentDescription = null,
                                tint = emblemTint,
                                modifier = Modifier.size(28.dp)
                            )
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = title,
                            style = MaterialTheme.typography.headlineSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = contentColor
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = subtitle,
                            style = MaterialTheme.typography.bodySmall,
                            color = contentColor.copy(alpha = 0.74f),
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    if (checked != null) {
                        val heroShown = heroTap.shown(checked)
                        Spacer(modifier = Modifier.width(12.dp))
                        Switch(
                            checked = heroShown,
                            enabled = switchEnabled,
                            onCheckedChange = {
                                haptic(Haptic.CONFIRM)
                                heroTap.tap(it)
                                onCheckedChange(it)
                            },
                            thumbContent = {
                                Icon(
                                    imageVector = if (heroShown) Icons.Rounded.Check else Icons.Rounded.Close,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        )
                    }
                }

                if (stats.isNotEmpty()) {
                    Spacer(modifier = Modifier.height(16.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        stats.forEach { stat ->
                            Surface(
                                modifier = Modifier.weight(1f),
                                shape = RoundedCornerShape(18.dp),
                                color = serene.heroPillBg,
                                contentColor = contentColor
                            ) {
                                Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)) {
                                    Text(
                                        text = stat.value,
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.SemiBold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = stat.label,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = contentColor.copy(alpha = 0.70f),
                                        maxLines = 1
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun SectionTitle(text: String, modifier: Modifier = Modifier) {
    Text(
        text = text,
        style = MaterialTheme.typography.titleSmall,
        fontWeight = FontWeight.SemiBold,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = modifier.padding(start = 6.dp, bottom = 6.dp)
    )
}

/** Compact Monet-tinted sub-header inside a SettingsCard to clearly separate groups. */
@Composable
fun SubSectionLabel(text: String, modifier: Modifier = Modifier) {
    Text(
        text = text,
        style = MaterialTheme.typography.labelMedium,
        fontWeight = FontWeight.SemiBold,
        color = MaterialTheme.colorScheme.primary,
        modifier = modifier.padding(start = 4.dp, top = 4.dp)
    )
}

/** Compact horizontal segmented pill bar matching ZeroDolby's IEQ selector. */
@Composable
fun <T> SegmentedChoiceBar(
    choices: List<Choice<T>>,
    selected: T,
    onSelect: (T) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true
) {
    val haptic = rememberHaptic()
    val colors = MaterialTheme.colorScheme
    val serene = SereneTheme.palette

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .alpha(if (enabled) 1f else 0.5f),
        shape = CircleShape,
        color = serene.well
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(4.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            choices.forEach { choice ->
                val isSelected = choice.value == selected
                val bg by animateColorAsState(
                    if (isSelected) colors.primary else Color.Transparent,
                    label = "seg_bg"
                )
                val fg by animateColorAsState(
                    if (isSelected) colors.onPrimary else colors.onSurfaceVariant,
                    label = "seg_fg"
                )
                Surface(
                    onClick = {
                        if (!isSelected) {
                            haptic(Haptic.CLICK)
                            onSelect(choice.value)
                        }
                    },
                    enabled = enabled,
                    shape = CircleShape,
                    color = bg,
                    modifier = Modifier
                        .weight(1f)
                        .height(40.dp)
                        .squishable(enabled, scaleDown = 0.96f)
                ) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier.padding(horizontal = 6.dp)
                    ) {
                        Text(
                            text = choice.title,
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium,
                            color = fg,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }
}

/** Compact summary row that displays the active value pill and opens a [ChoiceBottomSheet] on tap. */
@Composable
fun PickerRow(
    title: String,
    valueText: String,
    icon: ImageVector,
    isCustomized: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    subtitle: String? = null
) {
    val haptic = rememberHaptic()
    val colors = MaterialTheme.colorScheme
    val serene = SereneTheme.palette

    Surface(
        onClick = {
            haptic(Haptic.CLICK)
            onClick()
        },
        enabled = enabled,
        modifier = modifier
            .fillMaxWidth()
            .alpha(if (enabled) 1f else 0.5f)
            .squishable(enabled, scaleDown = 0.97f),
        shape = RoundedCornerShape(20.dp),
        color = if (isCustomized && enabled) serene.tonalActive else serene.well
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .clip(CircleShape)
                    .background(
                        if (isCustomized && enabled) colors.primary
                        else serene.wellElevated
                    ),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = if (isCustomized && enabled) colors.onPrimary else colors.onSurfaceVariant,
                    modifier = Modifier.size(18.dp)
                )
            }
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.bodyLarge,
                    fontWeight = FontWeight.Medium,
                    color = colors.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (!subtitle.isNullOrEmpty()) {
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            Spacer(modifier = Modifier.width(8.dp))
            Surface(
                shape = CircleShape,
                color = if (isCustomized && enabled) colors.primary.copy(alpha = 0.16f)
                else serene.wellElevated
            ) {
                Text(
                    text = valueText,
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = if (isCustomized) FontWeight.SemiBold else FontWeight.Medium,
                    color = if (isCustomized && enabled) colors.primary else colors.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                )
            }
            Spacer(modifier = Modifier.width(4.dp))
            Icon(
                imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                contentDescription = null,
                tint = colors.onSurfaceVariant,
                modifier = Modifier.size(20.dp)
            )
        }
    }
}

/** Material 3 ModalBottomSheet wrapping a scrollable [ChoiceList] for long option lists. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun <T> ChoiceBottomSheet(
    title: String,
    choices: List<Choice<T>>,
    selected: T,
    onSelect: (T) -> Unit,
    onDismiss: () -> Unit,
    subtitle: String? = null
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = SereneTheme.palette.card
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(start = 20.dp, end = 20.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface
            )
            if (!subtitle.isNullOrEmpty()) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            ChoiceList(
                choices = choices,
                selected = selected,
                onSelect = {
                    onSelect(it)
                    onDismiss()
                }
            )
        }
    }
}

@Composable
fun ConfirmDialog(
    title: String,
    message: String,
    icon: ImageVector,
    confirmLabel: String,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        icon = {
            Icon(
                imageVector = icon,
                contentDescription = null,
                modifier = Modifier.size(28.dp),
                tint = MaterialTheme.colorScheme.primary
            )
        },
        title = { Text(title, fontWeight = FontWeight.SemiBold) },
        text = {
            Text(
                message,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        },
        confirmButton = {
            Button(onClick = onConfirm, shape = CircleShape) { Text(confirmLabel) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, shape = CircleShape) {
                Text(stringResource(android.R.string.cancel))
            }
        },
        containerColor = SereneTheme.palette.card,
        shape = MaterialTheme.shapes.extraLarge
    )
}

data class NavItem(val route: String, val icon: ImageVector, val label: String)

/** Airy floating frosted capsule dock matching ZeroDolby 1:1. */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun FloatingNavToolbar(
    items: List<NavItem>,
    currentRoute: String,
    onNavigate: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val haptic = rememberHaptic()
    val colors = MaterialTheme.colorScheme
    val serene = SereneTheme.palette

    Box(
        modifier = modifier
            .fillMaxWidth()
            .padding(vertical = 12.dp),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            shape = CircleShape,
            color = serene.dockContainer,
            border = BorderStroke(1.dp, serene.dockBorder),
            modifier = Modifier.shadow(
                elevation = 16.dp,
                shape = CircleShape,
                ambientColor = Color.Black.copy(alpha = 0.45f),
                spotColor = Color.Black.copy(alpha = 0.55f)
            )
        ) {
            Row(
                modifier = Modifier.padding(6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                items.forEach { item ->
                    val selected = item.route == currentRoute
                    val pillBg by animateColorAsState(
                        if (selected) serene.tonalActive else Color.Transparent,
                        label = "dock_bg_${item.route}"
                    )
                    val pillFg by animateColorAsState(
                        if (selected) colors.primary else colors.onSurfaceVariant,
                        label = "dock_fg_${item.route}"
                    )
                    Surface(
                        onClick = {
                            if (!selected) {
                                haptic(Haptic.CLICK)
                                onNavigate(item.route)
                            }
                        },
                        shape = CircleShape,
                        color = pillBg,
                        contentColor = pillFg,
                        modifier = Modifier
                            .height(46.dp)
                            .squishable(scaleDown = 0.94f)
                    ) {
                        Row(
                            modifier = Modifier
                                .animateContentSize(
                                    animationSpec = MaterialTheme.motionScheme.defaultSpatialSpec()
                                )
                                .padding(horizontal = if (selected) 16.dp else 13.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center
                        ) {
                            Icon(
                                imageVector = item.icon,
                                contentDescription = item.label,
                                modifier = Modifier.size(20.dp)
                            )
                            AnimatedVisibility(
                                visible = selected,
                                enter = expandHorizontally(
                                    animationSpec = MaterialTheme.motionScheme.defaultSpatialSpec(),
                                    expandFrom = Alignment.Start
                                ) + fadeIn(),
                                exit = shrinkHorizontally(
                                    animationSpec = MaterialTheme.motionScheme.defaultSpatialSpec(),
                                    shrinkTowards = Alignment.Start
                                ) + fadeOut()
                            ) {
                                Text(
                                    text = item.label,
                                    fontSize = 13.5.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    softWrap = false,
                                    overflow = TextOverflow.Clip,
                                    modifier = Modifier.padding(start = 7.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

/** A main screen: serene editorial title, borderless cards, and the floating capsule dock. */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun TabScaffold(
    title: String,
    navItems: List<NavItem>,
    currentRoute: String,
    onNavigate: (String) -> Unit,
    actions: @Composable () -> Unit = {},
    subtitle: String? = null,
    content: LazyListScope.() -> Unit
) {
    val layoutDirection = LocalLayoutDirection.current
    val cutout = WindowInsets.displayCutout.asPaddingValues()
    val imeVisible = WindowInsets.isImeVisible
    val serene = SereneTheme.palette

    Scaffold(
        topBar = {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .statusBarsPadding()
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.End,
                verticalAlignment = Alignment.CenterVertically
            ) {
                actions()
            }
        },
        containerColor = serene.canvas,
        contentColor = MaterialTheme.colorScheme.onSurface
    ) { padding ->
        Box(modifier = Modifier.fillMaxSize()) {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding)
                    .imePadding(),
                contentPadding = PaddingValues(
                    start = 16.dp,
                    end = 16.dp,
                    top = 2.dp,
                    bottom = if (imeVisible) 16.dp else 132.dp
                ),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                item(key = "__editorial_header__") {
                    Column(modifier = Modifier.padding(horizontal = 4.dp, vertical = 4.dp)) {
                        Text(
                            text = title,
                            style = MaterialTheme.typography.displaySmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        if (!subtitle.isNullOrEmpty()) {
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = subtitle,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
                content()
            }
            if (!imeVisible) {
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .height(124.dp)
                        .background(
                            Brush.verticalGradient(
                                listOf(
                                    Color.Transparent,
                                    serene.canvas.copy(alpha = 0.94f)
                                )
                            )
                        )
                )
                FloatingNavToolbar(
                    items = navItems,
                    currentRoute = currentRoute,
                    onNavigate = onNavigate,
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .padding(
                            start = cutout.calculateStartPadding(layoutDirection),
                            end = cutout.calculateEndPadding(layoutDirection),
                            bottom = padding.calculateBottomPadding()
                        )
                )
            }
        }
    }
}

/** A sub-screen opened from a main screen, with a calm orb back button. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SubScaffold(
    title: String,
    onBack: () -> Unit,
    actions: @Composable () -> Unit = {},
    header: (@Composable () -> Unit)? = null,
    content: LazyListScope.() -> Unit
) {
    val serene = SereneTheme.palette

    Scaffold(
        topBar = {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .statusBarsPadding()
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                SereneOrbButton(
                    icon = Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = null,
                    onClick = onBack
                )
                Spacer(modifier = Modifier.width(12.dp))
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    actions()
                }
            }
        },
        containerColor = serene.canvas,
        contentColor = MaterialTheme.colorScheme.onSurface
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
        ) {
            header?.invoke()
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 6.dp, bottom = 32.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
                content = content
            )
        }
    }
}
