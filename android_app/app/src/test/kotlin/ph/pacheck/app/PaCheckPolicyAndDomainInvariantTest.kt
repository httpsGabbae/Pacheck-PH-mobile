package ph.pacheck.app

import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import ph.pacheck.app.data.AccountActivityResponse
import ph.pacheck.app.data.CustomPinValidationResponse
import ph.pacheck.app.data.PaCheckDomainHelpers
import ph.pacheck.app.data.StreetCoverageAndTrendsResponse
import ph.pacheck.app.data.extractSixDigitOtpFromSmsMessage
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

  private fun locateAppFile(relativePath: String): File {
    val direct = File(relativePath)
    if (direct.exists()) return direct
    val fromRoot = File("app/$relativePath")
    if (fromRoot.exists()) return fromRoot
    throw AssertionError("Could not locate $relativePath from working dir ${File(".").absolutePath}")
  }
}
