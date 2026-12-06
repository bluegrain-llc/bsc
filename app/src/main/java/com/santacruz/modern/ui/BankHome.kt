package com.santacruz.modern.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import com.santacruz.modern.R
import com.santacruz.modern.data.Account
import com.santacruz.modern.data.Transaction
import com.santacruz.modern.i18n.*

/** All values come from the authenticated account and history reads; no sample ledger rows. */
@Composable
internal fun BankHome(
    accounts: List<Account>, account: Account?, hidden: Boolean, enabled: Boolean,
    loading: Boolean, activity: List<Transaction>, activityError: CharSequence?,
    statementsAvailable: Boolean,
    onSelect: (Account) -> Unit, onPrivacy: () -> Unit, onTransfer: () -> Unit,
    onPay: () -> Unit, onHistory: () -> Unit, onStatements: () -> Unit,
    onRetry: () -> Unit, onReceipt: (Transaction, Account) -> Unit,
) {
    var pickerOpen by remember { mutableStateOf(false) }
    BoxWithConstraints(Modifier.fillMaxWidth().testTag("bank-home")) {
    val expandedText = maxWidth < 360.dp || LocalDensity.current.fontScale > 1.2f
    Column(Modifier.fillMaxWidth()) {
        Column(Modifier.fillMaxWidth().background(BrandSurface).padding(start = 16.dp, end = 16.dp, bottom = 20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)) {
            LocalizedText(message(R.string.nav_home), style = MaterialTheme.typography.headlineMedium, color = BrandOnSurface)
            if (account != null) Surface(color = MaterialTheme.colorScheme.surface, shape = MaterialTheme.shapes.medium) {
                Column(Modifier.fillMaxWidth().heightIn(min = 159.dp).padding(20.dp), verticalArrangement = Arrangement.SpaceBetween) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(Modifier.weight(1f)) {
                            Row(Modifier.fillMaxWidth().heightIn(min = 48.dp).clickable(enabled = enabled,
                                role = androidx.compose.ui.semantics.Role.Button, onClick = { pickerOpen = true }).testTag("home-account-selector"),
                                verticalAlignment = Alignment.CenterVertically) {
                                Column(Modifier.weight(1f)) {
                                    LocalizedText(accountDisplayName(account), style = MaterialTheme.typography.titleLarge, color = Forest)
                                    LocalizedText("•••• ${account.number.takeLast(4)} · ${account.currency.name}", style = MaterialTheme.typography.bodyMedium, color = Muted)
                                }
                                LocalizedIcon(Icons.Default.ExpandMore, null, Modifier.size(20.dp))
                            }
                            DropdownMenu(pickerOpen, { pickerOpen = false }) {
                                accounts.forEach { option ->
                                    DropdownMenuItem(text = {
                                        Column {
                                            LocalizedText(accountDisplayName(option))
                                            LocalizedText("•••• ${option.number.takeLast(4)} · ${option.currency.name}", style = MaterialTheme.typography.bodySmall)
                                        }
                                    }, onClick = { pickerOpen = false; onSelect(option) },
                                        modifier = Modifier.testTag("home-account-${option.id}-${option.currency.name}"))
                                }
                            }
                        }
                        IconButton(onPrivacy, Modifier.testTag("home-balance-privacy")) {
                            LocalizedIcon(if (hidden) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                                message(if (hidden) R.string.msg_show_balances else R.string.msg_hide_balances))
                        }
                    }
                    LocalizedText(message(R.string.msg_available), style = MaterialTheme.typography.bodyMedium, color = Muted)
                    LocalizedText(if (hidden) "••••••" else liveMoney(account.balanceMinor, account.currency),
                        style = if (expandedText) MaterialTheme.typography.headlineLarge else MaterialTheme.typography.displayMedium,
                        color = Forest, modifier = Modifier.testTag("home-balance"))
                }
            } else LocalizedText(message(R.string.msg_the_bank_did_not_return_available_accounts_for_this),
                style = MaterialTheme.typography.bodyMedium, color = BrandOnSurface)
        }
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            val actions = listOf(
                Triple(message(R.string.msg_transfer), Icons.Outlined.SwapHoriz, onTransfer),
                Triple(message(R.string.msg_pay), Icons.Outlined.ReceiptLong, onPay),
                Triple(message(R.string.home_receipts), Icons.Outlined.Receipt, onHistory),
                Triple(message(R.string.st_title), Icons.Outlined.BarChart, onStatements),
            )
            val tags = listOf("live-home-transfer", "live-home-payment", "home-receipts", "home-statements")
            actions.chunked(if (expandedText) 2 else 4).forEachIndexed { group, row ->
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    row.forEachIndexed { column, (label, icon, click) ->
                        val index = group * (if (expandedText) 2 else 4) + column
                        QuickAction(label, icon, click, Modifier.weight(1f).testTag(tags[index]),
                            enabled && account != null && (index != 3 || statementsAvailable),
                            iconSize = 56.dp, labelStyle = MaterialTheme.typography.bodySmall)
                    }
                }
            }
            if (!expandedText) Spacer(Modifier.height(8.dp))
            if (expandedText) {
                LocalizedText(message(R.string.home_recent_activity), style = MaterialTheme.typography.titleLarge)
                if (account != null && enabled) TextButton(onHistory) { LocalizedText(message(R.string.home_view_all)) }
            } else SectionTitle(message(R.string.home_recent_activity), message(R.string.home_view_all),
                if (account != null && enabled) onHistory else null)
            if (account != null) {
                if (loading) {
                    LinearProgressIndicator(Modifier.fillMaxWidth().testTag("home-activity-loading"))
                    LocalizedText(message(R.string.msg_loading_movements), style = MaterialTheme.typography.bodyMedium, color = Muted)
                } else if (activityError != null) {
                    ErrorBanner(activityError)
                    TextButton(onRetry, modifier = Modifier.testTag("home-activity-retry")) { LocalizedText(message(R.string.msg_try_again)) }
                } else if (activity.isEmpty()) {
                    LocalizedText(message(R.string.msg_there_are_no_movements_in_this_period), color = Muted,
                        modifier = Modifier.testTag("home-activity-empty"))
                } else Surface(color = MaterialTheme.colorScheme.surface, shape = MaterialTheme.shapes.medium) {
                    Column {
                        activity.sortedByDescending { it.timestamp }.take(3).forEachIndexed { index, row ->
                            if (index > 0) HorizontalDivider(color = Border)
                            LiveTransactionRow(row, account.currency, hidden, showReference = false) { onReceipt(row, account) }
                        }
                    }
                }
            }
        }
    }
}
}
