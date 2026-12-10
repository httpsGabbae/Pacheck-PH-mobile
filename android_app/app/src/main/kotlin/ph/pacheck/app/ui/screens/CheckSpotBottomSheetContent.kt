package ph.pacheck.app.ui.screens

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BookmarkBorder
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Directions
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.InputChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import ph.pacheck.app.data.ApprovedPointOfInterest
import ph.pacheck.app.data.PaCheckDomainHelpers
import ph.pacheck.app.data.PaCheckUiState
import ph.pacheck.app.data.RequesterCheckRecord
import ph.pacheck.app.data.SavedUserLocation
import ph.pacheck.app.data.SelectedSpotSummary
import ph.pacheck.app.data.UnlockedClipRecord
import kotlin.math.roundToInt

@Composable
fun CheckSpotBottomSheetContent(
  uiState: PaCheckUiState,
  onClearSelectedSpot: () -> Unit,
  onSelectPoi: (ApprovedPointOfInterest) -> Unit,
  onSelectSavedLocation: (SavedUserLocation) -> Unit,
  onSaveSelectedSpot: () -> Unit,
  onDeleteSavedLocation: (Int) -> Unit,
  onSubmitLiveCheck: (reconTag: String, requesterNote: String) -> Unit,
  onCancelOpenCheck: (Int) -> Unit,
  onRequestSecondAngle: (RequesterCheckRecord) -> Unit,
  onRequestDirections: (travelMode: String) -> Unit,
  onAcceptLocationDisclosure: () -> Unit,
  onCompareTwoSpots: (Int, Int) -> Unit,
  onPostCommunityUpdate: (category: String, summaryNote: String) -> Unit,
  onReportCommunityUpdate: (Int) -> Unit,
  onOpenClipReview: (RequesterCheckRecord) -> Unit,
  onUnlockFreshClip: (Int) -> Unit,
  onOpenFreshSightingClip: (SelectedSpotSummary) -> Unit,
  onOpenUnlockedClip: (UnlockedClipRecord) -> Unit,
) {
  val context = LocalContext.current
  var selectedTagKey by remember { mutableStateOf("queue_length") }
  var requesterNoteInput by remember { mutableStateOf("") }
  var selectedTravelMode by remember { mutableStateOf("walking") }
  var showCommunityPostDialog by remember { mutableStateOf(false) }
  var showCompareDialog by remember { mutableStateOf(false) }
  var pendingDirectionsModeAfterPermission by remember { mutableStateOf<String?>(null) }
  var showDirectionsLocationDisclosure by remember { mutableStateOf(false) }

  val directionsLocationPermissionLauncher = rememberLauncherForActivityResult(
    contract = ActivityResultContracts.RequestMultiplePermissions(),
  ) { grants ->
    val granted = grants[Manifest.permission.ACCESS_FINE_LOCATION] == true ||
      grants[Manifest.permission.ACCESS_COARSE_LOCATION] == true
    val pendingMode = pendingDirectionsModeAfterPermission
    pendingDirectionsModeAfterPermission = null
    if (granted && pendingMode != null) {
      onRequestDirections(pendingMode)
    }
  }

  val requestDirectionsWithPermission: (String) -> Unit = { modeKey ->
    selectedTravelMode = modeKey
    val hasFine = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED
    val hasCoarse = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED
    if (hasFine || hasCoarse) {
      onRequestDirections(modeKey)
    } else if (!uiState.hasAcceptedLocationDisclosure) {
      pendingDirectionsModeAfterPermission = modeKey
      showDirectionsLocationDisclosure = true
    } else {
      pendingDirectionsModeAfterPermission = modeKey
      directionsLocationPermissionLauncher.launch(
        arrayOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION),
      )
    }
  }

  val selectedSpot = uiState.selectedSpot
  val passBalance = uiState.currentUser?.checkPassBalance ?: 0

  Column(
    modifier = Modifier
      .fillMaxWidth()
      .verticalScroll(rememberScrollState())
      .padding(horizontal = 16.dp, vertical = 12.dp),
    verticalArrangement = Arrangement.spacedBy(12.dp),
  ) {
    if (!uiState.errorBannerMessage.isNullOrBlank()) {
      Surface(color = MaterialTheme.colorScheme.error.copy(alpha = 0.14f), shape = RoundedCornerShape(12.dp), modifier = Modifier.fillMaxWidth()) {
        Text(uiState.errorBannerMessage, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(10.dp))
      }
    }
    if (!uiState.statusBannerMessage.isNullOrBlank()) {
      Surface(color = MaterialTheme.colorScheme.primaryContainer, shape = RoundedCornerShape(12.dp), modifier = Modifier.fillMaxWidth()) {
        Text(uiState.statusBannerMessage, color = MaterialTheme.colorScheme.onPrimaryContainer, style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(10.dp))
      }
    }

    if (selectedSpot != null) {
      Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.weight(1f)) {
          Text(selectedSpot.locationName, style = MaterialTheme.typography.titleLarge)
          Text(
            text = buildString {
              append(selectedSpot.districtLabel)
              if (!selectedSpot.isCustomPin) {
                append(" • ${selectedSpot.nearbyScoutCount} Scout(s) nearby")
              } else {
                append(" • Verified public street")
              }
            },
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
        IconButton(onClick = onSaveSelectedSpot, enabled = !uiState.isBusy) {
          Icon(Icons.Default.BookmarkBorder, contentDescription = "Save location")
        }
        IconButton(onClick = onClearSelectedSpot) {
          Icon(Icons.Default.Close, contentDescription = "Clear spot")
        }
      }

      val spotWeather = uiState.selectedSpotWeather
      if (spotWeather != null && spotWeather.weatherAvailable) {
        Surface(
          color = MaterialTheme.colorScheme.surfaceVariant,
          shape = RoundedCornerShape(12.dp),
          modifier = Modifier.fillMaxWidth(),
        ) {
          Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
              text = "External weather: ${spotWeather.weatherLabel} • ${spotWeather.temperatureC ?: "--"}°C • Rain ${spotWeather.precipitationMm ?: 0.0} mm",
              style = MaterialTheme.typography.labelMedium,
              color = MaterialTheme.colorScheme.primary,
            )
            Text(
              text = "Open-Meteo at ${spotWeather.fetchedAt} (regional estimate, not street video proof)",
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
        }
      }

      if (uiState.nearbyAlternativeSpots.isNotEmpty() && selectedSpot.nearbyScoutCount == 0) {
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
          Text(
            text = "Nearby public alternatives with active Scouts (optional):",
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
          Row(
            modifier = Modifier
              .fillMaxWidth()
              .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
          ) {
            uiState.nearbyAlternativeSpots.forEach { alt ->
              AssistChip(
                onClick = {
                  val matched = uiState.pointsOfInterest.firstOrNull { it.pointOfInterestId == alt.pointOfInterestId }
                  if (matched != null) onSelectPoi(matched)
                },
                label = { Text("${alt.locationName} (${alt.distanceFromRequestedMeters}m • ${alt.nearbyScoutCount} Scout)") },
              )
            }
          }
        }
      }

      val freshSighting = selectedSpot.latestSighting
      if (freshSighting != null) {
        val sightingClipId = freshSighting.reconRequestId ?: 0
        val ageMinutes = (freshSighting.minutesAgo ?: 1).coerceAtLeast(1)
        val categoryLabel = PaCheckDomainHelpers.formatCheckCategoryLabel(
          freshSighting.reconTag.ifBlank { "queue_length" },
          uiState.isTaglishLanguage,
        )
        Surface(
          color = if (freshSighting.canWatchVideo || (freshSighting.isFreshClip == true && freshSighting.canUnlockForPass)) {
            MaterialTheme.colorScheme.primaryContainer
          } else {
            MaterialTheme.colorScheme.surfaceVariant
          },
          shape = RoundedCornerShape(12.dp),
          modifier = Modifier.fillMaxWidth(),
        ) {
          Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            if (freshSighting.canWatchVideo && sightingClipId > 0) {
              Text(
                text = "Checked ${ageMinutes}m ago • ${freshSighting.scoutQuickVerdict}",
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onPrimaryContainer,
              )
              Text(
                text = categoryLabel,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onPrimaryContainer,
              )
              Button(
                onClick = { onOpenFreshSightingClip(selectedSpot) },
                enabled = !uiState.isBusy,
              ) {
                Icon(Icons.Default.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.size(4.dp))
                Text(if (freshSighting.alreadyUnlocked) "Watch unlocked clip" else "Watch clip")
              }
            } else if (freshSighting.isFreshClip == true && freshSighting.canUnlockForPass && sightingClipId > 0) {
              val unlockPassCost = freshSighting.unlockPassCost.coerceAtLeast(1)
              Text(
                text = "Fresh 3s clip • ${ageMinutes}m ago",
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onPrimaryContainer,
              )
              Text(
                text = "$categoryLabel — unlock to view the clip and verdict. Scout earns +15 pts.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onPrimaryContainer,
              )
              Button(
                onClick = { onUnlockFreshClip(sightingClipId) },
                enabled = !uiState.isBusy && passBalance >= unlockPassCost,
              ) {
                Text("Unlock & Watch • $unlockPassCost pass")
              }
            } else {
              Text(
                text = "Checked ${ageMinutes}m ago — unlock window closed; request a fresh clip if you need a new check.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }
          }
        }
      }

      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        listOf("walking" to "Walk", "motorcycle" to "Moto", "driving" to "Drive").forEach { (modeKey, modeLabel) ->
          FilterChip(
            selected = selectedTravelMode == modeKey && uiState.activeDirectionsRoute != null,
            onClick = { requestDirectionsWithPermission(modeKey) },
            label = { Text(modeLabel) },
          )
        }
        Spacer(modifier = Modifier.weight(1f))
        OutlinedButton(
          onClick = {
            val geoUri = Uri.parse(
              "geo:${selectedSpot.latitude},${selectedSpot.longitude}?q=${selectedSpot.latitude},${selectedSpot.longitude}(${Uri.encode(selectedSpot.locationName)})",
            )
            runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, geoUri)) }
              .onFailure {
                val webMapsUri = Uri.parse(
                  "https://www.openstreetmap.org/?mlat=${selectedSpot.latitude}&mlon=${selectedSpot.longitude}#map=17/${selectedSpot.latitude}/${selectedSpot.longitude}",
                )
                runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, webMapsUri)) }
              }
          },
        ) {
          Icon(Icons.Default.Directions, contentDescription = null, modifier = Modifier.size(16.dp))
          Spacer(modifier = Modifier.size(4.dp))
          Text("Maps")
        }
      }

      val route = uiState.activeDirectionsRoute
      if (route != null) {
        Card(
          shape = RoundedCornerShape(12.dp),
          colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
          modifier = Modifier.fillMaxWidth(),
        ) {
          Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            val kmText = String.format("%.1f km", route.distanceMeters / 1000.0)
            val mins = (route.durationSeconds / 60.0).roundToInt().coerceAtLeast(1)
            Text("Route preview: $kmText • ~$mins min", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
            if (route.firstStepInstruction.isNotBlank()) {
              Text(route.firstStepInstruction, style = MaterialTheme.typography.bodySmall)
            }
          }
        }
      }

      Text(
        text = if (uiState.isTaglishLanguage) "Anong gusto mong ipa-check?" else "What do you want to check?",
        style = MaterialTheme.typography.titleMedium,
      )

      Row(
        modifier = Modifier
          .fillMaxWidth()
          .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        PaCheckDomainHelpers.CHECK_CATEGORIES.forEach { category ->
          FilterChip(
            selected = selectedTagKey == category.tagKey,
            onClick = { selectedTagKey = category.tagKey },
            label = { Text(if (uiState.isTaglishLanguage) category.taglishLabel else category.englishLabel) },
          )
        }
      }

      OutlinedTextField(
        value = requesterNoteInput,
        onValueChange = { requesterNoteInput = it.take(120) },
        label = { Text("Optional note (public scenes only, max 120 chars)") },
        singleLine = true,
        modifier = Modifier.fillMaxWidth(),
      )

      if (passBalance <= 0) {
        Surface(color = MaterialTheme.colorScheme.surfaceVariant, shape = RoundedCornerShape(12.dp), modifier = Modifier.fillMaxWidth()) {
          Text(
            text = "0 Check Passes available. Earn Scout Points to convert passes in Rewards, or sync passes from your web account.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(10.dp),
          )
        }
      }

      Button(
        onClick = {
          val noteValidationError = PaCheckDomainHelpers.validatePublicCheckNote(requesterNoteInput)
          onSubmitLiveCheck(selectedTagKey, requesterNoteInput)
          if (noteValidationError == null) {
            requesterNoteInput = ""
          }
        },
        enabled = !uiState.isBusy && passBalance > 0 && !uiState.safetyStatus.isTyphoonPauseEnabled && !uiState.safetyStatus.isCurfewActive,
        modifier = Modifier
          .fillMaxWidth()
          .height(48.dp),
      ) {
        if (uiState.isBusy) {
          CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
        } else {
          Text("Request Live 3s Check (1 Pass • $passBalance left)")
        }
      }

      OutlinedButton(
        onClick = { showCommunityPostDialog = true },
        enabled = !uiState.isBusy,
        modifier = Modifier.fillMaxWidth(),
      ) {
        Text("Post Street / Sidewalk Note for This Spot")
      }
    } else {
      Text(
        text = if (uiState.isTaglishLanguage) {
          "Mag-tap ng kahit anong public street sa mapa para magpa-check"
        } else {
          "Tap any green pin or public street on the map to request a live check"
        },
        style = MaterialTheme.typography.titleMedium,
      )
      Text(
        text = "You have $passBalance Check Pass(es) ready. Clips stay silent, blur faces automatically, and auto-delete after 24 hours.",
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )

      if (uiState.savedLocations.isNotEmpty()) {
        Text("Saved Locations", style = MaterialTheme.typography.labelLarge)
        Row(
          modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
          horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
          uiState.savedLocations.forEach { saved ->
            InputChip(
              selected = false,
              onClick = { onSelectSavedLocation(saved) },
              label = { Text("${saved.label} (${saved.districtLabel})") },
              trailingIcon = {
                Icon(
                  imageVector = Icons.Default.Close,
                  contentDescription = "Remove ${saved.label}",
                  modifier = Modifier
                    .size(16.dp)
                    .clickable { onDeleteSavedLocation(saved.savedLocationId) },
                )
              },
            )
          }
        }
      }

      Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
        if (uiState.pointsOfInterest.size >= 2) {
          OutlinedButton(
            onClick = { showCompareDialog = true },
            modifier = Modifier.weight(1f),
          ) {
            Text("Compare 2 Spots")
          }
        }
        OutlinedButton(
          onClick = { showCommunityPostDialog = true },
          modifier = Modifier.weight(1f),
        ) {
          Text("Post Street Note")
        }
      }
    }

    if (showCommunityPostDialog) {
      var chosenCategory by remember { mutableStateOf("blocked_sidewalk") }
      var noteText by remember { mutableStateOf("") }
      AlertDialog(
        onDismissRequest = { showCommunityPostDialog = false },
        title = { Text("Community / Accessibility Observation") },
        text = {
          Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
              "Separate from verified Scout video clips. Accessibility notes are informal street observations, not official certifications.",
              style = MaterialTheme.typography.bodySmall,
            )
            Row(
              modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
              horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
              PaCheckDomainHelpers.COMMUNITY_UPDATE_CATEGORIES.forEach { (key, label) ->
                FilterChip(
                  selected = chosenCategory == key,
                  onClick = { chosenCategory = key },
                  label = { Text(label) },
                )
              }
            }
            OutlinedTextField(
              value = noteText,
              onValueChange = { noteText = it.take(160) },
              label = { Text("Street or sidewalk observation (8–160 chars)") },
              modifier = Modifier.fillMaxWidth(),
            )
          }
        },
        confirmButton = {
          Button(
            onClick = {
              showCommunityPostDialog = false
              onPostCommunityUpdate(chosenCategory, noteText)
            },
            enabled = noteText.trim().length >= 8,
          ) { Text("Post") }
        },
        dismissButton = {
          TextButton(onClick = { showCommunityPostDialog = false }) { Text("Cancel") }
        },
      )
    }

    if (showDirectionsLocationDisclosure) {
      AlertDialog(
        onDismissRequest = {
          showDirectionsLocationDisclosure = false
          pendingDirectionsModeAfterPermission = null
        },
        title = { Text("Foreground Location for Route Preview") },
        text = {
          Text(
            "PaCheck PH checks your current location only while the app is open to calculate a route to this public street. Location is never tracked in the background.",
            style = MaterialTheme.typography.bodySmall,
          )
        },
        confirmButton = {
          Button(
            onClick = {
              showDirectionsLocationDisclosure = false
              onAcceptLocationDisclosure()
              directionsLocationPermissionLauncher.launch(
                arrayOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION),
              )
            },
          ) { Text("Continue") }
        },
        dismissButton = {
          TextButton(
            onClick = {
              showDirectionsLocationDisclosure = false
              pendingDirectionsModeAfterPermission = null
            },
          ) { Text("Not Now") }
        },
      )
    }

    if (showCompareDialog && uiState.pointsOfInterest.size >= 2) {
      val comparableSpots = uiState.pointsOfInterest.take(8)
      var firstPoiId by remember(comparableSpots) {
        mutableStateOf(comparableSpots.getOrNull(0)?.pointOfInterestId ?: 0)
      }
      var secondPoiId by remember(comparableSpots) {
        mutableStateOf(comparableSpots.getOrNull(1)?.pointOfInterestId ?: 0)
      }
      val resolvedFirstId = comparableSpots.firstOrNull { it.pointOfInterestId == firstPoiId }?.pointOfInterestId
        ?: comparableSpots.getOrNull(0)?.pointOfInterestId
        ?: 0
      val resolvedSecondId = comparableSpots.firstOrNull { it.pointOfInterestId == secondPoiId }?.pointOfInterestId
        ?: comparableSpots.getOrNull(1)?.pointOfInterestId
        ?: 0
      AlertDialog(
        onDismissRequest = { showCompareDialog = false },
        title = { Text("Compare Spots & 7-Day Trends") },
        text = {
          Column(
            modifier = Modifier.verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            Text("First spot:", style = MaterialTheme.typography.labelMedium)
            Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
              comparableSpots.forEach { poi ->
                FilterChip(
                  selected = resolvedFirstId == poi.pointOfInterestId,
                  onClick = { firstPoiId = poi.pointOfInterestId },
                  label = { Text(poi.locationName) },
                )
              }
            }
            Text("Second spot:", style = MaterialTheme.typography.labelMedium)
            Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
              comparableSpots.forEach { poi ->
                FilterChip(
                  selected = resolvedSecondId == poi.pointOfInterestId,
                  onClick = { secondPoiId = poi.pointOfInterestId },
                  label = { Text(poi.locationName) },
                )
              }
            }
            val comparison = uiState.streetComparison
            if (comparison != null && comparison.spots.size == 2) {
              HorizontalDivider()
              comparison.spots.forEach { sp ->
                Text(
                  "${sp.locationName}: ${sp.latestVerdict ?: "No clip"} (${sp.freshness.freshnessLabel}, ${sp.successfulChecks7d} checks/7d)",
                  style = MaterialTheme.typography.bodySmall,
                )
              }
              Text(
                comparison.simultaneousDisclaimer,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }
            if (uiState.streetTrends.isNotEmpty()) {
              HorizontalDivider()
              Text("7-Day Street Condition Trends", style = MaterialTheme.typography.labelMedium)
              uiState.streetTrends.take(5).forEach { trend ->
                Text(
                  "${trend.locationName} (${trend.districtLabel}): ${trend.observationCount7d} checks • ${trend.observedVerdict.ifBlank { trend.reconTag }} (${trend.confidenceLabel})",
                  style = MaterialTheme.typography.bodySmall,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
              }
            }
          }
        },
        confirmButton = {
          Button(
            onClick = {
              if (resolvedFirstId > 0 && resolvedSecondId > 0 && resolvedFirstId != resolvedSecondId) {
                onCompareTwoSpots(resolvedFirstId, resolvedSecondId)
              }
            },
            enabled = resolvedFirstId > 0 && resolvedSecondId > 0 && resolvedFirstId != resolvedSecondId && !uiState.isBusy,
          ) { Text("Compare") }
        },
        dismissButton = {
          TextButton(onClick = { showCompareDialog = false }) { Text("Close") }
        },
      )
    }

    if (uiState.requesterRequests.isNotEmpty()) {
      HorizontalDivider()
      Text("Your Recent Checks", style = MaterialTheme.typography.titleMedium)
      uiState.requesterRequests.take(5).forEach { checkRecord ->
        Card(
          shape = RoundedCornerShape(14.dp),
          colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
          modifier = Modifier.fillMaxWidth(),
        ) {
          Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
              Column(modifier = Modifier.weight(1f)) {
                Text(
                  text = if (checkRecord.parentRequestId != null) "${checkRecord.locationName} (2nd Angle)" else checkRecord.locationName,
                  style = MaterialTheme.typography.titleMedium,
                  maxLines = 1,
                )
                Text(
                  text = buildString {
                    append(PaCheckDomainHelpers.formatCheckCategoryLabel(checkRecord.reconTag, uiState.isTaglishLanguage))
                    append(" • ")
                    append(checkRecord.requestStatus.replace('_', ' '))
                    val fresh = checkRecord.freshness?.freshnessLabel.orEmpty()
                    if (fresh.isNotBlank() && fresh != "No clip yet") append(" • $fresh")
                  },
                  style = MaterialTheme.typography.bodySmall,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
              }
              if (checkRecord.hasPlayableVideo == 1) {
                Button(onClick = { onOpenClipReview(checkRecord) }) {
                  Icon(Icons.Default.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                  Spacer(modifier = Modifier.size(4.dp))
                  Text("Watch")
                }
              } else if (checkRecord.requestStatus == "open") {
                OutlinedButton(
                  onClick = { onCancelOpenCheck(checkRecord.reconRequestId) },
                  enabled = !uiState.isBusy,
                ) {
                  Text("Cancel")
                }
              }
            }

            if (checkRecord.lifecycleTimeline.isNotEmpty()) {
              val latestStage = checkRecord.lifecycleTimeline.last()
              Text(
                text = "Timeline (${checkRecord.lifecycleTimeline.size} steps): ${latestStage.label} • ${latestStage.timestamp}",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.primary,
              )
            }

            if ((checkRecord.requestStatus == "submitted" || checkRecord.requestStatus == "approved") && passBalance > 0) {
              TextButton(
                onClick = { onRequestSecondAngle(checkRecord) },
                enabled = !uiState.isBusy,
              ) {
                Text("Request 2nd Viewing Angle (1 Pass)")
              }
            }
          }
        }
      }
    }

    if (uiState.unlockedClips.isNotEmpty()) {
      HorizontalDivider()
      Text("Unlocked Clips", style = MaterialTheme.typography.titleMedium)
      uiState.unlockedClips.take(6).forEach { unlockedClip ->
        Card(
          shape = RoundedCornerShape(14.dp),
          colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
          modifier = Modifier.fillMaxWidth(),
        ) {
          Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(12.dp),
          ) {
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
              Text(unlockedClip.locationName, style = MaterialTheme.typography.titleMedium, maxLines = 1)
              Text(
                text = buildString {
                  append(PaCheckDomainHelpers.formatCheckCategoryLabel(unlockedClip.reconTag, uiState.isTaglishLanguage))
                  if (!unlockedClip.scoutQuickVerdict.isNullOrBlank()) append(" • ${unlockedClip.scoutQuickVerdict}")
                  append(if (unlockedClip.hasPlayableVideo == 1) " • Unlocked" else " • Expired")
                },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }
            if (unlockedClip.hasPlayableVideo == 1) {
              Button(onClick = { onOpenUnlockedClip(unlockedClip) }) {
                Icon(Icons.Default.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.size(4.dp))
                Text("Watch")
              }
            }
          }
        }
      }
    }

    if (uiState.communityUpdates.isNotEmpty()) {
      HorizontalDivider()
      Text("Community & Accessibility Street Notes", style = MaterialTheme.typography.titleSmall)
      if (uiState.communityFeedDisclaimer.isNotBlank()) {
        Text(
          uiState.communityFeedDisclaimer,
          style = MaterialTheme.typography.labelSmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
      }
      uiState.communityUpdates.take(3).forEach { note ->
        Card(
          shape = RoundedCornerShape(12.dp),
          colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
          modifier = Modifier.fillMaxWidth(),
        ) {
          Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(10.dp)) {
            Column(modifier = Modifier.weight(1f)) {
              Text("${note.locationName} • ${note.categoryLabel}", style = MaterialTheme.typography.labelMedium)
              Text(note.summaryNote, style = MaterialTheme.typography.bodySmall)
              Text("${note.authorDisplayName} • ${note.createdAt}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            TextButton(onClick = { onReportCommunityUpdate(note.updateId) }) {
              Text("Report")
            }
          }
        }
      }
    }
  }
}
