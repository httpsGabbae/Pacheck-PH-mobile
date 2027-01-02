package ph.pacheck.app.data

import android.Manifest
import android.annotation.SuppressLint
import android.app.Application
import android.content.pm.PackageManager
import android.location.Location
import android.os.Looper
import androidx.core.content.ContextCompat
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.google.android.gms.location.LocationCallback
import com.google.android.gms.location.LocationRequest
import com.google.android.gms.location.LocationResult
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import com.google.android.gms.tasks.CancellationTokenSource
import com.google.firebase.FirebaseApp
import com.google.firebase.messaging.FirebaseMessaging
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withTimeoutOrNull
import java.io.File
import kotlin.coroutines.resume

enum class MainNavTab {
  CHECK,
  EARN,
  REWARDS,
  ACCOUNT,
}

enum class PaCheckAppMode {
  REQUESTER,
  SCOUT,
}

data class ModeTransitionEvent(
  val targetMode: PaCheckAppMode,
  val eventId: Long,
)

object PaCheckModeSwitchRules {
  fun hasActiveScoutClaim(scoutAssignments: List<ScoutAssignmentRecord>): Boolean {
    return scoutAssignments.any { assignment ->
      assignment.requestStatus == "claimed" || assignment.requestStatus == "processing_video"
    }
  }

  fun findSwitchToRequesterBlockReason(
    scoutAssignments: List<ScoutAssignmentRecord>,
    hasPendingRetryUpload: Boolean,
  ): String? {
    if (hasPendingRetryUpload) {
      return "Finish retrying or discard your saved street clip before switching back to Requester Mode."
    }
    if (hasActiveScoutClaim(scoutAssignments)) {
      return "Finish filming your active claimed check or use Safe Withdrawal first before switching back to Requester Mode."
    }
    return null
  }

  fun findReadyRequesterClipCount(requesterRequests: List<RequesterCheckRecord>): Int {
    return requesterRequests.count { clip -> clip.hasPlayableVideo == 1 }
  }

  fun resolveModeFromBackendDutyFlag(isScoutOnDutyFromServer: Boolean): PaCheckAppMode {
    return if (isScoutOnDutyFromServer) PaCheckAppMode.SCOUT else PaCheckAppMode.REQUESTER
  }

  fun homeTabForMode(mode: PaCheckAppMode): MainNavTab {
    return if (mode == PaCheckAppMode.SCOUT) MainNavTab.EARN else MainNavTab.CHECK
  }

  fun resolveAllowedTabForMode(mode: PaCheckAppMode, requestedTab: MainNavTab): MainNavTab {
    return when {
      mode == PaCheckAppMode.REQUESTER && requestedTab == MainNavTab.EARN -> MainNavTab.CHECK
      mode == PaCheckAppMode.SCOUT && requestedTab == MainNavTab.CHECK -> MainNavTab.EARN
      else -> requestedTab
    }
  }

  fun shouldShowModePopupModal(
    targetMode: PaCheckAppMode,
    hasSeenScoutModeModal: Boolean,
    hasSeenRequesterModeModal: Boolean,
  ): Boolean {
    return when (targetMode) {
      PaCheckAppMode.SCOUT -> !hasSeenScoutModeModal
      PaCheckAppMode.REQUESTER -> !hasSeenRequesterModeModal
    }
  }
}

data class CameraRecordingTarget(
  val assignment: ScoutAssignmentRecord,
  val recordingSessionToken: String,
)

data class PendingRetryClipUpload(
  val target: CameraRecordingTarget,
  val orientationDeltaDegrees: Int,
  val scoutQuickVerdict: String,
  val blurredMp4File: File,
  val lastErrorMessage: String,
)

data class RejectedPinAppealContext(
  val latitude: Double,
  val longitude: Double,
  val locationLabel: String,
  val classificationKind: String,
  val reasonMessage: String,
)

data class PaCheckUiState(
  val isBootstrapping: Boolean = true,
  val isAuthenticated: Boolean = false,
  val isBusy: Boolean = false,
  val statusBannerMessage: String? = null,
  val errorBannerMessage: String? = null,

  val activeMode: PaCheckAppMode = PaCheckAppMode.REQUESTER,
  val activeTab: MainNavTab = MainNavTab.CHECK,
  val activeModeTransition: ModeTransitionEvent? = null,
  val isDarkTheme: Boolean = false,
  val isTaglishLanguage: Boolean = false,
  val isSatelliteMap: Boolean = false,
  val showHeatZonesLayer: Boolean = true,
  val showRestrictedZonesLayer: Boolean = true,
  val hasAcceptedLocationDisclosure: Boolean = false,
  val hasAcceptedCommunityGuidelines: Boolean = false,
  val hasSeenScoutModeModal: Boolean = false,
  val hasSeenRequesterModeModal: Boolean = false,

  val activeOtpChallenge: SmsOtpRequestResponse? = null,
  val otpResendCooldownSeconds: Int = 0,

  val currentUser: UserAccountSnapshot? = null,
  val scoutReputation: ScoutReputationSummary? = null,
  val legalCompliance: UserLegalComplianceSnapshot? = null,
  val safetyStatus: SafetyStatusSnapshot = SafetyStatusSnapshot(),
  val pointsOfInterest: List<ApprovedPointOfInterest> = emptyList(),
  val restrictedZones: List<RestrictedZoneBox> = emptyList(),
  val activeScoutHeatZones: List<ActiveScoutHeatZoneCell> = emptyList(),
  val requesterRequests: List<RequesterCheckRecord> = emptyList(),
  val unlockedClips: List<UnlockedClipRecord> = emptyList(),
  val scoutAssignments: List<ScoutAssignmentRecord> = emptyList(),
  val prepaidLoadCatalog: List<PrepaidLoadCatalogItem> = emptyList(),
  val availableEgcCatalog: List<AvailableVoucherCatalogItem> = emptyList(),
  val rewardRedemptions: List<RewardRedemptionRecord> = emptyList(),
  val accountLedgerEntries: List<AccountLedgerEntry> = emptyList(),
  val blockedContributors: List<BlockedContributorRecord> = emptyList(),
  val savedLocations: List<SavedUserLocation> = emptyList(),

  val selectedSpot: SelectedSpotSummary? = null,
  val selectedSpotWeather: WeatherContextResponse? = null,
  val nearbyAlternativeSpots: List<NearbyAlternativeSpot> = emptyList(),
  val lastRejectedPinForAppeal: RejectedPinAppealContext? = null,
  val mapSearchQuery: String = "",
  val cameraFlyToTarget: Pair<Double, Double>? = null,
  val activeDirectionsRoute: DirectionsRouteResponse? = null,

  val communityUpdates: List<CommunityStreetUpdateRecord> = emptyList(),
  val communityFeedDisclaimer: String = "",
  val streetComparison: StreetComparisonPayload? = null,
  val streetTrends: List<StreetConditionTrend> = emptyList(),

  val isScoutOnDuty: Boolean = false,
  val isLiveLocationTracking: Boolean = false,
  val latestGpsSnapshot: GpsLocationFix? = null,
  val nearbyOpenRequests: List<NearbyOpenReconRequest> = emptyList(),
  val pendingRetryUpload: PendingRetryClipUpload? = null,

  val liveNotifications: List<LiveMobileNotificationItem> = emptyList(),
  val readNotificationIds: Set<String> = emptySet(),
  val unreadNotificationCount: Int = 0,
  val isNotificationSheetOpen: Boolean = false,

  val activeCameraTarget: CameraRecordingTarget? = null,
  val activeClipReviewRequest: RequesterCheckRecord? = null,
  val activeClipReviewIsUnlockedByViewer: Boolean = false,
)

class PaCheckAppStateStore(application: Application) : AndroidViewModel(application) {

  private val sessionStorage = EncryptedMobileSessionStorage(application)
  val apiClient = PaCheckBackendApiClient(sessionStorage)
  private val playIntegrityProvider = PlayIntegrityTokenProvider(application)
  private val radarNotifier = ScoutForegroundRadarNotifier(application)
  private val fusedLocationClient = LocationServices.getFusedLocationProviderClient(application)

  private val mutableUiState = MutableStateFlow(PaCheckUiState())
  val uiState: StateFlow<PaCheckUiState> = mutableUiState.asStateFlow()

  private var foregroundRadarPollingJob: Job? = null
  private var foregroundLiveSyncJob: Job? = null
  private var otpCooldownTimerJob: Job? = null
  private var weatherFetchJob: Job? = null
  private var activeLiveLocationCallback: LocationCallback? = null
  private var hasAutoCenteredOnLiveGps: Boolean = false
  private var isWorkspaceRefreshing: Boolean = false
  private var isModeSwitchInProgress: Boolean = false

  init {
    apiClient.onSessionExpired = {
      handleSessionExpiredFromApi()
    }
    bootstrapSavedMobileSession()
  }

  private fun deleteCachedRecordingFiles() {
    val pendingFile = mutableUiState.value.pendingRetryUpload?.blurredMp4File
    if (pendingFile != null && pendingFile.exists()) {
      runCatching { pendingFile.delete() }
    }
    val cacheDir = getApplication<Application>().cacheDir
    cacheDir.listFiles()?.forEach { file ->
      if (file.isFile && (file.name.startsWith("raw_silent_") || file.name.startsWith("pacheck_blurred_")) && file.name.endsWith(".mp4")) {
        runCatching { file.delete() }
      }
    }
  }

  private fun clearLocalSessionStateAndFiles(
    statusMessage: String? = null,
    errorMessage: String? = null,
  ) {
    stopScoutDutyLoop()
    stopForegroundLiveLocationTracking()
    stopForegroundLiveSyncLoop()
    hasAutoCenteredOnLiveGps = false
    weatherFetchJob?.cancel()
    weatherFetchJob = null
    otpCooldownTimerJob?.cancel()
    otpCooldownTimerJob = null
    deleteCachedRecordingFiles()
    mutableUiState.update { current ->
      PaCheckUiState(
        isBootstrapping = false,
        isAuthenticated = false,
        isBusy = false,
        statusBannerMessage = statusMessage,
        errorBannerMessage = errorMessage,
        activeMode = PaCheckAppMode.REQUESTER,
        activeTab = MainNavTab.CHECK,
        activeModeTransition = null,
        isDarkTheme = current.isDarkTheme,
        isTaglishLanguage = current.isTaglishLanguage,
        isSatelliteMap = current.isSatelliteMap,
        showHeatZonesLayer = current.showHeatZonesLayer,
        showRestrictedZonesLayer = current.showRestrictedZonesLayer,
        hasAcceptedLocationDisclosure = current.hasAcceptedLocationDisclosure,
        hasAcceptedCommunityGuidelines = current.hasAcceptedCommunityGuidelines,
        hasSeenScoutModeModal = current.hasSeenScoutModeModal,
        hasSeenRequesterModeModal = current.hasSeenRequesterModeModal,
        readNotificationIds = current.readNotificationIds,
      )
    }
  }

  private fun handleSessionExpiredFromApi() {
    clearLocalSessionStateAndFiles(
      errorMessage = "Your session expired. Please sign in again.",
    )
  }

  private fun bootstrapSavedMobileSession() {
    viewModelScope.launch {
      val storedPrefs = sessionStorage.loadPreferences()
      val storedTokens = sessionStorage.loadAuthTokens()
      mutableUiState.update {
        it.copy(
          isDarkTheme = storedPrefs.isDarkTheme,
          isTaglishLanguage = storedPrefs.isTaglishLanguage,
          isSatelliteMap = storedPrefs.isSatelliteMap,
          hasAcceptedLocationDisclosure = storedPrefs.hasAcceptedLocationDisclosure,
          hasAcceptedCommunityGuidelines = storedPrefs.hasAcceptedCommunityGuidelines,
          hasSeenScoutModeModal = storedPrefs.hasSeenScoutModeModal,
          hasSeenRequesterModeModal = storedPrefs.hasSeenRequesterModeModal,
          readNotificationIds = storedPrefs.readNotificationIds,
        )
      }
      if (storedTokens != null) {
        apiClient.setInMemoryTokens(storedTokens)
        syncFirebasePushTokenIfAvailable()
        refreshWorkspaceData(isInitialBootstrap = true)
      } else {
        mutableUiState.update { it.copy(isBootstrapping = false, isAuthenticated = false) }
      }
    }
  }

  fun selectMainTab(tab: MainNavTab) {
    mutableUiState.update { current ->
      val allowedTab = PaCheckModeSwitchRules.resolveAllowedTabForMode(current.activeMode, tab)
      current.copy(activeTab = allowedTab, errorBannerMessage = null)
    }
  }

  fun clearModeTransitionAnimation() {
    val dismissedMode = mutableUiState.value.activeModeTransition?.targetMode
    mutableUiState.update { current ->
      current.copy(
        activeModeTransition = null,
        hasSeenScoutModeModal = current.hasSeenScoutModeModal || dismissedMode == PaCheckAppMode.SCOUT,
        hasSeenRequesterModeModal = current.hasSeenRequesterModeModal || dismissedMode == PaCheckAppMode.REQUESTER,
      )
    }
    if (dismissedMode != null) {
      persistPreferences()
    }
  }

  fun showLocationRequiredForScoutModeError() {
    mutableUiState.update { current ->
      current.copy(
        activeMode = PaCheckAppMode.REQUESTER,
        activeTab = PaCheckModeSwitchRules.resolveAllowedTabForMode(PaCheckAppMode.REQUESTER, current.activeTab),
        isScoutOnDuty = false,
        errorBannerMessage = "Foreground location is required to go On Duty as a Scout. Stayed safely in Requester Mode.",
      )
    }
  }

  fun updateSearchQuery(query: String) {
    mutableUiState.update { it.copy(mapSearchQuery = query) }
  }

  fun flyToDistrictCoordinate(latitude: Double, longitude: Double) {
    mutableUiState.update { it.copy(cameraFlyToTarget = latitude to longitude) }
  }

  fun consumeCameraFlyToTarget() {
    mutableUiState.update { it.copy(cameraFlyToTarget = null) }
  }

  fun toggleDarkTheme(enabled: Boolean) {
    mutableUiState.update { it.copy(isDarkTheme = enabled) }
    persistPreferences()
  }

  fun toggleTaglishLanguage(enabled: Boolean) {
    mutableUiState.update { it.copy(isTaglishLanguage = enabled) }
    persistPreferences()
  }

  fun toggleSatelliteMap(enabled: Boolean) {
    mutableUiState.update { it.copy(isSatelliteMap = enabled) }
    persistPreferences()
  }

  fun toggleHeatZonesLayer(enabled: Boolean) {
    mutableUiState.update { it.copy(showHeatZonesLayer = enabled) }
  }

  fun toggleRestrictedZonesLayer(enabled: Boolean) {
    mutableUiState.update { it.copy(showRestrictedZonesLayer = enabled) }
  }

  fun acceptForegroundLocationDisclosure() {
    mutableUiState.update { it.copy(hasAcceptedLocationDisclosure = true) }
    persistPreferences()
  }

  private fun persistPreferences() {
    val state = mutableUiState.value
    viewModelScope.launch {
      sessionStorage.savePreferences(
        StoredAppPreferences(
          isDarkTheme = state.isDarkTheme,
          isTaglishLanguage = state.isTaglishLanguage,
          isSatelliteMap = state.isSatelliteMap,
          hasAcceptedLocationDisclosure = state.hasAcceptedLocationDisclosure,
          hasAcceptedCommunityGuidelines = state.hasAcceptedCommunityGuidelines,
          readNotificationIds = state.readNotificationIds,
          hasSeenScoutModeModal = state.hasSeenScoutModeModal,
          hasSeenRequesterModeModal = state.hasSeenRequesterModeModal,
        ),
      )
    }
  }

  fun requestSmsOtpCode(rawMobileInput: String) {
    val normalizedMobile = PaCheckDomainHelpers.normalizePhilippineMobileNumber(rawMobileInput)
    if (!PaCheckDomainHelpers.isValidPhilippineMobileNumber(normalizedMobile)) {
      mutableUiState.update { it.copy(errorBannerMessage = "Enter a valid 11-digit mobile number starting with 09.") }
      return
    }
    viewModelScope.launch {
      mutableUiState.update { it.copy(isBusy = true, errorBannerMessage = null, statusBannerMessage = null) }
      try {
        val integrityToken = playIntegrityProvider.requestIntegrityTokenOrEmpty(normalizedMobile)
        val challenge = apiClient.requestSmsOtp(normalizedMobile, integrityToken)
        mutableUiState.update {
          it.copy(
            isBusy = false,
            activeOtpChallenge = challenge,
            otpResendCooldownSeconds = challenge.resendCooldownSeconds,
            statusBannerMessage = if (challenge.devPreviewOtpCode != null) {
              "Code ready (local preview): ${challenge.devPreviewOtpCode}"
            } else {
              "6-digit code sent to $normalizedMobile"
            },
          )
        }
        startOtpCooldownCountdown(challenge.resendCooldownSeconds)
      } catch (error: Exception) {
        mutableUiState.update { it.copy(isBusy = false, errorBannerMessage = error.message) }
      }
    }
  }

  private fun startOtpCooldownCountdown(seconds: Int) {
    otpCooldownTimerJob?.cancel()
    otpCooldownTimerJob = viewModelScope.launch {
      var remaining = seconds
      while (remaining > 0 && isActive) {
        delay(1000)
        remaining--
        mutableUiState.update { it.copy(otpResendCooldownSeconds = remaining) }
      }
    }
  }

  fun resetOtpChallenge() {
    otpCooldownTimerJob?.cancel()
    mutableUiState.update { it.copy(activeOtpChallenge = null, otpResendCooldownSeconds = 0, errorBannerMessage = null) }
  }

  fun verifySmsOtpCode(
    otpCode: String,
    displayName: String,
    termsAccepted: Boolean = false,
    privacyAcknowledged: Boolean = false,
    optionalCoarseHeatConsent: Boolean = false,
  ) {
    val challenge = mutableUiState.value.activeOtpChallenge ?: return
    val cleanCode = otpCode.filter { it.isDigit() }
    if (cleanCode.length != 6) {
      mutableUiState.update { it.copy(errorBannerMessage = "Enter the 6-digit verification code.") }
      return
    }
    if (!challenge.accountExists && displayName.trim().length < 2) {
      mutableUiState.update { it.copy(errorBannerMessage = "Enter your display name (at least 2 characters).") }
      return
    }
    if (!challenge.accountExists && (!termsAccepted || !privacyAcknowledged)) {
      mutableUiState.update { it.copy(errorBannerMessage = "Please accept the Terms and acknowledge the Privacy Policy first.") }
      return
    }
    viewModelScope.launch {
      mutableUiState.update { it.copy(isBusy = true, errorBannerMessage = null) }
      try {
        apiClient.verifySmsOtp(
          challengeId = challenge.challengeId,
          mobileNumber = challenge.mobileNumber,
          otpCode = cleanCode,
          displayName = displayName,
          termsAccepted = !challenge.accountExists && termsAccepted,
          privacyAcknowledged = !challenge.accountExists && privacyAcknowledged,
          optionalCoarseHeatConsent = optionalCoarseHeatConsent,
        )
        mutableUiState.update {
          it.copy(
            isBusy = false,
            isAuthenticated = true,
            activeOtpChallenge = null,
            hasAcceptedCommunityGuidelines = true,
            statusBannerMessage = "Signed in!",
          )
        }
        persistPreferences()
        syncFirebasePushTokenIfAvailable()
        refreshWorkspaceData(isInitialBootstrap = false)
      } catch (error: Exception) {
        mutableUiState.update { it.copy(isBusy = false, errorBannerMessage = error.message) }
      }
    }
  }

  fun signInOrRegisterWithPassword(
    isRegister: Boolean,
    rawMobileInput: String,
    password: String,
    displayName: String,
    termsAccepted: Boolean = false,
    privacyAcknowledged: Boolean = false,
    optionalCoarseHeatConsent: Boolean = false,
  ) {
    val trimmedIdentifier = rawMobileInput.trim()
    val isFixedAdmin = !isRegister && trimmedIdentifier.equals("admin", ignoreCase = true)
    val loginMobile = if (isFixedAdmin) "admin" else PaCheckDomainHelpers.normalizePhilippineMobileNumber(trimmedIdentifier)
    if (!isFixedAdmin && !PaCheckDomainHelpers.isValidPhilippineMobileNumber(loginMobile)) {
      mutableUiState.update { it.copy(errorBannerMessage = "Enter a valid 11-digit mobile number starting with 09.") }
      return
    }
    if (password.length < 6) {
      mutableUiState.update { it.copy(errorBannerMessage = "Password must be at least 6 characters.") }
      return
    }
    if (isRegister && displayName.trim().length < 2) {
      mutableUiState.update { it.copy(errorBannerMessage = "Enter a display name (at least 2 characters).") }
      return
    }
    if (isRegister && (!termsAccepted || !privacyAcknowledged)) {
      mutableUiState.update { it.copy(errorBannerMessage = "Please accept the Terms and acknowledge the Privacy Policy first.") }
      return
    }

    viewModelScope.launch {
      mutableUiState.update { it.copy(isBusy = true, errorBannerMessage = null, statusBannerMessage = null) }
      try {
        apiClient.signInOrRegisterWithPassword(
          isRegister = isRegister,
          mobileNumber = loginMobile,
          password = password,
          displayName = displayName,
          termsAccepted = isRegister && termsAccepted,
          privacyAcknowledged = isRegister && privacyAcknowledged,
          optionalCoarseHeatConsent = optionalCoarseHeatConsent,
        )
        mutableUiState.update {
          it.copy(
            isBusy = false,
            isAuthenticated = true,
            hasAcceptedCommunityGuidelines = true,
            statusBannerMessage = if (isRegister) "Account created! 3 Check Passes added." else "Welcome back!",
          )
        }
        persistPreferences()
        syncFirebasePushTokenIfAvailable()
        refreshWorkspaceData(isInitialBootstrap = false)
      } catch (error: Exception) {
        mutableUiState.update { it.copy(isBusy = false, errorBannerMessage = error.message) }
      }
    }
  }

  fun acceptUpdatedLegalDocuments() {
    val compliance = mutableUiState.value.legalCompliance
    viewModelScope.launch {
      mutableUiState.update { it.copy(isBusy = true, errorBannerMessage = null) }
      try {
        apiClient.acceptUpdatedLegalDocuments(
          termsVersionId = compliance?.publishedTerms?.id,
          privacyVersionId = compliance?.publishedPrivacy?.id,
        )
        mutableUiState.update {
          it.copy(
            isBusy = false,
            legalCompliance = it.legalCompliance?.copy(requiresReacceptance = false),
            statusBannerMessage = "Updated Terms and Privacy Policy accepted.",
          )
        }
        refreshWorkspaceData(silentRefresh = true)
      } catch (error: Exception) {
        mutableUiState.update { it.copy(isBusy = false, errorBannerMessage = error.message) }
      }
    }
  }

  private fun updateStateWithRebuiltNotifications(transform: (PaCheckUiState) -> PaCheckUiState) {
    mutableUiState.update { current ->
      val updated = transform(current)
      val feed = LiveMobileNotificationFeedBuilder.buildFeed(updated)
      val unreadCount = feed.count { it.notificationId !in updated.readNotificationIds }
      updated.copy(
        liveNotifications = feed,
        unreadNotificationCount = unreadCount,
      )
    }
  }

  fun openNotificationSheet() {
    updateStateWithRebuiltNotifications { it.copy(isNotificationSheetOpen = true) }
    refreshWorkspaceData(silentRefresh = true)
  }

  fun closeNotificationSheet() {
    mutableUiState.update { it.copy(isNotificationSheetOpen = false) }
  }

  fun markAllNotificationsRead() {
    updateStateWithRebuiltNotifications { current ->
      val nextReadIds = (current.readNotificationIds + current.liveNotifications.map { it.notificationId }).take(200).toSet()
      current.copy(readNotificationIds = nextReadIds)
    }
    persistPreferences()
  }

  fun handleNotificationClick(
    item: LiveMobileNotificationItem,
    onRequestEnableLocation: () -> Unit,
    onRequestSwitchMode: (PaCheckAppMode) -> Unit,
  ) {
    updateStateWithRebuiltNotifications { current ->
      val nextReadIds = (current.readNotificationIds + item.notificationId).take(200).toSet()
      current.copy(readNotificationIds = nextReadIds, isNotificationSheetOpen = false)
    }
    persistPreferences()

    val currentMode = mutableUiState.value.activeMode
    when (item.action) {
      MobileNotificationAction.FOCUS_SPOT -> {
        if (currentMode == PaCheckAppMode.SCOUT) {
          selectMainTab(MainNavTab.EARN)
        } else {
          val matchedPoi = item.pointOfInterestId?.let { id ->
            mutableUiState.value.pointsOfInterest.firstOrNull { it.pointOfInterestId == id }
          }
          if (matchedPoi != null) {
            selectApprovedSpot(matchedPoi)
          }
          selectMainTab(MainNavTab.CHECK)
        }
      }
      MobileNotificationAction.WATCH_CLIP -> {
        val matchedClip = item.reconRequestId?.let { id ->
          mutableUiState.value.requesterRequests.firstOrNull { it.reconRequestId == id && it.hasPlayableVideo == 1 }
        }
        if (matchedClip != null) {
          openClipReview(matchedClip)
        } else {
          selectMainTab(PaCheckModeSwitchRules.homeTabForMode(currentMode))
        }
      }
      MobileNotificationAction.OPEN_EARN_TAB -> {
        if (currentMode == PaCheckAppMode.SCOUT) {
          selectMainTab(MainNavTab.EARN)
        } else {
          onRequestSwitchMode(PaCheckAppMode.SCOUT)
        }
      }
      MobileNotificationAction.OPEN_REWARDS_TAB -> selectMainTab(MainNavTab.REWARDS)
      MobileNotificationAction.OPEN_CHECK_TAB -> {
        if (currentMode == PaCheckAppMode.REQUESTER) {
          selectMainTab(MainNavTab.CHECK)
        } else {
          onRequestSwitchMode(PaCheckAppMode.REQUESTER)
        }
      }
      MobileNotificationAction.ENABLE_LOCATION -> onRequestEnableLocation()
    }
  }

  fun refreshWorkspaceData(isInitialBootstrap: Boolean = false, silentRefresh: Boolean = false) {
    if (isWorkspaceRefreshing) return
    viewModelScope.launch {
      isWorkspaceRefreshing = true
      try {
        val account = apiClient.fetchAccountAndActivity()
        if (!account.authenticated || account.user == null) {
          apiClient.clearInMemoryTokens()
          sessionStorage.clearAuthTokens()
          clearLocalSessionStateAndFiles()
          return@launch
        }
        val mapData = apiClient.fetchPointsOfInterestAndZones()
        val communityData = runCatching { apiClient.fetchCommunityStreetUpdates() }.getOrNull()
        val trendsData = runCatching { apiClient.fetchStreetCoverageAndTrends() }.getOrNull()
        val blockedIds = account.blockedContributors.map { it.blockedUserId }.toSet()
        val filteredRequesterClips = account.requesterRequests.filter { clip ->
          clip.claimedByScoutId == null || clip.claimedByScoutId !in blockedIds
        }
        val filteredUnlockedClips = account.unlockedClips.filter { clip ->
          clip.claimedByScoutId == null || clip.claimedByScoutId !in blockedIds
        }

        val serverScoutOnDuty = account.user.isScoutOnDuty
        updateStateWithRebuiltNotifications {
          val refreshedSelectedSpot = it.selectedSpot?.let { currentSpot ->
            val matchedPoi = currentSpot.pointOfInterestId?.let { poiId ->
              mapData.pointsOfInterest.firstOrNull { poi -> poi.pointOfInterestId == poiId }
            }
            if (matchedPoi != null) {
              currentSpot.copy(
                nearbyScoutCount = matchedPoi.nearbyScoutCount,
                openRequestCount = matchedPoi.openRequestCount,
                latestSighting = matchedPoi.latestSighting,
              )
            } else {
              currentSpot
            }
          }
          val syncedMode = if (isModeSwitchInProgress) {
            it.activeMode
          } else {
            PaCheckModeSwitchRules.resolveModeFromBackendDutyFlag(serverScoutOnDuty)
          }
          val syncedScoutOnDuty = if (isModeSwitchInProgress) it.isScoutOnDuty else serverScoutOnDuty
          val syncedTab = PaCheckModeSwitchRules.resolveAllowedTabForMode(syncedMode, it.activeTab)
          it.copy(
            isBootstrapping = false,
            isAuthenticated = true,
            activeMode = syncedMode,
            activeTab = syncedTab,
            isScoutOnDuty = syncedScoutOnDuty,
            currentUser = account.user,
            scoutReputation = account.scoutReputation,
            legalCompliance = account.legalCompliance,
            safetyStatus = account.safetyStatus,
            prepaidLoadCatalog = account.prepaidLoadCatalog,
            availableEgcCatalog = account.availableEgcCatalog,
            requesterRequests = filteredRequesterClips,
            unlockedClips = filteredUnlockedClips,
            scoutAssignments = account.scoutAssignments,
            rewardRedemptions = account.rewardRedemptions,
            accountLedgerEntries = account.accountLedgerEntries,
            blockedContributors = account.blockedContributors,
            savedLocations = account.savedLocations,
            pointsOfInterest = mapData.pointsOfInterest,
            restrictedZones = mapData.restrictedZones,
            activeScoutHeatZones = mapData.activeScoutHeatZones,
            selectedSpot = if (syncedMode == PaCheckAppMode.SCOUT) null else refreshedSelectedSpot,
            nearbyOpenRequests = if (syncedScoutOnDuty) it.nearbyOpenRequests else emptyList(),
            communityUpdates = communityData?.communityUpdates ?: it.communityUpdates,
            communityFeedDisclaimer = communityData?.feedDisclaimer ?: it.communityFeedDisclaimer,
            streetTrends = trendsData?.streetConditionTrends ?: it.streetTrends,
          )
        }
        if (!isModeSwitchInProgress) {
          if (serverScoutOnDuty && hasAnyLocationPermission() && foregroundRadarPollingJob == null) {
            startForegroundRadarPollingLoop()
          } else if (!serverScoutOnDuty && foregroundRadarPollingJob != null) {
            stopScoutDutyLoop()
          }
        }
        startForegroundLiveSyncLoop()
      } catch (error: Exception) {
        val isAuthRejected = error is BackendApiException && (error.httpStatusCode == 401 || error.httpStatusCode == 403)
        if (isAuthRejected) {
          apiClient.clearInMemoryTokens()
          sessionStorage.clearAuthTokens()
          clearLocalSessionStateAndFiles(errorMessage = error.message)
        } else if (!silentRefresh) {
          // Preserve signed-in state during transient offline/5xx startup failures so mobile users can retry.
          mutableUiState.update {
            it.copy(
              isBootstrapping = false,
              isAuthenticated = if (isInitialBootstrap) true else it.isAuthenticated,
              errorBannerMessage = error.message ?: "Offline or server unavailable. Tap refresh to retry.",
            )
          }
        }
      } finally {
        isWorkspaceRefreshing = false
      }
    }
  }

  fun selectApprovedSpot(spot: ApprovedPointOfInterest) {
    mutableUiState.update {
      it.copy(
        selectedSpot = SelectedSpotSummary(
          pointOfInterestId = spot.pointOfInterestId,
          locationName = spot.locationName,
          districtLabel = spot.districtLabel,
          exteriorVantageNote = spot.exteriorVantageNote,
          latitude = spot.latitude,
          longitude = spot.longitude,
          nearbyScoutCount = spot.nearbyScoutCount,
          openRequestCount = spot.openRequestCount,
          latestSighting = spot.latestSighting,
          isCustomPin = false,
        ),
        selectedSpotWeather = null,
        nearbyAlternativeSpots = emptyList(),
        lastRejectedPinForAppeal = null,
        cameraFlyToTarget = spot.latitude to spot.longitude,
        activeDirectionsRoute = null,
        errorBannerMessage = null,
      )
    }
    fetchWeatherForSpotCoordinates(spot.latitude, spot.longitude)
  }

  fun selectSavedLocation(saved: SavedUserLocation) {
    val matchedPoi = saved.pointOfInterestId?.let { id ->
      mutableUiState.value.pointsOfInterest.firstOrNull { it.pointOfInterestId == id }
    }
    if (matchedPoi != null) {
      selectApprovedSpot(matchedPoi)
    } else {
      mutableUiState.update { it.copy(cameraFlyToTarget = saved.latitude to saved.longitude) }
      validateMapTapPin(saved.latitude, saved.longitude)
    }
  }

  fun clearSelectedSpot() {
    mutableUiState.update {
      it.copy(
        selectedSpot = null,
        selectedSpotWeather = null,
        nearbyAlternativeSpots = emptyList(),
        activeDirectionsRoute = null,
      )
    }
  }

  private fun fetchWeatherForSpotCoordinates(latitude: Double, longitude: Double) {
    weatherFetchJob?.cancel()
    weatherFetchJob = viewModelScope.launch {
      val weather = runCatching { apiClient.fetchLocationWeatherContext(latitude, longitude) }.getOrNull()
      if (weather != null) {
        mutableUiState.update { current ->
          if (current.selectedSpot?.latitude == latitude && current.selectedSpot.longitude == longitude) {
            current.copy(selectedSpotWeather = weather)
          } else {
            current
          }
        }
      }
    }
  }

  fun validateMapTapPin(latitude: Double, longitude: Double) {
    viewModelScope.launch {
      mutableUiState.update {
        it.copy(
          isBusy = true,
          errorBannerMessage = null,
          statusBannerMessage = null,
          lastRejectedPinForAppeal = null,
        )
      }
      try {
        val validation = apiClient.validateCustomPinnedLocation(latitude, longitude)
        if (validation.allowed) {
          mutableUiState.update {
            it.copy(
              isBusy = false,
              selectedSpot = SelectedSpotSummary(
                pointOfInterestId = null,
                locationName = validation.locationName.ifBlank { "Public Street Spot" },
                districtLabel = validation.districtLabel.ifBlank { "Philippines" },
                exteriorVantageNote = validation.exteriorVantageNote,
                latitude = validation.latitude,
                longitude = validation.longitude,
                latestSighting = validation.freshSighting?.copy(isFreshClip = true),
                isCustomPin = true,
              ),
              selectedSpotWeather = null,
              nearbyAlternativeSpots = validation.nearbyAlternativeSpots,
              activeDirectionsRoute = null,
              statusBannerMessage = "Public spot ready: ${validation.locationName}",
            )
          }
          fetchWeatherForSpotCoordinates(validation.latitude, validation.longitude)
        } else {
          val refreshedZones = runCatching { apiClient.fetchPointsOfInterestAndZones().restrictedZones }.getOrNull()
          val rejectionMessage = validation.error ?: "That area cannot be pinned. Choose a public street instead."
          val appealContext = if (!validation.restrictedZoneKind.isNullOrBlank()) {
            RejectedPinAppealContext(
              latitude = latitude,
              longitude = longitude,
              locationLabel = validation.restrictedZoneLabel ?: "Tapped location",
              classificationKind = validation.restrictedZoneKind,
              reasonMessage = rejectionMessage,
            )
          } else {
            null
          }
          mutableUiState.update {
            it.copy(
              isBusy = false,
              selectedSpot = null,
              restrictedZones = refreshedZones ?: it.restrictedZones,
              lastRejectedPinForAppeal = appealContext,
              errorBannerMessage = rejectionMessage,
            )
          }
        }
      } catch (error: Exception) {
        mutableUiState.update { it.copy(isBusy = false, selectedSpot = null, errorBannerMessage = error.message) }
      }
    }
  }

  fun clearRejectedPinAppealContext() {
    mutableUiState.update { it.copy(lastRejectedPinForAppeal = null) }
  }

  fun submitRestrictedAreaAppeal(contextInfo: RejectedPinAppealContext, explanation: String) {
    viewModelScope.launch {
      mutableUiState.update { it.copy(isBusy = true, errorBannerMessage = null) }
      try {
        val response = apiClient.submitRestrictedAreaAppeal(
          latitude = contextInfo.latitude,
          longitude = contextInfo.longitude,
          locationLabel = contextInfo.locationLabel,
          currentClassification = contextInfo.classificationKind,
          explanation = explanation,
        )
        mutableUiState.update {
          it.copy(
            isBusy = false,
            lastRejectedPinForAppeal = null,
            statusBannerMessage = response.message ?: "Appeal submitted for human admin verification.",
          )
        }
      } catch (error: Exception) {
        mutableUiState.update { it.copy(isBusy = false, errorBannerMessage = error.message) }
      }
    }
  }

  fun saveSelectedSpotAsFavorite() {
    val spot = mutableUiState.value.selectedSpot ?: return
    viewModelScope.launch {
      mutableUiState.update { it.copy(isBusy = true, errorBannerMessage = null) }
      try {
        val result = apiClient.saveFavoriteLocation(
          label = spot.locationName,
          districtLabel = spot.districtLabel,
          latitude = spot.latitude,
          longitude = spot.longitude,
          pointOfInterestId = spot.pointOfInterestId,
        )
        mutableUiState.update {
          it.copy(
            isBusy = false,
            savedLocations = result.savedLocations,
            statusBannerMessage = result.message ?: "Location saved.",
          )
        }
      } catch (error: Exception) {
        mutableUiState.update { it.copy(isBusy = false, errorBannerMessage = error.message) }
      }
    }
  }

  fun deleteSavedLocation(savedLocationId: Int) {
    viewModelScope.launch {
      try {
        val result = apiClient.deleteFavoriteLocation(savedLocationId)
        mutableUiState.update {
          it.copy(savedLocations = result.savedLocations, statusBannerMessage = result.message ?: "Saved location removed.")
        }
      } catch (error: Exception) {
        mutableUiState.update { it.copy(errorBannerMessage = error.message) }
      }
    }
  }

  fun cancelOpenCheckRequest(reconRequestId: Int) {
    viewModelScope.launch {
      mutableUiState.update { it.copy(isBusy = true, errorBannerMessage = null) }
      try {
        val res = apiClient.cancelOpenReconRequest(reconRequestId)
        mutableUiState.update { it.copy(isBusy = false, statusBannerMessage = res.message ?: "Request cancelled and pass refunded.") }
        refreshWorkspaceData()
      } catch (error: Exception) {
        mutableUiState.update { it.copy(isBusy = false, errorBannerMessage = error.message) }
      }
    }
  }

  fun requestSecondViewingAngle(originalRequest: RequesterCheckRecord) {
    viewModelScope.launch {
      mutableUiState.update { it.copy(isBusy = true, errorBannerMessage = null) }
      try {
        apiClient.createLiveCheckRequest(
          pointOfInterestId = originalRequest.pointOfInterestId,
          customLatitude = null,
          customLongitude = null,
          reconTag = originalRequest.reconTag,
          requesterNote = "Second angle requested",
          parentRequestId = originalRequest.reconRequestId,
        )
        mutableUiState.update {
          it.copy(isBusy = false, statusBannerMessage = "Second viewing angle requested (requires an independent Scout).")
        }
        refreshWorkspaceData()
      } catch (error: Exception) {
        mutableUiState.update { it.copy(isBusy = false, errorBannerMessage = error.message) }
      }
    }
  }

  suspend fun createTemporaryClipShareUrl(reconRequestId: Int): String? {
    return try {
      val response = apiClient.createTemporaryClipShareLink(reconRequestId, expiresInMinutes = 60)
      mutableUiState.update {
        it.copy(statusBannerMessage = response.message ?: "Paid sighting link ready to share.")
      }
      response.shareUrl
    } catch (error: Exception) {
      mutableUiState.update { it.copy(errorBannerMessage = error.message) }
      null
    }
  }

  fun unlockFreshClipAndWatch(reconRequestId: Int) {
    if (reconRequestId <= 0) return
    viewModelScope.launch {
      mutableUiState.update { it.copy(isBusy = true, errorBannerMessage = null, statusBannerMessage = null) }
      try {
        val unlocked = apiClient.unlockFreshReconClip(reconRequestId)
        val playableRecord = RequesterCheckRecord(
          reconRequestId = unlocked.reconRequestId,
          pointOfInterestId = mutableUiState.value.selectedSpot?.pointOfInterestId ?: 0,
          locationName = unlocked.locationName.ifBlank {
            mutableUiState.value.selectedSpot?.locationName ?: "Public Street Spot"
          },
          districtLabel = unlocked.districtLabel,
          reconTag = unlocked.reconTag,
          scoutQuickVerdict = unlocked.scoutQuickVerdict,
          requestStatus = "approved",
          aiMatchSummary = unlocked.aiMatchSummary.ifBlank { null },
          submittedAt = unlocked.submittedAt.ifBlank { null },
          videoExpiresAt = unlocked.videoExpiresAt.ifBlank { null },
          hasPlayableVideo = 1,
        )
        val isUnlockedByViewer = unlocked.status != "already_accessible"
        mutableUiState.update { current ->
          val updatedSpot = current.selectedSpot?.let { spot ->
            if (spot.latestSighting?.reconRequestId == reconRequestId) {
              spot.copy(
                latestSighting = spot.latestSighting.copy(
                  scoutQuickVerdict = unlocked.scoutQuickVerdict,
                  isVerdictLocked = false,
                  canWatchVideo = true,
                  alreadyUnlocked = isUnlockedByViewer,
                  canUnlockForPass = false,
                ),
              )
            } else {
              spot
            }
          }
          current.copy(
            isBusy = false,
            currentUser = current.currentUser?.copy(checkPassBalance = unlocked.buyerCheckPassBalance),
            selectedSpot = updatedSpot,
            activeClipReviewRequest = playableRecord,
            activeClipReviewIsUnlockedByViewer = isUnlockedByViewer,
            statusBannerMessage = unlocked.message ?: "Clip unlocked for 1 Check Pass.",
          )
        }
        refreshWorkspaceData(silentRefresh = true)
      } catch (error: Exception) {
        mutableUiState.update { it.copy(isBusy = false, errorBannerMessage = error.message) }
      }
    }
  }

  fun openUnlockedClip(clip: UnlockedClipRecord) {
    val playableRecord = RequesterCheckRecord(
      reconRequestId = clip.reconRequestId,
      pointOfInterestId = clip.pointOfInterestId,
      claimedByScoutId = clip.claimedByScoutId,
      locationName = clip.locationName,
      districtLabel = clip.districtLabel,
      reconTag = clip.reconTag,
      scoutQuickVerdict = clip.scoutQuickVerdict,
      requestStatus = clip.requestStatus,
      aiMatchStatus = clip.aiMatchStatus,
      aiMatchSummary = clip.aiMatchSummary,
      submittedAt = clip.submittedAt,
      videoExpiresAt = clip.videoExpiresAt,
      hasPlayableVideo = clip.hasPlayableVideo,
    )
    mutableUiState.update {
      it.copy(
        activeClipReviewRequest = playableRecord,
        activeClipReviewIsUnlockedByViewer = true,
        errorBannerMessage = null,
      )
    }
  }

  fun openFreshSightingClip(spot: SelectedSpotSummary) {
    val sighting = spot.latestSighting ?: return
    val clipId = sighting.reconRequestId ?: return
    val ownRecord = mutableUiState.value.requesterRequests.firstOrNull { it.reconRequestId == clipId }
    if (ownRecord != null) {
      openClipReview(ownRecord)
      return
    }
    val unlockedRecord = mutableUiState.value.unlockedClips.firstOrNull { it.reconRequestId == clipId }
    if (unlockedRecord != null) {
      openUnlockedClip(unlockedRecord)
      return
    }
    val fallbackRecord = RequesterCheckRecord(
      reconRequestId = clipId,
      pointOfInterestId = spot.pointOfInterestId ?: 0,
      locationName = sighting.locationName?.ifBlank { spot.locationName } ?: spot.locationName,
      districtLabel = spot.districtLabel,
      reconTag = sighting.reconTag.ifBlank { "queue_length" },
      scoutQuickVerdict = sighting.scoutQuickVerdict,
      requestStatus = "approved",
      submittedAt = sighting.submittedAt,
      hasPlayableVideo = 1,
    )
    mutableUiState.update {
      it.copy(
        activeClipReviewRequest = fallbackRecord,
        activeClipReviewIsUnlockedByViewer = true,
        errorBannerMessage = null,
      )
    }
  }

  fun compareTwoSpots(firstPoiId: Int, secondPoiId: Int) {
    viewModelScope.launch {
      mutableUiState.update { it.copy(isBusy = true, errorBannerMessage = null) }
      try {
        val result = apiClient.fetchStreetCoverageAndTrends(firstPoiId to secondPoiId)
        mutableUiState.update {
          it.copy(
            isBusy = false,
            streetComparison = result.comparison,
            streetTrends = result.streetConditionTrends,
          )
        }
      } catch (error: Exception) {
        mutableUiState.update { it.copy(isBusy = false, errorBannerMessage = error.message) }
      }
    }
  }

  fun postCommunityStreetUpdate(category: String, summaryNote: String) {
    viewModelScope.launch {
      mutableUiState.update { it.copy(isBusy = true, errorBannerMessage = null) }
      val spot = mutableUiState.value.selectedSpot
      val fallbackGps = if (spot == null) {
        mutableUiState.value.latestGpsSnapshot ?: fetchSingleForegroundGpsFix()
      } else {
        null
      }
      val lat = spot?.latitude ?: fallbackGps?.latitude
      val lng = spot?.longitude ?: fallbackGps?.longitude
      val locationName = spot?.locationName ?: "Public Street Spot"
      val district = spot?.districtLabel ?: "Philippines"
      if (lat == null || lng == null) {
        mutableUiState.update {
          it.copy(
            isBusy = false,
            errorBannerMessage = "Tap a public spot on the map first before posting a street observation.",
          )
        }
        return@launch
      }
      try {
        val res = apiClient.postCommunityStreetUpdate(
          category = category,
          locationName = locationName,
          districtLabel = district,
          latitude = lat,
          longitude = lng,
          summaryNote = summaryNote,
          pointOfInterestId = spot?.pointOfInterestId,
        )
        val refreshed = runCatching { apiClient.fetchCommunityStreetUpdates() }.getOrNull()
        mutableUiState.update {
          it.copy(
            isBusy = false,
            communityUpdates = refreshed?.communityUpdates ?: it.communityUpdates,
            statusBannerMessage = res.message ?: "Community street observation posted.",
          )
        }
      } catch (error: Exception) {
        mutableUiState.update { it.copy(isBusy = false, errorBannerMessage = error.message) }
      }
    }
  }

  fun reportCommunityStreetUpdate(updateId: Int) {
    viewModelScope.launch {
      try {
        val res = apiClient.reportCommunityStreetUpdate(updateId)
        mutableUiState.update { it.copy(statusBannerMessage = res.message ?: "Observation reported for moderation.") }
      } catch (error: Exception) {
        mutableUiState.update { it.copy(errorBannerMessage = error.message) }
      }
    }
  }

  fun updateScoutRadarRadius(radiusMeters: Int) {
    viewModelScope.launch {
      mutableUiState.update { it.copy(isBusy = true, errorBannerMessage = null) }
      try {
        val res = apiClient.updatePreferredScoutRadius(radiusMeters)
        mutableUiState.update {
          it.copy(
            isBusy = false,
            currentUser = it.currentUser?.copy(preferredScoutRadiusMeters = radiusMeters),
            statusBannerMessage = res.message ?: "Radar radius set to ${radiusMeters}m.",
          )
        }
      } catch (error: Exception) {
        mutableUiState.update { it.copy(isBusy = false, errorBannerMessage = error.message) }
      }
    }
  }

  fun loadDirectionsToSelectedSpot(travelMode: String) {
    val selectedSpot = mutableUiState.value.selectedSpot ?: return
    viewModelScope.launch {
      mutableUiState.update { it.copy(isBusy = true, errorBannerMessage = null) }
      val originGps = mutableUiState.value.latestGpsSnapshot ?: fetchSingleForegroundGpsFix()
      if (originGps == null) {
        mutableUiState.update {
          it.copy(isBusy = false, errorBannerMessage = "Enable location permission to preview turn-by-turn routes.")
        }
        return@launch
      }
      try {
        val route = apiClient.requestCappedDirectionsRoute(
          originLat = originGps.latitude,
          originLng = originGps.longitude,
          destinationLat = selectedSpot.latitude,
          destinationLng = selectedSpot.longitude,
          travelMode = travelMode,
        )
        mutableUiState.update { it.copy(isBusy = false, activeDirectionsRoute = route, latestGpsSnapshot = originGps) }
      } catch (error: Exception) {
        mutableUiState.update { it.copy(isBusy = false, errorBannerMessage = error.message) }
      }
    }
  }

  fun submitLiveCheckRequest(reconTag: String, requesterNote: String) {
    if (mutableUiState.value.activeMode == PaCheckAppMode.SCOUT || mutableUiState.value.isScoutOnDuty) {
      mutableUiState.update {
        it.copy(errorBannerMessage = "You are currently in Scout Mode. Switch back to Requester Mode before sending a new street check.")
      }
      return
    }
    val noteError = PaCheckDomainHelpers.validatePublicCheckNote(requesterNote)
    if (noteError != null) {
      mutableUiState.update { it.copy(errorBannerMessage = noteError) }
      return
    }
    val selectedSpot = mutableUiState.value.selectedSpot
    if (selectedSpot == null) {
      mutableUiState.update { it.copy(errorBannerMessage = "Tap any public street or spot on the map first.") }
      return
    }

    viewModelScope.launch {
      mutableUiState.update { it.copy(isBusy = true, errorBannerMessage = null, statusBannerMessage = null) }
      try {
        apiClient.createLiveCheckRequest(
          pointOfInterestId = selectedSpot.pointOfInterestId,
          customLatitude = if (selectedSpot.isCustomPin) selectedSpot.latitude else null,
          customLongitude = if (selectedSpot.isCustomPin) selectedSpot.longitude else null,
          reconTag = reconTag,
          requesterNote = requesterNote,
        )
        mutableUiState.update {
          it.copy(
            isBusy = false,
            statusBannerMessage = "Live check sent! Nearby Scouts are being alerted.",
          )
        }
        refreshWorkspaceData()
      } catch (error: Exception) {
        mutableUiState.update { it.copy(isBusy = false, errorBannerMessage = error.message) }
        if (error is BackendApiException && error.httpStatusCode == 409) {
          refreshWorkspaceData(silentRefresh = true)
        }
      }
    }
  }

  fun switchToScoutMode() {
    if (!hasAnyLocationPermission()) {
      showLocationRequiredForScoutModeError()
      return
    }
    if (isModeSwitchInProgress) return
    val currentState = mutableUiState.value
    if (currentState.activeMode == PaCheckAppMode.SCOUT && currentState.isScoutOnDuty) {
      selectMainTab(MainNavTab.EARN)
      return
    }

    viewModelScope.launch {
      isModeSwitchInProgress = true
      mutableUiState.update { it.copy(isBusy = true, errorBannerMessage = null, statusBannerMessage = null) }
      try {
        val gpsFix = fetchSingleForegroundGpsFix() ?: mutableUiState.value.latestGpsSnapshot
        val isAdminAccount = mutableUiState.value.currentUser?.isAdmin == true
        if (gpsFix == null && !isAdminAccount) {
          mutableUiState.update {
            it.copy(
              isBusy = false,
              activeMode = PaCheckAppMode.REQUESTER,
              isScoutOnDuty = false,
              errorBannerMessage = "Waiting for a GPS fix before going On Duty as a Scout. Make sure device location is turned on.",
            )
          }
          return@launch
        }

        val pollResult = apiClient.pollNearbyOpenRequests(isScoutOnDuty = true, gpsFix = gpsFix)
        radarNotifier.resetAlertedRequests()
        radarNotifier.notifyNewNearbyChecks(pollResult.nearbyOpenRequests)
        val shouldOpenScoutModal = PaCheckModeSwitchRules.shouldShowModePopupModal(
          targetMode = PaCheckAppMode.SCOUT,
          hasSeenScoutModeModal = mutableUiState.value.hasSeenScoutModeModal,
          hasSeenRequesterModeModal = mutableUiState.value.hasSeenRequesterModeModal,
        )
        val transitionEvent = if (shouldOpenScoutModal) {
          ModeTransitionEvent(
            targetMode = PaCheckAppMode.SCOUT,
            eventId = System.nanoTime(),
          )
        } else {
          null
        }
        updateStateWithRebuiltNotifications { state ->
          state.copy(
            isBusy = false,
            activeMode = PaCheckAppMode.SCOUT,
            activeTab = MainNavTab.EARN,
            activeModeTransition = transitionEvent,
            hasSeenScoutModeModal = true,
            isScoutOnDuty = true,
            selectedSpot = null,
            currentUser = state.currentUser?.copy(isScoutOnDuty = true),
            latestGpsSnapshot = gpsFix ?: state.latestGpsSnapshot,
            nearbyOpenRequests = pollResult.nearbyOpenRequests,
            errorBannerMessage = null,
            statusBannerMessage = "Scout Mode active. Foreground radar is scanning nearby streets.",
          )
        }
        if (shouldOpenScoutModal) {
          persistPreferences()
        }
        startForegroundRadarPollingLoop()
      } catch (error: Exception) {
        mutableUiState.update {
          it.copy(
            isBusy = false,
            activeMode = PaCheckAppMode.REQUESTER,
            isScoutOnDuty = false,
            errorBannerMessage = error.message ?: "Could not switch to Scout Mode right now.",
          )
        }
      } finally {
        isModeSwitchInProgress = false
      }
    }
  }

  fun switchToRequesterMode() {
    val currentState = mutableUiState.value
    val blockReason = PaCheckModeSwitchRules.findSwitchToRequesterBlockReason(
      scoutAssignments = currentState.scoutAssignments,
      hasPendingRetryUpload = currentState.pendingRetryUpload != null,
    )
    if (blockReason != null) {
      mutableUiState.update { it.copy(errorBannerMessage = blockReason, statusBannerMessage = null) }
      return
    }
    if (isModeSwitchInProgress) return
    if (currentState.activeMode == PaCheckAppMode.REQUESTER && !currentState.isScoutOnDuty) {
      selectMainTab(MainNavTab.CHECK)
      return
    }

    viewModelScope.launch {
      isModeSwitchInProgress = true
      mutableUiState.update { it.copy(isBusy = true, errorBannerMessage = null, statusBannerMessage = null) }
      try {
        apiClient.pollNearbyOpenRequests(isScoutOnDuty = false, gpsFix = null)
        stopScoutDutyLoop()
        stopForegroundLiveLocationTracking()
        val shouldOpenRequesterModal = PaCheckModeSwitchRules.shouldShowModePopupModal(
          targetMode = PaCheckAppMode.REQUESTER,
          hasSeenScoutModeModal = mutableUiState.value.hasSeenScoutModeModal,
          hasSeenRequesterModeModal = mutableUiState.value.hasSeenRequesterModeModal,
        )
        val transitionEvent = if (shouldOpenRequesterModal) {
          ModeTransitionEvent(
            targetMode = PaCheckAppMode.REQUESTER,
            eventId = System.nanoTime(),
          )
        } else {
          null
        }
        updateStateWithRebuiltNotifications { state ->
          state.copy(
            isBusy = false,
            activeMode = PaCheckAppMode.REQUESTER,
            activeTab = MainNavTab.CHECK,
            activeModeTransition = transitionEvent,
            hasSeenRequesterModeModal = true,
            isScoutOnDuty = false,
            currentUser = state.currentUser?.copy(isScoutOnDuty = false),
            nearbyOpenRequests = emptyList(),
            errorBannerMessage = null,
            statusBannerMessage = "Requester Mode active. Tap any public street to check.",
          )
        }
        if (shouldOpenRequesterModal) {
          persistPreferences()
        }
      } catch (error: Exception) {
        mutableUiState.update {
          it.copy(
            isBusy = false,
            errorBannerMessage = error.message ?: "Finish uploading or safely withdraw your active claimed check before switching back to Requester Mode.",
          )
        }
        if (error is BackendApiException && error.httpStatusCode == 409) {
          refreshWorkspaceData(silentRefresh = true)
        }
      } finally {
        isModeSwitchInProgress = false
      }
    }
  }

  fun setScoutOnDuty(turnOn: Boolean) {
    if (turnOn) {
      switchToScoutMode()
    } else {
      switchToRequesterMode()
    }
  }

  private fun startForegroundRadarPollingLoop() {
    foregroundRadarPollingJob?.cancel()
    foregroundRadarPollingJob = viewModelScope.launch {
      while (isActive && mutableUiState.value.isScoutOnDuty) {
        val gpsFix = fetchSingleForegroundGpsFix()
        if (gpsFix != null) {
          mutableUiState.update { it.copy(latestGpsSnapshot = gpsFix) }
          try {
            val pollResult = apiClient.pollNearbyOpenRequests(isScoutOnDuty = true, gpsFix = gpsFix)
            radarNotifier.notifyNewNearbyChecks(pollResult.nearbyOpenRequests)
            updateStateWithRebuiltNotifications {
              it.copy(nearbyOpenRequests = pollResult.nearbyOpenRequests, errorBannerMessage = null)
            }
          } catch (error: Exception) {
            mutableUiState.update { it.copy(errorBannerMessage = error.message) }
          }
        } else {
          mutableUiState.update {
            it.copy(errorBannerMessage = "Waiting for GPS fix. Make sure location is turned on.")
          }
        }
        delay(10_000)
      }
    }
  }

  private fun hasAnyLocationPermission(): Boolean {
    val appContext = getApplication<Application>()
    val hasFine = ContextCompat.checkSelfPermission(appContext, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED
    val hasCoarse = ContextCompat.checkSelfPermission(appContext, Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED
    return hasFine || hasCoarse
  }

  private fun applyFreshLiveGpsFix(gpsFix: GpsLocationFix, allowAutoCenter: Boolean) {
    val isInPhilippines = LiveMobileNotificationFeedBuilder.isCoordinateInsidePhilippines(gpsFix.latitude, gpsFix.longitude)
    val shouldFlyCamera = allowAutoCenter && isInPhilippines && !hasAutoCenteredOnLiveGps
    if (shouldFlyCamera) {
      hasAutoCenteredOnLiveGps = true
    }
    updateStateWithRebuiltNotifications { current ->
      current.copy(
        latestGpsSnapshot = gpsFix,
        cameraFlyToTarget = if (shouldFlyCamera) gpsFix.latitude to gpsFix.longitude else current.cameraFlyToTarget,
      )
    }
  }

  @SuppressLint("MissingPermission")
  fun startForegroundLiveLocationTracking(autoCenterOnFirstFix: Boolean = true) {
    if (!mutableUiState.value.isAuthenticated || !hasAnyLocationPermission()) {
      return
    }
    if (activeLiveLocationCallback == null) {
      val locationRequest = LocationRequest.Builder(Priority.PRIORITY_HIGH_ACCURACY, 8_000L)
        .setMinUpdateIntervalMillis(4_000L)
        .setMinUpdateDistanceMeters(8f)
        .setWaitForAccurateLocation(false)
        .build()
      val callback = object : LocationCallback() {
        override fun onLocationResult(result: LocationResult) {
          val location = result.lastLocation ?: return
          val fix = GpsLocationFix(
            latitude = location.latitude,
            longitude = location.longitude,
            accuracyMeters = location.accuracy.toInt().coerceAtLeast(1),
          )
          applyFreshLiveGpsFix(fix, allowAutoCenter = autoCenterOnFirstFix)
        }
      }
      runCatching {
        fusedLocationClient.requestLocationUpdates(locationRequest, callback, Looper.getMainLooper())
        activeLiveLocationCallback = callback
        mutableUiState.update { it.copy(isLiveLocationTracking = true) }
      }
    }

    viewModelScope.launch {
      val initialFix = fetchSingleForegroundGpsFix()
      if (initialFix != null) {
        applyFreshLiveGpsFix(initialFix, allowAutoCenter = autoCenterOnFirstFix)
      }
    }
  }

  fun recenterOnLiveLocation() {
    if (!hasAnyLocationPermission()) return
    startForegroundLiveLocationTracking(autoCenterOnFirstFix = false)
    viewModelScope.launch {
      val fix = fetchSingleForegroundGpsFix() ?: mutableUiState.value.latestGpsSnapshot
      if (fix != null) {
        if (LiveMobileNotificationFeedBuilder.isCoordinateInsidePhilippines(fix.latitude, fix.longitude)) {
          hasAutoCenteredOnLiveGps = true
          updateStateWithRebuiltNotifications {
            it.copy(
              latestGpsSnapshot = fix,
              cameraFlyToTarget = fix.latitude to fix.longitude,
              statusBannerMessage = "Centered on your live location (~${fix.accuracyMeters}m)",
            )
          }
        } else {
          updateStateWithRebuiltNotifications {
            it.copy(
              latestGpsSnapshot = fix,
              statusBannerMessage = "Your GPS is outside the Philippines — staying on the Philippine map.",
            )
          }
        }
      } else {
        mutableUiState.update {
          it.copy(errorBannerMessage = "Waiting for GPS lock. Make sure device location is enabled.")
        }
      }
    }
  }

  fun stopForegroundLiveLocationTracking() {
    activeLiveLocationCallback?.let { callback ->
      runCatching { fusedLocationClient.removeLocationUpdates(callback) }
    }
    activeLiveLocationCallback = null
    mutableUiState.update { it.copy(isLiveLocationTracking = false) }
  }

  private fun startForegroundLiveSyncLoop() {
    if (!mutableUiState.value.isAuthenticated || foregroundLiveSyncJob != null) {
      return
    }
    foregroundLiveSyncJob = viewModelScope.launch {
      while (isActive && mutableUiState.value.isAuthenticated) {
        val hasWaitingCheck = mutableUiState.value.requesterRequests.any {
          it.requestStatus == "open" || it.requestStatus == "claimed"
        }
        delay(if (hasWaitingCheck) 8_000L else 15_000L)
        if (isActive && mutableUiState.value.isAuthenticated) {
          refreshWorkspaceData(silentRefresh = true)
        }
      }
    }
  }

  private fun stopForegroundLiveSyncLoop() {
    foregroundLiveSyncJob?.cancel()
    foregroundLiveSyncJob = null
  }

  fun pauseForegroundRadarForBackground() {
    // Strictly uphold foreground-only location disclosure: never poll GPS or server while app is backgrounded.
    stopScoutDutyLoop()
    stopForegroundLiveLocationTracking()
    stopForegroundLiveSyncLoop()
  }

  fun resumeForegroundRadarIfOnDuty() {
    if (!mutableUiState.value.isAuthenticated) return
    refreshWorkspaceData(silentRefresh = true)
    startForegroundLiveSyncLoop()
    if (hasAnyLocationPermission()) {
      startForegroundLiveLocationTracking(autoCenterOnFirstFix = !hasAutoCenteredOnLiveGps)
    }
    if (mutableUiState.value.isScoutOnDuty && foregroundRadarPollingJob == null) {
      startForegroundRadarPollingLoop()
    }
  }

  fun stopScoutDutyLoop() {
    foregroundRadarPollingJob?.cancel()
    foregroundRadarPollingJob = null
  }

  fun claimNearbyCheck(request: NearbyOpenReconRequest) {
    if (mutableUiState.value.activeMode != PaCheckAppMode.SCOUT || !mutableUiState.value.isScoutOnDuty) {
      mutableUiState.update {
        it.copy(errorBannerMessage = "Switch to Scout Mode (On Duty) before claiming a street check.")
      }
      return
    }
    viewModelScope.launch {
      mutableUiState.update { it.copy(isBusy = true, errorBannerMessage = null) }
      val gpsFix = fetchSingleForegroundGpsFix() ?: mutableUiState.value.latestGpsSnapshot
      if (gpsFix == null) {
        mutableUiState.update { it.copy(isBusy = false, errorBannerMessage = "Fresh GPS location is needed to claim a check.") }
        return@launch
      }
      try {
        apiClient.claimOpenReconRequest(request.reconRequestId, gpsFix)
        mutableUiState.update {
          it.copy(isBusy = false, statusBannerMessage = "Check claimed! You have 5 minutes to record a 3-second silent clip.")
        }
        refreshWorkspaceData()
      } catch (error: Exception) {
        mutableUiState.update { it.copy(isBusy = false, errorBannerMessage = error.message) }
        if (error is BackendApiException && error.httpStatusCode == 409) {
          refreshWorkspaceData(silentRefresh = true)
        }
      }
    }
  }

  fun openCameraStudioForAssignment(assignment: ScoutAssignmentRecord) {
    viewModelScope.launch {
      mutableUiState.update { it.copy(isBusy = true, errorBannerMessage = null) }
      try {
        val session = apiClient.startLiveRecordingSession(assignment.reconRequestId)
        mutableUiState.update {
          it.copy(
            isBusy = false,
            activeCameraTarget = CameraRecordingTarget(assignment, session.recordingSessionToken),
          )
        }
      } catch (error: Exception) {
        mutableUiState.update { it.copy(isBusy = false, errorBannerMessage = error.message) }
      }
    }
  }

  fun closeCameraStudio() {
    mutableUiState.update { it.copy(activeCameraTarget = null) }
  }

  fun uploadBakedBlurredClip(
    target: CameraRecordingTarget,
    orientationDeltaDegrees: Int,
    scoutQuickVerdict: String,
    blurredMp4File: File,
  ) {
    viewModelScope.launch {
      mutableUiState.update { it.copy(isBusy = true, errorBannerMessage = null) }
      val gpsFix = fetchSingleForegroundGpsFix() ?: mutableUiState.value.latestGpsSnapshot
      if (gpsFix == null) {
        mutableUiState.update {
          it.copy(
            isBusy = false,
            pendingRetryUpload = PendingRetryClipUpload(
              target = target,
              orientationDeltaDegrees = orientationDeltaDegrees,
              scoutQuickVerdict = scoutQuickVerdict,
              blurredMp4File = blurredMp4File,
              lastErrorMessage = "Waiting for GPS fix before retrying upload.",
            ),
            activeCameraTarget = null,
            errorBannerMessage = "Fresh GPS fix is required during upload. Clip saved locally for retry.",
          )
        }
        return@launch
      }
      var shouldKeepFileForRetry = false
      try {
        apiClient.uploadPreBlurredSilentVideo(
          reconRequestId = target.assignment.reconRequestId,
          recordingSessionToken = target.recordingSessionToken,
          gpsFix = gpsFix,
          orientationDeltaDegrees = orientationDeltaDegrees,
          scoutQuickVerdict = scoutQuickVerdict,
          blurredMp4File = blurredMp4File,
        )
        mutableUiState.update {
          it.copy(
            isBusy = false,
            activeCameraTarget = null,
            pendingRetryUpload = null,
            statusBannerMessage = "Clip uploaded! Points arrive once approved.",
          )
        }
        refreshWorkspaceData()
      } catch (error: Exception) {
        val isTransientNetworkError = error !is BackendApiException || error.httpStatusCode == 0 || error.httpStatusCode >= 500
        if (isTransientNetworkError && blurredMp4File.exists()) {
          shouldKeepFileForRetry = true
          mutableUiState.update {
            it.copy(
              isBusy = false,
              activeCameraTarget = null,
              pendingRetryUpload = PendingRetryClipUpload(
                target = target,
                orientationDeltaDegrees = orientationDeltaDegrees,
                scoutQuickVerdict = scoutQuickVerdict,
                blurredMp4File = blurredMp4File,
                lastErrorMessage = error.message ?: "Connection interrupted.",
              ),
              errorBannerMessage = "Connection interrupted. Your blurred clip is kept locally — tap Retry Upload when signal returns.",
            )
          }
        } else {
          mutableUiState.update {
            it.copy(
              isBusy = false,
              activeCameraTarget = null,
              pendingRetryUpload = null,
              errorBannerMessage = error.message,
            )
          }
        }
      } finally {
        if (!shouldKeepFileForRetry && blurredMp4File.exists()) {
          blurredMp4File.delete()
        }
      }
    }
  }

  fun retryPendingClipUpload() {
    val pending = mutableUiState.value.pendingRetryUpload ?: return
    if (!pending.blurredMp4File.exists()) {
      mutableUiState.update {
        it.copy(pendingRetryUpload = null, errorBannerMessage = "Saved clip file is no longer available. Please record again.")
      }
      return
    }
    viewModelScope.launch {
      mutableUiState.update { it.copy(isBusy = true, errorBannerMessage = null) }
      try {
        val refreshedSession = apiClient.startLiveRecordingSession(pending.target.assignment.reconRequestId)
        val refreshedTarget = pending.target.copy(recordingSessionToken = refreshedSession.recordingSessionToken)
        uploadBakedBlurredClip(
          target = refreshedTarget,
          orientationDeltaDegrees = pending.orientationDeltaDegrees,
          scoutQuickVerdict = pending.scoutQuickVerdict,
          blurredMp4File = pending.blurredMp4File,
        )
      } catch (error: Exception) {
        val isTransient = error !is BackendApiException || error.httpStatusCode == 0 || error.httpStatusCode >= 500
        if (isTransient) {
          mutableUiState.update {
            it.copy(
              isBusy = false,
              pendingRetryUpload = pending.copy(lastErrorMessage = error.message ?: "Connection interrupted."),
              errorBannerMessage = error.message ?: "Still offline. Tap Retry Upload once signal returns.",
            )
          }
        } else {
          if (pending.blurredMp4File.exists()) {
            runCatching { pending.blurredMp4File.delete() }
          }
          mutableUiState.update {
            it.copy(
              isBusy = false,
              pendingRetryUpload = null,
              errorBannerMessage = error.message ?: "This claim expired or can no longer accept uploads. Local clip cleared.",
            )
          }
          refreshWorkspaceData()
        }
      }
    }
  }

  fun discardPendingClipUpload() {
    val pending = mutableUiState.value.pendingRetryUpload
    if (pending != null && pending.blurredMp4File.exists()) {
      pending.blurredMp4File.delete()
    }
    mutableUiState.update {
      it.copy(pendingRetryUpload = null, statusBannerMessage = "Pending local clip discarded safely.")
    }
  }

  fun reportGuardAskedToStop(reconRequestId: Int, reason: String = "guard_asked_to_stop") {
    viewModelScope.launch {
      mutableUiState.update { it.copy(isBusy = true, errorBannerMessage = null) }
      try {
        apiClient.reportUnsafeOrGuardBlock(reconRequestId, reason)
        mutableUiState.update {
          it.copy(
            isBusy = false,
            activeCameraTarget = null,
            statusBannerMessage = "Check cancelled safely with zero penalty.",
          )
        }
        refreshWorkspaceData()
      } catch (error: Exception) {
        mutableUiState.update { it.copy(isBusy = false, errorBannerMessage = error.message) }
      }
    }
  }

  fun openClipReview(request: RequesterCheckRecord) {
    mutableUiState.update {
      it.copy(
        activeClipReviewRequest = request,
        activeClipReviewIsUnlockedByViewer = false,
        errorBannerMessage = null,
      )
    }
  }

  fun closeClipReview() {
    mutableUiState.update {
      it.copy(
        activeClipReviewRequest = null,
        activeClipReviewIsUnlockedByViewer = false,
      )
    }
  }

  fun approveReviewedClip(reconRequestId: Int) {
    viewModelScope.launch {
      mutableUiState.update { it.copy(isBusy = true, errorBannerMessage = null) }
      try {
        apiClient.approveOrDisputeClip(reconRequestId, "approve")
        mutableUiState.update {
          it.copy(isBusy = false, activeClipReviewRequest = null, statusBannerMessage = "Clip approved! Scout awarded +15 pts.")
        }
        refreshWorkspaceData()
      } catch (error: Exception) {
        mutableUiState.update { it.copy(isBusy = false, errorBannerMessage = error.message) }
      }
    }
  }

  fun disputeReviewedClip(reconRequestId: Int, disputeReason: String) {
    viewModelScope.launch {
      mutableUiState.update { it.copy(isBusy = true, errorBannerMessage = null) }
      try {
        apiClient.approveOrDisputeClip(reconRequestId, "dispute", disputeReason)
        mutableUiState.update {
          it.copy(isBusy = false, activeClipReviewRequest = null, statusBannerMessage = "Report submitted for review.")
        }
        refreshWorkspaceData()
      } catch (error: Exception) {
        mutableUiState.update { it.copy(isBusy = false, errorBannerMessage = error.message) }
      }
    }
  }

  fun blockContributor(targetUserId: Int, reasonNote: String = "Blocked from clip review") {
    viewModelScope.launch {
      mutableUiState.update { it.copy(isBusy = true, errorBannerMessage = null) }
      try {
        val response = apiClient.blockOrUnblockContributor("block", targetUserId, reasonNote)
        val remainingClips = mutableUiState.value.requesterRequests.filter { it.claimedByScoutId != targetUserId }
        mutableUiState.update {
          it.copy(
            isBusy = false,
            activeClipReviewRequest = null,
            blockedContributors = response.blockedContributors,
            requesterRequests = remainingClips,
            statusBannerMessage = "Contributor blocked. Their clips are hidden for you.",
          )
        }
        refreshWorkspaceData()
      } catch (error: Exception) {
        mutableUiState.update { it.copy(isBusy = false, errorBannerMessage = error.message) }
      }
    }
  }

  fun unblockContributor(targetUserId: Int) {
    viewModelScope.launch {
      mutableUiState.update { it.copy(isBusy = true, errorBannerMessage = null) }
      try {
        val response = apiClient.blockOrUnblockContributor("unblock", targetUserId)
        mutableUiState.update {
          it.copy(
            isBusy = false,
            blockedContributors = response.blockedContributors,
            statusBannerMessage = "Contributor unblocked.",
          )
        }
        refreshWorkspaceData()
      } catch (error: Exception) {
        mutableUiState.update { it.copy(isBusy = false, errorBannerMessage = error.message) }
      }
    }
  }

  fun convertPointsToCheckPasses(passCount: Int) {
    viewModelScope.launch {
      mutableUiState.update { it.copy(isBusy = true, errorBannerMessage = null) }
      try {
        val result = apiClient.convertScoutPointsToCheckPasses(passCount)
        mutableUiState.update {
          it.copy(
            isBusy = false,
            statusBannerMessage = result.message ?: "Converted Scout Points into Check Pass.",
          )
        }
        refreshWorkspaceData()
      } catch (error: Exception) {
        mutableUiState.update { it.copy(isBusy = false, errorBannerMessage = error.message) }
      }
    }
  }

  fun redeemScoutReward(redemptionType: String, rewardLabel: String, recipientMobile: String) {
    val cleanMobile = PaCheckDomainHelpers.normalizePhilippineMobileNumber(recipientMobile)
    if (!PaCheckDomainHelpers.isValidPhilippineMobileNumber(cleanMobile)) {
      mutableUiState.update { it.copy(errorBannerMessage = "Enter a valid 11-digit recipient mobile number (09XXXXXXXXX).") }
      return
    }
    viewModelScope.launch {
      mutableUiState.update { it.copy(isBusy = true, errorBannerMessage = null) }
      try {
        apiClient.redeemScoutPointsForReward(redemptionType, rewardLabel, cleanMobile)
        mutableUiState.update { it.copy(isBusy = false, statusBannerMessage = "Reward requested: $rewardLabel") }
        refreshWorkspaceData()
      } catch (error: Exception) {
        mutableUiState.update { it.copy(isBusy = false, errorBannerMessage = error.message) }
      }
    }
  }

  fun updateDisplayName(newName: String) {
    viewModelScope.launch {
      mutableUiState.update { it.copy(isBusy = true, errorBannerMessage = null) }
      try {
        apiClient.updateDisplayName(newName)
        mutableUiState.update { it.copy(isBusy = false, statusBannerMessage = "Display name updated.") }
        refreshWorkspaceData()
      } catch (error: Exception) {
        mutableUiState.update { it.copy(isBusy = false, errorBannerMessage = error.message) }
      }
    }
  }

  fun changePassword(currentPassword: String, newPassword: String) {
    viewModelScope.launch {
      mutableUiState.update { it.copy(isBusy = true, errorBannerMessage = null) }
      try {
        apiClient.changeAccountPassword(currentPassword, newPassword)
        mutableUiState.update { it.copy(isBusy = false, statusBannerMessage = "Password updated.") }
      } catch (error: Exception) {
        mutableUiState.update { it.copy(isBusy = false, errorBannerMessage = error.message) }
      }
    }
  }

  fun toggleCoarseHeatPresence(sharePresence: Boolean) {
    viewModelScope.launch {
      try {
        apiClient.updateHeatPresencePreference(sharePresence)
        mutableUiState.update {
          it.copy(
            currentUser = it.currentUser?.copy(shareCoarseHeatPresence = sharePresence),
            statusBannerMessage = if (sharePresence) "Area activity sharing enabled." else "Area activity sharing paused.",
          )
        }
      } catch (error: Exception) {
        mutableUiState.update { it.copy(errorBannerMessage = error.message) }
      }
    }
  }

  fun suggestPermanentOutdoorSpot(locationName: String, districtLabel: String, exteriorNote: String) {
    viewModelScope.launch {
      mutableUiState.update { it.copy(isBusy = true, errorBannerMessage = null) }
      val gps = mutableUiState.value.selectedSpot?.let { GpsLocationFix(it.latitude, it.longitude, 25) }
        ?: mutableUiState.value.latestGpsSnapshot
        ?: fetchSingleForegroundGpsFix()
      if (gps == null) {
        mutableUiState.update {
          it.copy(
            isBusy = false,
            errorBannerMessage = "Tap a public spot on the map or allow foreground location first so your suggestion has real coordinates.",
          )
        }
        return@launch
      }
      try {
        apiClient.suggestPublicOutdoorSpot(locationName, districtLabel, exteriorNote, gps.latitude, gps.longitude)
        mutableUiState.update { it.copy(isBusy = false, statusBannerMessage = "Spot suggestion submitted for review.") }
      } catch (error: Exception) {
        mutableUiState.update { it.copy(isBusy = false, errorBannerMessage = error.message) }
      }
    }
  }

  private fun syncFirebasePushTokenIfAvailable() {
    val app = getApplication<Application>()
    val hasFirebaseApp = runCatching { FirebaseApp.getApps(app).isNotEmpty() }.getOrDefault(false)
    if (!hasFirebaseApp) return
    runCatching {
      FirebaseMessaging.getInstance().token.addOnSuccessListener { fcmToken ->
        if (!isValidFcmRegistrationToken(fcmToken)) return@addOnSuccessListener
        viewModelScope.launch {
          sessionStorage.saveFcmRegistrationToken(fcmToken)
          runCatching { apiClient.registerMobilePushToken(fcmToken) }
        }
      }
    }
  }

  fun deleteAccount(confirmationText: String, currentPassword: String) {
    viewModelScope.launch {
      mutableUiState.update { it.copy(isBusy = true, errorBannerMessage = null, statusBannerMessage = null) }
      try {
        val storedFcmToken = sessionStorage.loadFcmRegistrationToken()
        if (storedFcmToken.isNotEmpty()) {
          apiClient.clearMobilePushToken(storedFcmToken)
        }
        apiClient.deleteUserAccount(confirmationText, currentPassword)
        sessionStorage.saveFcmRegistrationToken("")
        clearLocalSessionStateAndFiles(
          statusMessage = "Your account and personal data have been permanently deleted.",
        )
      } catch (error: Exception) {
        mutableUiState.update { it.copy(isBusy = false, errorBannerMessage = error.message) }
      }
    }
  }

  fun signOut() {
    stopScoutDutyLoop()
    viewModelScope.launch {
      val storedFcmToken = sessionStorage.loadFcmRegistrationToken()
      if (storedFcmToken.isNotEmpty()) {
        apiClient.clearMobilePushToken(storedFcmToken)
      }
      apiClient.signOutMobileSession()
      sessionStorage.saveFcmRegistrationToken("")
      clearLocalSessionStateAndFiles(statusMessage = "Signed out.")
    }
  }

  @SuppressLint("MissingPermission")
  private suspend fun fetchSingleForegroundGpsFix(): GpsLocationFix? {
    if (!hasAnyLocationPermission()) {
      return null
    }
    val currentFix = withTimeoutOrNull(6_000L) {
      suspendCancellableCoroutine<GpsLocationFix?> { continuation ->
        try {
          val cancellationToken = CancellationTokenSource()
          continuation.invokeOnCancellation { cancellationToken.cancel() }
          fusedLocationClient.getCurrentLocation(Priority.PRIORITY_HIGH_ACCURACY, cancellationToken.token)
            .addOnSuccessListener { location: Location? ->
              if (continuation.isActive) {
                continuation.resume(
                  location?.let {
                    GpsLocationFix(
                      latitude = it.latitude,
                      longitude = it.longitude,
                      accuracyMeters = it.accuracy.toInt().coerceAtLeast(1),
                    )
                  },
                )
              }
            }
            .addOnFailureListener {
              if (continuation.isActive) continuation.resume(null)
            }
        } catch (_: SecurityException) {
          if (continuation.isActive) continuation.resume(null)
        }
      }
    }
    if (currentFix != null) {
      return currentFix
    }

    // Fallback for cold-start GPS chips or indoors where getCurrentLocation returns null.
    val singleUpdateFix = withTimeoutOrNull(6_000L) {
      suspendCancellableCoroutine<GpsLocationFix?> { continuation ->
        try {
          val singleRequest = LocationRequest.Builder(Priority.PRIORITY_BALANCED_POWER_ACCURACY, 1_500L)
            .setMaxUpdates(1)
            .setWaitForAccurateLocation(false)
            .build()
          val singleCallback = object : LocationCallback() {
            override fun onLocationResult(result: LocationResult) {
              fusedLocationClient.removeLocationUpdates(this)
              val loc = result.lastLocation
              if (continuation.isActive) {
                continuation.resume(
                  loc?.let { GpsLocationFix(it.latitude, it.longitude, it.accuracy.toInt().coerceAtLeast(5)) },
                )
              }
            }
          }
          continuation.invokeOnCancellation {
            runCatching { fusedLocationClient.removeLocationUpdates(singleCallback) }
          }
          fusedLocationClient.requestLocationUpdates(singleRequest, singleCallback, Looper.getMainLooper())
            .addOnFailureListener {
              runCatching { fusedLocationClient.removeLocationUpdates(singleCallback) }
              if (continuation.isActive) continuation.resume(null)
            }
        } catch (_: SecurityException) {
          if (continuation.isActive) continuation.resume(null)
        }
      }
    }
    if (singleUpdateFix != null) {
      return singleUpdateFix
    }

    return suspendCancellableCoroutine { continuation ->
      try {
        fusedLocationClient.lastLocation
          .addOnSuccessListener { lastKnown ->
            if (continuation.isActive) {
              continuation.resume(
                lastKnown?.let {
                  GpsLocationFix(it.latitude, it.longitude, it.accuracy.toInt().coerceAtLeast(5))
                },
              )
            }
          }
          .addOnFailureListener { if (continuation.isActive) continuation.resume(null) }
      } catch (_: SecurityException) {
        if (continuation.isActive) continuation.resume(null)
      }
    }
  }

  override fun onCleared() {
    stopScoutDutyLoop()
    stopForegroundLiveLocationTracking()
    stopForegroundLiveSyncLoop()
    weatherFetchJob?.cancel()
    otpCooldownTimerJob?.cancel()
    deleteCachedRecordingFiles()
    super.onCleared()
  }
}
