package com.santacruz.modern.ui

import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.compose.ui.text.style.TextOverflow
import com.santacruz.modern.R
import com.santacruz.modern.i18n.*

internal enum class BankDestination(val label: Int, val icon: ImageVector) {
    HOME(R.string.nav_home, Icons.Default.Home),
    PRODUCTS(R.string.nav_products, Icons.Default.AccountBalanceWallet),
    SERVICES(R.string.nav_services, Icons.Default.ReceiptLong),
    MORE(R.string.nav_more, Icons.Default.MoreHoriz),
}

/** One navigation model, adapted to the available window rather than device identity. */
@Composable
internal fun BankNavigation(selected: BankDestination, rail: Boolean, enabled: Boolean, onSelect: (BankDestination) -> Unit) {
    if (rail) NavigationRail(containerColor = MaterialTheme.colorScheme.surface) {
        BankDestination.entries.forEach { destination ->
            NavigationRailItem(selected == destination, { onSelect(destination) },
                icon = { LocalizedIcon(destination.icon, null) },
                label = { LocalizedText(message(destination.label), maxLines = 1, overflow = TextOverflow.Ellipsis) }, enabled = enabled,
                modifier = Modifier.testTag("bank-tab-${destination.name.lowercase()}"))
        }
    } else NavigationBar(containerColor = MaterialTheme.colorScheme.surface, tonalElevation = 0.dp) {
        BankDestination.entries.forEach { destination ->
            NavigationBarItem(selected == destination, { onSelect(destination) },
                icon = { LocalizedIcon(destination.icon, null) },
                label = { LocalizedText(message(destination.label), maxLines = 1, overflow = TextOverflow.Ellipsis) }, enabled = enabled,
                modifier = Modifier.testTag("bank-tab-${destination.name.lowercase()}"))
        }
    }
}

@Composable
internal fun DestinationRow(label: CharSequence, icon: ImageVector, tag: String, enabled: Boolean, onClick: () -> Unit) {
    OutlinedButton(onClick, enabled = enabled,
        modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp).testTag(tag),
        shape = MaterialTheme.shapes.small, contentPadding = PaddingValues(14.dp)) {
        LocalizedIcon(icon, null, Modifier.size(22.dp))
        Spacer(Modifier.width(12.dp))
        LocalizedText(label, Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge)
        LocalizedIcon(Icons.Default.ChevronRight, null, Modifier.size(20.dp))
    }
}
