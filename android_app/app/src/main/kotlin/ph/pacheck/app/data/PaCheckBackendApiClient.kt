package ph.pacheck.app.data

import android.os.Build
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import okhttp3.Authenticator
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.MultipartBody
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.asRequestBody
import okhttp3.RequestBody.Companion.toRequestBody
import ph.pacheck.app.BuildConfig
import java.io.File
import java.io.IOException
import java.util.concurrent.TimeUnit

class BackendApiException(
  val httpStatusCode: Int,
  override val message: String,
) : IOException(message)

class PaCheckBackendApiClient(
  private val sessionStorage: EncryptedMobileSessionStorage,
  private val baseUrl: String = BuildConfig.API_BASE_URL.trimEnd('/'),
) {
  private val jsonParser = Json {
    ignoreUnknownKeys = true
    isLenient = true
    coerceInputValues = true
  }

  private val jsonMediaType = "application/json; charset=utf-8".toMediaType()
  private val mp4MediaType = "video/mp4".toMediaType()
  private val tokenRefreshMutex = Mutex()

  @Volatile
  private var cachedAccessToken: String = ""

  @Volatile
  private var cachedRefreshToken: String = ""

  @Volatile
  var onSessionExpired: (() -> Unit)? = null

  private val baseHttpClient: OkHttpClient = OkHttpClient.Builder()
    .connectTimeout(12, TimeUnit.SECONDS)
    .readTimeout(45, TimeUnit.SECONDS)
    .writeTimeout(45, TimeUnit.SECONDS)
    .build()

  fun setInMemoryTokens(tokens: MobileAuthTokenPair) {
    cachedAccessToken = tokens.accessToken
    cachedRefreshToken = tokens.refreshToken
  }

  fun clearInMemoryTokens() {
    cachedAccessToken = ""
    cachedRefreshToken = ""
  }

  fun currentDeviceLabel(): String = "${Build.MANUFACTURER} ${Build.MODEL}".trim().take(70)

  fun buildClipStreamUrl(reconRequestId: Int): String =
    "$baseUrl/api/stream_blurred_recon_video.php?recon_request_id=$reconRequestId"

  fun createAuthenticatedPlaybackHttpClient(): OkHttpClient {
    return baseHttpClient.newBuilder()
      .addInterceptor { chain ->
        val token = cachedAccessToken
        val requestBuilder = chain.request().newBuilder()
        if (token.isNotEmpty()) {
          requestBuilder.header("Authorization", "Bearer $token")
        }
        chain.proceed(requestBuilder.build())
      }
      .authenticator(
        Authenticator { _, response ->
          if (response.request.header("X-PCPH-Auth-Retried") == "1") {
            return@Authenticator null
          }
          val failedToken = response.request.header("Authorization")?.removePrefix("Bearer ")?.trim().orEmpty()
          val refreshed = runBlocking { tryRotateRefreshToken(failedAccessToken = failedToken) }
          if (!refreshed || cachedAccessToken.isEmpty()) {
            return@Authenticator null
          }
          response.request.newBuilder()
            .header("Authorization", "Bearer $cachedAccessToken")
            .header("X-PCPH-Auth-Retried", "1")
            .build()
        },
      )
      .build()
  }

  suspend fun requestSmsOtp(
    mobileNumber: String,
    playIntegrityToken: String,
  ): SmsOtpRequestResponse {
    val body = buildJsonObject {
      put("mobile_number", mobileNumber)
      if (playIntegrityToken.isNotEmpty()) put("play_integrity_token", playIntegrityToken)
    }
    return executeJsonPost("/api/request_sms_otp.php", body, requireAuth = false)
  }

  suspend fun verifySmsOtp(
    challengeId: Int,
    mobileNumber: String,
    otpCode: String,
    displayName: String,
    termsAccepted: Boolean = false,
    privacyAcknowledged: Boolean = false,
    optionalCoarseHeatConsent: Boolean = false,
  ): MobileAuthResponse {
    val body = buildJsonObject {
      put("challenge_id", challengeId)
      put("mobile_number", mobileNumber)
      put("otp_code", otpCode)
      if (displayName.isNotBlank()) put("display_name", displayName.trim())
      if (termsAccepted) put("terms_accepted", true)
      if (privacyAcknowledged) put("privacy_acknowledged", true)
      put(
        "optional_consents",
        buildJsonObject {
          put("coarse_heat_presence", optionalCoarseHeatConsent)
        },
      )
      put("device_label", currentDeviceLabel())
    }
    val response: MobileAuthResponse = executeJsonPost("/api/verify_sms_otp.php", body, requireAuth = false)
    persistRequiredTokenPair(response.mobileTokens)
    return response
  }

  suspend fun signInOrRegisterWithPassword(
    isRegister: Boolean,
    mobileNumber: String,
    password: String,
    displayName: String = "",
    termsAccepted: Boolean = false,
    privacyAcknowledged: Boolean = false,
    optionalCoarseHeatConsent: Boolean = false,
  ): MobileAuthResponse {
    val body = buildJsonObject {
      put("action", if (isRegister) "register" else "login")
      put("mobile_number", mobileNumber)
      put("password", password)
      if (isRegister && displayName.isNotBlank()) put("display_name", displayName.trim())
      if (isRegister) {
        put("terms_accepted", termsAccepted)
        put("privacy_acknowledged", privacyAcknowledged)
        put(
          "optional_consents",
          buildJsonObject {
            put("coarse_heat_presence", optionalCoarseHeatConsent)
          },
        )
      }
      put("client_type", "android_mobile")
      put("device_label", currentDeviceLabel())
    }
    val response: MobileAuthResponse = executeJsonPost("/api/register_or_login_user_account.php", body, requireAuth = false)
    persistRequiredTokenPair(response.mobileTokens)
    return response
  }

  suspend fun acceptUpdatedLegalDocuments(
    termsVersionId: Int?,
    privacyVersionId: Int?,
  ): GenericActionMessageResponse {
    val body = buildJsonObject {
      put("action", "accept_updated_legal")
      put("terms_accepted", true)
      put("privacy_acknowledged", true)
      if (termsVersionId != null && termsVersionId > 0) put("terms_version_id", termsVersionId)
      if (privacyVersionId != null && privacyVersionId > 0) put("privacy_version_id", privacyVersionId)
    }
    return executeJsonPost("/api/legal_documents_and_consent.php", body, requireAuth = true)
  }

  suspend fun deleteUserAccount(
    confirmationText: String,
    currentPassword: String,
  ): GenericActionMessageResponse {
    val body = buildJsonObject {
      put("confirmation_text", confirmationText.trim())
      if (currentPassword.isNotEmpty()) {
        put("current_password", currentPassword)
      }
    }
    val response: GenericActionMessageResponse = executeJsonPost("/api/delete_user_account.php", body, requireAuth = true)
    clearInMemoryTokens()
    sessionStorage.clearAuthTokens()
    return response
  }

  suspend fun signOutMobileSession() {
    try {
      val body = buildJsonObject { put("action", "logout") }
      executeJsonPost<GenericActionMessageResponse>("/api/register_or_login_user_account.php", body, requireAuth = true)
    } catch (_: Exception) {
      // Always finish clearing local encrypted session even if offline.
    } finally {
      clearInMemoryTokens()
      sessionStorage.clearAuthTokens()
    }
  }

  suspend fun fetchAccountAndActivity(): AccountActivityResponse {
    return executeJsonGet("/api/get_current_user_account_and_activity.php", requireAuth = true)
  }

  suspend fun fetchPointsOfInterestAndZones(): PointsOfInterestResponse {
    return executeJsonGet("/api/list_active_points_of_interest.php", requireAuth = true)
  }

  suspend fun validateCustomPinnedLocation(latitude: Double, longitude: Double): CustomPinValidationResponse {
    val body = buildJsonObject {
      put("latitude", latitude)
      put("longitude", longitude)
    }
    // Backend returns HTTP 403 with restricted_zone_bounds JSON when a tapped pin falls inside a restricted/private zone.
    val rawJson = executeWithSingleRefreshRetry(
      requireAuth = true,
      acceptedNon2xxStatuses = setOf(403),
    ) { activeToken ->
      val builder = Request.Builder()
        .url("$baseUrl/api/resolve_and_validate_custom_pin.php")
        .header("Accept", "application/json")
        .post(body.toString().toRequestBody(jsonMediaType))
      if (activeToken.isNotEmpty()) {
        builder.header("Authorization", "Bearer $activeToken")
      }
      builder.build()
    }
    return decodeJsonOrThrow(rawJson)
  }

  suspend fun requestCappedDirectionsRoute(
    originLat: Double,
    originLng: Double,
    destinationLat: Double,
    destinationLng: Double,
    travelMode: String,
  ): DirectionsRouteResponse {
    val body = buildJsonObject {
      put("origin_latitude", originLat)
      put("origin_longitude", originLng)
      put("destination_latitude", destinationLat)
      put("destination_longitude", destinationLng)
      put("travel_mode", travelMode)
    }
    return executeJsonPost("/api/get_capped_directions_route.php", body, requireAuth = true)
  }

  suspend fun createLiveCheckRequest(
    pointOfInterestId: Int?,
    customLatitude: Double?,
    customLongitude: Double?,
    reconTag: String,
    requesterNote: String,
    parentRequestId: Int? = null,
  ): CreateCheckResponse {
    val body = buildJsonObject {
      if (parentRequestId != null && parentRequestId > 0) {
        put("parent_request_id", parentRequestId)
      }
      if (pointOfInterestId != null && pointOfInterestId > 0) {
        put("point_of_interest_id", pointOfInterestId)
      } else if (customLatitude != null && customLongitude != null) {
        put("custom_latitude", customLatitude)
        put("custom_longitude", customLongitude)
      }
      put("recon_tag", reconTag)
      put("requester_note", requesterNote.trim())
    }
    return executeJsonPost("/api/create_recon_request.php", body, requireAuth = true)
  }

  suspend fun cancelOpenReconRequest(reconRequestId: Int): GenericActionMessageResponse {
    val body = buildJsonObject {
      put("recon_request_id", reconRequestId)
    }
    return executeJsonPost("/api/cancel_open_recon_request.php", body, requireAuth = true)
  }

  suspend fun updatePreferredScoutRadius(radiusMeters: Int): GenericActionMessageResponse {
    val body = buildJsonObject {
      put("action", "update_scout_radius")
      put("preferred_scout_radius_meters", radiusMeters)
    }
    return executeJsonPost("/api/update_user_profile_and_password.php", body, requireAuth = true)
  }

  suspend fun saveFavoriteLocation(
    label: String,
    districtLabel: String,
    latitude: Double,
    longitude: Double,
    pointOfInterestId: Int?,
  ): SavedLocationsResponse {
    val body = buildJsonObject {
      put("action", "save")
      put("label", label.trim())
      put("district_label", districtLabel.trim())
      put("latitude", latitude)
      put("longitude", longitude)
      if (pointOfInterestId != null && pointOfInterestId > 0) {
        put("point_of_interest_id", pointOfInterestId)
      }
    }
    return executeJsonPost("/api/manage_saved_locations.php", body, requireAuth = true)
  }

  suspend fun deleteFavoriteLocation(savedLocationId: Int): SavedLocationsResponse {
    val body = buildJsonObject {
      put("action", "delete")
      put("saved_location_id", savedLocationId)
    }
    return executeJsonPost("/api/manage_saved_locations.php", body, requireAuth = true)
  }

  suspend fun createTemporaryClipShareLink(
    reconRequestId: Int,
    expiresInMinutes: Int = 60,
  ): TemporaryShareLinkResponse {
    val body = buildJsonObject {
      put("action", "create")
      put("recon_request_id", reconRequestId)
      put("expires_in_minutes", expiresInMinutes)
    }
    return executeJsonPost("/api/create_temporary_clip_share_link.php", body, requireAuth = true)
  }

  suspend fun unlockFreshReconClip(reconRequestId: Int): UnlockFreshClipResponse {
    val body = buildJsonObject {
      put("recon_request_id", reconRequestId)
    }
    return executeJsonPost("/api/unlock_fresh_recon_clip.php", body, requireAuth = true)
  }

  suspend fun submitRestrictedAreaAppeal(
    latitude: Double,
    longitude: Double,
    locationLabel: String,
    currentClassification: String,
    explanation: String,
  ): GenericActionMessageResponse {
    val body = buildJsonObject {
      put("latitude", latitude)
      put("longitude", longitude)
      put("location_label", locationLabel.trim())
      put("current_classification", currentClassification)
      put("requester_explanation", explanation.trim())
    }
    return executeJsonPost("/api/restricted_area_appeals.php", body, requireAuth = true)
  }

  suspend fun fetchLocationWeatherContext(latitude: Double, longitude: Double): WeatherContextResponse {
    return executeJsonGet("/api/location_weather_context.php?latitude=$latitude&longitude=$longitude", requireAuth = true)
  }

  suspend fun fetchStreetCoverageAndTrends(comparePoiIds: Pair<Int, Int>? = null): StreetCoverageAndTrendsResponse {
    val query = if (comparePoiIds != null) {
      "?compare_poi_ids=${comparePoiIds.first},${comparePoiIds.second}"
    } else {
      ""
    }
    return executeJsonGet("/api/street_coverage_and_trends.php$query", requireAuth = true)
  }

  suspend fun fetchCommunityStreetUpdates(): CommunityStreetUpdatesResponse {
    return executeJsonGet("/api/community_street_updates.php", requireAuth = true)
  }

  suspend fun postCommunityStreetUpdate(
    category: String,
    locationName: String,
    districtLabel: String,
    latitude: Double,
    longitude: Double,
    summaryNote: String,
    pointOfInterestId: Int?,
  ): GenericActionMessageResponse {
    val body = buildJsonObject {
      put("action", "create")
      put("update_category", category)
      put("location_name", locationName.trim())
      put("district_label", districtLabel.trim())
      put("latitude", latitude)
      put("longitude", longitude)
      put("summary_note", summaryNote.trim())
      if (pointOfInterestId != null && pointOfInterestId > 0) {
        put("point_of_interest_id", pointOfInterestId)
      }
    }
    return executeJsonPost("/api/community_street_updates.php", body, requireAuth = true)
  }

  suspend fun reportCommunityStreetUpdate(updateId: Int): GenericActionMessageResponse {
    val body = buildJsonObject {
      put("action", "report")
      put("update_id", updateId)
    }
    return executeJsonPost("/api/community_street_updates.php", body, requireAuth = true)
  }

  suspend fun pollNearbyOpenRequests(
    isScoutOnDuty: Boolean,
    gpsFix: GpsLocationFix?,
  ): NearbyRadarPollResponse {
    val body = buildJsonObject {
      put("is_scout_on_duty", isScoutOnDuty)
      if (gpsFix != null) {
        put("scout_latitude", gpsFix.latitude)
        put("scout_longitude", gpsFix.longitude)
      }
    }
    return executeJsonPost("/api/poll_nearby_open_recon_requests.php", body, requireAuth = true)
  }

  suspend fun claimOpenReconRequest(
    reconRequestId: Int,
    gpsFix: GpsLocationFix,
  ): GenericActionMessageResponse {
    val body = buildJsonObject {
      put("recon_request_id", reconRequestId)
      put("scout_latitude", gpsFix.latitude)
      put("scout_longitude", gpsFix.longitude)
      put("gps_accuracy_meters", gpsFix.accuracyMeters)
    }
    return executeJsonPost("/api/claim_open_recon_request.php", body, requireAuth = true)
  }

  suspend fun startLiveRecordingSession(reconRequestId: Int): RecordingSessionResponse {
    val body = buildJsonObject {
      put("recon_request_id", reconRequestId)
    }
    return executeJsonPost("/api/start_live_recording_session.php", body, requireAuth = true)
  }

  suspend fun uploadPreBlurredSilentVideo(
    reconRequestId: Int,
    recordingSessionToken: String,
    gpsFix: GpsLocationFix,
    orientationDeltaDegrees: Int,
    scoutQuickVerdict: String,
    blurredMp4File: File,
  ): UploadVideoResponse = withContext(Dispatchers.IO) {
    val multipartBody = MultipartBody.Builder()
      .setType(MultipartBody.FORM)
      .addFormDataPart("recon_request_id", reconRequestId.toString())
      .addFormDataPart("recording_session_token", recordingSessionToken)
      .addFormDataPart("scout_latitude", gpsFix.latitude.toString())
      .addFormDataPart("scout_longitude", gpsFix.longitude.toString())
      .addFormDataPart("gps_accuracy_meters", gpsFix.accuracyMeters.toString())
      .addFormDataPart("device_orientation_delta_degrees", orientationDeltaDegrees.toString())
      .addFormDataPart("scout_quick_verdict", scoutQuickVerdict)
      .addFormDataPart(
        "live_video",
        "silent_check_${reconRequestId}.mp4",
        blurredMp4File.asRequestBody(mp4MediaType),
      )
      .build()

    val rawJson = executeWithSingleRefreshRetry(requireAuth = true) { activeToken ->
      val requestBuilder = Request.Builder()
        .url("$baseUrl/api/upload_and_blur_recon_video.php")
        .header("Accept", "application/json")
        .post(multipartBody)
      if (activeToken.isNotEmpty()) {
        requestBuilder.header("Authorization", "Bearer $activeToken")
      }
      requestBuilder.build()
    }
    decodeJsonOrThrow(rawJson)
  }

  suspend fun reportUnsafeOrGuardBlock(reconRequestId: Int, reason: String): GenericActionMessageResponse {
    val body = buildJsonObject {
      put("recon_request_id", reconRequestId)
      put("reason", reason)
    }
    return executeJsonPost("/api/report_unsafe_or_guard_block.php", body, requireAuth = true)
  }

  suspend fun approveOrDisputeClip(
    reconRequestId: Int,
    decision: String,
    disputeReason: String? = null,
  ): GenericActionMessageResponse {
    val body = buildJsonObject {
      put("recon_request_id", reconRequestId)
      put("decision", decision)
      if (!disputeReason.isNullOrBlank()) put("dispute_reason", disputeReason)
    }
    return executeJsonPost("/api/approve_or_dispute_recon_video.php", body, requireAuth = true)
  }

  suspend fun blockOrUnblockContributor(
    action: String,
    targetUserId: Int,
    reasonNote: String = "",
  ): BlockContributorResponse {
    val body = buildJsonObject {
      put("action", action)
      put("target_user_id", targetUserId)
      if (reasonNote.isNotBlank()) put("reason_note", reasonNote)
    }
    return executeJsonPost("/api/block_or_unblock_contributor.php", body, requireAuth = true)
  }

  suspend fun convertScoutPointsToCheckPasses(passCount: Int): GenericActionMessageResponse {
    val body = buildJsonObject { put("pass_count", passCount) }
    return executeJsonPost("/api/convert_scout_points_to_check_passes.php", body, requireAuth = true)
  }

  suspend fun redeemScoutPointsForReward(
    redemptionType: String,
    rewardLabel: String,
    recipientMobileNumber: String,
  ): GenericActionMessageResponse {
    val body = buildJsonObject {
      put("redemption_type", redemptionType)
      put("reward_label", rewardLabel)
      put("recipient_mobile_number", recipientMobileNumber)
    }
    return executeJsonPost("/api/redeem_scout_points_for_voucher.php", body, requireAuth = true)
  }

  suspend fun updateDisplayName(newDisplayName: String): GenericActionMessageResponse {
    val body = buildJsonObject {
      put("action", "update_display_name")
      put("display_name", newDisplayName.trim())
    }
    return executeJsonPost("/api/update_user_profile_and_password.php", body, requireAuth = true)
  }

  suspend fun changeAccountPassword(currentPassword: String, newPassword: String): GenericActionMessageResponse {
    val body = buildJsonObject {
      put("action", "change_password")
      put("current_password", currentPassword)
      put("new_password", newPassword)
    }
    return executeJsonPost("/api/update_user_profile_and_password.php", body, requireAuth = true)
  }

  suspend fun updateHeatPresencePreference(shareCoarseHeatPresence: Boolean): GenericActionMessageResponse {
    val body = buildJsonObject {
      put("action", "update_heat_presence_preference")
      put("share_coarse_heat_presence", shareCoarseHeatPresence)
    }
    return executeJsonPost("/api/update_user_profile_and_password.php", body, requireAuth = true)
  }

  suspend fun suggestPublicOutdoorSpot(
    locationName: String,
    districtLabel: String,
    exteriorVantageNote: String,
    latitude: Double,
    longitude: Double,
  ): GenericActionMessageResponse {
    val body = buildJsonObject {
      put("location_name", locationName.trim())
      put("district_label", districtLabel.trim())
      put("exterior_vantage_note", exteriorVantageNote.trim())
      put("latitude", latitude)
      put("longitude", longitude)
    }
    return executeJsonPost("/api/submit_community_outdoor_spot_suggestion.php", body, requireAuth = true)
  }

  private suspend fun persistTokenPair(tokens: MobileAuthTokenPair?) {
    if (tokens != null && tokens.accessToken.isNotEmpty() && tokens.refreshToken.isNotEmpty()) {
      setInMemoryTokens(tokens)
      sessionStorage.saveAuthTokens(tokens)
    }
  }

  private suspend fun persistRequiredTokenPair(tokens: MobileAuthTokenPair?) {
    if (tokens == null || tokens.accessToken.isEmpty() || tokens.refreshToken.isEmpty()) {
      throw BackendApiException(500, "Sign-in response did not include mobile session tokens. Please try again.")
    }
    persistTokenPair(tokens)
  }

  private inline fun <reified T> decodeJsonOrThrow(rawJson: String): T {
    return try {
      jsonParser.decodeFromString(rawJson)
    } catch (_: SerializationException) {
      throw BackendApiException(502, "Unexpected server response format. Please try again.")
    } catch (_: IllegalArgumentException) {
      throw BackendApiException(502, "Unexpected server response format. Please try again.")
    }
  }

  private suspend inline fun <reified T> executeJsonGet(path: String, requireAuth: Boolean): T {
    val rawJson = executeWithSingleRefreshRetry(requireAuth) { activeToken ->
      val builder = Request.Builder()
        .url("$baseUrl$path")
        .header("Accept", "application/json")
        .get()
      if (requireAuth && activeToken.isNotEmpty()) {
        builder.header("Authorization", "Bearer $activeToken")
      }
      builder.build()
    }
    return decodeJsonOrThrow(rawJson)
  }

  private suspend inline fun <reified T> executeJsonPost(
    path: String,
    payload: JsonObject,
    requireAuth: Boolean,
  ): T {
    val serializedPayload = payload.toString()
    val rawJson = executeWithSingleRefreshRetry(requireAuth) { activeToken ->
      val builder = Request.Builder()
        .url("$baseUrl$path")
        .header("Accept", "application/json")
        .post(serializedPayload.toRequestBody(jsonMediaType))
      if (requireAuth && activeToken.isNotEmpty()) {
        builder.header("Authorization", "Bearer $activeToken")
      }
      builder.build()
    }
    return decodeJsonOrThrow(rawJson)
  }

  private suspend fun executeWithSingleRefreshRetry(
    requireAuth: Boolean,
    acceptedNon2xxStatuses: Set<Int> = emptySet(),
    requestFactory: (activeAccessToken: String) -> Request,
  ): String = withContext(Dispatchers.IO) {
    val firstToken = if (requireAuth) cachedAccessToken else ""
    val firstAttempt = executeRawRequest(requestFactory(firstToken))
    if (firstAttempt.statusCode in 200..299 || firstAttempt.statusCode in acceptedNon2xxStatuses) {
      return@withContext firstAttempt.bodyText
    }
    if (requireAuth && firstAttempt.statusCode == 401 && cachedRefreshToken.isNotEmpty()) {
      val refreshed = tryRotateRefreshToken(failedAccessToken = firstToken)
      if (refreshed) {
        val retryAttempt = executeRawRequest(requestFactory(cachedAccessToken))
        if (retryAttempt.statusCode in 200..299 || retryAttempt.statusCode in acceptedNon2xxStatuses) {
          return@withContext retryAttempt.bodyText
        }
        throw BackendApiException(retryAttempt.statusCode, extractFriendlyErrorMessage(retryAttempt.bodyText, retryAttempt.statusCode))
      }
    }
    throw BackendApiException(firstAttempt.statusCode, extractFriendlyErrorMessage(firstAttempt.bodyText, firstAttempt.statusCode))
  }

  private suspend fun tryRotateRefreshToken(failedAccessToken: String): Boolean = tokenRefreshMutex.withLock {
    if (cachedAccessToken.isNotEmpty() && cachedAccessToken != failedAccessToken) {
      return true
    }
    val currentRefresh = cachedRefreshToken
    if (currentRefresh.isEmpty()) return false

    val refreshBody = buildJsonObject {
      put("refresh_token", currentRefresh)
      put("device_label", currentDeviceLabel())
    }.toString()

    val refreshRequest = Request.Builder()
      .url("$baseUrl/api/refresh_mobile_auth_token.php")
      .header("Accept", "application/json")
      .post(refreshBody.toRequestBody(jsonMediaType))
      .build()

    val result = executeRawRequest(refreshRequest)
    if (result.statusCode == 401 || result.statusCode == 403) {
      clearInMemoryTokens()
      sessionStorage.clearAuthTokens()
      onSessionExpired?.invoke()
      return false
    }
    if (result.statusCode !in 200..299) {
      return false
    }
    val parsed = try {
      jsonParser.decodeFromString(RefreshTokenResponse.serializer(), result.bodyText)
    } catch (_: Exception) {
      return false
    }
    val rotated = parsed.mobileTokens ?: return false
    persistTokenPair(rotated)
    return true
  }

  suspend fun registerMobilePushToken(fcmRegistrationToken: String) {
    val trimmedToken = fcmRegistrationToken.trim()
    if (trimmedToken.length < 20 || trimmedToken.length > 512) {
      return
    }
    val body = buildJsonObject {
      put("action", "register")
      put("fcm_registration_token", trimmedToken)
    }
    executeJsonPost<JsonObject>("/api/register_mobile_push_token.php", body, requireAuth = true)
  }

  suspend fun clearMobilePushToken(fcmRegistrationToken: String? = null) {
    val body = buildJsonObject {
      put("action", "clear")
      val trimmedToken = fcmRegistrationToken?.trim().orEmpty()
      if (trimmedToken.isNotEmpty()) {
        put("fcm_registration_token", trimmedToken)
      }
    }
    runCatching {
      executeJsonPost<JsonObject>("/api/register_mobile_push_token.php", body, requireAuth = true)
    }
  }

  private data class RawHttpResult(val statusCode: Int, val bodyText: String)

  private fun executeRawRequest(request: Request): RawHttpResult {
    try {
      baseHttpClient.newCall(request).execute().use { response ->
        val bodyText = response.body?.string().orEmpty()
        return RawHttpResult(response.code, bodyText)
      }
    } catch (networkError: IOException) {
      if (BuildConfig.IS_LOCAL_DEBUG_BUILD) {
        android.util.Log.w("PaCheckApi", "Request failed to ${request.url.encodedPath}: ${networkError.message}")
      }
      throw BackendApiException(0, "Cannot reach PaCheck PH right now. Check your connection and try again.")
    }
  }

  private fun extractFriendlyErrorMessage(rawBody: String, statusCode: Int): String {
    val parsedMessage = try {
      jsonParser.parseToJsonElement(rawBody).let { element ->
        (element as? JsonObject)?.get("error")?.jsonPrimitive?.content
      }
    } catch (_: Exception) {
      null
    }
    val cleanServerMessage = parsedMessage?.trim().orEmpty()
    if (cleanServerMessage.isNotEmpty()) {
      // Keep UI plain-language by stripping any statute labels if returned by older API strings.
      return cleanServerMessage
        .replace(Regex("""\s*\(RA\s*\d+[^)]*\)""", RegexOption.IGNORE_CASE), "")
        .replace(Regex("""\bRA\s*\d+\b""", RegexOption.IGNORE_CASE), "")
        .trim()
    }
    return when (statusCode) {
      401 -> "Please sign in again."
      403 -> "That action is not available here."
      404 -> "That item is no longer available."
      409 -> "Switch modes or finish your active check before trying again."
      429 -> "Too many requests. Please wait a moment."
      else -> "Something went wrong (error $statusCode). Please try again."
    }
  }
}
