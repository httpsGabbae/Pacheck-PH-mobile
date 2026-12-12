package ph.pacheck.app.data

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class MobileAuthTokenPair(
  @SerialName("access_token") val accessToken: String = "",
  @SerialName("refresh_token") val refreshToken: String = "",
  @SerialName("access_expires_at") val accessExpiresAt: String = "",
  @SerialName("refresh_expires_at") val refreshExpiresAt: String = "",
  @SerialName("token_type") val tokenType: String = "Bearer",
)

@Serializable
data class SmsOtpRequestResponse(
  val status: String = "",
  @SerialName("challenge_id") val challengeId: Int = 0,
  @SerialName("mobile_number") val mobileNumber: String = "",
  @SerialName("account_exists") val accountExists: Boolean = false,
  val purpose: String = "login",
  @SerialName("expires_in_seconds") val expiresInSeconds: Int = 300,
  @SerialName("resend_cooldown_seconds") val resendCooldownSeconds: Int = 60,
  @SerialName("delivery_mode") val deliveryMode: String = "",
  @SerialName("dev_preview_otp_code") val devPreviewOtpCode: String? = null,
)

@Serializable
data class MobileAuthResponse(
  val status: String = "",
  @SerialName("user_id") val userId: Int = 0,
  @SerialName("display_name") val displayName: String = "",
  @SerialName("check_pass_balance") val checkPassBalance: Int = 0,
  @SerialName("earned_reward_points") val earnedRewardPoints: Int = 0,
  @SerialName("is_admin") val isAdmin: Boolean = false,
  @SerialName("mobile_verified_at") val mobileVerifiedAt: String? = null,
  @SerialName("mobile_tokens") val mobileTokens: MobileAuthTokenPair? = null,
)

@Serializable
data class RefreshTokenResponse(
  val status: String = "",
  @SerialName("mobile_tokens") val mobileTokens: MobileAuthTokenPair? = null,
)

@Serializable
data class SafetyStatusSnapshot(
  @SerialName("is_typhoon_pause_enabled") val isTyphoonPauseEnabled: Boolean = false,
  @SerialName("is_curfew_active") val isCurfewActive: Boolean = false,
  @SerialName("curfew_start_hour") val curfewStartHour: Int = 22,
  @SerialName("curfew_end_hour") val curfewEndHour: Int = 5,
  @SerialName("server_manila_time") val serverManilaTime: String = "",
)

@Serializable
data class UserAccountSnapshot(
  @SerialName("user_id") val userId: Int = 0,
  @SerialName("mobile_number") val mobileNumber: String = "",
  @SerialName("display_name") val displayName: String = "",
  @SerialName("check_pass_balance") val checkPassBalance: Int = 0,
  @SerialName("earned_reward_points") val earnedRewardPoints: Int = 0,
  @SerialName("scout_approved_streak_count") val scoutApprovedStreakCount: Int = 0,
  @SerialName("total_approved_clips") val totalApprovedClips: Int = 0,
  @SerialName("is_scout_on_duty") val isScoutOnDuty: Boolean = false,
  @SerialName("share_coarse_heat_presence") val shareCoarseHeatPresence: Boolean = true,
  @SerialName("preferred_scout_radius_meters") val preferredScoutRadiusMeters: Int = 500,
  @SerialName("mobile_verified_at") val mobileVerifiedAt: String? = null,
  @SerialName("is_admin") val isAdmin: Boolean = false,
  @SerialName("created_at") val createdAt: String? = null,
)

@Serializable
data class AvailableVoucherCatalogItem(
  @SerialName("reward_label") val rewardLabel: String = "",
  @SerialName("point_cost") val pointCost: Int = 0,
  @SerialName("available_code_count") val availableCodeCount: Int = 0,
)

@Serializable
data class RequestTimelineStage(
  val stage: String = "",
  val label: String = "",
  val timestamp: String = "",
)

@Serializable
data class ClipFreshnessMetadata(
  @SerialName("minutes_since_recorded") val minutesSinceRecorded: Int? = null,
  @SerialName("freshness_label") val freshnessLabel: String = "",
  @SerialName("freshness_tier") val freshnessTier: String = "none",
  @SerialName("recording_distance_meters") val recordingDistanceMeters: Int? = null,
  @SerialName("location_verification_state") val locationVerificationState: String = "pending",
)

@Serializable
data class ScoutReputationSummary(
  @SerialName("tier_label") val tierLabel: String = "New Scout",
  @SerialName("reliability_percent") val reliabilityPercent: Int = 100,
  @SerialName("total_approved_clips") val totalApprovedClips: Int = 0,
  @SerialName("approved_streak_count") val approvedStreakCount: Int = 0,
  @SerialName("clips_completed_today") val clipsCompletedToday: Int = 0,
  @SerialName("is_mobile_verified") val isMobileVerified: Boolean = false,
  val badges: List<String> = emptyList(),
)

@Serializable
data class PrepaidLoadCatalogItem(
  @SerialName("reward_label") val rewardLabel: String = "",
  @SerialName("point_cost") val pointCost: Int = 0,
  @SerialName("redemption_type") val redemptionType: String = "prepaid_mobile_load",
)

@Serializable
data class SavedUserLocation(
  @SerialName("saved_location_id") val savedLocationId: Int = 0,
  val label: String = "",
  @SerialName("district_label") val districtLabel: String = "Philippines",
  val latitude: Double = 0.0,
  val longitude: Double = 0.0,
  @SerialName("point_of_interest_id") val pointOfInterestId: Int? = null,
  @SerialName("created_at") val createdAt: String = "",
)

@Serializable
data class SavedLocationsResponse(
  val status: String = "",
  @SerialName("saved_locations") val savedLocations: List<SavedUserLocation> = emptyList(),
  val message: String? = null,
)

@Serializable
data class NearbyAlternativeSpot(
  @SerialName("point_of_interest_id") val pointOfInterestId: Int = 0,
  @SerialName("location_name") val locationName: String = "",
  @SerialName("district_label") val districtLabel: String = "",
  val latitude: Double = 0.0,
  val longitude: Double = 0.0,
  @SerialName("distance_from_requested_meters") val distanceFromRequestedMeters: Int = 0,
  @SerialName("nearby_scout_count") val nearbyScoutCount: Int = 0,
  val notice: String = "",
)

@Serializable
data class TemporaryShareLinkResponse(
  val status: String = "",
  @SerialName("recon_request_id") val reconRequestId: Int = 0,
  @SerialName("share_url") val shareUrl: String = "",
  @SerialName("expires_at") val expiresAt: String = "",
  val message: String? = null,
)

@Serializable
data class WeatherContextResponse(
  @SerialName("weather_available") val weatherAvailable: Boolean = false,
  val provider: String = "open_meteo",
  @SerialName("is_external_weather_data") val isExternalWeatherData: Boolean = true,
  @SerialName("temperature_c") val temperatureC: Double? = null,
  @SerialName("precipitation_mm") val precipitationMm: Double? = null,
  @SerialName("weather_label") val weatherLabel: String = "",
  @SerialName("wind_kph") val windKph: Double? = null,
  @SerialName("fetched_at") val fetchedAt: String = "",
  val disclaimer: String = "",
)

@Serializable
data class CommunityStreetUpdateRecord(
  @SerialName("update_id") val updateId: Int = 0,
  @SerialName("author_user_id") val authorUserId: Int = 0,
  @SerialName("author_display_name") val authorDisplayName: String = "",
  @SerialName("point_of_interest_id") val pointOfInterestId: Int? = null,
  @SerialName("location_name") val locationName: String = "",
  @SerialName("district_label") val districtLabel: String = "",
  val latitude: Double = 0.0,
  val longitude: Double = 0.0,
  @SerialName("update_category") val updateCategory: String = "",
  @SerialName("category_label") val categoryLabel: String = "",
  @SerialName("is_accessibility_observation") val isAccessibilityObservation: Boolean = false,
  @SerialName("is_verified_scout_video") val isVerifiedScoutVideo: Boolean = false,
  @SerialName("summary_note") val summaryNote: String = "",
  @SerialName("created_at") val createdAt: String = "",
  @SerialName("expires_at") val expiresAt: String = "",
)

@Serializable
data class CommunityStreetUpdatesResponse(
  @SerialName("community_updates") val communityUpdates: List<CommunityStreetUpdateRecord> = emptyList(),
  @SerialName("feed_disclaimer") val feedDisclaimer: String = "",
)

@Serializable
data class StreetCoveragePoint(
  @SerialName("point_of_interest_id") val pointOfInterestId: Int = 0,
  @SerialName("location_name") val locationName: String = "",
  @SerialName("district_label") val districtLabel: String = "",
  val latitude: Double = 0.0,
  val longitude: Double = 0.0,
  @SerialName("successful_checks_7d") val successfulChecks7d: Int = 0,
  @SerialName("last_successful_check_at") val lastSuccessfulCheckAt: String? = null,
  @SerialName("coverage_tier") val coverageTier: String = "uncovered",
)

@Serializable
data class StreetConditionTrend(
  @SerialName("point_of_interest_id") val pointOfInterestId: Int = 0,
  @SerialName("location_name") val locationName: String = "",
  @SerialName("district_label") val districtLabel: String = "",
  @SerialName("recon_tag") val reconTag: String = "",
  @SerialName("observed_verdict") val observedVerdict: String = "",
  @SerialName("observation_count_7d") val observationCount7d: Int = 0,
  @SerialName("confidence_label") val confidenceLabel: String = "",
  @SerialName("latest_observed_at") val latestObservedAt: String = "",
)

@Serializable
data class StreetComparisonSpot(
  @SerialName("point_of_interest_id") val pointOfInterestId: Int = 0,
  @SerialName("location_name") val locationName: String = "",
  @SerialName("district_label") val districtLabel: String = "",
  @SerialName("has_recent_clip") val hasRecentClip: Boolean = false,
  @SerialName("latest_recon_tag") val latestReconTag: String? = null,
  @SerialName("latest_verdict") val latestVerdict: String? = null,
  @SerialName("recorded_at") val recordedAt: String? = null,
  val freshness: ClipFreshnessMetadata = ClipFreshnessMetadata(),
  @SerialName("successful_checks_7d") val successfulChecks7d: Int = 0,
)

@Serializable
data class StreetComparisonPayload(
  val spots: List<StreetComparisonSpot> = emptyList(),
  @SerialName("simultaneous_disclaimer") val simultaneousDisclaimer: String = "",
)

@Serializable
data class StreetCoverageAndTrendsResponse(
  @SerialName("generated_at") val generatedAt: String = "",
  @SerialName("coverage_heatmap") val coverageHeatmap: List<StreetCoveragePoint> = emptyList(),
  @SerialName("street_condition_trends") val streetConditionTrends: List<StreetConditionTrend> = emptyList(),
  val comparison: StreetComparisonPayload? = null,
)

@Serializable
data class RequesterCheckRecord(
  @SerialName("recon_request_id") val reconRequestId: Int = 0,
  @SerialName("point_of_interest_id") val pointOfInterestId: Int = 0,
  @SerialName("parent_request_id") val parentRequestId: Int? = null,
  @SerialName("claimed_by_scout_id") val claimedByScoutId: Int? = null,
  @SerialName("scout_display_name") val scoutDisplayName: String? = null,
  @SerialName("location_name") val locationName: String = "",
  @SerialName("district_label") val districtLabel: String = "",
  @SerialName("recon_tag") val reconTag: String = "queue_length",
  @SerialName("requester_note") val requesterNote: String? = null,
  @SerialName("scout_quick_verdict") val scoutQuickVerdict: String? = null,
  @SerialName("request_status") val requestStatus: String = "open",
  @SerialName("withdrawal_reason") val withdrawalReason: String? = null,
  @SerialName("ai_match_status") val aiMatchStatus: String? = null,
  @SerialName("ai_match_score") val aiMatchScore: Double? = null,
  @SerialName("ai_match_summary") val aiMatchSummary: String? = null,
  @SerialName("created_at") val createdAt: String = "",
  @SerialName("request_expires_at") val requestExpiresAt: String = "",
  @SerialName("submitted_at") val submittedAt: String? = null,
  @SerialName("video_expires_at") val videoExpiresAt: String? = null,
  @SerialName("has_playable_video") val hasPlayableVideo: Int = 0,
  @SerialName("lifecycle_timeline") val lifecycleTimeline: List<RequestTimelineStage> = emptyList(),
  val freshness: ClipFreshnessMetadata? = null,
)

@Serializable
data class ScoutAssignmentRecord(
  @SerialName("recon_request_id") val reconRequestId: Int = 0,
  @SerialName("point_of_interest_id") val pointOfInterestId: Int = 0,
  @SerialName("location_name") val locationName: String = "",
  @SerialName("exterior_vantage_note") val exteriorVantageNote: String = "",
  val latitude: Double = 0.0,
  val longitude: Double = 0.0,
  @SerialName("allowed_radius_meters") val allowedRadiusMeters: Int = 200,
  @SerialName("recon_tag") val reconTag: String = "queue_length",
  @SerialName("requester_note") val requesterNote: String? = null,
  @SerialName("scout_quick_verdict") val scoutQuickVerdict: String? = null,
  @SerialName("request_status") val requestStatus: String = "claimed",
  @SerialName("ai_match_status") val aiMatchStatus: String? = null,
  @SerialName("ai_match_score") val aiMatchScore: Double? = null,
  @SerialName("scout_reward_points") val scoutRewardPoints: Int = 15,
  @SerialName("claim_expires_at") val claimExpiresAt: String? = null,
  @SerialName("submitted_at") val submittedAt: String? = null,
)

@Serializable
data class RewardRedemptionRecord(
  @SerialName("redemption_id") val redemptionId: Int = 0,
  @SerialName("redemption_type") val redemptionType: String = "",
  @SerialName("reward_label") val rewardLabel: String = "",
  @SerialName("point_cost") val pointCost: Int = 0,
  @SerialName("recipient_mobile_number") val recipientMobileNumber: String = "",
  @SerialName("fulfillment_status") val fulfillmentStatus: String = "pending",
  @SerialName("external_fulfillment_reference") val externalFulfillmentReference: String? = null,
  @SerialName("created_at") val createdAt: String = "",
  @SerialName("fulfilled_at") val fulfilledAt: String? = null,
  @SerialName("voucher_code") val voucherCode: String? = null,
)

@Serializable
data class AccountLedgerEntry(
  @SerialName("ledger_entry_id") val ledgerEntryId: Int = 0,
  @SerialName("bucket_type") val bucketType: String = "",
  @SerialName("entry_type") val entryType: String = "",
  @SerialName("amount_delta") val amountDelta: Int = 0,
  @SerialName("related_recon_request_id") val relatedReconRequestId: Int? = null,
  @SerialName("external_payment_reference") val externalPaymentReference: String? = null,
  @SerialName("created_at") val createdAt: String = "",
)

@Serializable
data class BlockedContributorRecord(
  @SerialName("blocked_user_id") val blockedUserId: Int = 0,
  @SerialName("display_name") val displayName: String = "",
  @SerialName("reason_note") val reasonNote: String? = null,
  @SerialName("created_at") val createdAt: String = "",
)

@Serializable
data class UnlockedClipRecord(
  @SerialName("recon_request_id") val reconRequestId: Int = 0,
  @SerialName("point_of_interest_id") val pointOfInterestId: Int = 0,
  @SerialName("claimed_by_scout_id") val claimedByScoutId: Int? = null,
  @SerialName("location_name") val locationName: String = "",
  @SerialName("district_label") val districtLabel: String = "",
  @SerialName("recon_tag") val reconTag: String = "queue_length",
  @SerialName("scout_quick_verdict") val scoutQuickVerdict: String? = null,
  @SerialName("request_status") val requestStatus: String = "approved",
  @SerialName("ai_match_status") val aiMatchStatus: String? = null,
  @SerialName("ai_match_summary") val aiMatchSummary: String? = null,
  @SerialName("submitted_at") val submittedAt: String? = null,
  @SerialName("video_expires_at") val videoExpiresAt: String? = null,
  @SerialName("unlocked_at") val unlockedAt: String = "",
  @SerialName("pass_cost_count") val passCostCount: Int = 1,
  @SerialName("has_playable_video") val hasPlayableVideo: Int = 0,
)

@Serializable
data class UnlockFreshClipResponse(
  val status: String = "",
  @SerialName("recon_request_id") val reconRequestId: Int = 0,
  @SerialName("location_name") val locationName: String = "",
  @SerialName("district_label") val districtLabel: String = "",
  @SerialName("recon_tag") val reconTag: String = "queue_length",
  @SerialName("scout_quick_verdict") val scoutQuickVerdict: String = "",
  @SerialName("ai_match_summary") val aiMatchSummary: String = "",
  @SerialName("submitted_at") val submittedAt: String = "",
  @SerialName("video_expires_at") val videoExpiresAt: String = "",
  @SerialName("charged_passes") val chargedPasses: Int = 0,
  @SerialName("scout_reward_points_awarded") val scoutRewardPointsAwarded: Int = 0,
  @SerialName("buyer_check_pass_balance") val buyerCheckPassBalance: Int = 0,
  val message: String? = null,
)

@Serializable
data class LegalDocumentVersionSummary(
  val id: Int = 0,
  val version: String = "1.0.0",
  val title: String = "",
  @SerialName("summary_of_changes") val summaryOfChanges: String = "",
  @SerialName("effective_at") val effectiveAt: String = "",
  val url: String = "",
)

@Serializable
data class UserLegalComplianceSnapshot(
  @SerialName("published_terms") val publishedTerms: LegalDocumentVersionSummary? = null,
  @SerialName("published_privacy") val publishedPrivacy: LegalDocumentVersionSummary? = null,
  @SerialName("requires_reacceptance") val requiresReacceptance: Boolean = false,
)

@Serializable
data class AccountActivityResponse(
  val authenticated: Boolean = false,
  val user: UserAccountSnapshot? = null,
  @SerialName("scout_reputation") val scoutReputation: ScoutReputationSummary? = null,
  @SerialName("legal_compliance") val legalCompliance: UserLegalComplianceSnapshot? = null,
  @SerialName("safety_status") val safetyStatus: SafetyStatusSnapshot = SafetyStatusSnapshot(),
  @SerialName("prepaid_load_catalog") val prepaidLoadCatalog: List<PrepaidLoadCatalogItem> = emptyList(),
  @SerialName("available_egc_catalog") val availableEgcCatalog: List<AvailableVoucherCatalogItem> = emptyList(),
  @SerialName("requester_requests") val requesterRequests: List<RequesterCheckRecord> = emptyList(),
  @SerialName("unlocked_clips") val unlockedClips: List<UnlockedClipRecord> = emptyList(),
  @SerialName("scout_assignments") val scoutAssignments: List<ScoutAssignmentRecord> = emptyList(),
  @SerialName("reward_redemptions") val rewardRedemptions: List<RewardRedemptionRecord> = emptyList(),
  @SerialName("account_ledger_entries") val accountLedgerEntries: List<AccountLedgerEntry> = emptyList(),
  @SerialName("blocked_contributors") val blockedContributors: List<BlockedContributorRecord> = emptyList(),
  @SerialName("saved_locations") val savedLocations: List<SavedUserLocation> = emptyList(),
)

@Serializable
data class SpotOpenTaskSummary(
  @SerialName("recon_request_id") val reconRequestId: Int = 0,
  @SerialName("recon_tag") val reconTag: String = "",
  @SerialName("requester_note") val requesterNote: String? = null,
  @SerialName("scout_reward_points") val scoutRewardPoints: Int = 15,
  @SerialName("request_expires_at") val requestExpiresAt: String = "",
  @SerialName("is_own_request") val isOwnRequest: Boolean = false,
)

@Serializable
data class LatestSpotSighting(
  @SerialName("recon_request_id") val reconRequestId: Int? = null,
  @SerialName("location_name") val locationName: String? = null,
  @SerialName("recon_tag") val reconTag: String = "",
  @SerialName("scout_quick_verdict") val scoutQuickVerdict: String = "",
  @SerialName("is_verdict_locked") val isVerdictLocked: Boolean = false,
  @SerialName("submitted_at") val submittedAt: String = "",
  @SerialName("minutes_ago") val minutesAgo: Int? = null,
  @SerialName("is_fresh_clip") val isFreshClip: Boolean? = null,
  @SerialName("can_watch_video") val canWatchVideo: Boolean = false,
  @SerialName("already_unlocked") val alreadyUnlocked: Boolean = false,
  @SerialName("can_unlock_for_pass") val canUnlockForPass: Boolean = false,
  @SerialName("unlock_pass_cost") val unlockPassCost: Int = 1,
  @SerialName("ai_match_status") val aiMatchStatus: String? = null,
)

@Serializable
data class ApprovedPointOfInterest(
  @SerialName("point_of_interest_id") val pointOfInterestId: Int = 0,
  @SerialName("location_name") val locationName: String = "",
  @SerialName("district_label") val districtLabel: String = "",
  @SerialName("exterior_vantage_note") val exteriorVantageNote: String = "",
  val latitude: Double = 0.0,
  val longitude: Double = 0.0,
  @SerialName("allowed_radius_meters") val allowedRadiusMeters: Int = 200,
  @SerialName("nearby_scout_count") val nearbyScoutCount: Int = 0,
  @SerialName("open_request_count") val openRequestCount: Int = 0,
  @SerialName("open_requests") val openRequests: List<SpotOpenTaskSummary> = emptyList(),
  @SerialName("latest_sighting") val latestSighting: LatestSpotSighting? = null,
  @SerialName("guard_cancellation_count") val guardCancellationCount: Int = 0,
)

@Serializable
data class RestrictedZoneBox(
  @SerialName("zone_id") val zoneId: String = "",
  @SerialName("zone_kind") val zoneKind: String = "restricted",
  val label: String = "",
  val reason: String = "",
  val bounds: List<Double> = emptyList(),
)

@Serializable
data class ActiveScoutHeatZoneCell(
  @SerialName("cell_id") val cellId: String = "",
  @SerialName("center_latitude") val centerLatitude: Double = 0.0,
  @SerialName("center_longitude") val centerLongitude: Double = 0.0,
  @SerialName("radius_meters") val radiusMeters: Int = 650,
  @SerialName("activity_level") val activityLevel: String = "active",
)

@Serializable
data class PointsOfInterestResponse(
  @SerialName("points_of_interest") val pointsOfInterest: List<ApprovedPointOfInterest> = emptyList(),
  @SerialName("restricted_zones") val restrictedZones: List<RestrictedZoneBox> = emptyList(),
  @SerialName("active_scout_heat_zones") val activeScoutHeatZones: List<ActiveScoutHeatZoneCell> = emptyList(),
)

@Serializable
data class CustomPinValidationResponse(
  val allowed: Boolean = false,
  val error: String? = null,
  val latitude: Double = 0.0,
  val longitude: Double = 0.0,
  @SerialName("location_name") val locationName: String = "",
  @SerialName("district_label") val districtLabel: String = "",
  @SerialName("exterior_vantage_note") val exteriorVantageNote: String = "",
  @SerialName("restricted_zone_kind") val restrictedZoneKind: String? = null,
  @SerialName("restricted_zone_label") val restrictedZoneLabel: String? = null,
  @SerialName("restricted_zone_bounds") val restrictedZoneBounds: List<Double>? = null,
  @SerialName("fresh_sighting") val freshSighting: LatestSpotSighting? = null,
  @SerialName("nearby_alternative_spots") val nearbyAlternativeSpots: List<NearbyAlternativeSpot> = emptyList(),
)

@Serializable
data class RouteManeuverStep(
  val instruction: String = "",
  @SerialName("distance_meters") val distanceMeters: Double = 0.0,
  @SerialName("duration_seconds") val durationSeconds: Double = 0.0,
  val latitude: Double = 0.0,
  val longitude: Double = 0.0,
)

@Serializable
data class DirectionsRouteResponse(
  @SerialName("route_available") val routeAvailable: Boolean = false,
  val provider: String = "fallback_direct",
  @SerialName("fallback_reason") val fallbackReason: String? = null,
  @SerialName("travel_mode") val travelMode: String = "walking",
  @SerialName("distance_meters") val distanceMeters: Double = 0.0,
  @SerialName("duration_seconds") val durationSeconds: Double = 0.0,
  @SerialName("geometry_lat_lng") val geometryLatLng: List<List<Double>> = emptyList(),
  @SerialName("first_step_instruction") val firstStepInstruction: String = "",
  @SerialName("turn_by_turn_steps") val turnByTurnSteps: List<RouteManeuverStep> = emptyList(),
)

@Serializable
data class CreateCheckResponse(
  val status: String = "",
  @SerialName("recon_request_id") val reconRequestId: Int = 0,
  @SerialName("point_of_interest_id") val pointOfInterestId: Int = 0,
  @SerialName("location_name") val locationName: String = "",
  @SerialName("recon_tag") val reconTag: String = "",
)

@Serializable
data class NearbyOpenReconRequest(
  @SerialName("recon_request_id") val reconRequestId: Int = 0,
  @SerialName("point_of_interest_id") val pointOfInterestId: Int = 0,
  @SerialName("location_name") val locationName: String = "",
  @SerialName("district_label") val districtLabel: String = "",
  @SerialName("exterior_vantage_note") val exteriorVantageNote: String = "",
  val latitude: Double = 0.0,
  val longitude: Double = 0.0,
  @SerialName("recon_tag") val reconTag: String = "queue_length",
  @SerialName("requester_note") val requesterNote: String? = null,
  @SerialName("scout_reward_points") val scoutRewardPoints: Int = 15,
  @SerialName("distance_meters") val distanceMeters: Int = 0,
  @SerialName("allowed_radius_meters") val allowedRadiusMeters: Int = 200,
  @SerialName("request_expires_at") val requestExpiresAt: String = "",
)

@Serializable
data class NearbyRadarPollResponse(
  @SerialName("is_scout_on_duty") val isScoutOnDuty: Boolean = false,
  @SerialName("nearby_open_requests") val nearbyOpenRequests: List<NearbyOpenReconRequest> = emptyList(),
  @SerialName("own_nearby_request_count") val ownNearbyRequestCount: Int = 0,
)

@Serializable
data class RecordingSessionResponse(
  val status: String = "",
  @SerialName("recon_request_id") val reconRequestId: Int = 0,
  @SerialName("recording_session_token") val recordingSessionToken: String = "",
  @SerialName("recording_token_expires_at") val recordingTokenExpiresAt: String = "",
)

@Serializable
data class UploadVideoResponse(
  val status: String = "",
  @SerialName("recon_request_id") val reconRequestId: Int = 0,
  @SerialName("video_expires_at") val videoExpiresAt: String = "",
)

@Serializable
data class BlockContributorResponse(
  val status: String = "",
  @SerialName("blocked_contributors") val blockedContributors: List<BlockedContributorRecord> = emptyList(),
  val message: String? = null,
)

@Serializable
data class GenericActionMessageResponse(
  val status: String = "",
  val message: String? = null,
  val error: String? = null,
)

data class GpsLocationFix(
  val latitude: Double,
  val longitude: Double,
  val accuracyMeters: Int,
)

data class SelectedSpotSummary(
  val pointOfInterestId: Int? = null,
  val locationName: String,
  val districtLabel: String,
  val exteriorVantageNote: String = "",
  val latitude: Double,
  val longitude: Double,
  val nearbyScoutCount: Int = 0,
  val openRequestCount: Int = 0,
  val latestSighting: LatestSpotSighting? = null,
  val isCustomPin: Boolean = false,
)

data class CheckCategoryOption(
  val tagKey: String,
  val englishLabel: String,
  val taglishLabel: String,
  val quickVerdicts: List<String>,
)

data class PhilippineDistrictShortcut(
  val label: String,
  val latitude: Double,
  val longitude: Double,
  val zoomLevel: Double,
)

object PaCheckDomainHelpers {
  val CHECK_CATEGORIES: List<CheckCategoryOption> = listOf(
    CheckCategoryOption(
      tagKey = "queue_length",
      englishLabel = "Queue length",
      taglishLabel = "Haba ng pila",
      quickVerdicts = listOf("Short (<10)", "Moderate", "Long (30+)"),
    ),
    CheckCategoryOption(
      tagKey = "street_flood_level",
      englishLabel = "Street flood",
      taglishLabel = "Baha sa kalsada",
      quickVerdicts = listOf("Dry", "Gutter deep", "Knee+ / Flooded"),
    ),
    CheckCategoryOption(
      tagKey = "store_open_status",
      englishLabel = "Open or closed",
      taglishLabel = "Bukas ba",
      quickVerdicts = listOf("Open", "Closed"),
    ),
    CheckCategoryOption(
      tagKey = "crowd_density",
      englishLabel = "Crowd level",
      taglishLabel = "Dami ng tao",
      quickVerdicts = listOf("Light", "Busy", "Packed"),
    ),
    CheckCategoryOption(
      tagKey = "road_traffic",
      englishLabel = "Road traffic",
      taglishLabel = "Trapik",
      quickVerdicts = listOf("Light traffic", "Moderate traffic", "Heavy traffic"),
    ),
    CheckCategoryOption(
      tagKey = "weather_power",
      englishLabel = "Weather & power",
      taglishLabel = "Panahon / ilaw",
      quickVerdicts = listOf("Clear", "Raining", "Dark / Outage"),
    ),
  )

  val SCOUT_RADIUS_OPTIONS_METERS: List<Int> = listOf(200, 500, 1000)

  val SAFE_WITHDRAWAL_REASONS: List<Pair<String, String>> = listOf(
    "guard_asked_to_stop" to "Security guard asked me to stop",
    "property_owner_objection" to "Property owner objected",
    "unsafe_surroundings" to "Unsafe surroundings or traffic",
    "harassment" to "Harassment or confrontational person",
    "unsafe_weather" to "Heavy rain / unsafe weather",
    "poor_network" to "Poor mobile signal",
    "personal_emergency" to "Personal emergency",
  )

  val COMMUNITY_UPDATE_CATEGORIES: List<Pair<String, String>> = listOf(
    "blocked_sidewalk" to "Blocked sidewalk (accessibility)",
    "missing_ramp" to "Missing / blocked ramp",
    "pedestrian_crossing" to "Pedestrian crossing condition",
    "flooding_alert" to "Street flooding observation",
    "roadwork_obstacle" to "Roadwork or obstacle",
    "crowd_update" to "General public street update",
  )

  val DISTRICT_SHORTCUTS: List<PhilippineDistrictShortcut> = listOf(
    PhilippineDistrictShortcut("BGC", 14.5506, 121.0504, 15.0),
    PhilippineDistrictShortcut("Makati", 14.5547, 121.0244, 15.0),
    PhilippineDistrictShortcut("Quezon City", 14.6507, 121.0498, 14.5),
    PhilippineDistrictShortcut("Manila", 14.5995, 120.9842, 14.5),
    PhilippineDistrictShortcut("Cebu", 10.3157, 123.8854, 14.5),
    PhilippineDistrictShortcut("Davao", 7.0731, 125.6128, 14.5),
  )

  fun formatCheckCategoryLabel(tagKey: String, isTaglish: Boolean): String {
    val matched = CHECK_CATEGORIES.firstOrNull { it.tagKey == tagKey }
    return when {
      matched == null -> tagKey.replace('_', ' ')
      isTaglish -> matched.taglishLabel
      else -> matched.englishLabel
    }
  }

  fun quickVerdictsForTag(tagKey: String): List<String> {
    return CHECK_CATEGORIES.firstOrNull { it.tagKey == tagKey }?.quickVerdicts
      ?: listOf("Short (<10)", "Moderate", "Long (30+)")
  }

  fun normalizePhilippineMobileNumber(rawInput: String): String {
    val digitsOnly = rawInput.filter { it.isDigit() }
    return when {
      digitsOnly.startsWith("639") && digitsOnly.length >= 12 -> "0" + digitsOnly.substring(2, 12)
      digitsOnly.length > 11 -> digitsOnly.take(11)
      else -> digitsOnly
    }
  }

  fun sanitizeAuthMobileOrAdminInput(rawInput: String, isRegisterMode: Boolean): String {
    val normalizedLower = rawInput.trim().lowercase()
    if (!isRegisterMode && normalizedLower.isNotEmpty() && "admin".startsWith(normalizedLower)) {
      return normalizedLower
    }
    return normalizePhilippineMobileNumber(rawInput)
  }

  fun isValidPhilippineMobileNumber(normalizedMobile: String): Boolean {
    return normalizedMobile.length == 11 && normalizedMobile.startsWith("09") && normalizedMobile.all { it.isDigit() }
  }

  fun validatePublicCheckNote(rawNote: String): String? {
    val trimmedNote = rawNote.trim()
    if (trimmedNote.isEmpty()) return null
    if (trimmedNote.length > 120) return "Keep your note under 120 characters."
    if (Regex("""\b09\d{9}\b|\b\+?639\d{9}\b""").containsMatchIn(trimmedNote)) {
      return "Phone numbers are not allowed in check notes."
    }
    if (Regex("""\b(blk|block|lot|unit|room|rm|apt|house\s*#?)\s*\d+""", RegexOption.IGNORE_CASE).containsMatchIn(trimmedNote)) {
      return "Private house, lot, or unit numbers are not allowed."
    }
    if (Regex("""\b[A-Z]{2,3}[-\s]?\d{3,4}\b""", RegexOption.IGNORE_CASE).containsMatchIn(trimmedNote)) {
      return "Vehicle plate numbers are not allowed in check notes."
    }
    val lower = trimmedNote.lowercase()
    val blockedTerms = listOf(
      "follow", "stalk", "spy", "sneak", "my ex", "girlfriend", "boyfriend",
      "wife", "husband", "cheating", "bedroom", "bathroom", "toilet", "window",
      "inside house", "my house", "their house", "face of", "zoom on face", "plate number",
    )
    if (blockedTerms.any { lower.contains(it) }) {
      return "Notes should describe public street conditions only."
    }
    return null
  }
}
