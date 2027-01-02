package ph.pacheck.app.data

import android.content.Context
import android.util.Base64
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.google.crypto.tink.Aead
import com.google.crypto.tink.KeyTemplates
import com.google.crypto.tink.RegistryConfiguration
import com.google.crypto.tink.aead.AeadConfig
import com.google.crypto.tink.integration.android.AndroidKeysetManager
import kotlinx.coroutines.flow.first
import java.nio.charset.StandardCharsets
import java.security.KeyStore

private val Context.pacheckSecurePreferencesStore by preferencesDataStore(name = "pacheck_encrypted_session_store")

data class StoredAppPreferences(
  val isDarkTheme: Boolean = false,
  val isTaglishLanguage: Boolean = false,
  val isSatelliteMap: Boolean = false,
  val hasAcceptedLocationDisclosure: Boolean = false,
  val hasAcceptedCommunityGuidelines: Boolean = false,
  val readNotificationIds: Set<String> = emptySet(),
  val hasSeenScoutModeModal: Boolean = false,
  val hasSeenRequesterModeModal: Boolean = false,
  val fcmRegistrationToken: String = "",
)

/**
 * Replaces deprecated EncryptedSharedPreferences with Jetpack DataStore Preferences
 * encrypted by Google Tink AEAD backed by Android Keystore.
 */
class EncryptedMobileSessionStorage(private val applicationContext: Context) {

  private val encryptedAccessTokenKey = stringPreferencesKey("encrypted_access_token")
  private val encryptedRefreshTokenKey = stringPreferencesKey("encrypted_refresh_token")
  private val darkThemeKey = booleanPreferencesKey("is_dark_theme")
  private val taglishLanguageKey = booleanPreferencesKey("is_taglish_language")
  private val satelliteMapKey = booleanPreferencesKey("is_satellite_map_default")
  private val locationDisclosureAcceptedKey = booleanPreferencesKey("location_disclosure_accepted")
  private val communityGuidelinesAcceptedKey = booleanPreferencesKey("community_guidelines_accepted")
  private val readNotificationIdsKey = stringSetPreferencesKey("read_notification_ids")
  private val seenModeModalScoutKey = booleanPreferencesKey("seen_mode_modal_scout")
  private val seenModeModalRequesterKey = booleanPreferencesKey("seen_mode_modal_requester")
  private val encryptedFcmTokenKey = stringPreferencesKey("encrypted_fcm_registration_token")

  private val aeadCipher: Aead by lazy { initializeKeystoreBackedAead() }

  private fun initializeKeystoreBackedAead(): Aead {
    AeadConfig.register()
    return try {
      buildKeysetManager().keysetHandle.getPrimitive(RegistryConfiguration.get(), Aead::class.java)
    } catch (_: Exception) {
      applicationContext.getSharedPreferences(TINK_KEYSET_PREFS_NAME, Context.MODE_PRIVATE).edit().clear().commit()
      runCatching {
        val keyStore = KeyStore.getInstance("AndroidKeyStore")
        keyStore.load(null)
        if (keyStore.containsAlias(MASTER_KEY_ALIAS)) {
          keyStore.deleteEntry(MASTER_KEY_ALIAS)
        }
      }
      buildKeysetManager().keysetHandle.getPrimitive(RegistryConfiguration.get(), Aead::class.java)
    }
  }

  private fun buildKeysetManager(): AndroidKeysetManager {
    return AndroidKeysetManager.Builder()
      .withSharedPref(applicationContext, TINK_KEYSET_NAME, TINK_KEYSET_PREFS_NAME)
      .withKeyTemplate(KeyTemplates.get("AES256_GCM"))
      .withMasterKeyUri("android-keystore://$MASTER_KEY_ALIAS")
      .build()
  }

  private fun encryptSecretValue(plainText: String, associatedContext: String): String {
    if (plainText.isEmpty()) return ""
    val cipherBytes = aeadCipher.encrypt(
      plainText.toByteArray(StandardCharsets.UTF_8),
      associatedContext.toByteArray(StandardCharsets.UTF_8),
    )
    return Base64.encodeToString(cipherBytes, Base64.NO_WRAP)
  }

  private fun decryptSecretValue(encodedCipherText: String?, associatedContext: String): String {
    if (encodedCipherText.isNullOrEmpty()) return ""
    return try {
      val cipherBytes = Base64.decode(encodedCipherText, Base64.NO_WRAP)
      val plainBytes = aeadCipher.decrypt(cipherBytes, associatedContext.toByteArray(StandardCharsets.UTF_8))
      String(plainBytes, StandardCharsets.UTF_8)
    } catch (_: Exception) {
      ""
    }
  }

  suspend fun loadAuthTokens(): MobileAuthTokenPair? {
    val prefs = applicationContext.pacheckSecurePreferencesStore.data.first()
    val access = decryptSecretValue(prefs[encryptedAccessTokenKey], "access_token")
    val refresh = decryptSecretValue(prefs[encryptedRefreshTokenKey], "refresh_token")
    return if (access.isNotEmpty()) MobileAuthTokenPair(accessToken = access, refreshToken = refresh) else null
  }

  suspend fun saveAuthTokens(tokens: MobileAuthTokenPair) {
    applicationContext.pacheckSecurePreferencesStore.edit { prefs ->
      prefs[encryptedAccessTokenKey] = encryptSecretValue(tokens.accessToken, "access_token")
      prefs[encryptedRefreshTokenKey] = encryptSecretValue(tokens.refreshToken, "refresh_token")
    }
  }

  suspend fun clearAuthTokens() {
    applicationContext.pacheckSecurePreferencesStore.edit { prefs ->
      prefs.remove(encryptedAccessTokenKey)
      prefs.remove(encryptedRefreshTokenKey)
    }
  }

  suspend fun saveFcmRegistrationToken(fcmToken: String) {
    applicationContext.pacheckSecurePreferencesStore.edit { prefs ->
      if (fcmToken.isBlank()) {
        prefs.remove(encryptedFcmTokenKey)
      } else {
        prefs[encryptedFcmTokenKey] = encryptSecretValue(fcmToken.trim(), "fcm_registration_token")
      }
    }
  }

  suspend fun loadFcmRegistrationToken(): String {
    val prefs = applicationContext.pacheckSecurePreferencesStore.data.first()
    return decryptSecretValue(prefs[encryptedFcmTokenKey], "fcm_registration_token")
  }

  suspend fun loadPreferences(): StoredAppPreferences {
    val prefs = applicationContext.pacheckSecurePreferencesStore.data.first()
    return StoredAppPreferences(
      isDarkTheme = prefs[darkThemeKey] ?: false,
      isTaglishLanguage = prefs[taglishLanguageKey] ?: false,
      isSatelliteMap = prefs[satelliteMapKey] ?: false,
      hasAcceptedLocationDisclosure = prefs[locationDisclosureAcceptedKey] ?: false,
      hasAcceptedCommunityGuidelines = prefs[communityGuidelinesAcceptedKey] ?: false,
      readNotificationIds = prefs[readNotificationIdsKey].orEmpty(),
      hasSeenScoutModeModal = prefs[seenModeModalScoutKey] ?: false,
      hasSeenRequesterModeModal = prefs[seenModeModalRequesterKey] ?: false,
      fcmRegistrationToken = decryptSecretValue(prefs[encryptedFcmTokenKey], "fcm_registration_token"),
    )
  }

  suspend fun savePreferences(preferences: StoredAppPreferences) {
    applicationContext.pacheckSecurePreferencesStore.edit { prefs ->
      prefs[darkThemeKey] = preferences.isDarkTheme
      prefs[taglishLanguageKey] = preferences.isTaglishLanguage
      prefs[satelliteMapKey] = preferences.isSatelliteMap
      prefs[locationDisclosureAcceptedKey] = preferences.hasAcceptedLocationDisclosure
      prefs[communityGuidelinesAcceptedKey] = preferences.hasAcceptedCommunityGuidelines
      prefs[readNotificationIdsKey] = preferences.readNotificationIds.take(200).toSet()
      prefs[seenModeModalScoutKey] = preferences.hasSeenScoutModeModal
      prefs[seenModeModalRequesterKey] = preferences.hasSeenRequesterModeModal
    }
  }

  companion object {
    private const val TINK_KEYSET_NAME = "pacheck_session_keyset"
    private const val TINK_KEYSET_PREFS_NAME = "pacheck_tink_keyset_storage"
    private const val MASTER_KEY_ALIAS = "pacheck_ph_session_master_key"
  }
}
