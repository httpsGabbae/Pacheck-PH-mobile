package ph.pacheck.app.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material.icons.filled.MyLocation
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import org.maplibre.android.MapLibre
import org.maplibre.android.camera.CameraPosition
import org.maplibre.android.camera.CameraUpdateFactory
import org.maplibre.android.geometry.LatLng
import org.maplibre.android.geometry.LatLngBounds
import org.maplibre.android.maps.MapLibreMap
import org.maplibre.android.maps.MapView
import org.maplibre.android.maps.Style
import org.maplibre.android.style.expressions.Expression
import org.maplibre.android.style.layers.CircleLayer
import org.maplibre.android.style.layers.FillLayer
import org.maplibre.android.style.layers.LineLayer
import org.maplibre.android.style.layers.Property
import org.maplibre.android.style.layers.PropertyFactory.circleColor
import org.maplibre.android.style.layers.PropertyFactory.circleOpacity
import org.maplibre.android.style.layers.PropertyFactory.circleRadius
import org.maplibre.android.style.layers.PropertyFactory.circleStrokeColor
import org.maplibre.android.style.layers.PropertyFactory.circleStrokeWidth
import org.maplibre.android.style.layers.PropertyFactory.fillColor
import org.maplibre.android.style.layers.PropertyFactory.fillOpacity
import org.maplibre.android.style.layers.PropertyFactory.lineColor
import org.maplibre.android.style.layers.PropertyFactory.lineOpacity
import org.maplibre.android.style.layers.PropertyFactory.lineWidth
import org.maplibre.android.style.layers.PropertyFactory.visibility
import org.maplibre.android.style.sources.GeoJsonSource
import org.maplibre.geojson.Feature
import org.maplibre.geojson.FeatureCollection
import org.maplibre.geojson.LineString
import org.maplibre.geojson.Point
import org.maplibre.geojson.Polygon
import ph.pacheck.app.BuildConfig
import ph.pacheck.app.data.ApprovedPointOfInterest
import ph.pacheck.app.data.PaCheckAppMode
import ph.pacheck.app.data.PaCheckDomainHelpers
import ph.pacheck.app.data.PaCheckUiState
import ph.pacheck.app.data.RejectedPinAppealContext
import ph.pacheck.app.data.RequesterCheckRecord
import ph.pacheck.app.data.SavedUserLocation
import ph.pacheck.app.data.SelectedSpotSummary
import ph.pacheck.app.data.UnlockedClipRecord
import ph.pacheck.app.ui.components.SlidingRoleModeSwitcherPill
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.TextButton
import androidx.compose.runtime.rememberUpdatedState

private const val OPENFREEMAP_LIGHT_STYLE_URI = "https://tiles.openfreemap.org/styles/liberty"
private const val OPENFREEMAP_DARK_STYLE_URI = "https://tiles.openfreemap.org/styles/dark"

private fun buildLicensedSatelliteStyleJsonOrNull(): String? {
  val licensedTileTemplate = BuildConfig.SATELLITE_TILE_URL_TEMPLATE.trim()
  if (licensedTileTemplate.isEmpty()) return null
  val escapedTemplate = licensedTileTemplate.replace("\\", "\\\\").replace("\"", "\\\"")
  return """
    {
      "version": 8,
      "sources": {
        "licensed-satellite": {
          "type": "raster",
          "tiles": ["$escapedTemplate"],
          "tileSize": 256
        }
      },
      "layers": [
        {
          "id": "licensed-satellite-layer",
          "type": "raster",
          "source": "licensed-satellite"
        }
      ]
    }
  """.trimIndent()
}

private const val SOURCE_HEAT_ZONES = "pcph_heat_zones_source"
private const val SOURCE_PRIVATE_ZONES = "pcph_private_zones_source"
private const val SOURCE_RESTRICTED_ZONES = "pcph_restricted_zones_source"
private const val SOURCE_ROUTE_LINE = "pcph_route_line_source"
private const val SOURCE_POI_PINS = "pcph_poi_pins_source"
private const val SOURCE_CUSTOM_PIN = "pcph_custom_pin_source"
private const val SOURCE_USER_LOCATION = "pcph_user_location_source"
private const val VECTOR_LAYER_PRIVATE_LANDUSE = "pcph_vector_private_landuse_layer"
private const val VECTOR_LAYER_RESTRICTED_LANDUSE = "pcph_vector_restricted_landuse_layer"
private const val VECTOR_LAYER_RESTRICTED_AEROWAY = "pcph_vector_restricted_aeroway_layer"

private val PHILIPPINES_BOUNDS = LatLngBounds.from(21.35, 127.4, 4.45, 116.2)

@Composable
fun PhilippinesLiveMapScreen(
  uiState: PaCheckUiState,
  onRequestSwitchMode: (PaCheckAppMode) -> Unit,
  onSearchQueryChange: (String) -> Unit,
  onToggleSatellite: (Boolean) -> Unit,
  onToggleHeatLayer: (Boolean) -> Unit,
  onToggleRestrictedLayer: (Boolean) -> Unit,
  onRefreshMap: () -> Unit,
  onRecenterMyLocation: () -> Unit,
  onSelectPoi: (ApprovedPointOfInterest) -> Unit,
  onSelectSavedLocation: (SavedUserLocation) -> Unit,
  onSaveSelectedSpot: () -> Unit,
  onDeleteSavedLocation: (Int) -> Unit,
  onClearSelectedSpot: () -> Unit,
  onTapMapCoordinate: (latitude: Double, longitude: Double) -> Unit,
  onSubmitRestrictedAppeal: (RejectedPinAppealContext, String) -> Unit,
  onDismissRestrictedAppeal: () -> Unit,
  onFlyToDistrict: (latitude: Double, longitude: Double) -> Unit,
  onCameraFlyConsumed: () -> Unit,
  onLoadDirections: (travelMode: String) -> Unit,
  onAcceptLocationDisclosure: () -> Unit,
  onSubmitCheckRequest: (reconTag: String, requesterNote: String) -> Unit,
  onCancelOpenCheck: (Int) -> Unit,
  onRequestSecondAngle: (RequesterCheckRecord) -> Unit,
  onCompareTwoSpots: (Int, Int) -> Unit,
  onPostCommunityUpdate: (category: String, summaryNote: String) -> Unit,
  onReportCommunityUpdate: (Int) -> Unit,
  onOpenClipReview: (RequesterCheckRecord) -> Unit,
  onUnlockFreshClip: (Int) -> Unit,
  onOpenFreshSightingClip: (SelectedSpotSummary) -> Unit,
  onOpenUnlockedClip: (UnlockedClipRecord) -> Unit,
) {
  val context = LocalContext.current
  val lifecycleOwner = LocalLifecycleOwner.current
  val latestUiState by rememberUpdatedState(uiState)
  val latestOnSelectPoi by rememberUpdatedState(onSelectPoi)
  val latestOnTapMapCoordinate by rememberUpdatedState(onTapMapCoordinate)
  val licensedSatelliteStyleJson = remember { buildLicensedSatelliteStyleJsonOrNull() }
  val isSatelliteAvailable = licensedSatelliteStyleJson != null

  remember(context) {
    MapLibre.getInstance(context)
    true
  }

  val mapView = remember {
    MapView(context).apply { onCreate(null) }
  }
  var activeMap by remember { mutableStateOf<MapLibreMap?>(null) }
  var loadedStyleKey by remember { mutableStateOf("") }
  var isMapDestroyed by remember { mutableStateOf(false) }
  var isSheetExpanded by remember { mutableStateOf(false) }

  DisposableEffect(lifecycleOwner, mapView) {
    val observer = LifecycleEventObserver { _, event ->
      if (isMapDestroyed) return@LifecycleEventObserver
      when (event) {
        Lifecycle.Event.ON_START -> mapView.onStart()
        Lifecycle.Event.ON_RESUME -> mapView.onResume()
        Lifecycle.Event.ON_PAUSE -> mapView.onPause()
        Lifecycle.Event.ON_STOP -> mapView.onStop()
        Lifecycle.Event.ON_DESTROY -> {
          mapView.onDestroy()
          isMapDestroyed = true
        }
        else -> Unit
      }
    }
    lifecycleOwner.lifecycle.addObserver(observer)
    onDispose {
      lifecycleOwner.lifecycle.removeObserver(observer)
      if (!isMapDestroyed) {
        runCatching { mapView.onPause() }
        runCatching { mapView.onStop() }
        runCatching { mapView.onDestroy() }
        isMapDestroyed = true
      }
    }
  }

  val desiredStyleKey = when {
    uiState.isSatelliteMap && isSatelliteAvailable -> "satellite"
    uiState.isDarkTheme -> "dark"
    else -> "light"
  }

  LaunchedEffect(activeMap, desiredStyleKey) {
    val map = activeMap ?: return@LaunchedEffect
    if (loadedStyleKey == desiredStyleKey) return@LaunchedEffect
    val styleBuilder = if (uiState.isSatelliteMap && licensedSatelliteStyleJson != null) {
      Style.Builder().fromJson(licensedSatelliteStyleJson)
    } else if (uiState.isDarkTheme) {
      Style.Builder().fromUri(OPENFREEMAP_DARK_STYLE_URI)
    } else {
      Style.Builder().fromUri(OPENFREEMAP_LIGHT_STYLE_URI)
    }
    map.setStyle(styleBuilder) { loadedStyle ->
      loadedStyleKey = desiredStyleKey
      installPaCheckOverlayLayers(loadedStyle)
      syncPaCheckOverlayGeoJson(loadedStyle, latestUiState)
    }
  }

  LaunchedEffect(activeMap, uiState.cameraFlyToTarget) {
    val map = activeMap ?: return@LaunchedEffect
    val target = uiState.cameraFlyToTarget ?: return@LaunchedEffect
    map.animateCamera(
      CameraUpdateFactory.newLatLngZoom(LatLng(target.first, target.second), 15.0),
    )
    onCameraFlyConsumed()
  }

  LaunchedEffect(
    activeMap,
    uiState.pointsOfInterest,
    uiState.restrictedZones,
    uiState.activeScoutHeatZones,
    uiState.showHeatZonesLayer,
    uiState.showRestrictedZonesLayer,
    uiState.selectedSpot,
    uiState.activeDirectionsRoute,
    uiState.latestGpsSnapshot,
  ) {
    val loadedStyle = activeMap?.style
    if (loadedStyle != null && loadedStyle.isFullyLoaded) {
      syncPaCheckOverlayGeoJson(loadedStyle, uiState)
    }
  }

  val searchMatches = remember(uiState.mapSearchQuery, uiState.pointsOfInterest) {
    val q = uiState.mapSearchQuery.trim().lowercase()
    if (q.length < 2) emptyList()
    else uiState.pointsOfInterest.filter {
      it.locationName.lowercase().contains(q) || it.districtLabel.lowercase().contains(q)
    }.take(4)
  }

  Box(modifier = Modifier.fillMaxSize()) {
    AndroidView(
      modifier = Modifier.fillMaxSize(),
      factory = {
        mapView.getMapAsync { mapLibreMap ->
          activeMap = mapLibreMap
          mapLibreMap.setLatLngBoundsForCameraTarget(PHILIPPINES_BOUNDS)
          mapLibreMap.setMinZoomPreference(5.2)
          mapLibreMap.setMaxZoomPreference(18.5)
          mapLibreMap.cameraPosition = CameraPosition.Builder()
            .target(LatLng(14.5547, 121.0244))
            .zoom(12.2)
            .build()

          mapLibreMap.addOnMapClickListener { clickedLatLng ->
            val screenPoint = mapLibreMap.projection.toScreenLocation(clickedLatLng)
            val hitFeatures = mapLibreMap.queryRenderedFeatures(screenPoint, "pcph_poi_circle_layer")
            val hitPoiId = hitFeatures.firstOrNull()?.getNumberProperty("poi_id")?.toInt()
            val matchedPoi = hitPoiId?.let { id ->
              latestUiState.pointsOfInterest.firstOrNull { it.pointOfInterestId == id }
            }
            if (matchedPoi != null) {
              latestOnSelectPoi(matchedPoi)
            } else {
              latestOnTapMapCoordinate(clickedLatLng.latitude, clickedLatLng.longitude)
            }
            true
          }
        }
        mapView
      },
    )

    Column(
      modifier = Modifier
        .fillMaxWidth()
        .statusBarsPadding()
        .padding(horizontal = 12.dp, vertical = 10.dp),
      verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
      SlidingRoleModeSwitcherPill(
        activeMode = uiState.activeMode,
        isBusy = uiState.isBusy,
        isTaglishLanguage = uiState.isTaglishLanguage,
        onSelectMode = onRequestSwitchMode,
        isCompact = true,
        modifier = Modifier
          .fillMaxWidth()
          .padding(end = 56.dp),
      )

      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier.fillMaxWidth(),
      ) {
        Surface(
          shape = RoundedCornerShape(18.dp),
          color = MaterialTheme.colorScheme.surface.copy(alpha = 0.94f),
          shadowElevation = 4.dp,
          modifier = Modifier.weight(1f),
        ) {
          OutlinedTextField(
            value = uiState.mapSearchQuery,
            onValueChange = onSearchQueryChange,
            placeholder = { Text("Search PH street or spot…") },
            leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
            singleLine = true,
            shape = RoundedCornerShape(18.dp),
            modifier = Modifier.fillMaxWidth(),
          )
        }

        Surface(
          shape = CircleShape,
          color = if (uiState.isLiveLocationTracking && uiState.latestGpsSnapshot != null) {
            MaterialTheme.colorScheme.primaryContainer
          } else {
            MaterialTheme.colorScheme.surface.copy(alpha = 0.94f)
          },
          shadowElevation = 4.dp,
        ) {
          IconButton(onClick = onRecenterMyLocation) {
            Icon(
              Icons.Default.MyLocation,
              contentDescription = "Center on my live location",
              tint = if (uiState.isLiveLocationTracking && uiState.latestGpsSnapshot != null) {
                MaterialTheme.colorScheme.primary
              } else {
                MaterialTheme.colorScheme.onSurface
              },
            )
          }
        }

        if (isSatelliteAvailable) {
          Surface(shape = CircleShape, color = MaterialTheme.colorScheme.surface.copy(alpha = 0.94f), shadowElevation = 4.dp) {
            IconButton(onClick = { onToggleSatellite(!uiState.isSatelliteMap) }) {
              Icon(
                Icons.Default.Layers,
                contentDescription = "Toggle satellite",
                tint = if (uiState.isSatelliteMap) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
              )
            }
          }
        }

        Surface(shape = CircleShape, color = MaterialTheme.colorScheme.surface.copy(alpha = 0.94f), shadowElevation = 4.dp) {
          IconButton(onClick = onRefreshMap) {
            Icon(Icons.Default.Refresh, contentDescription = "Refresh map")
          }
        }
      }

      if (uiState.safetyStatus.isTyphoonPauseEnabled || uiState.safetyStatus.isCurfewActive) {
        Surface(
          shape = RoundedCornerShape(12.dp),
          color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.95f),
          modifier = Modifier.fillMaxWidth(),
        ) {
          val noticeText = if (uiState.safetyStatus.isTyphoonPauseEnabled) {
            "Weather / typhoon safety pause is active. Live checks are temporarily paused."
          } else {
            "Night safety curfew is active (${uiState.safetyStatus.curfewStartHour}:00–${uiState.safetyStatus.curfewEndHour}:00 PHT). Live checks resume after curfew."
          }
          Text(
            text = noticeText,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onErrorContainer,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
          )
        }
      }

      if (searchMatches.isNotEmpty()) {
        Surface(
          shape = RoundedCornerShape(14.dp),
          color = MaterialTheme.colorScheme.surface.copy(alpha = 0.96f),
          shadowElevation = 4.dp,
          modifier = Modifier.fillMaxWidth(),
        ) {
          Column(modifier = Modifier.padding(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            searchMatches.forEach { spot ->
              AssistChip(
                onClick = {
                  onSearchQueryChange("")
                  onSelectPoi(spot)
                },
                label = { Text("${spot.locationName} (${spot.districtLabel})") },
              )
            }
          }
        }
      }

      Row(
        modifier = Modifier
          .fillMaxWidth()
          .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
      ) {
        PaCheckDomainHelpers.DISTRICT_SHORTCUTS.forEach { shortcut ->
          Surface(
            onClick = { onFlyToDistrict(shortcut.latitude, shortcut.longitude) },
            shape = RoundedCornerShape(50),
            color = MaterialTheme.colorScheme.surface.copy(alpha = 0.92f),
            shadowElevation = 2.dp,
          ) {
            Text(
              text = shortcut.label,
              style = MaterialTheme.typography.labelMedium,
              modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
            )
          }
        }
      }

      Row(
        modifier = Modifier
          .fillMaxWidth()
          .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
      ) {
        FilterChip(
          selected = uiState.showHeatZonesLayer,
          onClick = { onToggleHeatLayer(!uiState.showHeatZonesLayer) },
          label = { Text("Scout Areas") },
        )
        FilterChip(
          selected = uiState.showRestrictedZonesLayer,
          onClick = { onToggleRestrictedLayer(!uiState.showRestrictedZonesLayer) },
          label = { Text("Restricted Zones") },
        )
      }
    }

    val appealContext = uiState.lastRejectedPinForAppeal
    if (appealContext != null) {
      var appealExplanation by remember(appealContext) { mutableStateOf("") }
      AlertDialog(
        onDismissRequest = onDismissRestrictedAppeal,
        title = { Text("Area Marked ${appealContext.classificationKind.replaceFirstChar { it.uppercase() }}") },
        text = {
          Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(appealContext.reasonMessage, style = MaterialTheme.typography.bodySmall)
            Text(
              "Automated map checks are safety estimates, not legal determinations. If this is a public street, appeal for human admin review:",
              style = MaterialTheme.typography.labelSmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            OutlinedTextField(
              value = appealExplanation,
              onValueChange = { appealExplanation = it.take(260) },
              label = { Text("Why is this a public street? (10+ chars)") },
              modifier = Modifier.fillMaxWidth(),
            )
          }
        },
        confirmButton = {
          Button(
            onClick = { onSubmitRestrictedAppeal(appealContext, appealExplanation) },
            enabled = appealExplanation.trim().length >= 10 && !uiState.isBusy,
          ) { Text("Submit Appeal") }
        },
        dismissButton = {
          TextButton(onClick = onDismissRestrictedAppeal) { Text("Close") }
        },
      )
    }

    val readyClipCount = uiState.requesterRequests.count { it.hasPlayableVideo == 1 } +
      uiState.unlockedClips.count { it.hasPlayableVideo == 1 }
    val sheetMaxHeight = when {
      uiState.selectedSpot != null -> 450.dp
      isSheetExpanded -> 540.dp
      else -> 260.dp
    }
    Surface(
      shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp),
      color = MaterialTheme.colorScheme.surface.copy(alpha = 0.97f),
      shadowElevation = 10.dp,
      modifier = Modifier
        .align(Alignment.BottomCenter)
        .fillMaxWidth()
        .heightIn(max = sheetMaxHeight),
    ) {
      Column(modifier = Modifier.fillMaxWidth()) {
        if (uiState.selectedSpot == null) {
          Row(
            modifier = Modifier
              .fillMaxWidth()
              .clickable { isSheetExpanded = !isSheetExpanded }
              .padding(horizontal = 16.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
          ) {
            Text(
              text = buildString {
                append(if (isSheetExpanded) "Collapse panel" else "Expand recent checks & street notes")
                if (readyClipCount > 0) append(" • $readyClipCount clip(s) ready")
              },
              style = MaterialTheme.typography.labelMedium,
              color = MaterialTheme.colorScheme.primary,
            )
            Icon(
              imageVector = if (isSheetExpanded) Icons.Default.ExpandMore else Icons.Default.ExpandLess,
              contentDescription = if (isSheetExpanded) "Collapse sheet" else "Expand sheet",
              tint = MaterialTheme.colorScheme.primary,
              modifier = Modifier.size(20.dp),
            )
          }
        }
        CheckSpotBottomSheetContent(
          uiState = uiState,
          onClearSelectedSpot = onClearSelectedSpot,
          onSelectPoi = onSelectPoi,
          onSelectSavedLocation = onSelectSavedLocation,
          onSaveSelectedSpot = onSaveSelectedSpot,
          onDeleteSavedLocation = onDeleteSavedLocation,
          onSubmitLiveCheck = onSubmitCheckRequest,
          onCancelOpenCheck = onCancelOpenCheck,
          onRequestSecondAngle = onRequestSecondAngle,
          onRequestDirections = onLoadDirections,
          onAcceptLocationDisclosure = onAcceptLocationDisclosure,
          onCompareTwoSpots = onCompareTwoSpots,
          onPostCommunityUpdate = onPostCommunityUpdate,
          onReportCommunityUpdate = onReportCommunityUpdate,
          onOpenClipReview = onOpenClipReview,
          onUnlockFreshClip = onUnlockFreshClip,
          onOpenFreshSightingClip = onOpenFreshSightingClip,
          onOpenUnlockedClip = onOpenUnlockedClip,
        )
      }
    }
  }
}

private fun installPaCheckOverlayLayers(style: Style) {
  fun ensureGeoJsonSource(sourceId: String) {
    if (style.getSource(sourceId) == null) {
      style.addSource(GeoJsonSource(sourceId))
    }
  }

  ensureGeoJsonSource(SOURCE_HEAT_ZONES)
  ensureGeoJsonSource(SOURCE_PRIVATE_ZONES)
  ensureGeoJsonSource(SOURCE_RESTRICTED_ZONES)
  ensureGeoJsonSource(SOURCE_ROUTE_LINE)
  ensureGeoJsonSource(SOURCE_POI_PINS)
  ensureGeoJsonSource(SOURCE_CUSTOM_PIN)
  ensureGeoJsonSource(SOURCE_USER_LOCATION)

  if (style.getSource("openmaptiles") != null) {
    if (style.getLayer(VECTOR_LAYER_PRIVATE_LANDUSE) == null) {
      style.addLayer(
        FillLayer(VECTOR_LAYER_PRIVATE_LANDUSE, "openmaptiles")
          .withSourceLayer("landuse")
          .withFilter(Expression.eq(Expression.get("class"), Expression.literal("residential")))
          .withProperties(
            fillColor("#D97706"),
            fillOpacity(0.18f),
          ),
      )
    }
    if (style.getLayer(VECTOR_LAYER_RESTRICTED_LANDUSE) == null) {
      style.addLayer(
        FillLayer(VECTOR_LAYER_RESTRICTED_LANDUSE, "openmaptiles")
          .withSourceLayer("landuse")
          .withFilter(
            Expression.any(
              Expression.eq(Expression.get("class"), Expression.literal("military")),
              Expression.eq(Expression.get("class"), Expression.literal("school")),
              Expression.eq(Expression.get("class"), Expression.literal("hospital")),
              Expression.eq(Expression.get("class"), Expression.literal("cemetery")),
              Expression.eq(Expression.get("class"), Expression.literal("kindergarten")),
              Expression.eq(Expression.get("class"), Expression.literal("college")),
              Expression.eq(Expression.get("class"), Expression.literal("university")),
            ),
          )
          .withProperties(
            fillColor("#C81E1E"),
            fillOpacity(0.24f),
          ),
      )
    }
    if (style.getLayer(VECTOR_LAYER_RESTRICTED_AEROWAY) == null) {
      style.addLayer(
        FillLayer(VECTOR_LAYER_RESTRICTED_AEROWAY, "openmaptiles")
          .withSourceLayer("aeroway")
          .withFilter(
            Expression.any(
              Expression.eq(Expression.get("class"), Expression.literal("aerodrome")),
              Expression.eq(Expression.get("class"), Expression.literal("runway")),
              Expression.eq(Expression.get("class"), Expression.literal("taxiway")),
              Expression.eq(Expression.get("class"), Expression.literal("apron")),
              Expression.eq(Expression.get("class"), Expression.literal("helipad")),
            ),
          )
          .withProperties(
            fillColor("#C81E1E"),
            fillOpacity(0.24f),
          ),
      )
    }
  }

  if (style.getLayer("pcph_heat_circle_layer") == null) {
    style.addLayer(
      CircleLayer("pcph_heat_circle_layer", SOURCE_HEAT_ZONES).withProperties(
        circleColor("#068457"),
        circleOpacity(0.18f),
        circleRadius(28f),
        circleStrokeColor("#068457"),
        circleStrokeWidth(1.5f),
      ),
    )
  }
  if (style.getLayer("pcph_private_fill_layer") == null) {
    style.addLayer(
      FillLayer("pcph_private_fill_layer", SOURCE_PRIVATE_ZONES).withProperties(
        fillColor("#D97706"),
        fillOpacity(0.22f),
      ),
    )
  }
  if (style.getLayer("pcph_restricted_fill_layer") == null) {
    style.addLayer(
      FillLayer("pcph_restricted_fill_layer", SOURCE_RESTRICTED_ZONES).withProperties(
        fillColor("#C81E1E"),
        fillOpacity(0.22f),
      ),
    )
  }
  if (style.getLayer("pcph_route_line_layer") == null) {
    style.addLayer(
      LineLayer("pcph_route_line_layer", SOURCE_ROUTE_LINE).withProperties(
        lineColor("#068457"),
        lineWidth(4.5f),
        lineOpacity(0.92f),
      ),
    )
  }
  if (style.getLayer("pcph_poi_circle_layer") == null) {
    style.addLayer(
      CircleLayer("pcph_poi_circle_layer", SOURCE_POI_PINS).withProperties(
        circleColor("#068457"),
        circleRadius(9f),
        circleStrokeColor("#FFFFFF"),
        circleStrokeWidth(2.5f),
      ),
    )
  }
  if (style.getLayer("pcph_custom_pin_layer") == null) {
    style.addLayer(
      CircleLayer("pcph_custom_pin_layer", SOURCE_CUSTOM_PIN).withProperties(
        circleColor("#111513"),
        circleRadius(10f),
        circleStrokeColor("#34D399"),
        circleStrokeWidth(3f),
      ),
    )
  }
  if (style.getLayer("pcph_user_location_halo_layer") == null) {
    style.addLayer(
      CircleLayer("pcph_user_location_halo_layer", SOURCE_USER_LOCATION).withProperties(
        circleColor("#2563EB"),
        circleOpacity(0.22f),
        circleRadius(18f),
      ),
    )
  }
  if (style.getLayer("pcph_user_location_dot_layer") == null) {
    style.addLayer(
      CircleLayer("pcph_user_location_dot_layer", SOURCE_USER_LOCATION).withProperties(
        circleColor("#2563EB"),
        circleRadius(7.5f),
        circleStrokeColor("#FFFFFF"),
        circleStrokeWidth(2.5f),
      ),
    )
  }
}

private fun syncPaCheckOverlayGeoJson(style: Style, uiState: PaCheckUiState) {
  val heatFeatures = if (uiState.showHeatZonesLayer) {
    uiState.activeScoutHeatZones.map { cell ->
      Feature.fromGeometry(Point.fromLngLat(cell.centerLongitude, cell.centerLatitude))
    }
  } else {
    emptyList()
  }
  style.getSourceAs<GeoJsonSource>(SOURCE_HEAT_ZONES)?.setGeoJson(FeatureCollection.fromFeatures(heatFeatures))

  val privateFeatures = mutableListOf<Feature>()
  val restrictedFeatures = mutableListOf<Feature>()
  if (uiState.showRestrictedZonesLayer) {
    for (zone in uiState.restrictedZones) {
      if (zone.bounds.size == 4) {
        val south = zone.bounds[0]
        val north = zone.bounds[1]
        val west = zone.bounds[2]
        val east = zone.bounds[3]
        val ring = listOf(
          Point.fromLngLat(west, south),
          Point.fromLngLat(east, south),
          Point.fromLngLat(east, north),
          Point.fromLngLat(west, north),
          Point.fromLngLat(west, south),
        )
        val feature = Feature.fromGeometry(Polygon.fromLngLats(listOf(ring)))
        if (zone.zoneKind == "private") privateFeatures.add(feature) else restrictedFeatures.add(feature)
      }
    }
  }
  val vectorZoneVisibility = if (uiState.showRestrictedZonesLayer) Property.VISIBLE else Property.NONE
  style.getLayer(VECTOR_LAYER_PRIVATE_LANDUSE)?.setProperties(visibility(vectorZoneVisibility))
  style.getLayer(VECTOR_LAYER_RESTRICTED_LANDUSE)?.setProperties(visibility(vectorZoneVisibility))
  style.getLayer(VECTOR_LAYER_RESTRICTED_AEROWAY)?.setProperties(visibility(vectorZoneVisibility))

  style.getSourceAs<GeoJsonSource>(SOURCE_PRIVATE_ZONES)?.setGeoJson(FeatureCollection.fromFeatures(privateFeatures))
  style.getSourceAs<GeoJsonSource>(SOURCE_RESTRICTED_ZONES)?.setGeoJson(FeatureCollection.fromFeatures(restrictedFeatures))

  val routePoints = uiState.activeDirectionsRoute?.geometryLatLng.orEmpty()
    .filter { it.size >= 2 }
    .map { Point.fromLngLat(it[1], it[0]) }
  val routeFeatures = if (routePoints.size >= 2) {
    listOf(Feature.fromGeometry(LineString.fromLngLats(routePoints)))
  } else {
    emptyList()
  }
  style.getSourceAs<GeoJsonSource>(SOURCE_ROUTE_LINE)?.setGeoJson(FeatureCollection.fromFeatures(routeFeatures))

  val selectedPoiId = uiState.selectedSpot?.pointOfInterestId
  val poiFeatures = uiState.pointsOfInterest
    .filter { spot ->
      spot.pointOfInterestId == selectedPoiId ||
        spot.openRequestCount > 0 ||
        spot.nearbyScoutCount > 0 ||
        spot.latestSighting?.isFreshClip == true
    }
    .map { spot ->
      Feature.fromGeometry(Point.fromLngLat(spot.longitude, spot.latitude)).apply {
        addNumberProperty("poi_id", spot.pointOfInterestId)
        addStringProperty("location_name", spot.locationName)
      }
    }
  style.getSourceAs<GeoJsonSource>(SOURCE_POI_PINS)?.setGeoJson(FeatureCollection.fromFeatures(poiFeatures))

  val customPinFeatures = uiState.selectedSpot?.takeIf { it.isCustomPin }?.let { pin ->
    listOf(Feature.fromGeometry(Point.fromLngLat(pin.longitude, pin.latitude)))
  } ?: emptyList()
  style.getSourceAs<GeoJsonSource>(SOURCE_CUSTOM_PIN)?.setGeoJson(FeatureCollection.fromFeatures(customPinFeatures))

  val userLocationFeatures = uiState.latestGpsSnapshot
    ?.takeIf { ph.pacheck.app.data.LiveMobileNotificationFeedBuilder.isCoordinateInsidePhilippines(it.latitude, it.longitude) }
    ?.let { gps -> listOf(Feature.fromGeometry(Point.fromLngLat(gps.longitude, gps.latitude))) }
    ?: emptyList()
  style.getSourceAs<GeoJsonSource>(SOURCE_USER_LOCATION)?.setGeoJson(FeatureCollection.fromFeatures(userLocationFeatures))
}
