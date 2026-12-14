package com.example.ui.screens

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.FlightTakeoff
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.ui.theme.CeruleanSky
import com.example.ui.theme.ChampagneGold
import com.example.ui.theme.ImperialNavy
import com.example.ui.theme.MidnightObsidian
import com.example.ui.theme.PureWhite
import com.example.ui.theme.SkyGlow
import com.example.ui.theme.WarmGoldGlow
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * Full-screen animated SKY Copilot launch intro clip displayed immediately when the app opens.
 * Combines orbital flight-arc Canvas motion, pulsing Crown Gold radar rings, the official
 * SKY Prosperity Club crest with metallic shimmer, and a smooth flight progress indicator.
 */
@Composable
fun SkyCopilotIntroScreen(
    onIntroFinished: () -> Unit
) {
    val logoScale = remember { Animatable(0.58f) }
    val logoAlpha = remember { Animatable(0f) }
    val titleAlpha = remember { Animatable(0f) }
    val titleOffsetY = remember { Animatable(28f) }
    val subtitleAlpha = remember { Animatable(0f) }
    val flightProgress = remember { Animatable(0f) }
    val screenFadeOut = remember { Animatable(1f) }
    var hasFinished by remember { mutableStateOf(false) }
    val finishOnce = {
        if (!hasFinished) {
            hasFinished = true
            onIntroFinished()
        }
    }

    val infiniteTransition = rememberInfiniteTransition(label = "copilot_ambient")
    val orbitAngle by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 4800, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "orbit_angle"
    )
    val pulseRadius by infiniteTransition.animateFloat(
        initialValue = 0.88f,
        targetValue = 1.14f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1500, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "pulse_radius"
    )
    val shimmerProgress by infiniteTransition.animateFloat(
        initialValue = -0.4f,
        targetValue = 1.4f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1400, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "gold_shimmer"
    )

    LaunchedEffect(Unit) {
        launch {
            logoAlpha.animateTo(1f, animationSpec = tween(420, easing = FastOutSlowInEasing))
        }
        launch {
            logoScale.animateTo(
                targetValue = 1f,
                animationSpec = spring(
                    dampingRatio = Spring.DampingRatioMediumBouncy,
                    stiffness = Spring.StiffnessLow
                )
            )
        }
        launch {
            delay(360L)
            titleAlpha.animateTo(1f, animationSpec = tween(450, easing = FastOutSlowInEasing))
        }
        launch {
            delay(360L)
            titleOffsetY.animateTo(0f, animationSpec = tween(480, easing = FastOutSlowInEasing))
        }
        launch {
            delay(700L)
            subtitleAlpha.animateTo(1f, animationSpec = tween(450, easing = FastOutSlowInEasing))
        }
        launch {
            delay(200L)
            flightProgress.animateTo(1f, animationSpec = tween(2300, easing = FastOutSlowInEasing))
        }

        delay(2650L)
        screenFadeOut.animateTo(0f, animationSpec = tween(320, easing = FastOutSlowInEasing))
        finishOnce()
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .alpha(screenFadeOut.value)
            .background(
                Brush.verticalGradient(
                    colors = listOf(
                        MidnightObsidian,
                        ImperialNavy,
                        MidnightObsidian
                    )
                )
            )
            .testTag("sky_copilot_intro_screen")
    ) {
        // Animated Copilot orbital flight arcs, pulsing radar rings, and golden starlight
        Canvas(modifier = Modifier.fillMaxSize()) {
            val center = Offset(size.width * 0.5f, size.height * 0.41f)
            val minDim = size.minDimension

            // Soft golden atmospheric aura behind the emblem
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        ChampagneGold.copy(alpha = 0.28f),
                        CeruleanSky.copy(alpha = 0.10f),
                        Color.Transparent
                    ),
                    center = center,
                    radius = minDim * 0.56f * pulseRadius
                ),
                radius = minDim * 0.56f * pulseRadius,
                center = center
            )

            // Concentric Copilot navigation rings
            val ringRadii = listOf(minDim * 0.27f, minDim * 0.37f, minDim * 0.48f)
            ringRadii.forEachIndexed { idx, radius ->
                drawCircle(
                    color = ChampagneGold.copy(alpha = 0.22f - (idx * 0.055f)),
                    radius = radius * (if (idx == 0) pulseRadius else 1f),
                    center = center,
                    style = Stroke(width = (1.8f - idx * 0.35f).dp.toPx())
                )
            }

            // Rotating Copilot dual gold orbital arcs
            val outerArcRadius = minDim * 0.37f
            drawArc(
                brush = Brush.sweepGradient(
                    colors = listOf(Color.Transparent, WarmGoldGlow, ChampagneGold, Color.Transparent),
                    center = center
                ),
                startAngle = orbitAngle,
                sweepAngle = 115f,
                useCenter = false,
                topLeft = Offset(center.x - outerArcRadius, center.y - outerArcRadius),
                size = Size(outerArcRadius * 2f, outerArcRadius * 2f),
                style = Stroke(width = 3.dp.toPx(), cap = StrokeCap.Round)
            )

            val innerArcRadius = minDim * 0.27f
            drawArc(
                brush = Brush.sweepGradient(
                    colors = listOf(Color.Transparent, SkyGlow, CeruleanSky, Color.Transparent),
                    center = center
                ),
                startAngle = -orbitAngle * 1.25f,
                sweepAngle = 90f,
                useCenter = false,
                topLeft = Offset(center.x - innerArcRadius, center.y - innerArcRadius),
                size = Size(innerArcRadius * 2f, innerArcRadius * 2f),
                style = Stroke(width = 2.2.dp.toPx(), cap = StrokeCap.Round)
            )

            // Orbiting beacon node on the gold arc
            val beaconRad = ((orbitAngle + 115f) * PI / 180.0)
            val beaconOffset = Offset(
                x = center.x + (outerArcRadius * cos(beaconRad)).toFloat(),
                y = center.y + (outerArcRadius * sin(beaconRad)).toFloat()
            )
            drawCircle(
                color = WarmGoldGlow,
                radius = 5.dp.toPx(),
                center = beaconOffset
            )
            drawCircle(
                color = WarmGoldGlow.copy(alpha = 0.35f),
                radius = 12.dp.toPx(),
                center = beaconOffset
            )

            // Sweeping Copilot flight trajectory curve across the horizon
            val pathProgress = flightProgress.value.coerceIn(0.05f, 1f)
            val startX = size.width * 0.08f
            val endX = startX + (size.width * 0.84f * pathProgress)
            val curvePath = Path().apply {
                moveTo(startX, size.height * 0.72f)
                quadraticTo(
                    size.width * 0.48f,
                    size.height * 0.56f,
                    endX,
                    size.height * (0.72f - 0.16f * pathProgress)
                )
            }
            drawPath(
                path = curvePath,
                brush = Brush.horizontalGradient(
                    colors = listOf(
                        Color.Transparent,
                        ChampagneGold.copy(alpha = 0.65f),
                        WarmGoldGlow
                    )
                ),
                style = Stroke(width = 2.4.dp.toPx(), cap = StrokeCap.Round)
            )
        }

        // Top-right Skip button (>= 48dp accessible touch target)
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .statusBarsPadding()
                .padding(horizontal = 16.dp, vertical = 8.dp),
            contentAlignment = Alignment.TopEnd
        ) {
            TextButton(
                onClick = finishOnce,
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("intro_skip_button")
            ) {
                Text(
                    text = "Skip",
                    style = MaterialTheme.typography.labelLarge,
                    color = WarmGoldGlow
                )
            }
        }

        // Center Hero Crest + SKY Copilot Motion Typography
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(horizontal = 28.dp, vertical = 32.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Spacer(Modifier.weight(0.7f))

            // Official Gold Crown Crest with sweeping metallic gold sheen
            Box(
                modifier = Modifier
                    .scale(logoScale.value)
                    .alpha(logoAlpha.value)
                    .size(144.dp),
                contentAlignment = Alignment.Center
            ) {
                Surface(
                    shape = RoundedCornerShape(34.dp),
                    color = PureWhite,
                    border = BorderStroke(3.dp, ChampagneGold),
                    shadowElevation = 18.dp,
                    modifier = Modifier.fillMaxSize()
                ) {
                    Box(modifier = Modifier.fillMaxSize()) {
                        Image(
                            painter = painterResource(id = R.drawable.img_spc_official_logo),
                            contentDescription = "SKY Copilot official crest",
                            contentScale = ContentScale.Fit,
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(10.dp)
                        )
                        // Diagonal animated gold shimmer overlay
                        Canvas(modifier = Modifier.fillMaxSize()) {
                            val startX = size.width * shimmerProgress
                            drawRect(
                                brush = Brush.linearGradient(
                                    colors = listOf(
                                        Color.Transparent,
                                        WarmGoldGlow.copy(alpha = 0.34f),
                                        Color.Transparent
                                    ),
                                    start = Offset(startX - size.width * 0.35f, 0f),
                                    end = Offset(startX + size.width * 0.35f, size.height)
                                )
                            )
                        }
                    }
                }
            }

            Spacer(Modifier.height(28.dp))

            // Animated brand pill + headline
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier
                    .alpha(titleAlpha.value)
                    .offset(y = titleOffsetY.value.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(50),
                    color = ChampagneGold.copy(alpha = 0.16f),
                    border = BorderStroke(1.dp, ChampagneGold.copy(alpha = 0.55f))
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Default.FlightTakeoff,
                            contentDescription = null,
                            tint = WarmGoldGlow,
                            modifier = Modifier.size(15.dp)
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = "SKY PROSPERITY CLUB",
                            style = MaterialTheme.typography.labelSmall,
                            color = WarmGoldGlow,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }

                Spacer(Modifier.height(14.dp))

                Text(
                    text = "SKY Copilot",
                    style = MaterialTheme.typography.displayMedium,
                    color = PureWhite,
                    fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.Center
                )
            }

            Spacer(Modifier.height(10.dp))

            Text(
                text = "Your Intelligent Travel, Membership & Global Prosperity Companion",
                style = MaterialTheme.typography.bodyMedium,
                color = PureWhite.copy(alpha = 0.86f),
                textAlign = TextAlign.Center,
                modifier = Modifier
                    .alpha(subtitleAlpha.value)
                    .widthIn(max = 320.dp)
            )

            Spacer(Modifier.weight(1f))

            // Smooth animated golden flight launch bar
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 280.dp)
                    .alpha(subtitleAlpha.value)
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(5.dp)
                        .clip(RoundedCornerShape(50))
                        .background(PureWhite.copy(alpha = 0.14f))
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(flightProgress.value.coerceIn(0.04f, 1f))
                            .height(5.dp)
                            .clip(RoundedCornerShape(50))
                            .background(
                                Brush.horizontalGradient(listOf(ChampagneGold, WarmGoldGlow))
                            )
                    )
                }
                Spacer(Modifier.height(10.dp))
                Text(
                    text = "Preparing live skyprosperityclub.com workspace...",
                    style = MaterialTheme.typography.labelSmall,
                    color = SkyGlow.copy(alpha = 0.9f),
                    textAlign = TextAlign.Center
                )
            }
        }
    }
}
