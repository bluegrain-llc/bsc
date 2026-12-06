package com.santacruz.modern.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.santacruz.modern.R
import com.santacruz.modern.data.Account
import com.santacruz.modern.i18n.*
import com.santacruz.modern.network.*

/** The full bank catalogue stays reachable even when no deposit account is available. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun BankHomeCatalogue(
    products: List<LiveAccountProduct>, cards: List<LiveCard>, selected: Account?,
    hidden: Boolean, enabled: Boolean, onDismiss: () -> Unit,
    onSelect: (Account) -> Unit, onCreditProduct: (Account) -> Unit, onCard: (LiveCard) -> Unit,
) {
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)) {
        Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp).padding(bottom = 24.dp)
            .testTag("home-catalogue"), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                LocalizedText(message(R.string.home_accounts_cards), Modifier.weight(1f), style = MaterialTheme.typography.titleLarge)
                IconButton(onClick = onDismiss) { LocalizedIcon(Icons.Default.Close, message(R.string.msg_cancel)) }
            }
            products.forEach { product ->
                val account = product.account
                val deposit = product.type == LiveProductType.DEPOSIT
                val credit = product.type == LiveProductType.CREDIT_CARD
                Row(Modifier.fillMaxWidth().heightIn(min = 72.dp).clickable(enabled = enabled,
                    role = androidx.compose.ui.semantics.Role.Button,
                    onClick = { if (deposit) onSelect(account) else onCreditProduct(account) })
                    .testTag("home-account-${account.id}-${account.currency.name}").padding(vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    LocalizedIcon(if (credit) Icons.Default.CreditCard else Icons.Default.AccountBalance, null)
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        LocalizedText(accountDisplayName(account), style = MaterialTheme.typography.titleMedium)
                        LocalizedText("•••• ${account.number.takeLast(4)} · ${account.currency.name}", style = MaterialTheme.typography.bodySmall, color = Muted)
                        LocalizedText(joinedText(message(if (credit) R.string.msg_credit_available else R.string.msg_available), ": ",
                            if (hidden) "••••••" else liveMoney(account.balanceMinor, account.currency)), style = MaterialTheme.typography.bodyMedium)
                    }
                    LocalizedIcon(if (deposit && selected?.id == account.id && selected.currency == account.currency) Icons.Default.Check else Icons.Default.ChevronRight, null)
                }
            }
            if (cards.isNotEmpty()) {
                HorizontalDivider(color = Border)
                cards.forEach { card ->
                    TextButton(onClick = { onCard(card) }, enabled = enabled,
                        modifier = Modifier.fillMaxWidth().heightIn(min = 64.dp).testTag(cardPreviewTag(card.identity))) {
                        LocalizedIcon(Icons.Default.CreditCard, null)
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            LocalizedText(joinedText(card.brand, " ", card.maskedNumber))
                            LocalizedText(card.status, style = MaterialTheme.typography.bodySmall)
                        }
                        LocalizedIcon(Icons.Default.ChevronRight, null)
                    }
                }
            }
        }
    }
}
