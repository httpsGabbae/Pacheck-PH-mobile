package ph.pacheck.app.ui.components

import android.provider.Settings
import androidx.activity.compose.BackHandler
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Radar
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import ph.pacheck.app.data.ModeTransitionEvent
import ph.pacheck.app.data.PaCheckAppMode
import ph.pacheck.app.ui.theme.PaCheckCrispWhite
import ph.pacheck.app.ui.theme.PaCheckEmerald
import ph.pacheck.app.ui.theme.PaCheckObsidian
import kotlin.math.PI
import kotlin.math.sin

@Composable
fun SlidingRoleModeSwitcherPill(
  activeMode: PaCheckAppMode,
  isBusy: Boolean,
  isTaglishLanguage: Boolean,
  onSelectMode: (PaCheckAppMode) -> Unit,
  modifier: Modifier = Modifier,
  isCompact: Boolean = false,
) {
  val isScoutMode = activeMode == PaCheckAppMode.SCOUT
  val pillHeight = if (isCompact) 40.dp else 46.dp
  val innerPadding = 3.dp

  val activeCapsuleColor by animateColorAsState(
    targetValue = if (isScoutMode) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.secondary,
    animationSpec = tween(durationMillis = 220),
    label = "mode_pill_capsule_color",
  )
  val requesterTextColor by animateColorAsState(
    targetValue = if (!isScoutMode) MaterialTheme.colorScheme.onSecondary else MaterialTheme.colorScheme.onSurfaceVariant,
    animationSpec = tween(durationMillis = 180),
    label = "requester_pill_text_color",
  )
  val scoutTextColor by animateColorAsState(
    targetValue = if (isScoutMode) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
    animationSpec = tween(durationMillis = 180),
    label = "scout_pill_text_color",
  )

  Surface(
    shape = RoundedCornerShape(50),
    color = MaterialTheme.colorScheme.surface.copy(alpha = 0.96f),
    border = BorderStroke(
      width = 1.dp,
      color = if (isScoutMode) {
        MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)
      } else {
        MaterialTheme.colorScheme.outline.copy(alpha = 0.35f)
      },
    ),
    shadowElevation = if (isCompact) 4.dp else 2.dp,
    modifier = modifier.height(pillHeight),
  ) {
    BoxWithConstraints(
      modifier = Modifier
        .fillMaxSize()
        .padding(innerPadding),
    ) {
      val segmentWidth = maxWidth / 2
      val capsuleOffset by animateDpAsState(
        targetValue = if (isScoutMode) segmentWidth else 0.dp,
        animationSpec = spring(
          dampingRatio = 0.82f,
          stiffness = Spring.StiffnessMedium,
        ),
        label = "mode_pill_slide_offset",
      )

      Box(
        modifier = Modifier
          .offset(x = capsuleOffset)
          .width(segmentWidth)
          .fillMaxHeight()
          .clip(RoundedCornerShape(50))
          .background(activeCapsuleColor),
      )

      Row(modifier = Modifier.fillMaxSize()) {
        val requesterLabel = "Requester"
        val scoutLabel = "Scout"

        Box(
          contentAlignment = Alignment.Center,
          modifier = Modifier
            .weight(1f)
            .fillMaxHeight()
            .clip(RoundedCornerShape(50))
            .semantics {
              role = Role.Tab
              selected = !isScoutMode
            }
            .clickable(enabled = !isBusy) {
              if (activeMode != PaCheckAppMode.REQUESTER) {
                onSelectMode(PaCheckAppMode.REQUESTER)
              }
            },
        ) {
          Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp),
          ) {
            Icon(
              imageVector = Icons.Default.LocationOn,
              contentDescription = null,
              tint = requesterTextColor,
              modifier = Modifier.size(if (isCompact) 15.dp else 17.dp),
            )
            Text(
              text = requesterLabel,
              style = if (isCompact) MaterialTheme.typography.labelMedium else MaterialTheme.typography.labelLarge,
              fontWeight = if (!isScoutMode) FontWeight.Bold else FontWeight.Medium,
              color = requesterTextColor,
              maxLines = 1,
            )
          }
        }

        Box(
          contentAlignment = Alignment.Center,
          modifier = Modifier
            .weight(1f)
            .fillMaxHeight()
            .clip(RoundedCornerShape(50))
            .semantics {
              role = Role.Tab
              selected = isScoutMode
            }
            .clickable(enabled = !isBusy) {
              if (activeMode != PaCheckAppMode.SCOUT) {
                onSelectMode(PaCheckAppMode.SCOUT)
              }
            },
        ) {
          Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp),
          ) {
            Icon(
              imageVector = Icons.Default.Radar,
              contentDescription = null,
              tint = scoutTextColor,
              modifier = Modifier.size(if (isCompact) 15.dp else 17.dp),
            )
            Text(
              text = scoutLabel,
              style = if (isCompact) MaterialTheme.typography.labelMedium else MaterialTheme.typography.labelLarge,
              fontWeight = if (isScoutMode) FontWeight.Bold else FontWeight.Medium,
              color = scoutTextColor,
              maxLines = 1,
            )
          }
        }
      }
    }
  }
}

@Composable
fun ScoutReadyClipBanner(
  readyClipCount: Int,
  isBusy: Boolean,
  onSwitchToRequesterMode: () -> Unit,
  modifier: Modifier = Modifier,
) {
  if (readyClipCount <= 0) return

  Surface(
    shape = RoundedCornerShape(16.dp),
    color = MaterialTheme.colorScheme.primaryContainer,
    border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)),
    modifier = modifier.fillMaxWidth(),
  ) {
    Row(
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(10.dp),
      modifier = Modifier
        .fillMaxWidth()
        .padding(horizontal = 12.dp, vertical = 10.dp),
    ) {
      Icon(
        imageVector = Icons.Default.PlayArrow,
        contentDescription = null,
        tint = MaterialTheme.colorScheme.primary,
        modifier = Modifier.size(22.dp),
      )
      Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(
          text = "Your street clip is ready — Switch to Requester Mode to watch",
          style = MaterialTheme.typography.labelLarge,
          color = MaterialTheme.colorScheme.onPrimaryContainer,
        )
        if (readyClipCount > 1) {
          Text(
            text = "$readyClipCount street clips ready to review",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.85f),
          )
        }
      }
      Button(
        onClick = onSwitchToRequesterMode,
        enabled = !isBusy,
        shape = RoundedCornerShape(50),
        colors = ButtonDefaults.buttonColors(
          containerColor = MaterialTheme.colorScheme.primary,
          contentColor = MaterialTheme.colorScheme.onPrimary,
        ),
      ) {
        Text("Switch", style = MaterialTheme.typography.labelMedium)
      }
    }
  }
}

@Composable
fun ScoutModeLocationDisclosureDialog(
  onAccept: () -> Unit,
  onDismiss: () -> Unit,
) {
  AlertDialog(
    onDismissRequest = onDismiss,
    icon = {
      Icon(
        imageVector = Icons.Default.LocationOn,
        contentDescription = null,
        tint = MaterialTheme.colorScheme.primary,
      )
    },
    title = { Text("Foreground Location for Scout Mode") },
    text = {
      Text(
        "PaCheck PH checks your GPS only while Scout Mode is active with the app open on screen, so we can match you with nearby street checks. Your location is never tracked in the background.",
      )
    },
    confirmButton = {
      Button(onClick = onAccept) {
        Text("Continue")
      }
    },
    dismissButton = {
      TextButton(onClick = onDismiss) {
        Text("Not now")
      }
    },
  )
}

@Composable
fun RoleModeTransitionOverlay(
  transitionEvent: ModeTransitionEvent?,
  isTaglishLanguage: Boolean,
  onFinished: () -> Unit,
) {
  if (transitionEvent == null) return

  BackHandler(enabled = true) {
    onFinished()
  }

  val context = LocalContext.current
  val animatorDurationScale = remember(context, transitionEvent.eventId) {
    runCatching {
      Settings.Global.getFloat(context.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f)
    }.getOrDefault(1f)
  }
  val isReducedMotion = animatorDurationScale <= 0f

  val entranceProgress = remember(transitionEvent.eventId) { Animatable(if (isReducedMotion) 1f else 0f) }
  LaunchedEffect(transitionEvent.eventId, isReducedMotion) {
    if (isReducedMotion) {
      entranceProgress.snapTo(1f)
    } else {
      entranceProgress.snapTo(0f)
      entranceProgress.animateTo(
        targetValue = 1f,
        animationSpec = tween(durationMillis = 650, easing = FastOutSlowInEasing),
      )
    }
  }

  val ambientCycle = if (isReducedMotion) {
    0.55f
  } else {
    val infiniteTransition = rememberInfiniteTransition(label = "mode_modal_emblem_cycle")
    val animatedCycle by infiniteTransition.animateFloat(
      initialValue = 0f,
      targetValue = 1f,
      animationSpec = infiniteRepeatable(
        animation = tween(durationMillis = 1800, easing = LinearEasing),
        repeatMode = RepeatMode.Restart,
      ),
      label = "mode_modal_emblem_phase",
    )
    animatedCycle
  }

  val t = entranceProgress.value
  val isEnteringScout = transitionEvent.targetMode == PaCheckAppMode.SCOUT
  val scrimColor = if (isEnteringScout) {
    Color(0xFF04140E).copy(alpha = 0.72f)
  } else {
    PaCheckObsidian.copy(alpha = 0.70f)
  }
  val modalCardColor = if (isEnteringScout) Color(0xFF0B251B) else Color(0xFF141B18)
  val modalBorderColor = if (isEnteringScout) {
    Color(0xFF34D399).copy(alpha = 0.45f)
  } else {
    PaCheckCrispWhite.copy(alpha = 0.18f)
  }

  Box(
    contentAlignment = Alignment.Center,
    modifier = Modifier
      .fillMaxSize()
      .background(scrimColor)
      .clickable(
        interactionSource = remember { MutableInteractionSource() },
        indication = null,
      ) {
        // Consume background taps; modal closes only via top-right X button or system back.
      },
  ) {
    Surface(
      shape = RoundedCornerShape(26.dp),
      color = modalCardColor,
      border = BorderStroke(1.2.dp, modalBorderColor),
      shadowElevation = 14.dp,
      modifier = Modifier
        .padding(horizontal = 24.dp)
        .widthIn(max = 340.dp)
        .fillMaxWidth(),
    ) {
      Box(modifier = Modifier.fillMaxWidth()) {
        Surface(
          shape = CircleShape,
          color = PaCheckCrispWhite.copy(alpha = 0.12f),
          modifier = Modifier
            .align(Alignment.TopEnd)
            .padding(top = 12.dp, end = 12.dp)
            .size(44.dp),
        ) {
          IconButton(
            onClick = onFinished,
            modifier = Modifier.fillMaxSize(),
          ) {
            Icon(
              imageVector = Icons.Default.Close,
              contentDescription = "Close",
              tint = PaCheckCrispWhite,
              modifier = Modifier.size(20.dp),
            )
          }
        }

        Column(
          horizontalAlignment = Alignment.CenterHorizontally,
          verticalArrangement = Arrangement.spacedBy(14.dp),
          modifier = Modifier
            .fillMaxWidth()
            .padding(start = 22.dp, end = 22.dp, top = 30.dp, bottom = 24.dp),
        ) {
          Canvas(modifier = Modifier.size(190.dp)) {
            val center = Offset(size.width / 2f, size.height / 2f)
            val maxRadius = size.minDimension * 0.46f

            if (isEnteringScout) {
              val emeraldBright = Color(0xFF34D399)
              for (ringIndex in 0 until 3) {
                val ringProgress = ((ambientCycle + ringIndex * 0.33f) % 1f)
                val ringRadius = maxRadius * (0.24f + 0.76f * ringProgress)
                val ringAlpha = (1f - ringProgress) * 0.72f
                drawCircle(
                  color = emeraldBright.copy(alpha = ringAlpha),
                  radius = ringRadius,
                  center = center,
                  style = Stroke(width = (3.2f - 1.5f * ringProgress).dp.toPx()),
                )
              }

              val sweepStartAngle = -90f + (ambientCycle * 360f)
              drawArc(
                brush = Brush.sweepGradient(
                  colors = listOf(
                    Color.Transparent,
                    emeraldBright.copy(alpha = 0.32f),
                    emeraldBright.copy(alpha = 0.80f),
                  ),
                  center = center,
                ),
                startAngle = sweepStartAngle,
                sweepAngle = 110f,
                useCenter = true,
                topLeft = Offset(center.x - maxRadius * 0.78f, center.y - maxRadius * 0.78f),
                size = Size(maxRadius * 1.56f, maxRadius * 1.56f),
              )

              val bracketSnap = 1f + (1f - t).coerceIn(0f, 1f) * 0.25f
              val halfBox = maxRadius * 0.56f * bracketSnap
              val cornerLen = 16.dp.toPx()
              val bracketStroke = 3.dp.toPx()
              val bracketColor = emeraldBright.copy(alpha = 0.92f)

              val corners = listOf(
                Pair(Offset(center.x - halfBox, center.y - halfBox), Pair(1f, 1f)),
                Pair(Offset(center.x + halfBox, center.y - halfBox), Pair(-1f, 1f)),
                Pair(Offset(center.x - halfBox, center.y + halfBox), Pair(1f, -1f)),
                Pair(Offset(center.x + halfBox, center.y + halfBox), Pair(-1f, -1f)),
              )
              for ((cornerPoint, dirs) in corners) {
                drawLine(
                  color = bracketColor,
                  start = cornerPoint,
                  end = Offset(cornerPoint.x + cornerLen * dirs.first, cornerPoint.y),
                  strokeWidth = bracketStroke,
                  cap = StrokeCap.Round,
                )
                drawLine(
                  color = bracketColor,
                  start = cornerPoint,
                  end = Offset(cornerPoint.x, cornerPoint.y + cornerLen * dirs.second),
                  strokeWidth = bracketStroke,
                  cap = StrokeCap.Round,
                )
              }

              val emblemRadius = 30.dp.toPx()
              drawCircle(
                color = PaCheckEmerald,
                radius = emblemRadius,
                center = center,
              )
              drawCircle(
                color = PaCheckCrispWhite.copy(alpha = 0.35f),
                radius = emblemRadius,
                center = center,
                style = Stroke(width = 2.dp.toPx()),
              )
              val strideSwing = if (isReducedMotion) 0f else sin(ambientCycle * PI.toFloat() * 4f) * 3.5.dp.toPx()
              val figColor = PaCheckCrispWhite
              drawCircle(
                color = figColor,
                radius = 5.2.dp.toPx(),
                center = Offset(center.x, center.y - 12.dp.toPx()),
              )
              drawLine(
                color = figColor,
                start = Offset(center.x, center.y - 5.5.dp.toPx()),
                end = Offset(center.x, center.y + 5.5.dp.toPx()),
                strokeWidth = 3.dp.toPx(),
                cap = StrokeCap.Round,
              )
              drawLine(
                color = figColor,
                start = Offset(center.x, center.y - 2.dp.toPx()),
                end = Offset(center.x - 7.5.dp.toPx(), center.y + 3.dp.toPx() + strideSwing * 0.4f),
                strokeWidth = 2.5.dp.toPx(),
                cap = StrokeCap.Round,
              )
              drawLine(
                color = figColor,
                start = Offset(center.x, center.y - 2.dp.toPx()),
                end = Offset(center.x + 7.5.dp.toPx(), center.y + 3.dp.toPx() - strideSwing * 0.4f),
                strokeWidth = 2.5.dp.toPx(),
                cap = StrokeCap.Round,
              )
              drawLine(
                color = figColor,
                start = Offset(center.x, center.y + 5.5.dp.toPx()),
                end = Offset(center.x - 5.5.dp.toPx() - strideSwing * 0.5f, center.y + 16.dp.toPx()),
                strokeWidth = 2.8.dp.toPx(),
                cap = StrokeCap.Round,
              )
              drawLine(
                color = figColor,
                start = Offset(center.x, center.y + 5.5.dp.toPx()),
                end = Offset(center.x + 5.5.dp.toPx() + strideSwing * 0.5f, center.y + 16.dp.toPx()),
                strokeWidth = 2.8.dp.toPx(),
                cap = StrokeCap.Round,
              )
            } else {
              val landingPoint = Offset(center.x, center.y + 22.dp.toPx())
              val emeraldTint = Color(0xFF34D399)

              for (rippleIndex in 0 until 2) {
                val singleRipple = ((ambientCycle + rippleIndex * 0.5f) % 1f)
                val rx = maxRadius * (0.22f + 0.78f * singleRipple)
                val ry = rx * 0.38f
                val rippleAlpha = (1f - singleRipple) * 0.72f
                drawOval(
                  color = emeraldTint.copy(alpha = rippleAlpha),
                  topLeft = Offset(landingPoint.x - rx, landingPoint.y - ry),
                  size = Size(rx * 2f, ry * 2f),
                  style = Stroke(width = 2.4.dp.toPx()),
                )
              }

              drawOval(
                color = PaCheckCrispWhite.copy(alpha = 0.25f),
                topLeft = Offset(landingPoint.x - 16.dp.toPx(), landingPoint.y - 5.dp.toPx()),
                size = Size(32.dp.toPx(), 10.dp.toPx()),
              )

              val dropProgress = (t / 0.48f).coerceIn(0f, 1f)
              val bounceOffset = if (isReducedMotion) {
                0f
              } else if (dropProgress < 1f) {
                val inv = 1f - dropProgress
                -60.dp.toPx() * inv * inv
              } else {
                val settle = ((t - 0.48f) / 0.32f).coerceIn(0f, 1f)
                -sin(settle * PI.toFloat()) * 5.dp.toPx()
              }
              val pinTipY = landingPoint.y + bounceOffset
              val pinHeadCenter = Offset(center.x, pinTipY - 32.dp.toPx())
              val pinHeadRadius = 23.dp.toPx()

              val pinPath = Path().apply {
                moveTo(center.x, pinTipY)
                lineTo(pinHeadCenter.x - pinHeadRadius * 0.78f, pinHeadCenter.y + pinHeadRadius * 0.56f)
                lineTo(pinHeadCenter.x + pinHeadRadius * 0.78f, pinHeadCenter.y + pinHeadRadius * 0.56f)
                close()
              }
              drawPath(path = pinPath, color = PaCheckEmerald)
              drawCircle(
                color = PaCheckEmerald,
                radius = pinHeadRadius,
                center = pinHeadCenter,
              )
              drawCircle(
                color = PaCheckCrispWhite,
                radius = pinHeadRadius * 0.48f,
                center = pinHeadCenter,
              )
              drawCircle(
                color = PaCheckEmerald,
                radius = pinHeadRadius * 0.22f,
                center = pinHeadCenter,
              )
            }
          }

          Surface(
            shape = RoundedCornerShape(50),
            color = if (isEnteringScout) PaCheckEmerald else PaCheckCrispWhite,
            shadowElevation = 4.dp,
          ) {
            Row(
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(8.dp),
              modifier = Modifier.padding(horizontal = 16.dp, vertical = 9.dp),
            ) {
              Icon(
                imageVector = if (isEnteringScout) Icons.Default.Videocam else Icons.Default.Search,
                contentDescription = null,
                tint = if (isEnteringScout) PaCheckCrispWhite else PaCheckEmerald,
                modifier = Modifier.size(18.dp),
              )
              Text(
                text = if (isEnteringScout) {
                  "Scout Mode Active • Radar On"
                } else {
                  "Requester Mode • Tap Any Street"
                },
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color = if (isEnteringScout) PaCheckCrispWhite else PaCheckObsidian,
              )
            }
          }

          Text(
            text = if (isEnteringScout) {
              if (isTaglishLanguage) {
                "Bukas na ang Scout Radar. Tanggapin ang malapit na street checks para kumita ng Scout Points."
              } else {
                "Scout Radar is live. Claim nearby street checks and film 3-second silent clips to earn Scout Points."
              }
            } else {
              if (isTaglishLanguage) {
                "Puwede ka nang mag-tap ng kahit anong pampublikong kalsada para magpa-check o manood ng clips."
              } else {
                "Tap any public street on the map to send a live check request or watch your street clips."
              }
            },
            style = MaterialTheme.typography.bodySmall,
            textAlign = TextAlign.Center,
            color = PaCheckCrispWhite.copy(alpha = 0.84f),
          )
        }
      }
    }
  }
}
