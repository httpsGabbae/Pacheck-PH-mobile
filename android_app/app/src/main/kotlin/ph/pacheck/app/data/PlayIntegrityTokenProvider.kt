package ph.pacheck.app.data

import android.content.Context
import com.google.android.play.core.integrity.IntegrityManagerFactory
import com.google.android.play.core.integrity.StandardIntegrityManager
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import ph.pacheck.app.BuildConfig
import java.security.MessageDigest
import kotlin.coroutines.resume

/**
 * Fetches a Google Play Integrity Standard token bound to the normalized mobile number
 * and 1-minute bucket before SMS OTP dispatch. Reuses a warmed-up token provider per session.
 */
class PlayIntegrityTokenProvider(private val context: Context) {

  private val prepareMutex = Mutex()
  private var warmedProvider: StandardIntegrityManager.StandardIntegrityTokenProvider? = null

  suspend fun requestIntegrityTokenOrEmpty(normalizedMobileNumber: String): String {
    val cloudProjectNumber = BuildConfig.PLAY_INTEGRITY_CLOUD_PROJECT_NUMBER.toLongOrNull()
      ?: return ""

    return try {
      val tokenProvider = getOrPrepareTokenProvider(cloudProjectNumber) ?: return ""
      val minuteBucket = System.currentTimeMillis() / 60_000L
      val hashInput = "pacheck_otp:$normalizedMobileNumber:$minuteBucket"
      val requestHashBytes = MessageDigest.getInstance("SHA-256").digest(hashInput.toByteArray())
      val requestHashHex = requestHashBytes.joinToString("") { "%02x".format(it) }

      suspendCancellableCoroutine { continuation ->
        val tokenRequest = StandardIntegrityManager.StandardIntegrityTokenRequest.builder()
          .setRequestHash(requestHashHex)
          .build()
        tokenProvider.request(tokenRequest)
          .addOnSuccessListener { response -> if (continuation.isActive) continuation.resume(response.token()) }
          .addOnFailureListener { if (continuation.isActive) continuation.resume("") }
      }
    } catch (_: Exception) {
      ""
    }
  }

  private suspend fun getOrPrepareTokenProvider(
    cloudProjectNumber: Long,
  ): StandardIntegrityManager.StandardIntegrityTokenProvider? = prepareMutex.withLock {
    warmedProvider?.let { return it }
    val standardManager = IntegrityManagerFactory.createStandard(context)
    val prepared = suspendCancellableCoroutine<StandardIntegrityManager.StandardIntegrityTokenProvider?> { continuation ->
      val prepareRequest = StandardIntegrityManager.PrepareIntegrityTokenRequest.builder()
        .setCloudProjectNumber(cloudProjectNumber)
        .build()
      standardManager.prepareIntegrityToken(prepareRequest)
        .addOnSuccessListener { provider -> if (continuation.isActive) continuation.resume(provider) }
        .addOnFailureListener { if (continuation.isActive) continuation.resume(null) }
    }
    warmedProvider = prepared
    prepared
  }
}
