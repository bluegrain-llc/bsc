package com.santacruz.modern.ui

import com.santacruz.modern.R
import com.santacruz.modern.i18n.*
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.santacruz.modern.AppViewModel
import com.santacruz.modern.PendingOperation
import com.santacruz.modern.data.*
import java.math.BigDecimal

@Composable
fun ChoiceField(label: CharSequence, selected: String, options: List<Pair<String, CharSequence>>, onSelected: (String) -> Unit, modifier: Modifier = Modifier) {
    var open by remember { mutableStateOf(false) }
    Box(modifier.fillMaxWidth()) {
        OutlinedButton(onClick = { open = true }, modifier = Modifier.fillMaxWidth().heightIn(min = 67.dp), shape = RoundedCornerShape(16.dp),
            contentPadding = PaddingValues(horizontal = 15.dp, vertical = 12.dp), colors = ButtonDefaults.outlinedButtonColors(contentColor = Forest)) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                LocalizedText(label, style = MaterialTheme.typography.bodySmall, color = Muted)
                LocalizedText(options.find { it.first == selected }?.second ?: message(R.string.msg_select), style = MaterialTheme.typography.bodyLarge)
            }
            LocalizedIcon(Icons.Default.ExpandMore, null, modifier = Modifier.size(20.dp))
        }
        DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            options.forEach { (id, name) -> DropdownMenuItem(text = { LocalizedText(name) }, onClick = { onSelected(id); open = false }) }
        }
    }
}

@Composable
fun TransferScreen(vm: AppViewModel, state: BankState, onBeneficiaries: () -> Unit, initialSourceId: String? = null,
    initialBeneficiary: Beneficiary? = null) {
    var type by rememberSaveable { mutableStateOf(if (initialBeneficiary == null) "own" else if (initialBeneficiary.kind == BeneficiaryKind.SAME_BANK) "same" else "other") }
    var sourceId by rememberSaveable { mutableStateOf(initialSourceId?.takeIf { id -> state.accounts.any { it.id == id } } ?: state.accounts.first().id) }
    var destinationId by rememberSaveable { mutableStateOf(initialBeneficiary?.id ?: "") }
    var amount by rememberSaveable { mutableStateOf("") }
    var note by rememberSaveable { mutableStateOf("") }
    val focus = LocalFocusManager.current
    val source = state.accounts.find { it.id == (initialSourceId ?: sourceId) }
        ?: if (initialSourceId == null) state.accounts.first() else null
    if (source == null) {
        Page(message(R.string.msg_transfer)) { ErrorBanner(message(R.string.msg_selected_source_unavailable)) }
        return
    }
    val options = when (type) {
        "own" -> state.accounts.filter { it.id != source.id && it.currency == source.currency }.map { ownAccountOption(it.id, it, vm.balanceHidden) }
        else -> state.beneficiaries.filter { it.currency == source.currency && it.kind == if (type == "same") BeneficiaryKind.SAME_BANK else BeneficiaryKind.OTHER_BANK }
            .map { AccountPickerOption(it.id, bankDisplayLabel(it.name, it.accountNumber), "${bankDisplayLabel(it.bank)} · •••• ${it.accountNumber.takeLast(6)} · ${if (it.currency == Currency.DOP) "RD$" else "USD"}", "${it.name} ${it.bank} ${it.accountNumber} ${it.currency.name}") }
    }
    LaunchedEffect(source.id, type) { if (options.none { it.id == destinationId }) destinationId = options.firstOrNull()?.id ?: "" }
    Page(message(R.string.msg_transfer), message(R.string.msg_a_destiny_an_amount_everything_clear)) {
        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf("own" to message(R.string.msg_among_my_accounts), "same" to message(R.string.msg_to_banco_santa_cruz), "other" to message(R.string.msg_to_other_banks)).forEach { (id, label) ->
                FilterChip(selected = type == id, onClick = { type = id; vm.clearError() }, label = { LocalizedText(label) })
            }
        }
        if (initialSourceId == null) AccountPicker(message(R.string.msg_origin_account), sourceId, state.accounts.map { ownAccountOption(it.id, it, vm.balanceHidden) }, { sourceId = it; vm.clearError() })
        LocalizedText(message(R.string.msg_available_ad232, if (vm.balanceHidden) "••••" else Money.format(source.balanceMinor, source.currency)), color = Muted, style = MaterialTheme.typography.bodySmall)
        if (options.isEmpty()) {
            EmptyState(message(R.string.msg_no_destinations_in, source.currency), if (type == "own") message(R.string.msg_choose_another_source_account_to_transfer_between_your_accounts) else message(R.string.msg_save_a_beneficiary_in_this_currency_to_continue))
            if (type != "own") OutlinedButton(onClick = onBeneficiaries, modifier = Modifier.fillMaxWidth()) { LocalizedText(message(R.string.msg_add_beneficiary)) }
        } else {
            AccountPicker(if (type == "own") message(R.string.msg_destination_account) else message(R.string.msg_beneficiary), destinationId, options, { destinationId = it; vm.clearError() })
        }
        AmountField(amount, { amount = it; vm.clearError() }, message(R.string.msg_amount_to_transfer), source.currency.name,
            Modifier.testTag("transfer-amount"), supportingText = { LocalizedText(message(R.string.msg_without_thousands_separators_example)) })
        OutlinedTextField(note, { note = it; vm.clearError() }, Modifier.fillMaxWidth(), label = { LocalizedText(message(R.string.msg_concept_optional)) },
            shape = RoundedCornerShape(17.dp), minLines = 2, maxLines = 3, supportingText = { LocalizedText("${note.length}/200") })
        ErrorBanner(vm.error, vm::clearError)
        InfoBanner(message(R.string.msg_only_fictitious_funds_are_transferred_between_accounts_of_the, Money.format(0, source.currency)))
        LargeButton(message(R.string.msg_continue), {
            focus.clearFocus()
            vm.stageTransfer(source.id, if (type == "own") destinationId else null, if (type == "own") null else destinationId, amount, note)
        }, Modifier.testTag("transfer-next"), enabled = !vm.busy && sourceId.isNotBlank() && destinationId.isNotBlank())
        if (type != "own") TextButton(onClick = onBeneficiaries) { LocalizedIcon(Icons.Default.PeopleOutline, null); Spacer(Modifier.width(8.dp)); LocalizedText(message(R.string.msg_manage_beneficiaries)) }
    }
}

@Composable
fun PaymentsScreen(vm: AppViewModel, state: BankState, initialSourceId: String? = null) {
    var type by rememberSaveable { mutableStateOf("services") }
    var sourceId by rememberSaveable { mutableStateOf(initialSourceId?.takeIf { id -> state.accounts.any { it.id == id } } ?: state.accounts.first().id) }
    var selectedId by rememberSaveable { mutableStateOf("") }
    var amount by rememberSaveable { mutableStateOf("") }
    var note by rememberSaveable { mutableStateOf("") }
    val focus = LocalFocusManager.current
    val source = state.accounts.find { it.id == (initialSourceId ?: sourceId) }
        ?: if (initialSourceId == null) state.accounts.first() else null
    if (source == null) {
        Page(message(R.string.msg_payments)) { ErrorBanner(message(R.string.msg_selected_source_unavailable)) }
        return
    }
    val bills = state.bills.filter { it.currency == source.currency && !it.paid }
    val cards = state.cards.filter { it.currency == source.currency && it.outstandingMinor > 0 }
    val options = if (type == "services") bills.map { AccountPickerOption(it.id, demoText(bankDisplayLabel(it.name, it.contract)),
        joinedText(message(R.string.ux_service_contract_number), ": •••• ${it.contract.takeLast(6)} · ${it.currency.name}"), "${it.name} ${it.contract} ${it.currency.name}") }
        else cards.map { AccountPickerOption(it.id, demoText(bankDisplayLabel(it.name, it.number)), "•••• ${it.number.takeLast(4)} · ${it.currency.name}", "${it.name} ${it.number} ${it.currency.name}") }
    val bill = bills.find { it.id == selectedId }
    val card = cards.find { it.id == selectedId }
    LaunchedEffect(source.id, type, options) {
        if (options.none { it.id == selectedId }) {
            selectedId = options.firstOrNull()?.id ?: ""
            val initial = if (type == "services") bills.firstOrNull()?.amountMinor else cards.firstOrNull()?.minimumMinor
            amount = initial?.let { BigDecimal.valueOf(it, 2).toPlainString() } ?: ""
        }
    }
    Page(message(R.string.msg_payments), message(R.string.msg_your_commitments_up_to_date)) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterChip(selected = type == "services", onClick = { type = "services"; vm.clearError() }, label = { LocalizedText(message(R.string.msg_services)) }, leadingIcon = { LocalizedIcon(Icons.Default.ReceiptLong, null, Modifier.size(17.dp)) })
            FilterChip(selected = type == "cards", onClick = { type = "cards"; vm.clearError() }, label = { LocalizedText(message(R.string.msg_my_cards)) }, leadingIcon = { LocalizedIcon(Icons.Default.CreditCard, null, Modifier.size(17.dp)) })
        }
        if (initialSourceId == null) AccountPicker(message(R.string.msg_origin_account), sourceId, state.accounts.map { ownAccountOption(it.id, it, vm.balanceHidden) }, { sourceId = it; vm.clearError() })
        LocalizedText(message(R.string.msg_available_ad232, if (vm.balanceHidden) "••••" else Money.format(source.balanceMinor, source.currency)), style = MaterialTheme.typography.bodySmall, color = Muted)
        if (options.isEmpty()) {
            EmptyState(message(R.string.msg_everything_up_to_date_on, source.currency), message(R.string.msg_there_are_no_outstanding_in_this_coin, if (type == "services") message(R.string.msg_services_5cbd4) else message(R.string.msg_cards)))
        } else {
            AccountPicker(if (type == "services") message(R.string.msg_registered_service) else message(R.string.msg_card), selectedId,
                options, { id ->
                selectedId = id
                val initial = if (type == "services") bills.find { it.id == id }?.amountMinor else cards.find { it.id == id }?.minimumMinor
                amount = initial?.let { BigDecimal.valueOf(it, 2).toPlainString() } ?: ""
                vm.clearError()
            })
            Card(shape = RoundedCornerShape(20.dp), colors = CardDefaults.cardColors(containerColor = Color.White)) {
                Column(Modifier.fillMaxWidth().padding(18.dp)) {
                    if (bill != null) {
                        DetailLine(message(R.string.msg_outstanding_balance_f27a9, demoText(bill.category)), Money.format(bill.amountMinor, bill.currency))
                        LocalizedText(message(R.string.msg_registered_fictitious_service), style = MaterialTheme.typography.bodySmall, color = Muted)
                    }
                    if (card != null) {
                        DetailLine(message(R.string.msg_outstanding_balance), Money.format(card.outstandingMinor, card.currency))
                        DetailLine(message(R.string.msg_minimum_payment), Money.format(card.minimumMinor, card.currency))
                        LocalizedText(message(R.string.msg_deadline, displayDate(card.dueDate)), style = MaterialTheme.typography.bodySmall, color = Muted)
                    }
                }
            }
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                if (card != null && card.minimumMinor > 0) AssistChip(onClick = { amount = BigDecimal.valueOf(card.minimumMinor, 2).toPlainString() }, label = { LocalizedText(message(R.string.msg_minimum_payment)) })
                AssistChip(onClick = { amount = BigDecimal.valueOf(bill?.amountMinor ?: card!!.outstandingMinor, 2).toPlainString() }, label = { LocalizedText(message(R.string.msg_total_balance)) })
                AssistChip(onClick = { amount = "" }, label = { LocalizedText(message(R.string.msg_other_amount)) })
            }
            AmountField(amount, { amount = it; vm.clearError() }, message(R.string.msg_amount_to_pay), source.currency.name,
                Modifier.testTag("payment-amount"))
            OutlinedTextField(note, { note = it; vm.clearError() }, Modifier.fillMaxWidth(), label = { LocalizedText(message(R.string.msg_concept_optional)) }, shape = RoundedCornerShape(17.dp), maxLines = 3)
            ErrorBanner(vm.error, vm::clearError)
            InfoBanner(message(R.string.msg_the_payment_will_only_update_the_trial_balance_no))
            LargeButton(message(R.string.msg_continue), { focus.clearFocus(); vm.stagePayment(source.id, if (type == "services") selectedId else null, if (type == "cards") selectedId else null, amount, note) }, Modifier.testTag("payment-next"), !vm.busy && sourceId.isNotBlank() && selectedId.isNotBlank())
        }
        if (state.bills.any { it.paid } && type == "services") {
            SectionTitle(message(R.string.msg_paid_services))
            state.bills.filter { it.paid }.forEach { LocalizedText(message(R.string.msg_paid_on_trial, bankDisplayLabel(it.name, it.contract)), color = Teal, style = MaterialTheme.typography.bodyMedium) }
        }
    }
}

@Composable
fun ReviewScreen(vm: AppViewModel, state: BankState) {
    val pending = vm.pending ?: return
    val source = state.accounts.first { it.id == pending.sourceId }
    var code by rememberSaveable(pending) { mutableStateOf("") }
    val focus = LocalFocusManager.current
    val transfer = pending is PendingOperation.Transfer
    Page(if (transfer) message(R.string.msg_review_transfer) else message(R.string.msg_review_payment), message(R.string.msg_one_last_look_before_confirming), vm::cancelPending) {
        LocalizedText(Money.format(pending.amountMinor, source.currency), style = MaterialTheme.typography.headlineLarge)
        Card(shape = RoundedCornerShape(22.dp), colors = CardDefaults.cardColors(containerColor = Color.White)) {
            Column(Modifier.fillMaxWidth().padding(20.dp)) {
                DetailLine(message(R.string.msg_from), joinedText(accountDisplayName(source, demo = true), " · •••• ${source.number.takeLast(4)}"))
                DetailLine(message(R.string.msg_towards), bankDisplayLabel(pending.destination))
                if (pending.note.isNotEmpty()) DetailLine(message(R.string.msg_concept), pending.note)
                HorizontalDivider(color = Border, modifier = Modifier.padding(vertical = 10.dp))
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) { LocalizedText(message(R.string.msg_testing_commission), color = Muted); LocalizedText(Money.format(0, source.currency)) }
                Spacer(Modifier.height(12.dp))
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) { LocalizedText(message(R.string.msg_test_total), style = MaterialTheme.typography.titleMedium); LocalizedText(Money.format(pending.amountMinor, source.currency), style = MaterialTheme.typography.titleMedium) }
            }
        }
        InfoBanner(message(R.string.msg_no_real_money_will_be_moved_this_authorization_only))
        SectionTitle(message(R.string.msg_test_authorization))
        LocalizedText(message(R.string.msg_test_code), color = Teal, style = MaterialTheme.typography.titleMedium)
        OutlinedTextField(code, { code = it; vm.clearError() }, Modifier.fillMaxWidth().testTag("confirm-code"), label = { LocalizedText(message(R.string.msg_authorization_code)) },
            enabled = !vm.busy, shape = RoundedCornerShape(17.dp), singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number, imeAction = ImeAction.Done))
        ErrorBanner(vm.error, vm::clearError)
        LargeButton(if (vm.busy) message(R.string.msg_saving_operation) else if (transfer) message(R.string.msg_confirm_transfer) else message(R.string.msg_confirm_payment),
            { focus.clearFocus(); vm.authorize(code) }, Modifier.testTag("confirm-submit"), enabled = !vm.busy)
    }
}

@Composable
fun ReceiptScreen(receipt: Receipt, state: BankState, onFinish: () -> Unit) {
    val context = LocalContext.current
    val source = state.accounts.find { it.id == receipt.sourceAccountId }
    Page(message(R.string.msg_everything_ready), message(R.string.msg_test_operation_completed)) {
        Box(Modifier.align(Alignment.CenterHorizontally).size(74.dp).clip(CircleShape).background(Lime), contentAlignment = Alignment.Center) {
            LocalizedIcon(Icons.Default.Check, null, tint = Forest, modifier = Modifier.size(36.dp))
        }
        LocalizedText(Money.format(receipt.amountMinor, receipt.currency), style = MaterialTheme.typography.headlineLarge, modifier = Modifier.align(Alignment.CenterHorizontally))
        Card(shape = RoundedCornerShape(22.dp), colors = CardDefaults.cardColors(containerColor = Color.White)) {
            Column(Modifier.padding(20.dp)) {
                DetailLine(message(R.string.msg_operation), demoText(receipt.title))
                DetailLine(message(R.string.msg_from), source?.let { joinedText(accountDisplayName(it, demo = true), " · •••• ${it.number.takeLast(4)}") } ?: receipt.sourceAccountId)
                DetailLine(message(R.string.msg_destination), bankDisplayLabel(receipt.destination))
                DetailLine(message(R.string.msg_date), dateText(receipt.timestamp, true))
                DetailLine(message(R.string.msg_test_reference), receipt.reference)
                if (receipt.note.isNotBlank()) DetailLine(message(R.string.msg_concept), receipt.note)
                DetailLine(message(R.string.msg_testing_commission), Money.format(receipt.feeMinor, receipt.currency))
            }
        }
        InfoBanner(message(R.string.msg_fictitious_receipt_no_real_money_was_moved))
        LargeButton(message(R.string.msg_share_receipt), {
            shareText(context, message(R.string.msg_test_receipt), message(R.string.msg_test_mode_no_real_money_moved_amount_destination_date, demoText(receipt.title), Money.format(receipt.amountMinor, receipt.currency), receipt.destination, dateText(receipt.timestamp, true), receipt.reference, receipt.note, Money.format(receipt.feeMinor, receipt.currency)))
        })
        OutlinedButton(onClick = onFinish, modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp), shape = RoundedCornerShape(17.dp)) { LocalizedText(message(R.string.msg_back_to_top)) }
    }
}
