package ph.pacheck.app.data

import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt

enum class MobileNotificationCategory {
  CLOSE_PIN,
  REWARD,
  CLIP_UPDATE,
  SAFETY,
}

enum class MobileNotificationFilter {
  ALL,
  CLOSE_PIN,
  REWARD,
  MORE,
}

enum class MobileNotificationAction {
  FOCUS_SPOT,
  OPEN_EARN_TAB,
  WATCH_CLIP,
  OPEN_REWARDS_TAB,
  OPEN_CHECK_TAB,
  ENABLE_LOCATION,
}

data class LiveMobileNotificationItem(
  val notificationId: String,
  val category: MobileNotificationCategory,
  val priorityRank: Double,
  val title: String,
  val detail: String,
  val metaLabel: String,
  val isUrgent: Boolean,
  val action: MobileNotificationAction,
  val pointOfInterestId: Int? = null,
  val reconRequestId: Int? = null,
  val distanceMeters: Int? = null,
)

object LiveMobileNotificationFeedBuilder {
  private const val DEFAULT_CLOSE_PIN_RADIUS_METERS = 500
  private const val MIN_CLOSE_PIN_RADIUS_METERS = 200
  private const val MAX_CLOSE_PIN_RADIUS_METERS = 1000
  private const val CHECK_PASS_CONVERSION_POINTS = 25
  private const val DEFAULT_MIN_PREPAID_LOAD_POINTS = 50

  fun isCoordinateInsidePhilippines(latitude: Double, longitude: Double): Boolean {
    return latitude in 4.45..21.35 && longitude in 116.2..127.4
  }

  fun calculateDistanceMeters(
    firstLatitude: Double,
    firstLongitude: Double,
    secondLatitude: Double,
    secondLongitude: Double,
  ): Double {
    val earthRadiusMeters = 6371000.0
    val deltaLatitudeRadians = Math.toRadians(secondLatitude - firstLatitude)
    val deltaLongitudeRadians = Math.toRadians(secondLongitude - firstLongitude)
    val haversineTerm =
      sin(deltaLatitudeRadians / 2) * sin(deltaLatitudeRadians / 2) +
        cos(Math.toRadians(firstLatitude)) *
        cos(Math.toRadians(secondLatitude)) *
        sin(deltaLongitudeRadians / 2) * sin(deltaLongitudeRadians / 2)
    return earthRadiusMeters * 2.0 * atan2(sqrt(haversineTerm), sqrt(1.0 - haversineTerm))
  }

  fun resolveClosePinRadiusMeters(user: UserAccountSnapshot?): Int {
    val rawRadius = user?.preferredScoutRadiusMeters ?: DEFAULT_CLOSE_PIN_RADIUS_METERS
    return rawRadius.coerceIn(MIN_CLOSE_PIN_RADIUS_METERS, MAX_CLOSE_PIN_RADIUS_METERS)
  }

  fun buildFeed(state: PaCheckUiState): List<LiveMobileNotificationItem> {
    val user = state.currentUser
    if (!state.isAuthenticated || user == null) {
      return emptyList()
    }

    val notifications = mutableListOf<LiveMobileNotificationItem>()
    val closePinRadiusMeters = resolveClosePinRadiusMeters(user)

    // 1. Safety & curfew notices
    if (state.safetyStatus.isTyphoonPauseEnabled) {
      notifications.add(
        LiveMobileNotificationItem(
          notificationId = "safety:typhoon_pause",
          category = MobileNotificationCategory.SAFETY,
          priorityRank = 10.0,
          title = "Typhoon safety pause active",
          detail = "Live outdoor street checks are temporarily paused nationwide for Scout safety.",
          metaLabel = "Safety alert",
          isUrgent = true,
          action = MobileNotificationAction.OPEN_CHECK_TAB,
        ),
      )
    } else if (state.safetyStatus.isCurfewActive) {
      val startHour = state.safetyStatus.curfewStartHour
      val endHour = state.safetyStatus.curfewEndHour
      notifications.add(
        LiveMobileNotificationItem(
          notificationId = "safety:curfew:${startHour}_$endHour",
          category = MobileNotificationCategory.SAFETY,
          priorityRank = 12.0,
          title = "Night safety curfew active",
          detail = "Live checks pause from $startHour:00 to $endHour:00 PHT and resume after curfew.",
          metaLabel = "Curfew",
          isUrgent = true,
          action = MobileNotificationAction.OPEN_CHECK_TAB,
        ),
      )
    }

    // 2. Ready clips to watch/approve & active claimed Scout assignments
    for (clip in state.requesterRequests) {
      if (clip.requestStatus == "submitted" && clip.hasPlayableVideo == 1) {
        val detailText = if (!clip.scoutQuickVerdict.isNullOrBlank()) {
          "Verdict: ${clip.scoutQuickVerdict} • Tap to watch and approve."
        } else {
          "Tap to watch and approve (+15 pts to Scout)."
        }
        notifications.add(
          LiveMobileNotificationItem(
            notificationId = "clip_ready:${clip.reconRequestId}",
            category = MobileNotificationCategory.CLIP_UPDATE,
            priorityRank = 20.0,
            title = "Clip ready: ${clip.locationName}",
            detail = detailText,
            metaLabel = "Watch clip",
            isUrgent = true,
            action = MobileNotificationAction.WATCH_CLIP,
            pointOfInterestId = clip.pointOfInterestId,
            reconRequestId = clip.reconRequestId,
          ),
        )
      } else if (clip.requestStatus == "claimed") {
        notifications.add(
          LiveMobileNotificationItem(
            notificationId = "clip_claimed:${clip.reconRequestId}",
            category = MobileNotificationCategory.CLIP_UPDATE,
            priorityRank = 35.0,
            title = "Scout heading to ${clip.locationName}",
            detail = "Your 3-second silent street check was claimed and is being recorded.",
            metaLabel = "In progress",
            isUrgent = false,
            action = MobileNotificationAction.OPEN_CHECK_TAB,
            pointOfInterestId = clip.pointOfInterestId,
            reconRequestId = clip.reconRequestId,
          ),
        )
      }
    }

    for (assignment in state.scoutAssignments) {
      if (assignment.requestStatus == "claimed") {
        val categoryLabel = PaCheckDomainHelpers.formatCheckCategoryLabel(assignment.reconTag, state.isTaglishLanguage)
        notifications.add(
          LiveMobileNotificationItem(
            notificationId = "scout_claim:${assignment.reconRequestId}",
            category = MobileNotificationCategory.CLIP_UPDATE,
            priorityRank = 18.0,
            title = "Finish claimed check: ${assignment.locationName}",
            detail = "$categoryLabel • Record your 3s clip to earn +${assignment.scoutRewardPoints} pts.",
            metaLabel = "Record now",
            isUrgent = true,
            action = MobileNotificationAction.OPEN_EARN_TAB,
            pointOfInterestId = assignment.pointOfInterestId,
            reconRequestId = assignment.reconRequestId,
          ),
        )
      }
    }

    // 3. Available close pins (nearby open checks even while Off Duty via live GPS + POIs)
    val seenOpenRequestIds = mutableSetOf<Int>()
    data class ClosePinCandidate(
      val reconRequestId: Int,
      val pointOfInterestId: Int,
      val locationName: String,
      val reconTag: String,
      val scoutRewardPoints: Int,
      val distanceMeters: Int,
      val requesterNote: String?,
    )

    val closePinCandidates = mutableListOf<ClosePinCandidate>()
    for (nearbyRequest in state.nearbyOpenRequests) {
      if (seenOpenRequestIds.add(nearbyRequest.reconRequestId)) {
        closePinCandidates.add(
          ClosePinCandidate(
            reconRequestId = nearbyRequest.reconRequestId,
            pointOfInterestId = nearbyRequest.pointOfInterestId,
            locationName = nearbyRequest.locationName,
            reconTag = nearbyRequest.reconTag,
            scoutRewardPoints = nearbyRequest.scoutRewardPoints,
            distanceMeters = nearbyRequest.distanceMeters.coerceAtLeast(0),
            requesterNote = nearbyRequest.requesterNote,
          ),
        )
      }
    }

    val userGps = state.latestGpsSnapshot
    if (userGps != null) {
      for (spot in state.pointsOfInterest) {
        if (spot.openRequests.isEmpty()) continue
        val distanceMeters = calculateDistanceMeters(
          userGps.latitude,
          userGps.longitude,
          spot.latitude,
          spot.longitude,
        ).roundToInt()
        if (distanceMeters > closePinRadiusMeters) continue

        for (openTask in spot.openRequests) {
          if (openTask.isOwnRequest || !seenOpenRequestIds.add(openTask.reconRequestId)) continue
          closePinCandidates.add(
            ClosePinCandidate(
              reconRequestId = openTask.reconRequestId,
              pointOfInterestId = spot.pointOfInterestId,
              locationName = spot.locationName,
              reconTag = openTask.reconTag,
              scoutRewardPoints = openTask.scoutRewardPoints,
              distanceMeters = distanceMeters,
              requesterNote = openTask.requesterNote,
            ),
          )
        }
      }
    }

    closePinCandidates.sortBy { it.distanceMeters }
    for (pin in closePinCandidates.take(6)) {
      val categoryLabel = PaCheckDomainHelpers.formatCheckCategoryLabel(pin.reconTag, state.isTaglishLanguage)
      val distanceText = if (pin.distanceMeters < 1000) {
        "${pin.distanceMeters}m away"
      } else {
        String.format("%.1f km away", pin.distanceMeters / 1000.0)
      }
      val noteSuffix = if (!pin.requesterNote.isNullOrBlank()) " • \"${pin.requesterNote}\"" else ""
      notifications.add(
        LiveMobileNotificationItem(
          notificationId = "close_pin:${pin.reconRequestId}",
          category = MobileNotificationCategory.CLOSE_PIN,
          priorityRank = 25.0 + (pin.distanceMeters / 200.0).coerceAtMost(5.0),
          title = "Close pin available • ${pin.locationName}",
          detail = "$distanceText • $categoryLabel (+${pin.scoutRewardPoints} pts)$noteSuffix",
          metaLabel = distanceText,
          isUrgent = true,
          action = MobileNotificationAction.FOCUS_SPOT,
          pointOfInterestId = pin.pointOfInterestId,
          reconRequestId = pin.reconRequestId,
          distanceMeters = pin.distanceMeters,
        ),
      )
    }

    if (userGps == null) {
      val otherOpenPinsCount = state.pointsOfInterest.sumOf { spot ->
        spot.openRequests.count { !it.isOwnRequest }
      }
      if (otherOpenPinsCount > 0) {
        val pluralSuffix = if (otherOpenPinsCount == 1) "" else "s"
        notifications.add(
          LiveMobileNotificationItem(
            notificationId = "close_pin:enable_location_prompt",
            category = MobileNotificationCategory.CLOSE_PIN,
            priorityRank = 55.0,
            title = "$otherOpenPinsCount open pin$pluralSuffix active on map",
            detail = "Allow automatic foreground location to see which open street checks are closest to you.",
            metaLabel = "Enable GPS",
            isUrgent = false,
            action = MobileNotificationAction.ENABLE_LOCATION,
          ),
        )
      }
    }

    // 4. Rewards: fulfilled/pending redemptions, unlockable milestones, streak progress, and recent credits
    for (redemption in state.rewardRedemptions.take(4)) {
      if (redemption.fulfillmentStatus == "fulfilled") {
        val detailText = if (!redemption.voucherCode.isNullOrBlank()) {
          "Voucher code ready: ${redemption.voucherCode}"
        } else {
          "Sent to ${redemption.recipientMobileNumber}."
        }
        notifications.add(
          LiveMobileNotificationItem(
            notificationId = "reward_fulfilled:${redemption.redemptionId}",
            category = MobileNotificationCategory.REWARD,
            priorityRank = 28.0,
            title = "Reward fulfilled: ${redemption.rewardLabel}",
            detail = detailText,
            metaLabel = "Fulfilled",
            isUrgent = true,
            action = MobileNotificationAction.OPEN_REWARDS_TAB,
          ),
        )
      } else if (redemption.fulfillmentStatus == "pending") {
        notifications.add(
          LiveMobileNotificationItem(
            notificationId = "reward_pending:${redemption.redemptionId}",
            category = MobileNotificationCategory.REWARD,
            priorityRank = 52.0,
            title = "Reward processing: ${redemption.rewardLabel}",
            detail = "Queued for ${redemption.recipientMobileNumber} (${redemption.pointCost} pts).",
            metaLabel = "Pending",
            isUrgent = false,
            action = MobileNotificationAction.OPEN_REWARDS_TAB,
          ),
        )
      }
    }

    val currentPoints = user.earnedRewardPoints
    val lowestAvailableEgc = state.availableEgcCatalog
      .filter { it.availableCodeCount > 0 }
      .minByOrNull { it.pointCost }
    val lowestLoadPointCost = state.prepaidLoadCatalog
      .minOfOrNull { it.pointCost }
      ?: DEFAULT_MIN_PREPAID_LOAD_POINTS

    if (lowestAvailableEgc != null && currentPoints >= lowestAvailableEgc.pointCost) {
      notifications.add(
        LiveMobileNotificationItem(
          notificationId = "reward_ready:egc:${lowestAvailableEgc.pointCost}",
          category = MobileNotificationCategory.REWARD,
          priorityRank = 40.0,
          title = "Voucher reward ready ($currentPoints pts)",
          detail = "Claim ${lowestAvailableEgc.rewardLabel} (${lowestAvailableEgc.pointCost} pts) in Rewards.",
          metaLabel = "Claim eGC",
          isUrgent = false,
          action = MobileNotificationAction.OPEN_REWARDS_TAB,
        ),
      )
    } else if (currentPoints >= lowestLoadPointCost) {
      notifications.add(
        LiveMobileNotificationItem(
          notificationId = "reward_ready:load:${(currentPoints / 10) * 10}",
          category = MobileNotificationCategory.REWARD,
          priorityRank = 42.0,
          title = "Prepaid load unlocked ($currentPoints pts)",
          detail = "Redeem your Scout Points for Globe, Smart, or DITO load or convert into Check Passes.",
          metaLabel = "Redeem",
          isUrgent = false,
          action = MobileNotificationAction.OPEN_REWARDS_TAB,
        ),
      )
    } else if (currentPoints >= CHECK_PASS_CONVERSION_POINTS) {
      notifications.add(
        LiveMobileNotificationItem(
          notificationId = "reward_ready:pass_convert:$CHECK_PASS_CONVERSION_POINTS",
          category = MobileNotificationCategory.REWARD,
          priorityRank = 44.0,
          title = "Convert $CHECK_PASS_CONVERSION_POINTS pts to 1 Check Pass",
          detail = "You have $currentPoints Scout Points ready to convert in Rewards.",
          metaLabel = "Convert",
          isUrgent = false,
          action = MobileNotificationAction.OPEN_REWARDS_TAB,
        ),
      )
    }

    if (user.scoutApprovedStreakCount % 3 == 2) {
      notifications.add(
        LiveMobileNotificationItem(
          notificationId = "reward_streak:${user.totalApprovedClips}",
          category = MobileNotificationCategory.REWARD,
          priorityRank = 46.0,
          title = "1 clip away from +5 streak bonus",
          detail = "Complete 1 more approved street check to earn +5 bonus Scout Points automatically.",
          metaLabel = "2 / 3 streak",
          isUrgent = false,
          action = MobileNotificationAction.OPEN_EARN_TAB,
        ),
      )
    }

    val recentRewardLedgerEntries = state.accountLedgerEntries
      .filter { entry ->
        entry.amountDelta > 0 && entry.entryType in setOf(
          "scout_clip_reward",
          "scout_streak_bonus",
          "pass_purchase",
          "request_refund",
        )
      }
      .take(3)

    for (entry in recentRewardLedgerEntries) {
      val unitLabel = if (entry.bucketType == "check_pass") "Check Pass" else "pts"
      val titleText = when {
        entry.externalPaymentReference == "clip_unlock_royalty" -> "Clip unlock reward (+${entry.amountDelta} $unitLabel)"
        entry.entryType == "scout_streak_bonus" -> "3-Clip Streak Bonus (+${entry.amountDelta} $unitLabel)"
        entry.entryType == "scout_clip_reward" -> "Clip approved (+${entry.amountDelta} $unitLabel)"
        entry.entryType == "pass_purchase" -> "Check Passes synced (+${entry.amountDelta})"
        else -> "Pass refunded (+${entry.amountDelta})"
      }
      val detailText = if (entry.relatedReconRequestId != null) {
        "Check #${entry.relatedReconRequestId} • ${entry.createdAt}"
      } else {
        entry.createdAt
      }
      notifications.add(
        LiveMobileNotificationItem(
          notificationId = "ledger:${entry.ledgerEntryId}",
          category = MobileNotificationCategory.REWARD,
          priorityRank = 58.0,
          title = titleText,
          detail = detailText,
          metaLabel = "Balance update",
          isUrgent = false,
          action = MobileNotificationAction.OPEN_REWARDS_TAB,
        ),
      )
    }

    return notifications.sortedBy { it.priorityRank }
  }

  fun filterFeed(
    items: List<LiveMobileNotificationItem>,
    filter: MobileNotificationFilter,
  ): List<LiveMobileNotificationItem> {
    return when (filter) {
      MobileNotificationFilter.ALL -> items
      MobileNotificationFilter.CLOSE_PIN -> items.filter { it.category == MobileNotificationCategory.CLOSE_PIN }
      MobileNotificationFilter.REWARD -> items.filter { it.category == MobileNotificationCategory.REWARD }
      MobileNotificationFilter.MORE -> items.filter {
        it.category == MobileNotificationCategory.CLIP_UPDATE || it.category == MobileNotificationCategory.SAFETY
      }
    }
  }
}
