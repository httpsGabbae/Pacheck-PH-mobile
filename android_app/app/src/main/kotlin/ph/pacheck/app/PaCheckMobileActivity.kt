package ph.pacheck.app

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Color as AndroidColor
import android.net.Uri
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountCircle
import androidx.compose.material.icons.filled.CardGiftcard
import androidx.compose.material.icons.filled.ConfirmationNumber
import androidx.compose.material.icons.filled.Map
import androidx.compose.material.icons.filled.Radar
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import ph.pacheck.app.data.MainNavTab
import ph.pacheck.app.data.PaCheckAppMode
import ph.pacheck.app.data.PaCheckAppStateStore
import ph.pacheck.app.data.PaCheckModeSwitchRules
import ph.pacheck.app.ui.components.RoleModeTransitionOverlay
import ph.pacheck.app.ui.components.ScoutModeLocationDisclosureDialog
import ph.pacheck.app.ui.screens.AccountAndSettingsScreen
import ph.pacheck.app.ui.screens.AutomaticForegroundLocationDisclosureDialog
import ph.pacheck.app.ui.screens.LiveNotificationCenterSheet
import ph.pacheck.app.ui.screens.MutedClipPlayerAndSafetySheet
import ph.pacheck.app.ui.screens.PhilippinesLiveMapScreen
import ph.pacheck.app.ui.screens.RewardsAndPassesWalletScreen
import ph.pacheck.app.ui.screens.ScoutEarnRadarScreen
import ph.pacheck.app.ui.screens.SilentThreeSecondCameraScreen
import ph.pacheck.app.ui.screens.SmsOtpAndPasswordAuthScreen
import ph.pacheck.app.ui.screens.TopRightNotificationBellButton
import ph.pacheck.app.ui.theme.PaCheckMaterialTheme

class PaCheckMobileActivity : ComponentActivity() {
  override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)
    enableEdgeToEdge()
    setContent {
      PaCheckMobileAppRoot()
    }
  }
}

@Composable
private fun PaCheckMobileAppRoot(stateStore: PaCheckAppStateStore = viewModel()) {
  val uiState by stateStore.uiState.collectAsStateWithLifecycle()
  val appContext = LocalContext.current
  val hostActivity = LocalView.current.context as? ComponentActivity
  val lifecycleOwner = LocalLifecycleOwner.current
  var showAutoLocationDisclosure by remember { mutableStateOf(false) }
  var showScoutModeLocationDisclosure by remember { mutableStateOf(false) }
  var hasDismissedAutoLocationPromptThisSession by remember { mutableStateOf(false) }
  var shouldRecenterAfterPermissionGrant by remember { mutableStateOf(false) }

  val autoLocationPermissionLauncher = rememberLauncherForActivityResult(
    contract = ActivityResultContracts.RequestMultiplePermissions(),
  ) { grants ->
    val isLocationGranted = grants[Manifest.permission.ACCESS_FINE_LOCATION] == true ||
      grants[Manifest.permission.ACCESS_COARSE_LOCATION] == true
    val shouldRecenter = shouldRecenterAfterPermissionGrant
    shouldRecenterAfterPermissionGrant = false
    if (isLocationGranted) {
      if (shouldRecenter) {
        stateStore.recenterOnLiveLocation()
      } else {
        stateStore.startForegroundLiveLocationTracking(autoCenterOnFirstFix = true)
      }
    }
  }

  val scoutModeLocationPermissionLauncher = rememberLauncherForActivityResult(
    contract = ActivityResultContracts.RequestMultiplePermissions(),
  ) { grants ->
    val isLocationGranted = grants[Manifest.permission.ACCESS_FINE_LOCATION] == true ||
      grants[Manifest.permission.ACCESS_COARSE_LOCATION] == true
    if (isLocationGranted) {
      stateStore.switchToScoutMode()
    } else {
      stateStore.showLocationRequiredForScoutModeError()
    }
  }

  fun hasLocationPermission(): Boolean {
    val hasFine = ContextCompat.checkSelfPermission(appContext, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED
    val hasCoarse = ContextCompat.checkSelfPermission(appContext, Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED
    return hasFine || hasCoarse
  }

  fun launchScoutLocationPermissionRequest() {
    val requiredPermissions = buildList {
      add(Manifest.permission.ACCESS_FINE_LOCATION)
      add(Manifest.permission.ACCESS_COARSE_LOCATION)
      if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        add(Manifest.permission.POST_NOTIFICATIONS)
      }
    }.toTypedArray()
    scoutModeLocationPermissionLauncher.launch(requiredPermissions)
  }

  fun handleRequestSwitchMode(targetMode: PaCheckAppMode) {
    if (targetMode == PaCheckAppMode.REQUESTER) {
      stateStore.switchToRequesterMode()
      return
    }
    if (!uiState.hasAcceptedLocationDisclosure) {
      showScoutModeLocationDisclosure = true
      return
    }
    if (hasLocationPermission()) {
      stateStore.switchToScoutMode()
    } else {
      launchScoutLocationPermissionRequest()
    }
  }

  fun requestAutomaticLocationWithDisclosure(recenterAfterGrant: Boolean) {
    if (hasLocationPermission()) {
      if (recenterAfterGrant) {
        stateStore.recenterOnLiveLocation()
      } else {
        stateStore.startForegroundLiveLocationTracking(autoCenterOnFirstFix = true)
      }
      return
    }
    shouldRecenterAfterPermissionGrant = recenterAfterGrant
    if (!uiState.hasAcceptedLocationDisclosure) {
      showAutoLocationDisclosure = true
    } else {
      autoLocationPermissionLauncher.launch(
        arrayOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION),
      )
    }
  }

  LaunchedEffect(uiState.isAuthenticated, uiState.isBootstrapping) {
    if (uiState.isAuthenticated && !uiState.isBootstrapping) {
      if (hasLocationPermission()) {
        stateStore.startForegroundLiveLocationTracking(autoCenterOnFirstFix = true)
      } else if (!uiState.hasAcceptedLocationDisclosure && !hasDismissedAutoLocationPromptThisSession) {
        showAutoLocationDisclosure = true
      } else if (uiState.hasAcceptedLocationDisclosure && !hasDismissedAutoLocationPromptThisSession) {
        hasDismissedAutoLocationPromptThisSession = true
        autoLocationPermissionLauncher.launch(
          arrayOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION),
        )
      }
    }
  }

  LaunchedEffect(uiState.isDarkTheme) {
    hostActivity?.enableEdgeToEdge(
      statusBarStyle = if (uiState.isDarkTheme) {
        SystemBarStyle.dark(AndroidColor.TRANSPARENT)
      } else {
        SystemBarStyle.light(AndroidColor.TRANSPARENT, AndroidColor.TRANSPARENT)
      },
      navigationBarStyle = if (uiState.isDarkTheme) {
        SystemBarStyle.dark(AndroidColor.TRANSPARENT)
      } else {
        SystemBarStyle.light(AndroidColor.TRANSPARENT, AndroidColor.TRANSPARENT)
      },
    )
  }

  DisposableEffect(lifecycleOwner) {
    val observer = LifecycleEventObserver { _, event ->
      when (event) {
        Lifecycle.Event.ON_STOP -> stateStore.pauseForegroundRadarForBackground()
        Lifecycle.Event.ON_START -> stateStore.resumeForegroundRadarIfOnDuty()
        else -> Unit
      }
    }
    lifecycleOwner.lifecycle.addObserver(observer)
    onDispose {
      lifecycleOwner.lifecycle.removeObserver(observer)
      stateStore.pauseForegroundRadarForBackground()
    }
  }

  BackHandler(
    enabled = !uiState.isAuthenticated && uiState.activeOtpChallenge != null,
  ) {
    stateStore.resetOtpChallenge()
  }

  BackHandler(enabled = uiState.activeCameraTarget != null) {
    if (!uiState.isBusy) {
      stateStore.closeCameraStudio()
    }
  }

  BackHandler(enabled = uiState.isNotificationSheetOpen) {
    stateStore.closeNotificationSheet()
  }

  BackHandler(enabled = uiState.activeClipReviewRequest != null) {
    stateStore.closeClipReview()
  }

  val homeTabForActiveMode = PaCheckModeSwitchRules.homeTabForMode(uiState.activeMode)
  BackHandler(
    enabled = uiState.isAuthenticated
      && uiState.activeModeTransition == null
      && uiState.activeCameraTarget == null
      && uiState.activeClipReviewRequest == null
      && (uiState.selectedSpot != null || uiState.activeTab != homeTabForActiveMode),
  ) {
    if (uiState.selectedSpot != null) {
      stateStore.clearSelectedSpot()
    } else {
      stateStore.selectMainTab(homeTabForActiveMode)
    }
  }

  PaCheckMaterialTheme(isDarkTheme = uiState.isDarkTheme) {
    when {
      uiState.isBootstrapping -> {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
          CircularProgressIndicator()
        }
      }

      !uiState.isAuthenticated -> {
        SmsOtpAndPasswordAuthScreen(
          uiState = uiState,
          onToggleDarkTheme = stateStore::toggleDarkTheme,
          onRequestSmsOtp = stateStore::requestSmsOtpCode,
          onVerifySmsOtp = stateStore::verifySmsOtpCode,
          onResetOtpChallenge = stateStore::resetOtpChallenge,
          onPasswordAuthSubmit = stateStore::signInOrRegisterWithPassword,
        )
      }

      uiState.activeCameraTarget != null -> {
        val target = uiState.activeCameraTarget!!
        SilentThreeSecondCameraScreen(
          target = target,
          isUploading = uiState.isBusy,
          onUploadReadyBlurredMp4 = { deltaDeg, verdict, blurredFile ->
            stateStore.uploadBakedBlurredClip(target, deltaDeg, verdict, blurredFile)
          },
          onGuardAskedToStop = { stateStore.reportGuardAskedToStop(target.assignment.reconRequestId) },
          onClose = stateStore::closeCameraStudio,
        )
      }

      uiState.activeClipReviewRequest != null -> {
        val clip = uiState.activeClipReviewRequest!!
        MutedClipPlayerAndSafetySheet(
          clipRecord = clip,
          isUnlockedByViewer = uiState.activeClipReviewIsUnlockedByViewer,
          isTaglishLanguage = uiState.isTaglishLanguage,
          isBusy = uiState.isBusy,
          errorMessage = uiState.errorBannerMessage,
          apiClient = stateStore.apiClient,
          onApproveClip = stateStore::approveReviewedClip,
          onReportClip = stateStore::disputeReviewedClip,
          onBlockContributor = { scoutId -> stateStore.blockContributor(scoutId) },
          onCreateTemporaryShareUrl = stateStore::createTemporaryClipShareUrl,
          onClose = stateStore::closeClipReview,
        )
      }

      else -> {
        val safeActiveTab = PaCheckModeSwitchRules.resolveAllowedTabForMode(uiState.activeMode, uiState.activeTab)
        Box(modifier = Modifier.fillMaxSize()) {
          // Strict 3-tab role-specific navigation (Admin stays web-only).
          Scaffold(
            bottomBar = {
              NavigationBar {
                if (uiState.activeMode == PaCheckAppMode.REQUESTER) {
                  NavigationBarItem(
                    selected = safeActiveTab == MainNavTab.CHECK,
                    onClick = { stateStore.selectMainTab(MainNavTab.CHECK) },
                    icon = { Icon(Icons.Default.Map, contentDescription = "Check") },
                    label = { Text("Check") },
                  )
                  NavigationBarItem(
                    selected = safeActiveTab == MainNavTab.REWARDS,
                    onClick = { stateStore.selectMainTab(MainNavTab.REWARDS) },
                    icon = { Icon(Icons.Default.ConfirmationNumber, contentDescription = "Passes") },
                    label = { Text("Passes") },
                  )
                  NavigationBarItem(
                    selected = safeActiveTab == MainNavTab.ACCOUNT,
                    onClick = { stateStore.selectMainTab(MainNavTab.ACCOUNT) },
                    icon = { Icon(Icons.Default.AccountCircle, contentDescription = "Account") },
                    label = { Text("Account") },
                  )
                } else {
                  NavigationBarItem(
                    selected = safeActiveTab == MainNavTab.EARN,
                    onClick = { stateStore.selectMainTab(MainNavTab.EARN) },
                    icon = { Icon(Icons.Default.Radar, contentDescription = "Radar") },
                    label = { Text("Radar") },
                  )
                  NavigationBarItem(
                    selected = safeActiveTab == MainNavTab.REWARDS,
                    onClick = { stateStore.selectMainTab(MainNavTab.REWARDS) },
                    icon = { Icon(Icons.Default.CardGiftcard, contentDescription = "Rewards") },
                    label = { Text("Rewards") },
                  )
                  NavigationBarItem(
                    selected = safeActiveTab == MainNavTab.ACCOUNT,
                    onClick = { stateStore.selectMainTab(MainNavTab.ACCOUNT) },
                    icon = { Icon(Icons.Default.AccountCircle, contentDescription = "Account") },
                    label = { Text("Account") },
                  )
                }
              }
            },
          ) { innerPadding ->
            Box(
              modifier = Modifier
                .fillMaxSize()
                .padding(bottom = innerPadding.calculateBottomPadding()),
            ) {
              when (safeActiveTab) {
                MainNavTab.CHECK -> PhilippinesLiveMapScreen(
                  uiState = uiState,
                  onRequestSwitchMode = ::handleRequestSwitchMode,
                  onSearchQueryChange = stateStore::updateSearchQuery,
                  onToggleSatellite = stateStore::toggleSatelliteMap,
                  onToggleHeatLayer = stateStore::toggleHeatZonesLayer,
                  onToggleRestrictedLayer = stateStore::toggleRestrictedZonesLayer,
                  onRefreshMap = { stateStore.refreshWorkspaceData() },
                  onRecenterMyLocation = { requestAutomaticLocationWithDisclosure(recenterAfterGrant = true) },
                  onSelectPoi = stateStore::selectApprovedSpot,
                  onSelectSavedLocation = stateStore::selectSavedLocation,
                  onSaveSelectedSpot = stateStore::saveSelectedSpotAsFavorite,
                  onDeleteSavedLocation = stateStore::deleteSavedLocation,
                  onClearSelectedSpot = stateStore::clearSelectedSpot,
                  onTapMapCoordinate = stateStore::validateMapTapPin,
                  onSubmitRestrictedAppeal = stateStore::submitRestrictedAreaAppeal,
                  onDismissRestrictedAppeal = stateStore::clearRejectedPinAppealContext,
                  onFlyToDistrict = stateStore::flyToDistrictCoordinate,
                  onCameraFlyConsumed = stateStore::consumeCameraFlyToTarget,
                  onLoadDirections = stateStore::loadDirectionsToSelectedSpot,
                  onAcceptLocationDisclosure = stateStore::acceptForegroundLocationDisclosure,
                  onSubmitCheckRequest = stateStore::submitLiveCheckRequest,
                  onCancelOpenCheck = stateStore::cancelOpenCheckRequest,
                  onRequestSecondAngle = stateStore::requestSecondViewingAngle,
                  onCompareTwoSpots = stateStore::compareTwoSpots,
                  onPostCommunityUpdate = stateStore::postCommunityStreetUpdate,
                  onReportCommunityUpdate = stateStore::reportCommunityStreetUpdate,
                  onOpenClipReview = stateStore::openClipReview,
                  onUnlockFreshClip = stateStore::unlockFreshClipAndWatch,
                  onOpenFreshSightingClip = stateStore::openFreshSightingClip,
                  onOpenUnlockedClip = stateStore::openUnlockedClip,
                )

                MainNavTab.EARN -> ScoutEarnRadarScreen(
                  uiState = uiState,
                  onRequestSwitchMode = ::handleRequestSwitchMode,
                  onSelectRadarRadius = stateStore::updateScoutRadarRadius,
                  onClaimRequest = stateStore::claimNearbyCheck,
                  onStartCameraRecording = stateStore::openCameraStudioForAssignment,
                  onSafeWithdraw = stateStore::reportGuardAskedToStop,
                  onRetryPendingUpload = stateStore::retryPendingClipUpload,
                  onDiscardPendingUpload = stateStore::discardPendingClipUpload,
                )

                MainNavTab.REWARDS -> RewardsAndPassesWalletScreen(
                  uiState = uiState,
                  activeMode = uiState.activeMode,
                  onRequestSwitchMode = ::handleRequestSwitchMode,
                  onConvertPointsToPasses = stateStore::convertPointsToCheckPasses,
                  onRedeemReward = stateStore::redeemScoutReward,
                )

                MainNavTab.ACCOUNT -> AccountAndSettingsScreen(
                  uiState = uiState,
                  onRequestSwitchMode = ::handleRequestSwitchMode,
                  onToggleDarkTheme = stateStore::toggleDarkTheme,
                  onToggleTaglish = stateStore::toggleTaglishLanguage,
                  onToggleSatelliteDefault = stateStore::toggleSatelliteMap,
                  onToggleCoarseHeatPresence = stateStore::toggleCoarseHeatPresence,
                  onUpdateDisplayName = stateStore::updateDisplayName,
                  onChangePassword = stateStore::changePassword,
                  onSuggestOutdoorSpot = stateStore::suggestPermanentOutdoorSpot,
                  onUnblockContributor = stateStore::unblockContributor,
                  onDeleteAccount = stateStore::deleteAccount,
                  onSignOut = stateStore::signOut,
                )
              }

              TopRightNotificationBellButton(
                unreadCount = uiState.unreadNotificationCount,
                isSheetOpen = uiState.isNotificationSheetOpen,
                onClick = {
                  if (uiState.isNotificationSheetOpen) {
                    stateStore.closeNotificationSheet()
                  } else {
                    stateStore.openNotificationSheet()
                  }
                },
                modifier = Modifier
                  .align(Alignment.TopEnd)
                  .statusBarsPadding()
                  .padding(top = 10.dp, end = 12.dp),
              )
            }
          }

          RoleModeTransitionOverlay(
            transitionEvent = uiState.activeModeTransition,
            isTaglishLanguage = uiState.isTaglishLanguage,
            onFinished = stateStore::clearModeTransitionAnimation,
          )
        }

        if (uiState.isNotificationSheetOpen) {
          LiveNotificationCenterSheet(
            uiState = uiState,
            onDismiss = stateStore::closeNotificationSheet,
            onMarkAllRead = stateStore::markAllNotificationsRead,
            onEnableLocation = {
              stateStore.closeNotificationSheet()
              requestAutomaticLocationWithDisclosure(recenterAfterGrant = true)
            },
            onNotificationClick = { item ->
              stateStore.handleNotificationClick(
                item = item,
                onRequestEnableLocation = { requestAutomaticLocationWithDisclosure(recenterAfterGrant = true) },
                onRequestSwitchMode = ::handleRequestSwitchMode,
              )
            },
          )
        }

        if (showScoutModeLocationDisclosure) {
          ScoutModeLocationDisclosureDialog(
            onAccept = {
              showScoutModeLocationDisclosure = false
              hasDismissedAutoLocationPromptThisSession = true
              stateStore.acceptForegroundLocationDisclosure()
              if (hasLocationPermission()) {
                stateStore.switchToScoutMode()
              } else {
                launchScoutLocationPermissionRequest()
              }
            },
            onDismiss = {
              showScoutModeLocationDisclosure = false
              stateStore.showLocationRequiredForScoutModeError()
            },
          )
        }

        if (showAutoLocationDisclosure) {
          AutomaticForegroundLocationDisclosureDialog(
            onAccept = {
              showAutoLocationDisclosure = false
              hasDismissedAutoLocationPromptThisSession = true
              stateStore.acceptForegroundLocationDisclosure()
              autoLocationPermissionLauncher.launch(
                arrayOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION),
              )
            },
            onDismiss = {
              showAutoLocationDisclosure = false
              hasDismissedAutoLocationPromptThisSession = true
            },
          )
        }

        val pendingLegal = uiState.legalCompliance
        if (uiState.isAuthenticated && pendingLegal?.requiresReacceptance == true) {
          var reacceptTermsChecked by remember(pendingLegal.publishedTerms?.id) { mutableStateOf(false) }
          var reacceptPrivacyChecked by remember(pendingLegal.publishedPrivacy?.id) { mutableStateOf(false) }
          val legalBaseUrl = BuildConfig.API_BASE_URL.trimEnd('/')
          AlertDialog(
            onDismissRequest = {},
            title = { Text("Updated Terms & Privacy Policy") },
            text = {
              Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                  text = "Terms v${pendingLegal.publishedTerms?.version ?: "1.0.0"} and Privacy Policy v${pendingLegal.publishedPrivacy?.version ?: "1.0.0"} are now active. Please review and confirm to continue.",
                  style = MaterialTheme.typography.bodySmall,
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                  TextButton(onClick = {
                    runCatching { appContext.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("$legalBaseUrl/terms"))) }
                  }) { Text("Read Terms") }
                  TextButton(onClick = {
                    runCatching { appContext.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("$legalBaseUrl/privacy"))) }
                  }) { Text("Read Privacy") }
                }
                Row(
                  verticalAlignment = Alignment.CenterVertically,
                  modifier = Modifier
                    .fillMaxWidth()
                    .clickable { reacceptTermsChecked = !reacceptTermsChecked },
                ) {
                  Checkbox(checked = reacceptTermsChecked, onCheckedChange = { reacceptTermsChecked = it })
                  Text("I accept the updated Terms and Conditions.", style = MaterialTheme.typography.bodySmall)
                }
                Row(
                  verticalAlignment = Alignment.CenterVertically,
                  modifier = Modifier
                    .fillMaxWidth()
                    .clickable { reacceptPrivacyChecked = !reacceptPrivacyChecked },
                ) {
                  Checkbox(checked = reacceptPrivacyChecked, onCheckedChange = { reacceptPrivacyChecked = it })
                  Text("I acknowledge the updated Privacy Policy.", style = MaterialTheme.typography.bodySmall)
                }
              }
            },
            confirmButton = {
              Button(
                onClick = stateStore::acceptUpdatedLegalDocuments,
                enabled = !uiState.isBusy && reacceptTermsChecked && reacceptPrivacyChecked,
              ) { Text("Accept & Continue") }
            },
            dismissButton = {
              TextButton(onClick = stateStore::signOut) { Text("Sign Out") }
            },
          )
        }
      }
    }
  }
}
