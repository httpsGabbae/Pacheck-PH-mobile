package ph.pacheck.app.ui.screens

import androidx.annotation.OptIn
import android.content.Intent
import androidx.compose.foundation.background
import androidx.compose.runtime.rememberCoroutineScope
import kotlinx.coroutines.launch
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.okhttp.OkHttpDataSource
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.ui.PlayerView
import ph.pacheck.app.data.PaCheckBackendApiClient
import ph.pacheck.app.data.PaCheckDomainHelpers
import ph.pacheck.app.data.RequesterCheckRecord

@OptIn(UnstableApi::class)
@Composable
fun MutedClipPlayerAndSafetySheet(
  clipRecord: RequesterCheckRecord,
  isUnlockedByViewer: Boolean = false,
  isTaglishLanguage: Boolean,
  isBusy: Boolean,
  errorMessage: String? = null,
  apiClient: PaCheckBackendApiClient,
  onApproveClip: (Int) -> Unit,
  onReportClip: (reconRequestId: Int, reason: String) -> Unit,
  onBlockContributor: (scoutUserId: Int) -> Unit,
  onCreateTemporaryShareUrl: suspend (reconRequestId: Int) -> String?,
  onClose: () -> Unit,
) {
  val context = LocalContext.current
  val lifecycleOwner = LocalLifecycleOwner.current
  val coroutineScope = rememberCoroutineScope()
  var showReportPicker by remember { mutableStateOf(false) }
  var showBlockConfirmation by remember { mutableStateOf(false) }
  var isVideoBuffering by remember { mutableStateOf(true) }
  var isCreatingShareLink by remember { mutableStateOf(false) }
  var playbackErrorMessage by remember { mutableStateOf<String?>(null) }

  val exoPlayer = remember(clipRecord.reconRequestId) {
    val authHttpClient = apiClient.createAuthenticatedPlaybackHttpClient()
    val dataSourceFactory = OkHttpDataSource.Factory(authHttpClient)
    ExoPlayer.Builder(context)
      .setMediaSourceFactory(DefaultMediaSourceFactory(dataSourceFactory))
      .build()
      .apply {
        volume = 0f
        repeatMode = Player.REPEAT_MODE_ONE
        addListener(
          object : Player.Listener {
            override fun onPlaybackStateChanged(playbackState: Int) {
              isVideoBuffering = playbackState == Player.STATE_BUFFERING
              if (playbackState == Player.STATE_READY) {
                playbackErrorMessage = null
              }
            }

            override fun onPlayerError(error: PlaybackException) {
              isVideoBuffering = false
              playbackErrorMessage = "Could not load this silent clip. Check your connection and tap Retry."
            }
          },
        )
        setMediaItem(MediaItem.fromUri(apiClient.buildClipStreamUrl(clipRecord.reconRequestId)))
        prepare()
        playWhenReady = true
      }
  }

  DisposableEffect(exoPlayer, lifecycleOwner) {
    val lifecycleObserver = LifecycleEventObserver { _, event ->
      when (event) {
        Lifecycle.Event.ON_PAUSE, Lifecycle.Event.ON_STOP -> exoPlayer.pause()
        Lifecycle.Event.ON_RESUME -> if (playbackErrorMessage == null) exoPlayer.play()
        else -> Unit
      }
    }
    lifecycleOwner.lifecycle.addObserver(lifecycleObserver)
    onDispose {
      lifecycleOwner.lifecycle.removeObserver(lifecycleObserver)
      exoPlayer.release()
    }
  }

  if (showReportPicker) {
    AlertDialog(
      onDismissRequest = { showReportPicker = false },
      title = { Text("Report this clip") },
      text = {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
          Text("Choose what went wrong:", style = MaterialTheme.typography.bodySmall)
          listOf(
            "wrong_location" to "Wrong location or spot",
            "unusable_or_fake" to "Blurry, dark, or unusable clip",
            "inappropriate_or_privacy" to "Inappropriate or private scene",
          ).forEach { (reasonKey, label) ->
            OutlinedButton(
              onClick = {
                showReportPicker = false
                onReportClip(clipRecord.reconRequestId, reasonKey)
              },
              modifier = Modifier.fillMaxWidth(),
            ) {
              Text(label)
            }
          }
        }
      },
      confirmButton = {},
      dismissButton = {
        TextButton(onClick = { showReportPicker = false }) { Text("Cancel") }
      },
    )
  }

  val scoutId = clipRecord.claimedByScoutId
  if (showBlockConfirmation && scoutId != null) {
    AlertDialog(
      onDismissRequest = { showBlockConfirmation = false },
      title = { Text("Block contributor?") },
      text = {
        Text(
          "You will no longer see clips or requests from ${clipRecord.scoutDisplayName ?: "this Scout"}. You can unblock them anytime in Account settings.",
        )
      },
      confirmButton = {
        Button(
          onClick = {
            showBlockConfirmation = false
            onBlockContributor(scoutId)
          },
          colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
        ) {
          Text("Block Now")
        }
      },
      dismissButton = {
        TextButton(onClick = { showBlockConfirmation = false }) { Text("Cancel") }
      },
    )
  }

  Box(
    modifier = Modifier
      .fillMaxSize()
      .background(Color(0xFF0C0F0E))
      .safeDrawingPadding(),
  ) {
    AndroidView(
      modifier = Modifier.fillMaxSize(),
      factory = { ctx ->
        PlayerView(ctx).apply {
          player = exoPlayer
          useController = false
        }
      },
    )

    if (isVideoBuffering && playbackErrorMessage == null) {
      androidx.compose.material3.CircularProgressIndicator(
        modifier = Modifier.align(Alignment.Center),
        color = Color(0xFF34D399),
      )
    }

    if (playbackErrorMessage != null) {
      Surface(
        color = Color(0xE6111513),
        shape = RoundedCornerShape(16.dp),
        modifier = Modifier
          .align(Alignment.Center)
          .padding(24.dp),
      ) {
        Column(
          modifier = Modifier.padding(18.dp),
          horizontalAlignment = Alignment.CenterHorizontally,
          verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
          Text(playbackErrorMessage ?: "", color = Color.White, style = MaterialTheme.typography.bodyMedium)
          Button(
            onClick = {
              playbackErrorMessage = null
              isVideoBuffering = true
              exoPlayer.prepare()
              exoPlayer.playWhenReady = true
            },
          ) {
            Text("Retry Playback")
          }
        }
      }
    }

    // Top metadata overlay
    Row(
      verticalAlignment = Alignment.CenterVertically,
      modifier = Modifier
        .fillMaxWidth()
        .padding(14.dp),
    ) {
      Surface(
        color = Color(0xCC111513),
        shape = RoundedCornerShape(14.dp),
        modifier = Modifier.weight(1f),
      ) {
        Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)) {
          Text(clipRecord.locationName, style = MaterialTheme.typography.titleMedium, color = Color.White, maxLines = 1)
          Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Icon(Icons.AutoMirrored.Filled.VolumeOff, contentDescription = "Muted", tint = Color(0xFFA7F3D0), modifier = Modifier.size(14.dp))
            Text(
              text = buildString {
                append(PaCheckDomainHelpers.formatCheckCategoryLabel(clipRecord.reconTag, isTaglishLanguage))
                val freshnessLabel = clipRecord.freshness?.freshnessLabel.orEmpty()
                if (freshnessLabel.isNotBlank()) append(" • $freshnessLabel")
                val dist = clipRecord.freshness?.recordingDistanceMeters
                if (dist != null) append(" • ${dist}m from pin")
                append(" • Auto-deletes 24h")
              },
              style = MaterialTheme.typography.bodySmall,
              color = Color(0xFFD4DFD9),
            )
          }
        }
      }
      Spacer(modifier = Modifier.size(8.dp))
      Surface(color = Color(0xCC111513), shape = RoundedCornerShape(50)) {
        IconButton(onClick = onClose) {
          Icon(Icons.Default.Close, contentDescription = "Close clip", tint = Color.White)
        }
      }
    }

    // Bottom review actions: Approve, Report, and Instant Block Contributor
    Surface(
      color = Color(0xEB111513),
      shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp),
      modifier = Modifier
        .align(Alignment.BottomCenter)
        .fillMaxWidth(),
    ) {
      Column(
        modifier = Modifier.padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        if (!errorMessage.isNullOrBlank()) {
          Surface(
            color = Color(0xDDC81E1E),
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier.fillMaxWidth(),
          ) {
            Text(
              text = errorMessage,
              style = MaterialTheme.typography.bodySmall,
              color = Color.White,
              modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
            )
          }
        }
        if (!clipRecord.scoutQuickVerdict.isNullOrBlank()) {
          Text(
            text = "Scout update: ${clipRecord.scoutQuickVerdict}",
            style = MaterialTheme.typography.titleMedium,
            color = Color(0xFF34D399),
          )
        }
        if (!clipRecord.aiMatchSummary.isNullOrBlank()) {
          Text(
            text = clipRecord.aiMatchSummary,
            style = MaterialTheme.typography.bodySmall,
            color = Color(0xFFD4DFD9),
          )
        }

        if (!isUnlockedByViewer && clipRecord.requestStatus == "submitted") {
          Button(
            onClick = { onApproveClip(clipRecord.reconRequestId) },
            enabled = !isBusy,
            modifier = Modifier
              .fillMaxWidth()
              .height(48.dp),
          ) {
            Icon(Icons.Default.CheckCircle, contentDescription = null)
            Spacer(modifier = Modifier.size(8.dp))
            Text("Approve Clip (+15 pts to Scout)")
          }
        }

        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
          if (!isUnlockedByViewer && (clipRecord.requestStatus == "submitted" || clipRecord.requestStatus == "approved")) {
            OutlinedButton(
              onClick = { showReportPicker = true },
              enabled = !isBusy,
              modifier = Modifier.weight(1f),
            ) {
              Icon(Icons.Default.Flag, contentDescription = null, tint = Color(0xFFFCD34D))
              Spacer(modifier = Modifier.size(6.dp))
              Text("Report", color = Color(0xFFFCD34D))
            }
          }
          if (scoutId != null) {
            OutlinedButton(
              onClick = { showBlockConfirmation = true },
              enabled = !isBusy,
              modifier = Modifier.weight(1f),
            ) {
              Icon(Icons.Default.Block, contentDescription = null, tint = Color(0xFFFCA5A5))
              Spacer(modifier = Modifier.size(6.dp))
              Text("Block Scout", color = Color(0xFFFCA5A5))
            }
          }
        }

        if (!isUnlockedByViewer && clipRecord.requestStatus == "approved") {
          OutlinedButton(
            onClick = {
              if (isCreatingShareLink) return@OutlinedButton
              coroutineScope.launch {
                isCreatingShareLink = true
                try {
                  val shareUrl = onCreateTemporaryShareUrl(clipRecord.reconRequestId) ?: return@launch
                  val shareIntent = Intent(Intent.ACTION_SEND).apply {
                    type = "text/plain"
                    putExtra(Intent.EXTRA_SUBJECT, "PaCheck PH Street Clip — ${clipRecord.locationName}")
                    putExtra(
                      Intent.EXTRA_TEXT,
                      "PaCheck PH 3s street clip for ${clipRecord.locationName} — sign in and pay 1 Check Pass within 15 minutes to unlock: $shareUrl",
                    )
                  }
                  runCatching { context.startActivity(Intent.createChooser(shareIntent, "Share paid clip link")) }
                } finally {
                  isCreatingShareLink = false
                }
              }
            },
            enabled = !isBusy && !isCreatingShareLink,
            modifier = Modifier.fillMaxWidth(),
          ) {
            Text(
              if (isCreatingShareLink) "Creating paid clip link..." else "Share Clip Link (1 Pass to Unlock)",
              color = Color(0xFFA7F3D0),
            )
          }
        }
      }
    }
  }
}
