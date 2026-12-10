package ph.pacheck.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import ph.pacheck.app.data.LiveMobileNotificationFeedBuilder
import ph.pacheck.app.data.LiveMobileNotificationItem
import ph.pacheck.app.data.MobileNotificationCategory
import ph.pacheck.app.data.MobileNotificationFilter
import ph.pacheck.app.data.PaCheckUiState

@Composable
fun TopRightNotificationBellButton(
  unreadCount: Int,
  isSheetOpen: Boolean,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
) {
  Surface(
    shape = CircleShape,
    color = if (isSheetOpen) {
      MaterialTheme.colorScheme.primaryContainer
    } else {
      MaterialTheme.colorScheme.surface.copy(alpha = 0.95f)
    },
    shadowElevation = 5.dp,
    modifier = modifier,
  ) {
    IconButton(onClick = onClick) {
      BadgedBox(
        badge = {
          if (unreadCount > 0) {
            Badge(
              containerColor = MaterialTheme.colorScheme.error,
              contentColor = MaterialTheme.colorScheme.onError,
            ) {
              Text(if (unreadCount > 9) "9+" else unreadCount.toString())
            }
          }
        },
      ) {
        Icon(
          imageVector = Icons.Default.Notifications,
          contentDescription = if (unreadCount > 0) {
            "Notifications ($unreadCount unread)"
          } else {
            "Notifications"
          },
          tint = if (isSheetOpen) {
            MaterialTheme.colorScheme.primary
          } else {
            MaterialTheme.colorScheme.onSurface
          },
        )
      }
    }
  }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LiveNotificationCenterSheet(
  uiState: PaCheckUiState,
  onDismiss: () -> Unit,
  onMarkAllRead: () -> Unit,
  onEnableLocation: () -> Unit,
  onNotificationClick: (LiveMobileNotificationItem) -> Unit,
) {
  var selectedFilter by remember { mutableStateOf(MobileNotificationFilter.ALL) }
  val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
  val filteredItems = remember(uiState.liveNotifications, selectedFilter) {
    LiveMobileNotificationFeedBuilder.filterFeed(uiState.liveNotifications, selectedFilter)
  }
  val closePinRadiusMeters = LiveMobileNotificationFeedBuilder.resolveClosePinRadiusMeters(uiState.currentUser)

  ModalBottomSheet(
    onDismissRequest = onDismiss,
    sheetState = sheetState,
  ) {
    Column(
      modifier = Modifier
        .fillMaxWidth()
        .padding(horizontal = 16.dp)
        .padding(bottom = 24.dp),
      verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
      ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          Text(
            text = if (uiState.isTaglishLanguage) "Mga Abiso" else "Notifications",
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold,
          )
          Surface(
            shape = RoundedCornerShape(50),
            color = MaterialTheme.colorScheme.primaryContainer,
          ) {
            Text(
              text = "Live",
              style = MaterialTheme.typography.labelSmall,
              color = MaterialTheme.colorScheme.primary,
              fontWeight = FontWeight.Bold,
              modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
            )
          }
        }
        if (uiState.unreadNotificationCount > 0) {
          TextButton(onClick = onMarkAllRead) {
            Text(if (uiState.isTaglishLanguage) "Nabasa lahat" else "Mark all read")
          }
        }
      }

      Row(
        modifier = Modifier
          .fillMaxWidth()
          .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
      ) {
        val filterOptions = listOf(
          MobileNotificationFilter.ALL to "All",
          MobileNotificationFilter.CLOSE_PIN to "Close pins",
          MobileNotificationFilter.REWARD to "Rewards",
          MobileNotificationFilter.MORE to "Clips & more",
        )
        filterOptions.forEach { (filterKey, label) ->
          FilterChip(
            selected = selectedFilter == filterKey,
            onClick = { selectedFilter = filterKey },
            label = { Text(label) },
          )
        }
      }

      Surface(
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surfaceVariant,
        modifier = Modifier.fillMaxWidth(),
      ) {
        Row(
          modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 8.dp),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.SpaceBetween,
        ) {
          val latestGps = uiState.latestGpsSnapshot
          if (latestGps != null) {
            val isInPhilippines = LiveMobileNotificationFeedBuilder.isCoordinateInsidePhilippines(
              latestGps.latitude,
              latestGps.longitude,
            )
            Text(
              text = if (isInPhilippines) {
                "Live GPS active (~${latestGps.accuracyMeters}m) • Close pins within ${closePinRadiusMeters}m"
              } else {
                "GPS outside PH • Close-pin radius ${closePinRadiusMeters}m"
              },
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          } else {
            Text(
              text = "Auto-location paused • Enable GPS for close-pin alerts",
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
              modifier = Modifier.weight(1f),
            )
            TextButton(onClick = onEnableLocation) {
              Text("Enable")
            }
          }
        }
      }

      if (filteredItems.isEmpty()) {
        Surface(
          shape = RoundedCornerShape(14.dp),
          color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
          modifier = Modifier.fillMaxWidth(),
        ) {
          Text(
            text = if (uiState.isTaglishLanguage) {
              "Wala pang bagong update. Kusang lalabas dito ang malapit na open pins, handang clips, at premyo."
            } else {
              "No live updates yet. Nearby open pins, ready clips, and reward updates appear here automatically."
            },
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(16.dp),
          )
        }
      } else {
        Column(
          modifier = Modifier
            .fillMaxWidth()
            .heightIn(max = 420.dp)
            .verticalScroll(rememberScrollState()),
          verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          filteredItems.forEach { item ->
            val isUnread = item.notificationId !in uiState.readNotificationIds
            val categoryDotColor = when (item.category) {
              MobileNotificationCategory.REWARD -> Color(0xFFD97706)
              MobileNotificationCategory.SAFETY -> MaterialTheme.colorScheme.error
              else -> MaterialTheme.colorScheme.primary
            }
            Surface(
              shape = RoundedCornerShape(14.dp),
              color = if (isUnread) {
                MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)
              } else {
                MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f)
              },
              modifier = Modifier
                .fillMaxWidth()
                .clickable { onNotificationClick(item) },
            ) {
              Row(
                modifier = Modifier
                  .fillMaxWidth()
                  .padding(12.dp),
                verticalAlignment = Alignment.Top,
              ) {
                Box(
                  modifier = Modifier
                    .padding(top = 5.dp)
                    .size(9.dp)
                    .clip(CircleShape)
                    .background(categoryDotColor),
                )
                Spacer(modifier = Modifier.width(10.dp))
                Column(
                  modifier = Modifier.weight(1f),
                  verticalArrangement = Arrangement.spacedBy(3.dp),
                ) {
                  Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                  ) {
                    Text(
                      text = item.title,
                      style = MaterialTheme.typography.titleSmall,
                      fontWeight = FontWeight.Bold,
                      modifier = Modifier.weight(1f),
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                      text = item.metaLabel,
                      style = MaterialTheme.typography.labelSmall,
                      fontWeight = FontWeight.Bold,
                      color = MaterialTheme.colorScheme.primary,
                    )
                  }
                  Text(
                    text = item.detail,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                  )
                }
              }
            }
          }
        }
      }
    }
  }
}

@Composable
fun AutomaticForegroundLocationDisclosureDialog(
  onAccept: () -> Unit,
  onDismiss: () -> Unit,
) {
  AlertDialog(
    onDismissRequest = onDismiss,
    icon = {
      Icon(
        imageVector = Icons.Default.LocationOn,
        contentDescription = null,
        tint = MaterialTheme.colorScheme.primary,
      )
    },
    title = { Text("Use Automatic Foreground Location?") },
    text = {
      Text(
        "PaCheck PH uses your location data only while the app is open on screen to center the map on where you are and show nearby open street checks in your live notification bell. Your location is never tracked in the background.",
      )
    },
    confirmButton = {
      Button(onClick = onAccept) {
        Text("Allow Location")
      }
    },
    dismissButton = {
      TextButton(onClick = onDismiss) {
        Text("Not now")
      }
    },
  )
}
