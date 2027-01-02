package ph.pacheck.app

import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import ph.pacheck.app.data.AccountActivityResponse
import ph.pacheck.app.data.AccountLedgerEntry
import ph.pacheck.app.data.ApprovedPointOfInterest
import ph.pacheck.app.data.AvailableVoucherCatalogItem
import ph.pacheck.app.data.CustomPinValidationResponse
import ph.pacheck.app.data.GpsLocationFix
import ph.pacheck.app.data.LiveMobileNotificationFeedBuilder
import ph.pacheck.app.data.MainNavTab
import ph.pacheck.app.data.MobileNotificationAction
import ph.pacheck.app.data.MobileNotificationFilter
import ph.pacheck.app.data.PaCheckAppMode
import ph.pacheck.app.data.PaCheckDomainHelpers
import ph.pacheck.app.data.PaCheckModeSwitchRules
import ph.pacheck.app.data.PaCheckUiState
import ph.pacheck.app.data.RequesterCheckRecord
import ph.pacheck.app.data.RewardRedemptionRecord
import ph.pacheck.app.data.SafetyStatusSnapshot
import ph.pacheck.app.data.ScoutAssignmentRecord
import ph.pacheck.app.data.SpotOpenTaskSummary
import ph.pacheck.app.data.StreetCoverageAndTrendsResponse
import ph.pacheck.app.data.UnlockFreshClipResponse
import ph.pacheck.app.data.UserAccountSnapshot
import ph.pacheck.app.data.extractSixDigitOtpFromSmsMessage
import ph.pacheck.app.data.isValidFcmRegistrationToken
import java.io.File

class PaCheckPolicyAndDomainInvariantTest {

  @Test
  fun normalizesPhilippineMobileFormats() {
    assertEquals("09171110001", PaCheckDomainHelpers.normalizePhilippineMobileNumber("+63 917 111 0001"))
    assertEquals("09171110001", PaCheckDomainHelpers.normalizePhilippineMobileNumber("639171110001"))
    assertEquals("09171110001", PaCheckDomainHelpers.normalizePhilippineMobileNumber("0917-111-0001"))
    assertTrue(PaCheckDomainHelpers.isValidPhilippineMobileNumber("09171110001"))
    assertFalse(PaCheckDomainHelpers.isValidPhilippineMobileNumber("08171110001"))
    assertFalse(PaCheckDomainHelpers.isValidPhilippineMobileNumber("0917111"))

    // Exact website sanitizer behavior: supports "admin" (even with trailing space/caps) in Sign-in mode only.
    assertEquals("a", PaCheckDomainHelpers.sanitizeAuthMobileOrAdminInput("A", isRegisterMode = false))
    assertEquals("admin", PaCheckDomainHelpers.sanitizeAuthMobileOrAdminInput("Admin ", isRegisterMode = false))
    assertEquals("", PaCheckDomainHelpers.sanitizeAuthMobileOrAdminInput("admin", isRegisterMode = true))
    assertEquals("09171110001", PaCheckDomainHelpers.sanitizeAuthMobileOrAdminInput("0917-111-0001", isRegisterMode = false))
  }

  @Test
  fun extractsSixDigitOtpFromSmsRetrieverBody() {
    val sms = "Your PaCheck PH verification code is 482916. Valid for 5 mins. Never share this code.\nFa+9qCX9VSu"
    assertEquals("482916", extractSixDigitOtpFromSmsMessage(sms))
    assertNull(extractSixDigitOtpFromSmsMessage("No verification code here"))
  }

  @Test
  fun blocksPrivateIdentifiersInCheckNotes() {
    assertNull(PaCheckDomainHelpers.validatePublicCheckNote("Long queue outside main entrance?"))
    assertTrue(PaCheckDomainHelpers.validatePublicCheckNote("Check plate ABC 1234 outside") != null)
    assertTrue(PaCheckDomainHelpers.validatePublicCheckNote("Call me at 09171234567") != null)
    assertTrue(PaCheckDomainHelpers.validatePublicCheckNote("Look at Blk 4 Lot 12") != null)
    assertTrue(PaCheckDomainHelpers.validatePublicCheckNote("Check if my ex is there") != null)
  }

  @Test
  fun androidManifestOmitsForbiddenPermissions() {
    val manifestFile = locateAppFile("src/main/AndroidManifest.xml")
    val manifestText = manifestFile.readText()
    val forbiddenPermissions = listOf(
      "android.permission.RECORD_AUDIO",
      "android.permission.READ_SMS",
      "android.permission.RECEIVE_SMS",
      "android.permission.ACCESS_BACKGROUND_LOCATION",
      "android.permission.READ_MEDIA_VIDEO",
      "android.permission.READ_EXTERNAL_STORAGE",
    )
    for (permission in forbiddenPermissions) {
      assertFalse(
        "Forbidden permission $permission must never be declared in AndroidManifest.xml",
        manifestText.contains(permission),
      )
    }
  }

  @Test
  fun mobileUiContainsZeroLegalStatutesOrInAppCheckoutCopy() {
    val uiRoot = locateAppFile("src/main/kotlin/ph/pacheck/app/ui")
    val uiSourceFiles = uiRoot.walkTopDown().filter { it.isFile && it.extension == "kt" }.toList()
    assertTrue("Expected UI Kotlin files to verify", uiSourceFiles.size >= 6)

    val forbiddenUiTokens = listOf(
      "RA 10173",
      "RA 4200",
      "RA 10962",
      "RA 11967",
      "RA 11934",
      "NPC Circular",
      "BSP Circular",
      "Republic Act",
      "gcash_topup",
      "Buy Check Passes",
      "GCash QR",
    )
    for (sourceFile in uiSourceFiles) {
      val content = sourceFile.readText()
      for (forbidden in forbiddenUiTokens) {
        assertFalse(
          "Forbidden legal/checkout text '$forbidden' found in ${sourceFile.name}",
          content.contains(forbidden, ignoreCase = true),
        )
      }
    }
  }

  @Test
  fun enforcesEncryptedStorageExclusionAndLicensedTileCompliance() {
    val manifestText = locateAppFile("src/main/AndroidManifest.xml").readText()
    assertTrue(manifestText.contains("android:dataExtractionRules=\"@xml/data_extraction_rules\""))

    val extractionXml = locateAppFile("src/main/res/xml/data_extraction_rules.xml").readText()
    assertTrue(extractionXml.contains("pacheck_tink_keyset_storage.xml"))
    assertTrue(extractionXml.contains("pacheck_encrypted_session_store.preferences_pb"))

    val mapScreenText = locateAppFile("src/main/kotlin/ph/pacheck/app/ui/screens/PhilippinesLiveMapScreen.kt").readText()
    assertFalse(
      "Unkeyed Esri World Imagery URL must not be hardcoded in PhilippinesLiveMapScreen.kt",
      mapScreenText.contains("server.arcgisonline.com"),
    )
  }

  @Test
  fun deserializesApiV11ExtendedPayloadsCleanly() {
    val parser = Json {
      ignoreUnknownKeys = true
      isLenient = true
      coerceInputValues = true
    }

    val accountJson = """
      {
        "authenticated": true,
        "user": {
          "user_id": 9,
          "mobile_number": "09171110001",
          "display_name": "Scout Juan",
          "check_pass_balance": 3,
          "earned_reward_points": 90,
          "preferred_scout_radius_meters": 1000
        },
        "scout_reputation": {
          "tier_label": "Reliable Street Scout",
          "reliability_percent": 96,
          "total_approved_clips": 12,
          "approved_streak_count": 3,
          "clips_completed_today": 2,
          "is_mobile_verified": true,
          "badges": ["Verified Mobile Scout", "3x Quality Streak"]
        },
        "prepaid_load_catalog": [
          {"reward_label": "Globe/Smart/DITO 50 PHP Load", "point_cost": 80, "redemption_type": "prepaid_mobile_load"}
        ],
        "saved_locations": [
          {"saved_location_id": 1, "label": "Ayala Triangle", "district_label": "Makati", "latitude": 14.5567, "longitude": 121.0234, "point_of_interest_id": 2}
        ],
        "requester_requests": [
          {
            "recon_request_id": 44,
            "point_of_interest_id": 2,
            "parent_request_id": 40,
            "location_name": "Ayala Triangle",
            "district_label": "Makati",
            "recon_tag": "queue_length",
            "request_status": "submitted",
            "has_playable_video": 1,
            "lifecycle_timeline": [{"stage": "submitted", "label": "Request submitted", "timestamp": "2026-12-07 12:00:00"}],
            "freshness": {"minutes_since_recorded": 3, "freshness_label": "Fresh • 3m ago", "freshness_tier": "fresh", "recording_distance_meters": 22}
          }
        ]
      }
    """.trimIndent()
    val parsedAccount = parser.decodeFromString(AccountActivityResponse.serializer(), accountJson)
    assertEquals(1000, parsedAccount.user?.preferredScoutRadiusMeters)
    assertEquals("Reliable Street Scout", parsedAccount.scoutReputation?.tierLabel)
    assertEquals(80, parsedAccount.prepaidLoadCatalog.first().pointCost)
    assertEquals(1, parsedAccount.savedLocations.size)
    assertEquals(40, parsedAccount.requesterRequests.first().parentRequestId)
    assertEquals(22, parsedAccount.requesterRequests.first().freshness?.recordingDistanceMeters)

    val rejectedPinJson = """
      {
        "allowed": false,
        "error": "Restricted zone",
        "restricted_zone_kind": "restricted",
        "restricted_zone_label": "Camp Aguinaldo",
        "restricted_zone_bounds": [14.60, 14.61, 121.05, 121.06],
        "nearby_alternative_spots": []
      }
    """.trimIndent()
    val parsedPin = parser.decodeFromString(CustomPinValidationResponse.serializer(), rejectedPinJson)
    assertFalse(parsedPin.allowed)
    assertEquals("Camp Aguinaldo", parsedPin.restrictedZoneLabel)

    val compareJson = """
      {
        "generated_at": "2026-12-07 12:00:00",
        "coverage_heatmap": [],
        "street_condition_trends": [],
        "comparison": {
          "spots": [
            {"point_of_interest_id": 1, "location_name": "Spot A", "district_label": "Makati", "has_recent_clip": true, "successful_checks_7d": 4},
            {"point_of_interest_id": 2, "location_name": "Spot B", "district_label": "BGC", "has_recent_clip": false, "successful_checks_7d": 0}
          ],
          "simultaneous_disclaimer": "Not simultaneous"
        }
      }
    """.trimIndent()
    val parsedCompare = parser.decodeFromString(StreetCoverageAndTrendsResponse.serializer(), compareJson)
    assertEquals(2, parsedCompare.comparison?.spots?.size)
  }

  @Test
  fun buildsLiveNotificationsForClosePinsRewardsAndSafetyWhileOffDuty() {
    val state = PaCheckUiState(
      isBootstrapping = false,
      isAuthenticated = true,
      isScoutOnDuty = false,
      currentUser = UserAccountSnapshot(
        userId = 7,
        mobileNumber = "09171110001",
        displayName = "Juan",
        checkPassBalance = 3,
        earnedRewardPoints = 55,
        scoutApprovedStreakCount = 5,
        totalApprovedClips = 5,
        preferredScoutRadiusMeters = 500,
      ),
      safetyStatus = SafetyStatusSnapshot(isCurfewActive = true, curfewStartHour = 22, curfewEndHour = 5),
      latestGpsSnapshot = GpsLocationFix(14.5547, 121.0244, 15),
      pointsOfInterest = listOf(
        ApprovedPointOfInterest(
          pointOfInterestId = 1,
          locationName = "Ayala Triangle",
          districtLabel = "Makati",
          latitude = 14.5555,
          longitude = 121.0244,
          openRequestCount = 2,
          openRequests = listOf(
            SpotOpenTaskSummary(reconRequestId = 101, reconTag = "street_flood_level", scoutRewardPoints = 15, isOwnRequest = false),
            SpotOpenTaskSummary(reconRequestId = 102, reconTag = "queue_length", scoutRewardPoints = 15, isOwnRequest = true),
          ),
        ),
        ApprovedPointOfInterest(
          pointOfInterestId = 2,
          locationName = "Cebu Pier",
          districtLabel = "Cebu",
          latitude = 10.3157,
          longitude = 123.8854,
          openRequestCount = 1,
          openRequests = listOf(
            SpotOpenTaskSummary(reconRequestId = 103, reconTag = "road_traffic", scoutRewardPoints = 15, isOwnRequest = false),
          ),
        ),
      ),
      requesterRequests = listOf(
        RequesterCheckRecord(
          reconRequestId = 201,
          pointOfInterestId = 1,
          locationName = "Ayala Triangle",
          requestStatus = "submitted",
          hasPlayableVideo = 1,
          scoutQuickVerdict = "Short (<10)",
        ),
      ),
      rewardRedemptions = listOf(
        RewardRedemptionRecord(
          redemptionId = 88,
          rewardLabel = "GrabFood 50 PHP eGC",
          pointCost = 50,
          recipientMobileNumber = "09171110001",
          fulfillmentStatus = "fulfilled",
          voucherCode = "PCPH-50-OK",
        ),
      ),
      availableEgcCatalog = listOf(
        AvailableVoucherCatalogItem(rewardLabel = "Coffee 50 PHP eGC", pointCost = 50, availableCodeCount = 3),
      ),
      accountLedgerEntries = listOf(
        AccountLedgerEntry(ledgerEntryId = 900, bucketType = "scout_reward_points", entryType = "scout_clip_reward", amountDelta = 15, createdAt = "2026-12-07 22:00:00"),
      ),
    )

    val feed = LiveMobileNotificationFeedBuilder.buildFeed(state)
    val closePins = LiveMobileNotificationFeedBuilder.filterFeed(feed, MobileNotificationFilter.CLOSE_PIN)
    assertEquals(1, closePins.size)
    assertEquals("close_pin:101", closePins.first().notificationId)

    val rewards = LiveMobileNotificationFeedBuilder.filterFeed(feed, MobileNotificationFilter.REWARD)
    assertTrue(rewards.any { it.notificationId == "reward_fulfilled:88" })
    assertTrue(rewards.any { it.notificationId == "reward_ready:egc:50" })
    assertTrue(rewards.any { it.notificationId == "reward_streak:5" })
    assertTrue(rewards.any { it.notificationId == "ledger:900" })

    val more = LiveMobileNotificationFeedBuilder.filterFeed(feed, MobileNotificationFilter.MORE)
    assertTrue(more.any { it.notificationId == "clip_ready:201" && it.action == MobileNotificationAction.WATCH_CLIP })
    assertTrue(more.any { it.notificationId == "safety:curfew:22_5" })

    val noGpsFeed = LiveMobileNotificationFeedBuilder.buildFeed(state.copy(latestGpsSnapshot = null))
    assertTrue(noGpsFeed.any { it.action == MobileNotificationAction.ENABLE_LOCATION })
  }

  @Test
  fun deserializesPaidClipUnlockPayloadsAndFormatsRoyaltyNotifications() {
    val parser = Json {
      ignoreUnknownKeys = true
      isLenient = true
      coerceInputValues = true
    }

    val accountWithUnlockedJson = """
      {
        "authenticated": true,
        "user": {
          "user_id": 12,
          "mobile_number": "09171110002",
          "display_name": "Buyer B",
          "check_pass_balance": 2,
          "earned_reward_points": 30
        },
        "unlocked_clips": [
          {
            "recon_request_id": 77,
            "point_of_interest_id": 3,
            "claimed_by_scout_id": 5,
            "location_name": "Mahabang Parang Road",
            "district_label": "Binangonan",
            "recon_tag": "store_open_status",
            "scout_quick_verdict": "Open",
            "request_status": "approved",
            "unlocked_at": "2026-12-10 11:20:00",
            "pass_cost_count": 1,
            "has_playable_video": 1
          }
        ]
      }
    """.trimIndent()
    val parsedAccount = parser.decodeFromString(AccountActivityResponse.serializer(), accountWithUnlockedJson)
    assertEquals(1, parsedAccount.unlockedClips.size)
    assertEquals("Open", parsedAccount.unlockedClips.first().scoutQuickVerdict)
    assertEquals(1, parsedAccount.unlockedClips.first().hasPlayableVideo)

    val customPinWithFreshJson = """
      {
        "allowed": true,
        "latitude": 14.4648,
        "longitude": 121.1929,
        "location_name": "Mahabang Parang Road",
        "district_label": "Binangonan",
        "fresh_sighting": {
          "recon_request_id": 77,
          "location_name": "Mahabang Parang Road",
          "recon_tag": "store_open_status",
          "scout_quick_verdict": "Unlock clip to view",
          "is_verdict_locked": true,
          "minutes_ago": 2,
          "can_watch_video": false,
          "already_unlocked": false,
          "can_unlock_for_pass": true,
          "unlock_pass_cost": 1
        }
      }
    """.trimIndent()
    val parsedPin = parser.decodeFromString(CustomPinValidationResponse.serializer(), customPinWithFreshJson)
    assertTrue(parsedPin.allowed)
    assertTrue(parsedPin.freshSighting?.isVerdictLocked == true)
    assertTrue(parsedPin.freshSighting?.canUnlockForPass == true)
    assertFalse(parsedPin.freshSighting?.canWatchVideo == true)

    val unlockResponseJson = """
      {
        "status": "unlocked",
        "recon_request_id": 77,
        "location_name": "Mahabang Parang Road",
        "district_label": "Binangonan",
        "recon_tag": "store_open_status",
        "scout_quick_verdict": "Open",
        "charged_passes": 1,
        "scout_reward_points_awarded": 15,
        "buyer_check_pass_balance": 2,
        "message": "Clip unlocked for 1 Check Pass. Scout earned +15 reward points."
      }
    """.trimIndent()
    val parsedUnlock = parser.decodeFromString(UnlockFreshClipResponse.serializer(), unlockResponseJson)
    assertEquals("unlocked", parsedUnlock.status)
    assertEquals(15, parsedUnlock.scoutRewardPointsAwarded)
    assertEquals(2, parsedUnlock.buyerCheckPassBalance)

    val scoutState = PaCheckUiState(
      isBootstrapping = false,
      isAuthenticated = true,
      currentUser = UserAccountSnapshot(userId = 5, mobileNumber = "09172220002", displayName = "Scout A", earnedRewardPoints = 30),
      accountLedgerEntries = listOf(
        AccountLedgerEntry(
          ledgerEntryId = 905,
          bucketType = "scout_reward_points",
          entryType = "scout_clip_reward",
          amountDelta = 15,
          relatedReconRequestId = 77,
          externalPaymentReference = "clip_unlock_royalty",
          createdAt = "2026-12-10 11:20:00",
        ),
      ),
    )
    val rewardNotifications = LiveMobileNotificationFeedBuilder.filterFeed(
      LiveMobileNotificationFeedBuilder.buildFeed(scoutState),
      MobileNotificationFilter.REWARD,
    )
    assertTrue(rewardNotifications.any { it.title == "Clip unlock reward (+15 pts)" })
  }

  @Test
  fun enforcesStrictRequesterAndScoutModeSwitchInvariants() {
    val activeClaimAssignment = ScoutAssignmentRecord(
      reconRequestId = 501,
      locationName = "BGC High Street",
      requestStatus = "claimed",
    )
    val processingAssignment = ScoutAssignmentRecord(
      reconRequestId = 502,
      locationName = "Ayala Triangle",
      requestStatus = "processing_video",
    )
    val completedAssignment = ScoutAssignmentRecord(
      reconRequestId = 503,
      locationName = "Ortigas Center",
      requestStatus = "approved",
    )

    assertTrue(PaCheckModeSwitchRules.hasActiveScoutClaim(listOf(activeClaimAssignment)))
    assertTrue(PaCheckModeSwitchRules.hasActiveScoutClaim(listOf(processingAssignment)))
    assertFalse(PaCheckModeSwitchRules.hasActiveScoutClaim(listOf(completedAssignment)))

    // Active claimed or processing_video assignment blocks Scout -> Requester switch.
    assertTrue(
      PaCheckModeSwitchRules.findSwitchToRequesterBlockReason(
        scoutAssignments = listOf(activeClaimAssignment),
        hasPendingRetryUpload = false,
      ) != null,
    )
    assertTrue(
      PaCheckModeSwitchRules.findSwitchToRequesterBlockReason(
        scoutAssignments = listOf(processingAssignment),
        hasPendingRetryUpload = false,
      ) != null,
    )

    // Pending offline clip upload blocks Scout -> Requester switch even with no active claim.
    assertTrue(
      PaCheckModeSwitchRules.findSwitchToRequesterBlockReason(
        scoutAssignments = listOf(completedAssignment),
        hasPendingRetryUpload = true,
      ) != null,
    )

    // Clean Scout with no active claim and no pending retry upload may switch back to Requester.
    assertNull(
      PaCheckModeSwitchRules.findSwitchToRequesterBlockReason(
        scoutAssignments = listOf(completedAssignment),
        hasPendingRetryUpload = false,
      ),
    )

    // Strict role-specific tab separation and backend duty flag sync.
    assertEquals(PaCheckAppMode.SCOUT, PaCheckModeSwitchRules.resolveModeFromBackendDutyFlag(true))
    assertEquals(PaCheckAppMode.REQUESTER, PaCheckModeSwitchRules.resolveModeFromBackendDutyFlag(false))
    assertEquals(MainNavTab.CHECK, PaCheckModeSwitchRules.homeTabForMode(PaCheckAppMode.REQUESTER))
    assertEquals(MainNavTab.EARN, PaCheckModeSwitchRules.homeTabForMode(PaCheckAppMode.SCOUT))

    assertEquals(MainNavTab.CHECK, PaCheckModeSwitchRules.resolveAllowedTabForMode(PaCheckAppMode.REQUESTER, MainNavTab.EARN))
    assertEquals(MainNavTab.REWARDS, PaCheckModeSwitchRules.resolveAllowedTabForMode(PaCheckAppMode.REQUESTER, MainNavTab.REWARDS))
    assertEquals(MainNavTab.ACCOUNT, PaCheckModeSwitchRules.resolveAllowedTabForMode(PaCheckAppMode.REQUESTER, MainNavTab.ACCOUNT))

    assertEquals(MainNavTab.EARN, PaCheckModeSwitchRules.resolveAllowedTabForMode(PaCheckAppMode.SCOUT, MainNavTab.CHECK))
    assertEquals(MainNavTab.REWARDS, PaCheckModeSwitchRules.resolveAllowedTabForMode(PaCheckAppMode.SCOUT, MainNavTab.REWARDS))
    assertEquals(MainNavTab.ACCOUNT, PaCheckModeSwitchRules.resolveAllowedTabForMode(PaCheckAppMode.SCOUT, MainNavTab.ACCOUNT))

    // Non-blocking Ready-Clip Banner counts only playable clips.
    val requesterClips = listOf(
      RequesterCheckRecord(reconRequestId = 1, requestStatus = "submitted", hasPlayableVideo = 1),
      RequesterCheckRecord(reconRequestId = 2, requestStatus = "open", hasPlayableVideo = 0),
      RequesterCheckRecord(reconRequestId = 3, requestStatus = "approved", hasPlayableVideo = 1),
    )
    assertEquals(2, PaCheckModeSwitchRules.findReadyRequesterClipCount(requesterClips))

    // One-time-per-mode popup modal rules: show once per unseen mode, never re-show once seen.
    assertTrue(
      PaCheckModeSwitchRules.shouldShowModePopupModal(
        targetMode = PaCheckAppMode.SCOUT,
        hasSeenScoutModeModal = false,
        hasSeenRequesterModeModal = false,
      ),
    )
    assertFalse(
      PaCheckModeSwitchRules.shouldShowModePopupModal(
        targetMode = PaCheckAppMode.SCOUT,
        hasSeenScoutModeModal = true,
        hasSeenRequesterModeModal = false,
      ),
    )
    assertTrue(
      PaCheckModeSwitchRules.shouldShowModePopupModal(
        targetMode = PaCheckAppMode.REQUESTER,
        hasSeenScoutModeModal = true,
        hasSeenRequesterModeModal = false,
      ),
    )
    assertFalse(
      PaCheckModeSwitchRules.shouldShowModePopupModal(
        targetMode = PaCheckAppMode.REQUESTER,
        hasSeenScoutModeModal = true,
        hasSeenRequesterModeModal = true,
      ),
    )

    // Popup modal must close manually via X button / BackHandler without tap-to-skip copy.
    val modalOverlaySource = locateAppFile("src/main/kotlin/ph/pacheck/app/ui/components/ModeSwitcherAndTransitionOverlay.kt").readText()
    assertTrue(modalOverlaySource.contains("Icons.Default.Close"))
    assertTrue(modalOverlaySource.contains("contentDescription = \"Close\""))
    assertTrue(modalOverlaySource.contains("BackHandler(enabled = true)"))
    assertFalse(modalOverlaySource.contains("Tap anywhere to skip"))
  }

  @Test
  fun validatesFcmPushRegistrationTokensAndServiceDeclaration() {
    assertFalse(isValidFcmRegistrationToken(null))
    assertFalse(isValidFcmRegistrationToken(""))
    assertFalse(isValidFcmRegistrationToken("too_short"))
    assertTrue(isValidFcmRegistrationToken("fcm_sample_token_0123456789abcdef"))
    assertFalse(isValidFcmRegistrationToken("a".repeat(513)))

    val manifestText = locateAppFile("src/main/AndroidManifest.xml").readText()
    assertTrue(manifestText.contains("android:name=\".data.PaCheckFirebaseMessagingService\""))
    assertTrue(manifestText.contains("com.google.firebase.MESSAGING_EVENT"))
  }

  private fun locateAppFile(relativePath: String): File {
    val direct = File(relativePath)
    if (direct.exists()) return direct
    val fromRoot = File("app/$relativePath")
    if (fromRoot.exists()) return fromRoot
    throw AssertionError("Could not locate $relativePath from working dir ${File(".").absolutePath}")
  }
}
