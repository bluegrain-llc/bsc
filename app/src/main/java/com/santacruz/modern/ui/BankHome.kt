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
import com.santacruz.modern.network.*

/** All values come from the authenticated account and history reads; no sample ledger rows. */
@Composable
internal fun BankHome(
    products: List<LiveAccountProduct>, cards: List<LiveCard>, account: Account?, hidden: Boolean, enabled: Boolean,
    loading: Boolean, activity: List<Transaction>, activityError: CharSequence?,
    statementsAvailable: Boolean, detailsExpanded: Boolean, outstandingOperation: Boolean, status: CharSequence?,
    onDetails: () -> Unit, onShareQr: () -> Unit, onCard: (LiveCard) -> Unit,
    onCreditProduct: (Account) -> Unit,
    onSelect: (Account) -> Unit, onPrivacy: () -> Unit, onTransfer: () -> Unit,
    onPay: () -> Unit, onHistory: () -> Unit, onStatements: () -> Unit,
    onRetry: () -> Unit, onReceipt: (Transaction, Account) -> Unit,
) {
    var pickerOpen by remember { mutableStateOf(false) }
    if (pickerOpen) BankHomeCatalogue(products, cards, account, hidden, enabled,
        onDismiss = { pickerOpen = false },
        onSelect = { pickerOpen = false; onSelect(it) },
        onCreditProduct = { pickerOpen = false; onCreditProduct(it) },
        onCard = { pickerOpen = false; onCard(it) })
    BoxWithConstraints(Modifier.fillMaxWidth().testTag("bank-home")) {
    val expandedText = maxWidth < 360.dp || LocalDensity.current.fontScale > 1.2f
    Column(Modifier.fillMaxWidth()) {
        Column(Modifier.fillMaxWidth().background(BrandSurface).padding(start = 16.dp, end = 16.dp, bottom = 20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)) {
            LocalizedText(message(R.string.nav_home), style = MaterialTheme.typography.headlineMedium, color = BrandOnSurface)
            if (account != null) Surface(color = MaterialTheme.colorScheme.surface, shape = MaterialTheme.shapes.medium) {
                Column(Modifier.fillMaxWidth().heightIn(min = 159.dp).padding(horizontal = 20.dp).padding(top = 14.dp), verticalArrangement = Arrangement.SpaceBetween) {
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
                    HorizontalDivider(color = Border, modifier = Modifier.padding(top = 12.dp))
                    DetailsToggle(message(R.string.qr_account_details), detailsExpanded, onDetails,
                        Modifier.testTag("home-account-details"), enabled = enabled)
                    if (detailsExpanded) {
                        LiveAccountDetails(account, onShareQr, embedded = true)
                        val linked = cards.filter { card -> card.linkedProducts(products).any { it.account == account } }
                        if (linked.isNotEmpty()) {
                            LocalizedText(message(R.string.msg_cards_in_this_account), style = MaterialTheme.typography.labelMedium, color = Muted)
                            linked.forEach { card ->
                                TextButton(onClick = { onCard(card) }, enabled = enabled,
                                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("home-linked-${card.identity}")) {
                                    LocalizedIcon(Icons.Outlined.CreditCard, null, Modifier.size(20.dp))
                                    Spacer(Modifier.width(10.dp))
                                    LocalizedText(joinedText(card.brand, " ", card.maskedNumber), Modifier.weight(1f))
                                    LocalizedIcon(Icons.Default.ChevronRight, null)
                                }
                            }
                        }
                    }
                }
            } else {
                LocalizedText(message(R.string.msg_the_bank_did_not_return_available_accounts_for_this),
                    style = MaterialTheme.typography.bodyMedium, color = BrandOnSurface)
                TextButton(onClick = { pickerOpen = true }, enabled = enabled,
                    modifier = Modifier.testTag("home-account-selector")) {
                    LocalizedText(message(R.string.home_accounts_cards), color = BrandOnSurface)
                }
            }
        }
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            val actions = listOf(
                Triple(message(R.string.msg_transfer), Icons.Outlined.SwapHoriz, onTransfer),
                Triple(message(R.string.msg_pay), Icons.Outlined.ReceiptLong, onPay),
                Triple(message(R.string.home_history), Icons.Outlined.History, onHistory),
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
            if (status != null) InfoBanner(status)
            if (outstandingOperation) InfoBanner(message(R.string.msg_there_is_an_operation_whose_result_you_must_check_cf929))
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
                } else if (activity.isEmpty() && !outstandingOperation) {
                    LocalizedText(message(R.string.msg_there_are_no_movements_in_this_period), color = Muted,
                        modifier = Modifier.testTag("home-activity-empty"))
                } else if (activity.isNotEmpty()) Surface(color = MaterialTheme.colorScheme.surface, shape = MaterialTheme.shapes.medium) {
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
