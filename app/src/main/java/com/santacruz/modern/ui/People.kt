package com.santacruz.modern.ui

import com.santacruz.modern.R
import com.santacruz.modern.i18n.*
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.santacruz.modern.AppViewModel
import com.santacruz.modern.data.*

@Composable
fun BeneficiariesScreen(vm: AppViewModel, state: BankState, onBack: () -> Unit,
    initialRecipient: ScannedRecipient? = null, onScan: (() -> Unit)? = null, onTransfer: ((Beneficiary) -> Unit)? = null) {
    var adding by rememberSaveable { mutableStateOf(initialRecipient != null) }
    var name by rememberSaveable { mutableStateOf(initialRecipient?.holder ?: "") }
    var bank by rememberSaveable { mutableStateOf(initialRecipient?.bankName ?: "") }
    var number by rememberSaveable { mutableStateOf(initialRecipient?.accountNumber ?: "") }
    var currency by rememberSaveable { mutableStateOf(initialRecipient?.currency?.name ?: "DOP") }
    var kind by rememberSaveable { mutableStateOf(initialRecipient?.kind?.name ?: "SAME_BANK") }
    var savedRecipient by remember { mutableStateOf<Beneficiary?>(null) }
    var deleting by remember { mutableStateOf<Beneficiary?>(null) }
    val focus = LocalFocusManager.current
    if (adding) {
        Page(message(R.string.msg_new_beneficiary), onBack = { if (!vm.busy) { adding = false; vm.clearError() } }) {
            InfoBanner(message(R.string.msg_use_a_fictitious_name_and_account_this_data_is))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(selected = kind == "SAME_BANK", onClick = { kind = "SAME_BANK" }, label = { LocalizedText("Banco Santa Cruz") })
                FilterChip(selected = kind == "OTHER_BANK", onClick = { kind = "OTHER_BANK" }, label = { LocalizedText(message(R.string.msg_other_bank)) })
            }
            OutlinedTextField(name, { name = it; vm.clearError() }, Modifier.fillMaxWidth(), label = { LocalizedText(message(R.string.msg_name_of_beneficiary)) }, singleLine = true, shape = RoundedCornerShape(17.dp))
            if (kind == "OTHER_BANK") OutlinedTextField(bank, { bank = it; vm.clearError() }, Modifier.fillMaxWidth(), label = { LocalizedText(message(R.string.msg_bank)) }, singleLine = true, shape = RoundedCornerShape(17.dp))
            OutlinedTextField(number, { number = it; vm.clearError() }, Modifier.fillMaxWidth(), label = { LocalizedText(message(R.string.msg_test_account_number)) }, singleLine = true, shape = RoundedCornerShape(17.dp),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), supportingText = { LocalizedText(message(R.string.msg_from_to_digits)) })
            ChoiceField(message(R.string.msg_currency), currency, listOf("DOP" to message(R.string.msg_dominican_pesos_dop), "USD" to message(R.string.msg_us_dollars_usd)), { currency = it })
            ErrorBanner(vm.error, vm::clearError)
            LargeButton(if (vm.busy) "Guardando…" else message(R.string.msg_save_beneficiary), {
                focus.clearFocus()
                val savedNumber = number.trim()
                vm.addBeneficiary(name, if (kind == "SAME_BANK") "Banco Santa Cruz" else bank, number, Currency.valueOf(currency), BeneficiaryKind.valueOf(kind)) {
                    savedRecipient = vm.state?.beneficiaries?.lastOrNull { it.accountNumber == savedNumber }
                    adding = false; name = ""; bank = ""; number = ""
                }
            }, Modifier.testTag("demo-beneficiary-save"), enabled = !vm.busy)
        }
    } else {
        Page(message(R.string.msg_beneficiaries), onBack = onBack) {
            if (savedRecipient != null && onTransfer != null) TransferActionButton({ onTransfer(savedRecipient!!) }, onScan, transferModifier = Modifier.testTag("demo-beneficiary-transfer"))
            if (onScan != null) OutlinedButton(onClick = onScan, modifier = Modifier.fillMaxWidth()) { LocalizedText(message(R.string.msg_add_by_qr_or_barcode)) }
            LargeButton(message(R.string.msg_add_beneficiary), { vm.clearError(); adding = true })
            ErrorBanner(vm.error, vm::clearError)
            if (state.beneficiaries.isEmpty()) EmptyState(message(R.string.msg_there_are_no_beneficiaries_yet), message(R.string.msg_save_a_dummy_destination_for_your_test_transfers))
            state.beneficiaries.forEach { beneficiary ->
                Card(shape = RoundedCornerShape(21.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                    Row(Modifier.fillMaxWidth().padding(17.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        Box(Modifier.size(44.dp).clip(CircleShape).background(Lime.copy(alpha = .55f)), contentAlignment = Alignment.Center) {
                            LocalizedText(bankDisplayLabel(beneficiary.name, beneficiary.accountNumber).split(' ', '·').filter(String::isNotBlank).take(2).joinToString("") { it.take(1) }, style = MaterialTheme.typography.titleMedium)
                        }
                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                            LocalizedText(bankDisplayLabel(beneficiary.name, beneficiary.accountNumber), style = MaterialTheme.typography.titleMedium)
                            LocalizedText(bankDisplayLabel(beneficiary.bank), style = MaterialTheme.typography.bodySmall, color = Muted)
                            LocalizedText("•••• ${beneficiary.accountNumber.takeLast(4)} · ${beneficiary.currency}", style = MaterialTheme.typography.bodySmall, color = Muted)
                        }
                        IconButton(onClick = { deleting = beneficiary }, enabled = !vm.busy, modifier = Modifier.testTag("demo-beneficiary-delete-${beneficiary.id}")) { LocalizedIcon(Icons.Default.DeleteOutline, message(R.string.msg_delete_83a8a, bankDisplayLabel(beneficiary.name, beneficiary.accountNumber)), tint = Muted) }
                    }
                }
            }
            LocalizedText(message(R.string.msg_deleting_a_beneficiary_does_not_erase_their_previous_movements), style = MaterialTheme.typography.bodySmall, color = Muted)
        }
    }
    deleting?.let { beneficiary ->
        AlertDialog(onDismissRequest = { if (!vm.busy) deleting = null }, title = { LocalizedText(message(R.string.msg_delete_beneficiary_77c04)) },
            text = { LocalizedText(message(R.string.msg_will_no_longer_appear_in_saved_destinations_your_test, bankDisplayLabel(beneficiary.name, beneficiary.accountNumber))) },
            confirmButton = { TextButton(onClick = { vm.deleteBeneficiary(beneficiary.id) { if (savedRecipient?.id == beneficiary.id) savedRecipient = null; deleting = null } }, enabled = !vm.busy, modifier = Modifier.testTag("demo-beneficiary-confirm-delete")) { LocalizedText(message(R.string.msg_delete)) } },
            dismissButton = { TextButton(onClick = { deleting = null }) { LocalizedText(message(R.string.msg_cancel)) } })
    }
}

@Composable
fun ProfileScreen(vm: AppViewModel, state: BankState, onBack: () -> Unit) {
    var name by rememberSaveable { mutableStateOf(state.profile.name) }
    var email by rememberSaveable { mutableStateOf(state.profile.email) }
    var phone by rememberSaveable { mutableStateOf(state.profile.phone) }
    var saved by rememberSaveable { mutableStateOf(false) }
    var editRevision by rememberSaveable { mutableStateOf(0) }
    val focus = LocalFocusManager.current
    Page(message(R.string.msg_my_profile), onBack = onBack) {
        InfoBanner(message(R.string.msg_this_is_a_fictitious_profile_changing_it_does_not))
        OutlinedTextField(name, { name = it; editRevision++; saved = false; vm.clearError() }, Modifier.fillMaxWidth().testTag("demo-profile-name"), label = { LocalizedText(message(R.string.msg_test_name)) }, singleLine = true, shape = RoundedCornerShape(17.dp))
        OutlinedTextField(email, { email = it; editRevision++; saved = false; vm.clearError() }, Modifier.fillMaxWidth(), label = { LocalizedText(message(R.string.msg_test_email)) }, singleLine = true, shape = RoundedCornerShape(17.dp), keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email))
        OutlinedTextField(phone, { phone = it; editRevision++; saved = false; vm.clearError() }, Modifier.fillMaxWidth(), label = { LocalizedText(message(R.string.msg_test_phone)) }, singleLine = true, shape = RoundedCornerShape(17.dp), keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone))
        ErrorBanner(vm.error, vm::clearError)
        if (saved) InfoBanner(message(R.string.msg_your_trial_profile_has_been_successfully_saved))
        LargeButton(if (vm.busy) "Guardando…" else message(R.string.msg_save_changes), {
            focus.clearFocus()
            val submittedRevision = editRevision
            vm.updateProfile(name, email, phone) { saved = submittedRevision == editRevision }
        }, Modifier.testTag("demo-profile-save"), enabled = !vm.busy)
    }
}
