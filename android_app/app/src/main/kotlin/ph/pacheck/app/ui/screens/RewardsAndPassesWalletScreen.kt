package ph.pacheck.app.ui.screens

import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import ph.pacheck.app.data.AccountLedgerEntry
import ph.pacheck.app.data.PaCheckAppMode
import ph.pacheck.app.data.PaCheckDomainHelpers
import ph.pacheck.app.data.PaCheckUiState
import ph.pacheck.app.ui.components.SlidingRoleModeSwitcherPill

/**
 * Strict two-bucket wallet tailored to the active role:
 * - Requester ("Passes"): Check Passes balance-only (zero buy/checkout UI) + pass activity ledger.
 * - Scout ("Rewards"): Scout Points, points-to-pass conversion, load/eGC redemptions, and earnings ledger.
 */
@Composable
fun RewardsAndPassesWalletScreen(
  uiState: PaCheckUiState,
  activeMode: PaCheckAppMode = uiState.activeMode,
  onRequestSwitchMode: (PaCheckAppMode) -> Unit,
  onConvertPointsToPasses: (Int) -> Unit,
  onRedeemReward: (redemptionType: String, rewardLabel: String, recipientMobile: String) -> Unit,
) {
  val user = uiState.currentUser
  val pointsBalance = user?.earnedRewardPoints ?: 0
  val checkPassBalance = user?.checkPassBalance ?: 0
  var recipientMobileInput by remember(user?.mobileNumber) {
    mutableStateOf(
      if (user != null && user.mobileNumber.startsWith("09")) user.mobileNumber else "",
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
    SlidingRoleModeSwitcherPill(
      activeMode = uiState.activeMode,
      isBusy = uiState.isBusy,
      isTaglishLanguage = uiState.isTaglishLanguage,
      onSelectMode = onRequestSwitchMode,
      isCompact = true,
      modifier = Modifier
        .fillMaxWidth()
        .padding(end = 56.dp),
    )

    Text(
      text = if (activeMode == PaCheckAppMode.SCOUT) {
        if (uiState.isTaglishLanguage) "Mga Gantimpala ng Scout" else "Scout Rewards"
      } else {
        if (uiState.isTaglishLanguage) "Mga Check Pass" else "Check Passes"
      },
      style = MaterialTheme.typography.headlineSmall,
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

    if (activeMode == PaCheckAppMode.REQUESTER) {
      // Bucket 1: Check Passes (Balance-only, zero checkout UI)
      Card(
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
        modifier = Modifier.fillMaxWidth(),
      ) {
        Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
          Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Text("Check Passes", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onPrimaryContainer)
            Surface(color = MaterialTheme.colorScheme.primary, shape = RoundedCornerShape(50)) {
              Text(
                text = "Never expires",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onPrimary,
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
              )
            }
          }
          Text(
            text = "$checkPassBalance",
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.ExtraBold,
            color = MaterialTheme.colorScheme.onPrimaryContainer,
          )
          Text(
            text = "Each live street check or fresh clip unlock uses 1 Check Pass. Check Passes on your PaCheck PH web account sync automatically.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onPrimaryContainer,
          )
        }
      }

      // Earned Scout Points bridge (closed-loop conversion only, zero checkout UI)
      Card(
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
        modifier = Modifier.fillMaxWidth(),
      ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
          Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Text("Earned Scout Points", style = MaterialTheme.typography.titleMedium)
            Text(
              text = "$pointsBalance pts",
              style = MaterialTheme.typography.titleMedium,
              fontWeight = FontWeight.Bold,
              color = MaterialTheme.colorScheme.primary,
            )
          }
          Text(
            text = "Convert earned Scout Points into Check Passes, or switch to Scout Mode to earn points and redeem load or vouchers.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
          OutlinedButton(
            onClick = { onConvertPointsToPasses(1) },
            enabled = !uiState.isBusy && pointsBalance >= 25,
            modifier = Modifier.fillMaxWidth(),
          ) {
            Text("Convert 25 Points → 1 Check Pass")
          }
          OutlinedButton(
            onClick = { onRequestSwitchMode(PaCheckAppMode.SCOUT) },
            enabled = !uiState.isBusy,
            modifier = Modifier.fillMaxWidth(),
          ) {
            Text("Switch to Scout Mode to Earn & Redeem")
          }
        }
      }

      val passLedgerEntries = uiState.accountLedgerEntries.filter { it.bucketType == "check_pass" }
      Spacer(modifier = Modifier.height(4.dp))
      Text("Check Pass Activity", style = MaterialTheme.typography.titleMedium)
      if (passLedgerEntries.isEmpty()) {
        Card(
          shape = RoundedCornerShape(14.dp),
          colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
          modifier = Modifier.fillMaxWidth(),
        ) {
          Text(
            text = "No Check Pass activity yet. Requests, refunds, and synced passes will appear here.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(14.dp),
          )
        }
      } else {
        passLedgerEntries.take(15).forEach { entry ->
          LedgerActivityRowCard(entry = entry)
        }
      }
    } else {
      // Bucket 2: Scout Reward Points + Closed-Loop Conversion + Redemptions
      Card(
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
        modifier = Modifier.fillMaxWidth(),
      ) {
        Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
          Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Text("Scout Reward Points", style = MaterialTheme.typography.titleMedium)
            Surface(color = MaterialTheme.colorScheme.primaryContainer, shape = RoundedCornerShape(50)) {
              Text(
                text = "$checkPassBalance passes",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onPrimaryContainer,
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
              )
            }
          }
          Text(
            text = "$pointsBalance pts",
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.ExtraBold,
            color = MaterialTheme.colorScheme.primary,
          )
          Text(
            text = "Earn +15 points per approved check and +15 points whenever another user unlocks your fresh clip (+5 bonus every 3-clip streak).",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )

          OutlinedButton(
            onClick = { onConvertPointsToPasses(1) },
            enabled = !uiState.isBusy && pointsBalance >= 25,
            modifier = Modifier.fillMaxWidth(),
          ) {
            Text("Convert 25 Points → 1 Check Pass")
          }
        }
      }

      Text("Redeem Scout Points", style = MaterialTheme.typography.titleLarge)

      OutlinedTextField(
        value = recipientMobileInput,
        onValueChange = { recipientMobileInput = PaCheckDomainHelpers.normalizePhilippineMobileNumber(it) },
        label = { Text("Recipient PH Mobile Number (Globe / Smart / DITO)") },
        singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
        modifier = Modifier.fillMaxWidth(),
      )

      val loadCatalog = uiState.prepaidLoadCatalog.ifEmpty {
        listOf(
          ph.pacheck.app.data.PrepaidLoadCatalogItem("Globe/Smart/DITO 50 PHP Load", 50, "prepaid_mobile_load"),
          ph.pacheck.app.data.PrepaidLoadCatalogItem("Globe/Smart/DITO 100 PHP Load", 100, "prepaid_mobile_load"),
        )
      }
      loadCatalog.forEach { loadItem ->
        Card(
          shape = RoundedCornerShape(14.dp),
          colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
          modifier = Modifier.fillMaxWidth(),
        ) {
          Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(14.dp),
          ) {
            Column(modifier = Modifier.weight(1f)) {
              Text(loadItem.rewardLabel, style = MaterialTheme.typography.titleMedium)
              Text("${loadItem.pointCost} pts • Prepaid Mobile Load", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Button(
              onClick = { onRedeemReward(loadItem.redemptionType, loadItem.rewardLabel, recipientMobileInput) },
              enabled = !uiState.isBusy && pointsBalance >= loadItem.pointCost,
            ) {
              Text("Redeem")
            }
          }
        }
      }

      if (uiState.availableEgcCatalog.isNotEmpty()) {
        Text("Merchant eGC Vouchers", style = MaterialTheme.typography.titleMedium)
        uiState.availableEgcCatalog.forEach { voucher ->
          Card(
            shape = RoundedCornerShape(14.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
            modifier = Modifier.fillMaxWidth(),
          ) {
            Row(
              verticalAlignment = Alignment.CenterVertically,
              modifier = Modifier.padding(14.dp),
            ) {
              Column(modifier = Modifier.weight(1f)) {
                Text(voucher.rewardLabel, style = MaterialTheme.typography.titleMedium)
                Text(
                  "${voucher.pointCost} pts • ${voucher.availableCodeCount} in stock",
                  style = MaterialTheme.typography.bodySmall,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
              }
              Button(
                onClick = { onRedeemReward("merchant_egc_voucher", voucher.rewardLabel, recipientMobileInput) },
                enabled = !uiState.isBusy && pointsBalance >= voucher.pointCost && voucher.availableCodeCount > 0,
              ) {
                Text("Claim")
              }
            }
          }
        }
      }

      if (uiState.rewardRedemptions.isNotEmpty()) {
        Spacer(modifier = Modifier.height(4.dp))
        Text("Recent Redemptions", style = MaterialTheme.typography.titleMedium)
        uiState.rewardRedemptions.take(6).forEach { row ->
          Card(
            shape = RoundedCornerShape(14.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
            modifier = Modifier.fillMaxWidth(),
          ) {
            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
              Text("${row.rewardLabel} (${row.fulfillmentStatus})", style = MaterialTheme.typography.titleMedium)
              if (!row.voucherCode.isNullOrBlank()) {
                Text("Code: ${row.voucherCode}", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.primary)
              }
              Text("To ${row.recipientMobileNumber} • ${row.createdAt}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
          }
        }
      }

      val scoutEarningsEntries = uiState.accountLedgerEntries.filter { it.bucketType != "check_pass" }
      Spacer(modifier = Modifier.height(6.dp))
      Text("Scout Earnings Ledger", style = MaterialTheme.typography.titleMedium)
      if (scoutEarningsEntries.isEmpty()) {
        Card(
          shape = RoundedCornerShape(14.dp),
          colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
          modifier = Modifier.fillMaxWidth(),
        ) {
          Text(
            text = "No Scout Point earnings yet. Complete street checks on Radar to earn +15 points per approved clip.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(14.dp),
          )
        }
      } else {
        scoutEarningsEntries.take(15).forEach { entry ->
          LedgerActivityRowCard(entry = entry)
        }
      }
    }
  }
}

@Composable
private fun LedgerActivityRowCard(entry: AccountLedgerEntry) {
  val deltaPrefix = if (entry.amountDelta > 0) "+" else ""
  val unitLabel = if (entry.bucketType == "check_pass") "pass(es)" else "pts"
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
        val friendlyEntryLabel = when (entry.externalPaymentReference) {
          "points_to_check_pass_conversion" -> "Scout Points → Check Pass"
          "clip_unlock_purchase" -> "Clip unlocked"
          "clip_unlock_royalty" -> "Clip unlock reward"
          else -> entry.entryType.replace('_', ' ').replaceFirstChar { it.uppercase() }
        }
        Text(
          text = friendlyEntryLabel,
          style = MaterialTheme.typography.titleSmall,
        )
        Text(
          text = buildString {
            append(entry.createdAt)
            if (entry.relatedReconRequestId != null) append(" • Check #${entry.relatedReconRequestId}")
          },
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
      }
      Text(
        text = "$deltaPrefix${entry.amountDelta} $unitLabel",
        style = MaterialTheme.typography.labelLarge,
        fontWeight = FontWeight.Bold,
        color = if (entry.amountDelta >= 0) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error,
      )
    }
  }
}
