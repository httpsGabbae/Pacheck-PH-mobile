package ph.pacheck.app.data

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.google.firebase.messaging.FirebaseMessagingService
import com.google.firebase.messaging.RemoteMessage
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import ph.pacheck.app.PaCheckMobileActivity
import ph.pacheck.app.R

fun isValidFcmRegistrationToken(rawToken: String?): Boolean {
  val trimmed = rawToken?.trim().orEmpty()
  return trimmed.length in 20..512
}

/**
 * Receives Firebase Cloud Messaging background alerts for nearby street checks
 * and syncs refreshed FCM tokens to /api/register_mobile_push_token.php when signed in.
 */
class PaCheckFirebaseMessagingService : FirebaseMessagingService() {

  private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

  override fun onNewToken(token: String) {
    super.onNewToken(token)
    if (!isValidFcmRegistrationToken(token)) return
    serviceScope.launch {
      val sessionStorage = EncryptedMobileSessionStorage(applicationContext)
      sessionStorage.saveFcmRegistrationToken(token)
      val savedAuthTokens = sessionStorage.loadAuthTokens() ?: return@launch
      val apiClient = PaCheckBackendApiClient(sessionStorage)
      apiClient.setInMemoryTokens(savedAuthTokens)
      runCatching { apiClient.registerMobilePushToken(token) }
    }
  }

  override fun onMessageReceived(remoteMessage: RemoteMessage) {
    super.onMessageReceived(remoteMessage)
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
      val granted = ContextCompat.checkSelfPermission(
        this,
        Manifest.permission.POST_NOTIFICATIONS,
      ) == PackageManager.PERMISSION_GRANTED
      if (!granted) return
    }

    val reconRequestId = remoteMessage.data["recon_request_id"]?.toIntOrNull() ?: 0
    val locationName = remoteMessage.data["location_name"]?.trim().orEmpty()
    val notificationTitle = remoteMessage.notification?.title?.takeIf { it.isNotBlank() }
      ?: "Nearby street check (+15 pts)"
    val notificationBody = remoteMessage.notification?.body?.takeIf { it.isNotBlank() }
      ?: if (locationName.isNotEmpty()) "$locationName is open for a 3-second check." else "Tap to view nearby checks."

    ensureNotificationChannel()

    val launchIntent = Intent(this, PaCheckMobileActivity::class.java).apply {
      flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
      if (reconRequestId > 0) {
        putExtra("recon_request_id", reconRequestId)
      }
    }
    val notificationId = if (reconRequestId > 0) reconRequestId else System.currentTimeMillis().toInt()
    val pendingIntent = PendingIntent.getActivity(
      this,
      notificationId,
      launchIntent,
      PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
    )

    val notification = NotificationCompat.Builder(this, CHANNEL_ID)
      .setSmallIcon(R.drawable.pacheck_pin_mark)
      .setContentTitle(notificationTitle)
      .setContentText(notificationBody)
      .setPriority(NotificationCompat.PRIORITY_HIGH)
      .setAutoCancel(true)
      .setContentIntent(pendingIntent)
      .build()

    NotificationManagerCompat.from(this).notify(notificationId, notification)
  }

  private fun ensureNotificationChannel() {
    val channel = NotificationChannel(
      CHANNEL_ID,
      "Nearby Scout Checks",
      NotificationManager.IMPORTANCE_HIGH,
    ).apply {
      description = "Alerts when a nearby street check opens."
    }
    val manager = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
    manager.createNotificationChannel(channel)
  }

  companion object {
    const val CHANNEL_ID = "pacheck_scout_nearby_checks"
  }
}
