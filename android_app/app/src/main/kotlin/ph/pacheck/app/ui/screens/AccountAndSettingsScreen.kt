package ph.pacheck.app.ui.screens

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.ui.platform.LocalContext
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import ph.pacheck.app.BuildConfig
import ph.pacheck.app.data.PaCheckAppMode
import ph.pacheck.app.data.PaCheckModeSwitchRules
import ph.pacheck.app.data.PaCheckUiState
import ph.pacheck.app.ui.components.SlidingRoleModeSwitcherPill

@Composable
fun AccountAndSettingsScreen(
  uiState: PaCheckUiState,
  onRequestSwitchMode: (PaCheckAppMode) -> Unit,
  onToggleDarkTheme: (Boolean) -> Unit,
  onToggleTaglish: (Boolean) -> Unit,
  onToggleSatelliteDefault: (Boolean) -> Unit,
  onToggleCoarseHeatPresence: (Boolean) -> Unit,
  onUpdateDisplayName: (String) -> Unit,
  onChangePassword: (currentPassword: String, newPassword: String) -> Unit,
  onSuggestOutdoorSpot: (name: String, district: String, note: String) -> Unit,
  onUnblockContributor: (Int) -> Unit,
  onDeleteAccount: (confirmationText: String, currentPassword: String) -> Unit,
  onSignOut: () -> Unit,
) {
  val user = uiState.currentUser
  val context = LocalContext.current
  val isSatelliteAvailable = remember { BuildConfig.SATELLITE_TILE_URL_TEMPLATE.isNotBlank() }
  var showEditNameDialog by remember { mutableStateOf(false) }
  var showPasswordDialog by remember { mutableStateOf(false) }
  var showSuggestSpotDialog by remember { mutableStateOf(false) }
  var showGuidelinesDialog by remember { mutableStateOf(false) }
  var showDeleteAccountDialog by remember { mutableStateOf(false) }

  if (showEditNameDialog) {
    var nameInput by remember { mutableStateOf(user?.displayName.orEmpty()) }
    AlertDialog(
      onDismissRequest = { showEditNameDialog = false },
      title = { Text("Edit Display Name") },
      text = {
        OutlinedTextField(
          value = nameInput,
          onValueChange = { nameInput = it.take(60) },
          label = { Text("Display Name") },
          singleLine = true,
          modifier = Modifier.fillMaxWidth(),
        )
      },
      confirmButton = {
        Button(
          onClick = {
            showEditNameDialog = false
            onUpdateDisplayName(nameInput)
          },
          enabled = nameInput.trim().length >= 2,
        ) { Text("Save") }
      },
      dismissButton = {
        TextButton(onClick = { showEditNameDialog = false }) { Text("Cancel") }
      },
    )
  }

  if (showPasswordDialog) {
    var currentPw by remember { mutableStateOf("") }
    var newPw by remember { mutableStateOf("") }
    AlertDialog(
      onDismissRequest = { showPasswordDialog = false },
      title = { Text("Change Password") },
      text = {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
          OutlinedTextField(
            value = currentPw,
            onValueChange = { currentPw = it },
            label = { Text("Current Password") },
            visualTransformation = PasswordVisualTransformation(),
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
          )
          OutlinedTextField(
            value = newPw,
            onValueChange = { newPw = it.take(72) },
            label = { Text("New Password (6–72 characters)") },
            visualTransformation = PasswordVisualTransformation(),
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
          )
        }
      },
      confirmButton = {
        Button(
          onClick = {
            showPasswordDialog = false
            onChangePassword(currentPw, newPw)
          },
          enabled = currentPw.isNotEmpty() && newPw.length in 6..72,
        ) { Text("Update") }
      },
      dismissButton = {
        TextButton(onClick = { showPasswordDialog = false }) { Text("Cancel") }
      },
    )
  }

  if (showSuggestSpotDialog) {
    var spotName by remember { mutableStateOf("") }
    var districtName by remember { mutableStateOf("") }
    var vantageNote by remember { mutableStateOf("Film from the public sidewalk or entrance outside.") }
    AlertDialog(
      onDismissRequest = { showSuggestSpotDialog = false },
      title = { Text("Suggest Public Spot") },
      text = {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
          OutlinedTextField(
            value = spotName,
            onValueChange = { spotName = it.take(90) },
            label = { Text("Spot Name") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
          )
          OutlinedTextField(
            value = districtName,
            onValueChange = { districtName = it.take(60) },
            label = { Text("City or District") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
          )
          OutlinedTextField(
            value = vantageNote,
            onValueChange = { vantageNote = it.take(140) },
            label = { Text("Where to stand safely") },
            modifier = Modifier.fillMaxWidth(),
          )
        }
      },
      confirmButton = {
        Button(
          onClick = {
            showSuggestSpotDialog = false
            onSuggestOutdoorSpot(spotName, districtName, vantageNote)
          },
          enabled = spotName.trim().length >= 4 && districtName.trim().length >= 2 && vantageNote.trim().length >= 10,
        ) { Text("Submit") }
      },
      dismissButton = {
        TextButton(onClick = { showSuggestSpotDialog = false }) { Text("Cancel") }
      },
    )
  }

  if (showGuidelinesDialog) {
    AlertDialog(
      onDismissRequest = { showGuidelinesDialog = false },
      title = { Text("Community & Privacy Guide") },
      text = {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
          Text("• Film public streets, queues, roads, and open storefronts only—never private homes, schools, hospitals, or restricted areas.")
          Text("• Every clip is silent, lasts 3 seconds, blurs faces automatically on your phone, and auto-deletes after 24 hours.")
          Text("• If a security guard asks you to stop filming, tap 'Guard asked me to stop' to cancel safely with zero penalty.")
          Text("• You can report any clip or block any contributor directly from the video player.")
          Text("• You can permanently delete your account and personal data anytime from this Account screen.")
        }
      },
      confirmButton = {
        Button(onClick = { showGuidelinesDialog = false }) { Text("Got it") }
      },
    )
  }

  if (showDeleteAccountDialog) {
    var confirmationInput by remember { mutableStateOf("") }
    var currentPasswordInput by remember { mutableStateOf("") }
    val requiresPassword = user?.mobileVerifiedAt.isNullOrBlank()
    AlertDialog(
      onDismissRequest = { showDeleteAccountDialog = false },
      title = { Text("Delete Account Permanently") },
      text = {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
          Text(
            "This permanently deletes your profile, mobile number, active sessions, and saved clips. Remaining Check Passes and Scout Points cannot be recovered.",
            style = MaterialTheme.typography.bodySmall,
          )
          OutlinedTextField(
            value = confirmationInput,
            onValueChange = { confirmationInput = it.take(12) },
            label = { Text("Type DELETE to confirm") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
          )
          if (requiresPassword) {
            OutlinedTextField(
              value = currentPasswordInput,
              onValueChange = { currentPasswordInput = it },
              label = { Text("Current Password") },
              visualTransformation = PasswordVisualTransformation(),
              singleLine = true,
              modifier = Modifier.fillMaxWidth(),
            )
          }
        }
      },
      confirmButton = {
        Button(
          onClick = {
            showDeleteAccountDialog = false
            onDeleteAccount(confirmationInput, currentPasswordInput)
          },
          enabled = confirmationInput.trim().equals("DELETE", ignoreCase = true)
            && (!requiresPassword || currentPasswordInput.isNotEmpty()),
          colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
        ) { Text("Delete Permanently") }
      },
      dismissButton = {
        TextButton(onClick = { showDeleteAccountDialog = false }) { Text("Cancel") }
      },
    )
  }

  Column(
    modifier = Modifier
      .fillMaxSize()
      .statusBarsPadding()
      .verticalScroll(rememberScrollState())
      .padding(horizontal = 16.dp, vertical = 14.dp),
    verticalArrangement = Arrangement.spacedBy(14.dp),
  ) {
    Text(
      text = if (uiState.isTaglishLanguage) "Account at Settings" else "Account & Settings",
      style = MaterialTheme.typography.headlineSmall,
      modifier = Modifier.padding(end = 56.dp),
    )

    if (!uiState.errorBannerMessage.isNullOrBlank()) {
      Surface(color = MaterialTheme.colorScheme.error.copy(alpha = 0.14f), shape = RoundedCornerShape(12.dp), modifier = Modifier.fillMaxWidth()) {
        Text(uiState.errorBannerMessage, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(12.dp))
      }
    }
    if (!uiState.statusBannerMessage.isNullOrBlank()) {
      Surface(color = MaterialTheme.colorScheme.primaryContainer, shape = RoundedCornerShape(12.dp), modifier = Modifier.fillMaxWidth()) {
        Text(uiState.statusBannerMessage, color = MaterialTheme.colorScheme.onPrimaryContainer, style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(12.dp))
      }
    }

    Card(
      shape = RoundedCornerShape(18.dp),
      colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
      modifier = Modifier.fillMaxWidth(),
    ) {
      Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(user?.displayName ?: "PaCheck User", style = MaterialTheme.typography.titleLarge)
        Text(
          text = buildString {
            append(user?.mobileNumber.orEmpty())
            if (!user?.mobileVerifiedAt.isNullOrBlank()) append(" • SMS Verified")
          },
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.primary,
        )
        Text(
          text = "${user?.checkPassBalance ?: 0} Check Passes • ${user?.earnedRewardPoints ?: 0} Scout Points",
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
      }
    }

    // Active Mode Switcher card (Requester <-> Scout)
    val switchBlockReason = remember(uiState.scoutAssignments, uiState.pendingRetryUpload) {
      PaCheckModeSwitchRules.findSwitchToRequesterBlockReason(
        scoutAssignments = uiState.scoutAssignments,
        hasPendingRetryUpload = uiState.pendingRetryUpload != null,
      )
    }
    Card(
      shape = RoundedCornerShape(18.dp),
      colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
      modifier = Modifier.fillMaxWidth(),
    ) {
      Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Text(
            text = if (uiState.isTaglishLanguage) "Active Mode" else "Active Mode",
            style = MaterialTheme.typography.titleMedium,
          )
          Text(
            text = if (uiState.activeMode == PaCheckAppMode.SCOUT) "Scout • On Duty" else "Requester",
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.primary,
          )
        }
        SlidingRoleModeSwitcherPill(
          activeMode = uiState.activeMode,
          isBusy = uiState.isBusy,
          isTaglishLanguage = uiState.isTaglishLanguage,
          onSelectMode = onRequestSwitchMode,
          isCompact = false,
          modifier = Modifier.fillMaxWidth(),
        )
        Text(
          text = if (uiState.activeMode == PaCheckAppMode.SCOUT) {
            "Scout Mode keeps Radar & Rewards active so you can claim nearby street checks and earn points."
          } else {
            "Requester Mode lets you tap any public street on the map, send live checks, and review your clips."
          },
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        if (uiState.activeMode == PaCheckAppMode.SCOUT && switchBlockReason != null) {
          Text(
            text = switchBlockReason,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.error,
          )
        }
      }
    }

    // Preferences toggles
    Card(
      shape = RoundedCornerShape(18.dp),
      colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
      modifier = Modifier.fillMaxWidth(),
    ) {
      Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        PreferenceSwitchRow(
          title = "Dark Mode",
          subtitle = "Obsidian charcoal map and panels",
          checked = uiState.isDarkTheme,
          onCheckedChange = onToggleDarkTheme,
        )
        PreferenceSwitchRow(
          title = "Taglish Labels",
          subtitle = "Show casual Filipino + English labels",
          checked = uiState.isTaglishLanguage,
          onCheckedChange = onToggleTaglish,
        )
        if (isSatelliteAvailable) {
          PreferenceSwitchRow(
            title = "Satellite Map Default",
            subtitle = "Start map on satellite view",
            checked = uiState.isSatelliteMap,
            onCheckedChange = onToggleSatelliteDefault,
          )
        }
        PreferenceSwitchRow(
          title = "Share General Area Activity",
          subtitle = "Helps show busy Scout areas (~1 km grid, never exact GPS)",
          checked = user?.shareCoarseHeatPresence ?: true,
          onCheckedChange = onToggleCoarseHeatPresence,
        )
      }
    }

    // Account actions
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
      OutlinedButton(onClick = { showEditNameDialog = true }, modifier = Modifier.weight(1f)) {
        Text("Edit Name")
      }
      OutlinedButton(onClick = { showPasswordDialog = true }, modifier = Modifier.weight(1f)) {
        Text("Password")
      }
    }

    OutlinedButton(
      onClick = { showSuggestSpotDialog = true },
      modifier = Modifier.fillMaxWidth(),
    ) {
      Text("Suggest a Public Outdoor Spot")
    }

    OutlinedButton(
      onClick = { showGuidelinesDialog = true },
      modifier = Modifier.fillMaxWidth(),
    ) {
      Text("Community & Privacy Guide")
    }

    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
      OutlinedButton(
        onClick = {
          val url = "${BuildConfig.API_BASE_URL.trimEnd('/')}/privacy.html"
          runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url))) }
        },
        modifier = Modifier.weight(1f),
      ) {
        Text("Privacy Policy")
      }
      OutlinedButton(
        onClick = {
          val url = "${BuildConfig.API_BASE_URL.trimEnd('/')}/terms.html"
          runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url))) }
        },
        modifier = Modifier.weight(1f),
      ) {
        Text("Terms of Service")
      }
    }

    // Blocked Contributors management
    if (uiState.blockedContributors.isNotEmpty()) {
      Text("Blocked Contributors", style = MaterialTheme.typography.titleMedium)
      uiState.blockedContributors.forEach { blocked ->
        Card(
          shape = RoundedCornerShape(14.dp),
          colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
          modifier = Modifier.fillMaxWidth(),
        ) {
          Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(12.dp),
          ) {
            Column(modifier = Modifier.weight(1f)) {
              Text(blocked.displayName, style = MaterialTheme.typography.titleMedium)
              Text("Blocked ${blocked.createdAt}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            TextButton(onClick = { onUnblockContributor(blocked.blockedUserId) }) {
              Text("Unblock")
            }
          }
        }
      }
    }

    Spacer(modifier = Modifier.height(4.dp))
    OutlinedButton(
      onClick = onSignOut,
      modifier = Modifier
        .fillMaxWidth()
        .height(48.dp),
    ) {
      Text("Sign Out")
    }

    Button(
      onClick = { showDeleteAccountDialog = true },
      enabled = !uiState.isBusy,
      colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
      modifier = Modifier
        .fillMaxWidth()
        .height(48.dp),
    ) {
      Text("Delete Account & Data")
    }
  }
}

@Composable
private fun PreferenceSwitchRow(
  title: String,
  subtitle: String,
  checked: Boolean,
  onCheckedChange: (Boolean) -> Unit,
) {
  Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
    Column(modifier = Modifier.weight(1f)) {
      Text(title, style = MaterialTheme.typography.titleMedium)
      Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
    Switch(checked = checked, onCheckedChange = onCheckedChange)
  }
}
