package com.dwyanelin.voiceshortcuts.ui

import android.graphics.Paint
import android.graphics.RuntimeShader
import android.os.Build
import android.provider.Settings
import androidx.annotation.RequiresApi
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.PauseCircle
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import com.dwyanelin.voiceshortcuts.ui.theme.LocalIsDarkTheme
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin
import kotlinx.coroutines.delay

private data class OrbVisualSpec(
    val flowSpeed: Float,
    val baseEnergy: Float,
    val dimFactor: Float,
    val coronaReach: Float,
    val redAlert: Float,
    val amberMute: Float,
    val iconAlpha: Float,
    val audioReactivity: Float
)

private data class OrbRenderState(
    val phaseTime: Float,
    val energy: Float,
    val audioLevel: Float,
    val dimFactor: Float,
    val coronaReach: Float,
    val redAlert: Float,
    val amberMute: Float,
    val pressFlash: Float,
    val lightMode: Float
)

/**
 * Luminous golden fluid voice orb with internal silk-like flowing light/shadow
 * and an irregular, organically breathing rotating golden corona.
 * Uses GPU AGSL [RuntimeShader] on Android 13+ (API 33+) with a cohesive
 * multi-layer Compose Canvas fallback on Android 9–12 (API 28–32).
 */
@Composable
fun GoldenFluidVoiceOrb(
    orbState: CockpitOrbState,
    isStandbyActive: Boolean,
    liveAudioLevel: Float,
    onToggleStandby: () -> Unit,
    modifier: Modifier = Modifier
) {
    val isDarkTheme = LocalIsDarkTheme.current
    val spec = remember(orbState) { resolveOrbVisualSpec(orbState) }
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    var tapFlashTrigger by remember { mutableFloatStateOf(0f) }

    val renderState = rememberAnimatedOrbRenderState(
        spec = spec,
        liveAudioLevel = liveAudioLevel,
        pressFlashTarget = if (isPressed) 0.55f else tapFlashTrigger,
        isLightMode = !isDarkTheme
    )

    LaunchedEffect(tapFlashTrigger) {
        if (tapFlashTrigger > 0f) {
            delay(220L)
            tapFlashTrigger = 0f
        }
    }

    val pressScale by animateFloatAsState(
        targetValue = if (isPressed) 0.94f else 1.0f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMedium
        ),
        label = "orb_press_scale"
    )

    val stateDesc = UiDisplayLabels.statusPillLabel(orbState)
    val orbIcon = resolveOrbIcon(orbState)
    val iconTint = resolveOrbIconTint(orbState, spec.iconAlpha, renderState.audioLevel)

    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .size(232.dp)
            .scale(pressScale)
    ) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            AgslGoldenFluidOrbLayer(
                renderState = renderState,
                modifier = Modifier.fillMaxSize()
            )
        } else {
            CanvasGoldenFluidOrbLayer(
                renderState = renderState,
                modifier = Modifier.fillMaxSize()
            )
        }

        // Circular tap target centered on the glowing orb so edges outside the core don't steal taps
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(144.dp)
                .clip(CircleShape)
                .semantics { stateDescription = stateDesc }
                .clickable(
                    interactionSource = interactionSource,
                    indication = null,
                    role = Role.Button
                ) {
                    tapFlashTrigger = 1.0f
                    onToggleStandby()
                }
        ) {
            // Soft radial dark scrim keeps the lightweight translucent glyph readable over bright champagne wisps
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(54.dp)
                    .background(
                        brush = Brush.radialGradient(
                            colors = listOf(
                                Color(0xFF1F1202).copy(alpha = if (isDarkTheme) 0.28f else 0.34f),
                                Color.Transparent
                            )
                        ),
                        shape = CircleShape
                    )
            ) {
                Icon(
                    imageVector = orbIcon,
                    contentDescription = if (isStandbyActive) "停止語音待命" else "啟動語音待命",
                    tint = iconTint,
                    modifier = Modifier.size(30.dp)
                )
            }
        }
    }
}

@Composable
private fun rememberAnimatedOrbRenderState(
    spec: OrbVisualSpec,
    liveAudioLevel: Float,
    pressFlashTarget: Float,
    isLightMode: Boolean
): OrbRenderState {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val reduceMotion = remember(context) {
        runCatching {
            Settings.Global.getFloat(
                context.contentResolver,
                Settings.Global.ANIMATOR_DURATION_SCALE,
                1f
            ) == 0f
        }.getOrDefault(false)
    }

    val animatedEnergy by animateFloatAsState(
        targetValue = spec.baseEnergy,
        animationSpec = tween(durationMillis = 520),
        label = "orb_energy"
    )
    val animatedDim by animateFloatAsState(
        targetValue = spec.dimFactor,
        animationSpec = tween(durationMillis = 520),
        label = "orb_dim"
    )
    val animatedCorona by animateFloatAsState(
        targetValue = spec.coronaReach,
        animationSpec = tween(durationMillis = 520),
        label = "orb_corona"
    )
    val animatedRed by animateFloatAsState(
        targetValue = spec.redAlert,
        animationSpec = tween(durationMillis = 380),
        label = "orb_red"
    )
    val animatedAmber by animateFloatAsState(
        targetValue = spec.amberMute,
        animationSpec = tween(durationMillis = 480),
        label = "orb_amber"
    )
    val animatedAudio by animateFloatAsState(
        targetValue = (liveAudioLevel * spec.audioReactivity).coerceIn(0f, 1f),
        animationSpec = tween(durationMillis = 90),
        label = "orb_audio"
    )
    val animatedFlash by animateFloatAsState(
        targetValue = pressFlashTarget,
        animationSpec = tween(durationMillis = 220),
        label = "orb_flash"
    )
    val animatedLightMode by animateFloatAsState(
        targetValue = if (isLightMode) 1f else 0f,
        animationSpec = tween(durationMillis = 320),
        label = "orb_light_mode"
    )

    val latestSpeed by rememberUpdatedState(spec.flowSpeed)
    val latestAudio by rememberUpdatedState(animatedAudio)
    var phaseTime by remember { mutableFloatStateOf(1.8f) }

    LaunchedEffect(lifecycleOwner, reduceMotion) {
        if (reduceMotion) return@LaunchedEffect
        lifecycleOwner.lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
            var lastFrameNs = 0L
            while (true) {
                withFrameNanos { frameNs ->
                    if (lastFrameNs != 0L) {
                        val dtSec = ((frameNs - lastFrameNs) / 1_000_000_000f).coerceIn(0f, 0.05f)
                        val dynamicSpeed = latestSpeed + latestAudio * 0.85f
                        phaseTime = (phaseTime + dtSec * dynamicSpeed) % 6283.185f
                    }
                    lastFrameNs = frameNs
                }
            }
        }
    }

    return OrbRenderState(
        phaseTime = phaseTime,
        energy = animatedEnergy,
        audioLevel = animatedAudio,
        dimFactor = animatedDim,
        coronaReach = animatedCorona,
        redAlert = animatedRed,
        amberMute = animatedAmber,
        pressFlash = animatedFlash,
        lightMode = animatedLightMode
    )
}

@RequiresApi(Build.VERSION_CODES.TIRAMISU)
@Composable
private fun AgslGoldenFluidOrbLayer(renderState: OrbRenderState, modifier: Modifier = Modifier) {
    val shader = remember {
        runCatching { RuntimeShader(GOLDEN_ORB_AGSL) }.getOrNull()
    }
    if (shader == null) {
        CanvasGoldenFluidOrbLayer(renderState = renderState, modifier = modifier)
        return
    }
    val nativePaint = remember { Paint(Paint.ANTI_ALIAS_FLAG) }

    Canvas(modifier = modifier) {
        shader.setFloatUniform("iResolution", size.width, size.height)
        shader.setFloatUniform("iTime", renderState.phaseTime)
        shader.setFloatUniform("iEnergy", renderState.energy)
        shader.setFloatUniform("iAudioLevel", renderState.audioLevel)
        shader.setFloatUniform("iDimFactor", renderState.dimFactor)
        shader.setFloatUniform("iCoronaReach", renderState.coronaReach)
        shader.setFloatUniform("iRedAlert", renderState.redAlert)
        shader.setFloatUniform("iAmberMute", renderState.amberMute)
        shader.setFloatUniform("iPressFlash", renderState.pressFlash)
        shader.setFloatUniform("iLightMode", renderState.lightMode)

        drawIntoCanvas { canvas ->
            nativePaint.shader = shader
            canvas.nativeCanvas.drawRect(0f, 0f, size.width, size.height, nativePaint)
        }
    }
}

@Composable
private fun CanvasGoldenFluidOrbLayer(renderState: OrbRenderState, modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val center = Offset(size.width / 2f, size.height / 2f)
        val halfMin = min(size.width, size.height) / 2f
        val orbRadius = halfMin * 0.52f
        val t = renderState.phaseTime
        val audioBoost = renderState.audioLevel * 0.16f
        val brightness = renderState.dimFactor.coerceIn(0.45f, 1.25f)

        val deepColor = blendStateColor(
            gold = Color(0xFF2B1703),
            amber = Color(0xFF241605),
            red = Color(0xFF3A0A08),
            renderState = renderState
        )
        val midColor = blendStateColor(
            gold = Color(0xFFD98B14),
            amber = Color(0xFF9C6919),
            red = Color(0xFFD93025),
            renderState = renderState
        )
        val brightColor = blendStateColor(
            gold = Color(0xFFFAC646),
            amber = Color(0xFFD49E3B),
            red = Color(0xFFFF6D5A),
            renderState = renderState
        )
        val highlightColor = blendStateColor(
            gold = Color(0xFFFFF3C6),
            amber = Color(0xFFF6DCA2),
            red = Color(0xFFFFD8B0),
            renderState = renderState
        )

        val light = renderState.lightMode
        val auraInnerColor = lerpColor(brightColor, midColor, light * 0.65f)
        val auraOuterColor = lerpColor(midColor, deepColor, light * 0.42f)
        val auraAlphaBoost = 1f + light * 0.35f

        // 0. Soft warm ambient shadow on light surfaces for crisp 3D depth without hard borders
        if (light > 0.01f) {
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        deepColor.copy(alpha = 0.24f * light * brightness),
                        midColor.copy(alpha = 0.14f * light * brightness),
                        Color.Transparent
                    ),
                    center = Offset(center.x, center.y + orbRadius * 0.06f),
                    radius = orbRadius * 1.24f
                ),
                radius = orbRadius * 1.24f,
                center = Offset(center.x, center.y + orbRadius * 0.06f)
            )
        }

        // 1. Irregular rotating golden outer aura layers (clockwise & counter-clockwise)
        drawIrregularCoronaPath(
            center = center,
            baseRadius = orbRadius * (1.28f + renderState.coronaReach * 0.24f + audioBoost),
            time = t,
            rotationSpeed = 0.55f,
            lobeAmplitude = orbRadius * (0.14f + renderState.audioLevel * 0.08f),
            phaseOffset = 0.0f,
            innerColor = auraInnerColor.copy(alpha = (0.34f * brightness * auraAlphaBoost).coerceIn(0f, 0.68f)),
            midColor = auraOuterColor.copy(alpha = (0.16f * brightness * auraAlphaBoost).coerceIn(0f, 0.38f))
        )
        drawIrregularCoronaPath(
            center = center,
            baseRadius = orbRadius * (1.22f + renderState.coronaReach * 0.20f + audioBoost * 0.85f),
            time = t,
            rotationSpeed = -0.40f,
            lobeAmplitude = orbRadius * (0.17f + renderState.audioLevel * 0.09f),
            phaseOffset = 2.1f,
            innerColor = lerpColor(highlightColor, brightColor, light * 0.72f)
                .copy(alpha = (0.28f * brightness * auraAlphaBoost).coerceIn(0f, 0.58f)),
            midColor = auraInnerColor.copy(alpha = (0.12f * brightness * auraAlphaBoost).coerceIn(0f, 0.32f))
        )

        // 2. Clipped luminous 3D-feel fluid sphere
        val spherePath = Path().apply {
            addOval(
                androidx.compose.ui.geometry.Rect(
                    left = center.x - orbRadius,
                    top = center.y - orbRadius,
                    right = center.x + orbRadius,
                    bottom = center.y + orbRadius
                )
            )
        }
        clipPath(spherePath) {
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(midColor, deepColor),
                    center = center,
                    radius = orbRadius * 1.1f
                ),
                radius = orbRadius,
                center = center
            )

            // Swirling silk light pockets orbiting inside the sphere
            for (index in 0 until 3) {
                val angle = t * (0.65f + index * 0.28f) * (if (index % 2 == 0) 1f else -1f) + index * 2.1f
                val orbit = orbRadius * (0.24f + 0.14f * sin(t * 0.9f + index))
                val blobCenter = Offset(
                    x = center.x + cos(angle) * orbit,
                    y = center.y + sin(angle) * orbit
                )
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            highlightColor.copy(alpha = (0.52f * brightness).coerceIn(0f, 0.72f)),
                            brightColor.copy(alpha = (0.34f * brightness).coerceIn(0f, 0.52f)),
                            Color.Transparent
                        ),
                        center = blobCenter,
                        radius = orbRadius * (0.72f + renderState.audioLevel * 0.15f)
                    ),
                    radius = orbRadius * 0.85f,
                    center = blobCenter
                )
            }
        }

        // 3. Fresnel golden specular rim glow
        drawCircle(
            brush = Brush.sweepGradient(
                colors = listOf(
                    highlightColor.copy(alpha = (0.75f * brightness).coerceIn(0f, 0.9f)),
                    midColor.copy(alpha = (0.32f * brightness).coerceIn(0f, 0.5f)),
                    brightColor.copy(alpha = (0.68f * brightness).coerceIn(0f, 0.85f)),
                    deepColor.copy(alpha = 0.25f),
                    highlightColor.copy(alpha = (0.75f * brightness).coerceIn(0f, 0.9f))
                ),
                center = center
            ),
            radius = orbRadius - 1.5f,
            center = center,
            style = Stroke(width = 3.2f)
        )
    }
}

private fun DrawScope.drawIrregularCoronaPath(
    center: Offset,
    baseRadius: Float,
    time: Float,
    rotationSpeed: Float,
    lobeAmplitude: Float,
    phaseOffset: Float,
    innerColor: Color,
    midColor: Color
) {
    val steps = 48
    val path = Path()
    for (i in 0..steps) {
        val theta = (i.toFloat() / steps) * (2.0 * PI).toFloat()
        val rotAngle = theta + time * rotationSpeed + phaseOffset
        val wobble = 0.55f * sin(2f * rotAngle + time * 1.15f) +
            0.30f * cos(3f * rotAngle - time * 1.65f) +
            0.15f * sin(5f * rotAngle + time * 2.25f)
        val r = (baseRadius + wobble * lobeAmplitude).coerceAtMost(min(size.width, size.height) * 0.49f)
        val x = center.x + cos(theta) * r
        val y = center.y + sin(theta) * r
        if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
    }
    path.close()
    drawPath(
        path = path,
        brush = Brush.radialGradient(
            colors = listOf(innerColor, midColor, Color.Transparent),
            center = center,
            radius = baseRadius + lobeAmplitude
        )
    )
}

private fun blendStateColor(gold: Color, amber: Color, red: Color, renderState: OrbRenderState): Color {
    val muted = lerpColor(gold, amber, renderState.amberMute)
    return lerpColor(muted, red, renderState.redAlert)
}

private fun lerpColor(start: Color, end: Color, fraction: Float): Color {
    val t = fraction.coerceIn(0f, 1f)
    return Color(
        red = start.red + (end.red - start.red) * t,
        green = start.green + (end.green - start.green) * t,
        blue = start.blue + (end.blue - start.blue) * t,
        alpha = start.alpha + (end.alpha - start.alpha) * t
    )
}

private fun resolveOrbVisualSpec(orbState: CockpitOrbState): OrbVisualSpec = when (orbState) {
    CockpitOrbState.IDLE -> OrbVisualSpec(
        flowSpeed = 0.50f,
        baseEnergy = 0.36f,
        dimFactor = 0.76f,
        coronaReach = 0.74f,
        redAlert = 0f,
        amberMute = 0f,
        iconAlpha = 0.66f,
        audioReactivity = 0f
    )
    CockpitOrbState.STANDBY -> OrbVisualSpec(
        flowSpeed = 0.96f,
        baseEnergy = 0.68f,
        dimFactor = 1.00f,
        coronaReach = 0.96f,
        redAlert = 0f,
        amberMute = 0f,
        iconAlpha = 0.78f,
        audioReactivity = 1.0f
    )
    CockpitOrbState.SINGLE_SHOT -> OrbVisualSpec(
        flowSpeed = 1.24f,
        baseEnergy = 0.84f,
        dimFactor = 1.12f,
        coronaReach = 1.08f,
        redAlert = 0f,
        amberMute = 0f,
        iconAlpha = 0.84f,
        audioReactivity = 1.15f
    )
    CockpitOrbState.PROCESSING -> OrbVisualSpec(
        flowSpeed = 1.88f,
        baseEnergy = 0.94f,
        dimFactor = 1.15f,
        coronaReach = 1.04f,
        redAlert = 0f,
        amberMute = 0f,
        iconAlpha = 0.84f,
        audioReactivity = 0.25f
    )
    CockpitOrbState.EXECUTING -> OrbVisualSpec(
        flowSpeed = 1.62f,
        baseEnergy = 1.00f,
        dimFactor = 1.20f,
        coronaReach = 1.14f,
        redAlert = 0f,
        amberMute = 0f,
        iconAlpha = 0.86f,
        audioReactivity = 0.15f
    )
    CockpitOrbState.YIELDING -> OrbVisualSpec(
        flowSpeed = 0.34f,
        baseEnergy = 0.26f,
        dimFactor = 0.58f,
        coronaReach = 0.58f,
        redAlert = 0f,
        amberMute = 1.0f,
        iconAlpha = 0.64f,
        audioReactivity = 0f
    )
    CockpitOrbState.SAFETY_COUNTDOWN -> OrbVisualSpec(
        flowSpeed = 1.72f,
        baseEnergy = 0.96f,
        dimFactor = 1.10f,
        coronaReach = 1.12f,
        redAlert = 1.0f,
        amberMute = 0f,
        iconAlpha = 0.88f,
        audioReactivity = 0f
    )
}

private fun resolveOrbIcon(orbState: CockpitOrbState): ImageVector = when (orbState) {
    CockpitOrbState.IDLE -> Icons.Default.Mic
    CockpitOrbState.STANDBY -> Icons.Default.GraphicEq
    CockpitOrbState.YIELDING -> Icons.Default.PauseCircle
    CockpitOrbState.SINGLE_SHOT -> Icons.Default.Mic
    CockpitOrbState.PROCESSING -> Icons.Default.AutoAwesome
    CockpitOrbState.SAFETY_COUNTDOWN -> Icons.Default.Shield
    CockpitOrbState.EXECUTING -> Icons.Default.Bolt
}

private fun resolveOrbIconTint(orbState: CockpitOrbState, baseAlpha: Float, audioLevel: Float): Color {
    val dynamicAlpha = (baseAlpha + audioLevel * 0.14f).coerceIn(0.55f, 0.92f)
    return when (orbState) {
        CockpitOrbState.SAFETY_COUNTDOWN -> Color(0xFFFFEFE6).copy(alpha = dynamicAlpha)
        CockpitOrbState.YIELDING -> Color(0xFFF3D598).copy(alpha = dynamicAlpha)
        else -> Color(0xFFFFF5D6).copy(alpha = dynamicAlpha)
    }
}

private const val GOLDEN_ORB_AGSL = """
uniform float2 iResolution;
uniform float iTime;
uniform float iEnergy;
uniform float iAudioLevel;
uniform float iDimFactor;
uniform float iCoronaReach;
uniform float iRedAlert;
uniform float iAmberMute;
uniform float iPressFlash;
uniform float iLightMode;

float hash21(float2 p) {
    p = fract(p * float2(123.34, 456.21));
    p += dot(p, p + 45.32);
    return fract(p.x * p.y);
}

float noise(float2 p) {
    float2 i = floor(p);
    float2 f = fract(p);
    float2 u = f * f * (3.0 - 2.0 * f);
    float a = hash21(i);
    float b = hash21(i + float2(1.0, 0.0));
    float c = hash21(i + float2(0.0, 1.0));
    float d = hash21(i + float2(1.0, 1.0));
    return mix(mix(a, b, u.x), mix(c, d, u.x), u.y);
}

float fbm(float2 p) {
    float value = 0.0;
    float amp = 0.52;
    float2x2 rot = float2x2(0.80, 0.60, -0.60, 0.80);
    for (int i = 0; i < 4; i++) {
        value += amp * noise(p);
        p = rot * p * 2.03 + float2(1.7, 9.2);
        amp *= 0.50;
    }
    return value;
}

float2 rotate2d(float2 p, float angle) {
    float s = sin(angle);
    float c = cos(angle);
    return float2(p.x * c - p.y * s, p.x * s + p.y * c);
}

half4 main(float2 fragCoord) {
    float minDim = min(iResolution.x, iResolution.y);
    float2 p = (fragCoord - 0.5 * iResolution) / (0.5 * minDim);
    float r = length(p);
    float angle = atan(p.y, p.x);

    // State color palette (gold default, antique amber when yielding, crimson-gold on safety countdown)
    float3 deepCol = float3(0.15, 0.08, 0.015);
    float3 midCol = float3(0.85, 0.54, 0.07);
    float3 brightCol = float3(0.99, 0.78, 0.26);
    float3 hotCol = float3(1.00, 0.96, 0.78);

    deepCol = mix(deepCol, float3(0.13, 0.08, 0.025), iAmberMute);
    midCol = mix(midCol, float3(0.62, 0.42, 0.11), iAmberMute);
    brightCol = mix(brightCol, float3(0.84, 0.63, 0.23), iAmberMute);
    hotCol = mix(hotCol, float3(0.96, 0.86, 0.62), iAmberMute);

    deepCol = mix(deepCol, float3(0.24, 0.035, 0.03), iRedAlert);
    midCol = mix(midCol, float3(0.86, 0.19, 0.14), iRedAlert);
    brightCol = mix(brightCol, float3(1.00, 0.44, 0.34), iRedAlert);
    hotCol = mix(hotCol, float3(1.00, 0.85, 0.68), iRedAlert);

    float sphereRadius = 0.52 + iAudioLevel * 0.025 + iPressFlash * 0.018;
    float edgeFade = smoothstep(0.995, 0.70, r);

    // 1. Irregular rotating golden outer corona (3 asynchronous orbiting layers)
    float a1 = angle + iTime * 0.62;
    float wobble1 = 0.110 * sin(2.0 * a1 + iTime * 1.15)
        + 0.072 * cos(3.0 * a1 - iTime * 1.62)
        + 0.038 * sin(5.0 * a1 + iTime * 2.28);
    float voicePulse1 = iAudioLevel * (0.125 + 0.060 * sin(3.0 * a1 - iTime * 3.1));
    float coronaDist1 = r - (sphereRadius + wobble1 * iCoronaReach + voicePulse1);
    float corona1 = exp(-max(coronaDist1, 0.0) * (5.2 - iCoronaReach * 1.35)) * smoothstep(sphereRadius - 0.10, sphereRadius + 0.02, r);

    float a2 = angle - iTime * 0.48;
    float wobble2 = 0.125 * cos(2.0 * a2 - iTime * 0.92)
        + 0.068 * sin(3.0 * a2 + iTime * 1.48)
        + 0.035 * cos(4.0 * a2 - iTime * 2.05);
    float voicePulse2 = iAudioLevel * (0.105 + 0.050 * cos(2.0 * a2 + iTime * 2.7));
    float coronaDist2 = r - (sphereRadius + 0.02 + wobble2 * iCoronaReach + voicePulse2);
    float corona2 = exp(-max(coronaDist2, 0.0) * (5.8 - iCoronaReach * 1.30)) * smoothstep(sphereRadius - 0.06, sphereRadius + 0.03, r);

    // Orbiting liquid-gold wisps & crescent flare hugging the rim
    float2 auraUv = rotate2d(p * 2.35, -iTime * 0.36);
    float auraSilk = fbm(auraUv + float2(iTime * 0.26, -iTime * 0.20));
    float rimArc = 0.50 + 0.50 * sin(angle * 2.0 - iTime * 1.45 + auraSilk * 2.6);
    float rimGlow = exp(-abs(r - (sphereRadius + wobble1 * 0.42)) * 16.0) * rimArc;

    float auraIntensity = (corona1 * (0.62 + 0.34 * auraSilk) + corona2 * (0.48 + 0.38 * (1.0 - auraSilk)) + rimGlow * 0.62)
        * edgeFade * (0.76 + iEnergy * 0.36 + iAudioLevel * 0.46 + iPressFlash * 0.45);
    float3 darkAuraColor = mix(midCol, brightCol, clamp(corona2 + auraSilk * 0.55, 0.0, 1.0));
    darkAuraColor = mix(darkAuraColor, hotCol, clamp(rimGlow * 0.85 + iPressFlash * 0.4, 0.0, 1.0));

    // In Light Mode, deepen outer corona to saturated honey/amber-gold with a soft rim shadow so it reads cleanly on #FFFFFF
    float3 lightAuraBase = mix(deepCol * 1.45 + midCol * 0.65, midCol * 0.96, clamp(corona2 + auraSilk * 0.50, 0.0, 1.0));
    lightAuraBase = mix(lightAuraBase, brightCol * 0.92, clamp(rimGlow * 0.55 + iPressFlash * 0.30, 0.0, 1.0));
    float3 auraColor = mix(darkAuraColor, lightAuraBase, iLightMode);
    float lightRimShadow = exp(-max(r - sphereRadius, 0.0) * 11.5)
        * smoothstep(sphereRadius - 0.04, sphereRadius + 0.01, r) * edgeFade;
    auraIntensity = mix(auraIntensity, auraIntensity * 1.18 + lightRimShadow * 0.26, iLightMode);

    // 2. Volumetric luminous sphere with domain-warped flowing silk light & shadow
    float normR = min(r / sphereRadius, 1.0);
    float nz = sqrt(max(0.0, 1.0 - normR * normR));
    float2 sp = (p / sphereRadius) * (0.84 + 0.26 * (1.0 - nz));
    float2 swirlP = rotate2d(sp, iTime * 0.26);

    float2 q = float2(
        fbm(swirlP * 2.15 + float2(iTime * 0.34, -iTime * 0.22)),
        fbm(swirlP * 2.15 + float2(-iTime * 0.28, iTime * 0.36) + float2(5.2, 1.3))
    );
    float silkA = fbm(swirlP * 2.65 + 1.38 * q + float2(iTime * 0.44, -iTime * 0.20));
    float silkB = fbm(swirlP * 3.45 - 1.15 * q + float2(-iTime * 0.31, iTime * 0.49));
    float ribbon = smoothstep(0.28, 0.84, silkA * 0.65 + silkB * 0.45);
    float hotFilament = smoothstep(0.62, 0.90, silkA * silkB * 1.95);

    float3 sphereCol = mix(deepCol, midCol, smoothstep(0.18, 0.66, silkA));
    sphereCol = mix(sphereCol, brightCol, ribbon * (0.85 + iEnergy * 0.25));
    sphereCol = mix(sphereCol, hotCol, hotFilament * (0.72 + iAudioLevel * 0.40 + iPressFlash * 0.35));

    // Inner core radiance & volumetric Fresnel golden rim (safe pow bases for mobile GPUs)
    float coreGlow = pow(max(nz, 0.0001), 1.75) * (0.20 + iEnergy * 0.24 + iAudioLevel * 0.30 + iPressFlash * 0.25);
    sphereCol += brightCol * coreGlow;

    float fresnel = pow(max(1.0 - nz, 0.0001), 2.55);
    float rimOrbit = 0.62 + 0.38 * sin(angle * 2.0 + iTime * 1.25 + silkB * 2.0);
    sphereCol += mix(brightCol, hotCol, rimOrbit) * fresnel * (0.82 + iEnergy * 0.32 + iPressFlash * 0.40);

    // Subtle spherical specular sheen
    float specDist = length(sp - float2(-0.28, -0.32));
    float specular = exp(-specDist * specDist * 7.2) * (0.22 + 0.14 * silkB);
    sphereCol += hotCol * specular;

    // 3. Valid premultiplied alpha composite (sphere over irregular rotating outer golden corona)
    float sphereMask = smoothstep(sphereRadius + 0.016, sphereRadius - 0.016, r);
    float auraAlpha = clamp(auraIntensity * iDimFactor, 0.0, 1.0);
    float3 darkAuraPremul = clamp(auraColor * min(iDimFactor * 1.15, 1.35), 0.0, 1.0) * auraAlpha;
    float3 lightAuraPremul = clamp(auraColor * mix(0.88, 1.02, clamp(iDimFactor, 0.5, 1.2)), 0.0, 1.0) * auraAlpha;
    float3 auraPremul = mix(darkAuraPremul, lightAuraPremul, iLightMode);
    float sphereDim = mix(iDimFactor, clamp(iDimFactor * 0.94, 0.55, 1.08), iLightMode);
    float3 sphereLit = clamp(sphereCol * sphereDim, 0.0, 1.0);
    // Subtle burnished golden contour around sphere edge in Light Mode for crisp spherical definition on white
    float lightContour = smoothstep(0.055, 0.0, abs(r - sphereRadius)) * iLightMode * 0.22;
    sphereLit = mix(sphereLit, deepCol * 1.35 + midCol * 0.35, lightContour);

    float3 outRgb = sphereLit * sphereMask + auraPremul * (1.0 - sphereMask * 0.72);
    float outAlpha = clamp(sphereMask + auraAlpha * (1.0 - sphereMask), 0.0, 1.0);
    outRgb = min(outRgb, float3(outAlpha));
    return half4(half3(outRgb), half(outAlpha));
}
"""
