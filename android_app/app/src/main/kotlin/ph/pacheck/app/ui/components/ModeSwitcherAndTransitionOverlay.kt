package ph.pacheck.app.ui.components

import android.provider.Settings
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Radar
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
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

  val context = LocalContext.current
  val animatorDurationScale = remember(context, transitionEvent.eventId) {
    runCatching {
      Settings.Global.getFloat(context.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f)
    }.getOrDefault(1f)
  }

  if (animatorDurationScale <= 0f) {
    LaunchedEffect(transitionEvent.eventId) {
      onFinished()
    }
    return
  }

  val progress = remember(transitionEvent.eventId) { Animatable(0f) }
  LaunchedEffect(transitionEvent.eventId) {
    progress.snapTo(0f)
    progress.animateTo(
      targetValue = 1f,
      animationSpec = tween(durationMillis = 650, easing = FastOutSlowInEasing),
    )
    onFinished()
  }

  val t = progress.value
  val overlayAlpha = when {
    t < 0.14f -> (t / 0.14f).coerceIn(0f, 1f)
    t > 0.78f -> ((1f - t) / 0.22f).coerceIn(0f, 1f)
    else -> 1f
  }
  val isEnteringScout = transitionEvent.targetMode == PaCheckAppMode.SCOUT
  val scrimColor = if (isEnteringScout) {
    Color(0xFF061B14).copy(alpha = 0.86f * overlayAlpha)
  } else {
    PaCheckObsidian.copy(alpha = 0.82f * overlayAlpha)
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
        onFinished()
      },
  ) {
    Column(
      horizontalAlignment = Alignment.CenterHorizontally,
      verticalArrangement = Arrangement.spacedBy(16.dp),
      modifier = Modifier.padding(24.dp),
    ) {
      Canvas(modifier = Modifier.size(210.dp)) {
        val center = Offset(size.width / 2f, size.height / 2f)
        val maxRadius = size.minDimension * 0.46f

        if (isEnteringScout) {
          val emeraldBright = Color(0xFF34D399)
          // Three staggered expanding emerald radar rings
          for (ringIndex in 0 until 3) {
            val ringProgress = ((t * 1.35f) - ringIndex * 0.22f).coerceIn(0f, 1f)
            if (ringProgress > 0f) {
              val ringRadius = maxRadius * (0.24f + 0.76f * ringProgress)
              val ringAlpha = (1f - ringProgress) * 0.75f * overlayAlpha
              drawCircle(
                color = emeraldBright.copy(alpha = ringAlpha),
                radius = ringRadius,
                center = center,
                style = Stroke(width = (3.4f - 1.6f * ringProgress).dp.toPx()),
              )
            }
          }

          // Sweeping radar beam arc
          val sweepStartAngle = -90f + (t * 320f)
          drawArc(
            brush = Brush.sweepGradient(
              colors = listOf(
                Color.Transparent,
                emeraldBright.copy(alpha = 0.35f * overlayAlpha),
                emeraldBright.copy(alpha = 0.85f * overlayAlpha),
              ),
              center = center,
            ),
            startAngle = sweepStartAngle,
            sweepAngle = 110f,
            useCenter = true,
            topLeft = Offset(center.x - maxRadius * 0.78f, center.y - maxRadius * 0.78f),
            size = Size(maxRadius * 1.56f, maxRadius * 1.56f),
          )

          // Camera viewfinder corner brackets snapping inward
          val bracketSnap = 1f + (1f - t).coerceIn(0f, 1f) * 0.28f
          val halfBox = maxRadius * 0.56f * bracketSnap
          val cornerLen = 18.dp.toPx()
          val bracketStroke = 3.dp.toPx()
          val bracketColor = emeraldBright.copy(alpha = 0.92f * overlayAlpha)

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

          // Center emerald emblem + stylized Scout walking figure
          val emblemRadius = 32.dp.toPx()
          drawCircle(
            color = PaCheckEmerald.copy(alpha = 0.96f * overlayAlpha),
            radius = emblemRadius,
            center = center,
          )
          drawCircle(
            color = PaCheckCrispWhite.copy(alpha = 0.35f * overlayAlpha),
            radius = emblemRadius,
            center = center,
            style = Stroke(width = 2.dp.toPx()),
          )
          val strideSwing = sin(t * PI.toFloat() * 4f) * 4.dp.toPx()
          val figColor = PaCheckCrispWhite.copy(alpha = overlayAlpha)
          drawCircle(
            color = figColor,
            radius = 5.5.dp.toPx(),
            center = Offset(center.x, center.y - 13.dp.toPx()),
          )
          drawLine(
            color = figColor,
            start = Offset(center.x, center.y - 6.dp.toPx()),
            end = Offset(center.x, center.y + 6.dp.toPx()),
            strokeWidth = 3.2.dp.toPx(),
            cap = StrokeCap.Round,
          )
          drawLine(
            color = figColor,
            start = Offset(center.x, center.y - 2.dp.toPx()),
            end = Offset(center.x - 8.dp.toPx(), center.y + 3.dp.toPx() + strideSwing * 0.4f),
            strokeWidth = 2.6.dp.toPx(),
            cap = StrokeCap.Round,
          )
          drawLine(
            color = figColor,
            start = Offset(center.x, center.y - 2.dp.toPx()),
            end = Offset(center.x + 8.dp.toPx(), center.y + 3.dp.toPx() - strideSwing * 0.4f),
            strokeWidth = 2.6.dp.toPx(),
            cap = StrokeCap.Round,
          )
          drawLine(
            color = figColor,
            start = Offset(center.x, center.y + 6.dp.toPx()),
            end = Offset(center.x - 6.dp.toPx() - strideSwing * 0.5f, center.y + 17.dp.toPx()),
            strokeWidth = 3.dp.toPx(),
            cap = StrokeCap.Round,
          )
          drawLine(
            color = figColor,
            start = Offset(center.x, center.y + 6.dp.toPx()),
            end = Offset(center.x + 6.dp.toPx() + strideSwing * 0.5f, center.y + 17.dp.toPx()),
            strokeWidth = 3.dp.toPx(),
            cap = StrokeCap.Round,
          )
        } else {
          // Entering Requester Mode: street ripple + animated map-pin drop + check lens
          val landingPoint = Offset(center.x, center.y + 24.dp.toPx())
          val emeraldTint = Color(0xFF34D399)

          // Expanding street ripples after pin touch-down
          val ripplePhase = ((t - 0.22f) / 0.78f).coerceIn(0f, 1f)
          for (rippleIndex in 0 until 2) {
            val singleRipple = (ripplePhase * 1.25f - rippleIndex * 0.26f).coerceIn(0f, 1f)
            if (singleRipple > 0f) {
              val rx = maxRadius * (0.22f + 0.78f * singleRipple)
              val ry = rx * 0.38f
              val rippleAlpha = (1f - singleRipple) * 0.75f * overlayAlpha
              drawOval(
                color = emeraldTint.copy(alpha = rippleAlpha),
                topLeft = Offset(landingPoint.x - rx, landingPoint.y - ry),
                size = Size(rx * 2f, ry * 2f),
                style = Stroke(width = 2.6.dp.toPx()),
              )
            }
          }

          // Subtle street ground dot
          drawOval(
            color = PaCheckCrispWhite.copy(alpha = 0.25f * overlayAlpha),
            topLeft = Offset(landingPoint.x - 16.dp.toPx(), landingPoint.y - 5.dp.toPx()),
            size = Size(32.dp.toPx(), 10.dp.toPx()),
          )

          // Animated map-pin drop with crisp landing settle
          val dropProgress = (t / 0.42f).coerceIn(0f, 1f)
          val bounceOffset = if (dropProgress < 1f) {
            val inv = 1f - dropProgress
            -68.dp.toPx() * inv * inv
          } else {
            val settle = ((t - 0.42f) / 0.26f).coerceIn(0f, 1f)
            -sin(settle * PI.toFloat()) * 6.dp.toPx()
          }
          val pinTipY = landingPoint.y + bounceOffset
          val pinHeadCenter = Offset(center.x, pinTipY - 34.dp.toPx())
          val pinHeadRadius = 24.dp.toPx()

          val pinPath = Path().apply {
            moveTo(center.x, pinTipY)
            lineTo(pinHeadCenter.x - pinHeadRadius * 0.78f, pinHeadCenter.y + pinHeadRadius * 0.56f)
            lineTo(pinHeadCenter.x + pinHeadRadius * 0.78f, pinHeadCenter.y + pinHeadRadius * 0.56f)
            close()
          }
          drawPath(path = pinPath, color = PaCheckEmerald.copy(alpha = overlayAlpha))
          drawCircle(
            color = PaCheckEmerald.copy(alpha = overlayAlpha),
            radius = pinHeadRadius,
            center = pinHeadCenter,
          )
          drawCircle(
            color = PaCheckCrispWhite.copy(alpha = overlayAlpha),
            radius = pinHeadRadius * 0.48f,
            center = pinHeadCenter,
          )
          drawCircle(
            color = PaCheckEmerald.copy(alpha = overlayAlpha),
            radius = pinHeadRadius * 0.22f,
            center = pinHeadCenter,
          )
        }
      }

      Surface(
        shape = RoundedCornerShape(50),
        color = if (isEnteringScout) {
          PaCheckEmerald.copy(alpha = 0.96f * overlayAlpha)
        } else {
          PaCheckCrispWhite.copy(alpha = 0.96f * overlayAlpha)
        },
        shadowElevation = 6.dp,
      ) {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(8.dp),
          modifier = Modifier.padding(horizontal = 18.dp, vertical = 10.dp),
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
        text = if (isTaglishLanguage) "I-tap para laktawan" else "Tap anywhere to skip",
        style = MaterialTheme.typography.labelSmall,
        color = PaCheckCrispWhite.copy(alpha = 0.68f * overlayAlpha),
      )
    }
  }
}
