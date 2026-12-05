package com.santacruz.modern.ui

import com.santacruz.modern.R
import com.santacruz.modern.i18n.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.unit.dp
import com.santacruz.modern.data.Account
import com.santacruz.modern.data.Money
import com.santacruz.modern.network.LiveAccountProduct
import com.santacruz.modern.network.LiveProductType
import com.santacruz.modern.network.LiveParty
import java.math.BigDecimal
import java.text.Normalizer
import java.util.Locale
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull

data class AccountPickerOption(val id: String, val title: CharSequence, val detail: CharSequence, val searchText: CharSequence) {
    override fun toString() = "AccountPickerOption([redacted])"
}

private fun searchable(value: CharSequence): String = Normalizer.normalize(value.toString(), Normalizer.Form.NFD)
    .replace(Regex("\\p{M}+"), "").replace('/', ' ').replace('\\', ' ').lowercase(Locale.ROOT)

fun filterAccountOptions(options: List<AccountPickerOption>, query: String): List<AccountPickerOption> {
    val terms = searchable(query).trim().split(Regex("\\s+")).filter(String::isNotEmpty)
    if (terms.isEmpty()) return options
    return options.filter { option ->
        val text = searchable(option.searchText)
        terms.all(text::contains)
    }
}

/** Editing clears the actual selection; only tapping a bank-provided result can select it again. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AccountPicker(label: CharSequence, selected: String, options: List<AccountPickerOption>, onSelected: (String) -> Unit,
    modifier: Modifier = Modifier, ready: Boolean = true, onLoad: () -> Unit = {}, enabled: Boolean = true) {
    var expanded by remember { mutableStateOf(false) }
    var waitingToOpen by remember { mutableStateOf(false) }
    var query by remember { mutableStateOf("") }
    var editing by remember { mutableStateOf(false) }
    val focus = LocalFocusManager.current
    val windowFocused = LocalWindowInfo.current.isWindowFocused
    val choice = options.find { it.id == selected }
    val context = androidx.compose.ui.platform.LocalContext.current
    val configuration = androidx.compose.ui.platform.LocalConfiguration.current
    val searchableOptions = remember(options, context, configuration) {
        options.map { it.copy(searchText = joinedText(it.searchText, " ", it.title, " ", it.detail).resolve(context)) }
    }
    val results = remember(searchableOptions, query) { filterAccountOptions(searchableOptions, query) }

    fun open() {
        if (!editing) query = ""
        if (ready) expanded = true else { waitingToOpen = true; onLoad() }
    }
    // A loading dialog can finish before the Activity regains focus; keep the user's opening intent until then.
    LaunchedEffect(ready, enabled, windowFocused) {
        if (ready && enabled && windowFocused && waitingToOpen) { waitingToOpen = false; expanded = true }
    }
    LaunchedEffect(selected, enabled) {
        if (enabled && editing && selected.isNotEmpty()) onSelected("")
    }

    ExposedDropdownMenuBox(expanded = expanded && enabled, onExpandedChange = { shouldOpen ->
        if (enabled) { if (shouldOpen) open() else expanded = false }
    }, modifier = modifier.fillMaxWidth()) {
        OutlinedTextField(
            value = if (expanded || editing) query else choice?.title?.let { localized(it) }.orEmpty(),
            onValueChange = { value ->
                query = value; editing = true
                onSelected("")
                if (ready) expanded = true else { waitingToOpen = true; onLoad() }
            },
            modifier = Modifier.fillMaxWidth().menuAnchor(MenuAnchorType.PrimaryEditable, enabled),
            enabled = enabled, label = { LocalizedText(label) }, placeholder = { LocalizedText(message(R.string.msg_select_or_search)) },
            maxLines = 2, shape = RoundedCornerShape(16.dp),
            supportingText = { LocalizedText(if (expanded || editing) message(R.string.msg_type_to_search_and_choose_a_result) else choice?.detail ?: message(R.string.msg_tap_to_choose_or_write)) },
            trailingIcon = {
                if (query.isNotEmpty() && (expanded || editing)) IconButton(onClick = {
                    query = ""; editing = true; onSelected(""); expanded = ready
                }) { LocalizedIcon(Icons.Default.Close, message(R.string.msg_clear_search)) }
                else ExposedDropdownMenuDefaults.TrailingIcon(expanded, Modifier.menuAnchor(MenuAnchorType.SecondaryEditable, enabled))
            },
        )
        ExposedDropdownMenu(expanded = expanded && enabled && ready, onDismissRequest = { expanded = false },
            shape = RoundedCornerShape(16.dp), containerColor = MaterialTheme.colorScheme.surface, border = BorderStroke(1.dp, Border)) {
            if (results.isEmpty()) {
                DropdownMenuItem(text = { LocalizedText(if (options.isEmpty()) message(R.string.msg_no_options_available) else message(R.string.msg_no_matches_try_another_piece_of_information)) }, onClick = {}, enabled = false)
            }
            results.forEach { option ->
                DropdownMenuItem(text = {
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        LocalizedText(option.title, style = MaterialTheme.typography.bodyLarge)
                        if (option.detail.isNotBlank()) LocalizedText(option.detail, style = MaterialTheme.typography.bodySmall, color = Muted)
                    }
                }, trailingIcon = {
                    if (option.id == selected) LocalizedIcon(Icons.Default.Check, message(R.string.msg_selected), tint = Forest)
                }, onClick = {
                    onSelected(option.id); expanded = false; editing = false; query = ""; focus.clearFocus()
                }, contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp))
            }
        }
    }
}

private fun JsonObject.pickerText(vararg keys: String): String? = keys.firstNotNullOfOrNull { key ->
    (get(key) as? JsonPrimitive)?.contentOrNull?.takeIf(String::isNotBlank)
}

/** Present packed bank labels as distinct parts; raw names, search data and wire records stay intact. */
internal fun bankDisplayLabel(value: String, vararg identifiers: String): String {
    fun identity(text: String): String {
        val trimmed = text.trim()
        val number = trimmed.replace(Regex("[\\s-]"), "")
        return if (number.matches(Regex("[0-9]+"))) transferNumber(number) else trimmed
    }
    val known = identifiers.filter(String::isNotBlank).map(::identity).toSet()
    return value.split('/', '\\').map(String::trim).filter(String::isNotBlank)
        .filterNot { identity(it) in known }.distinctBy { it.lowercase(Locale.ROOT) }.joinToString(" · ")
}

internal fun accountDisplayName(account: Account, demo: Boolean = false): CharSequence =
    bankDisplayLabel(account.name, account.number, account.currency.name,
        if (account.currency.name == "DOP") "RD$" else "US$").takeIf(String::isNotBlank)
        ?.let { if (demo) demoText(it) else it } ?: message(R.string.msg_account)

private fun LiveParty.displayIdentifiers(): Array<String> = listOfNotNull(number,
    raw.pickerText("accountNumber"), raw.pickerText("payeeNumber"), raw.pickerText("contractNumber"),
    raw.pickerText("maskedNumber"), currency, transferCurrency(currency),
    if (transferCurrency(currency) == "DOP") "RD$" else if (transferCurrency(currency) == "USD") "US$" else null).toTypedArray()

internal fun compactAccountType(value: CharSequence): CharSequence = when (searchable(value).trim()) {
    "savings", "ahorros", "cuenta de ahorro", "cuenta de ahorros" -> message(R.string.msg_savings)
    "checking", "corriente", "cuenta corriente" -> message(R.string.msg_current)
    "creditcard", "credit_card", "tarjeta de credito" -> message(R.string.msg_card)
    "account", "bank", "cuenta" -> message(R.string.msg_account)
    else -> value
}

private fun currencyLabel(currency: String): String = if (currency in setOf("DOP", "RD$", "PESOS")) "RD$" else currency
private fun maskedAccount(number: String, bankMask: String? = null, digits: Int = 6): String {
    val suffix = bankMask?.filter(Char::isDigit)?.takeLast(digits)?.takeIf { it.length >= 4 }
        ?: number.filter(Char::isDigit).takeLast(digits).ifBlank { "••••" }
    return "•••• $suffix"
}

internal fun livePartyMask(party: LiveParty, own: Boolean, card: Boolean, fallbackDigits: Int = 6, service: Boolean = false): String {
    val raw = party.raw
    val number = if (own) party.number else (if (service) raw.pickerText("contractNumber") else null)
        ?: raw.pickerText("payeeNumber") ?: party.number
    val cardAccount = card || listOf("payeeType", "typeShortName", "accountType", "type").any {
        raw.pickerText(it)?.uppercase(Locale.ROOT)?.replace("_", "") in setOf("CREDITCARD", "DEBITCARD", "CC")
    }
    val bankMask = raw.pickerText("maskedNumber").takeUnless { service && raw.pickerText("contractNumber") != null }
    val boundedBankMask = bankMask?.takeIf { value -> value.count(Char::isDigit) in 4..6 &&
        value.any { it in "•*xX#" } && value.all { it.isDigit() || it.isWhitespace() || it in "•*xX#-" } }
    return when {
        cardAccount -> maskedAccount(number, bankMask, digits = 4)
        service && raw.pickerText("contractNumber") != null -> maskedAccount(number, digits = 6)
        bankMask == null -> maskedAccount(number, digits = fallbackDigits)
        own -> maskedAccount(number, bankMask)
        else -> boundedBankMask ?: maskedAccount(number, bankMask)
    }
}

/** Separate packed labels and known identifiers without changing the bank-owned identity. */
internal fun livePartySummary(party: LiveParty, own: Boolean = true, card: Boolean = false, service: Boolean = false): String {
    val mask = livePartyMask(party, own, card, fallbackDigits = 4, service = service)
    val label = party.raw.pickerText("alias", "name", "customerName")
        ?.let { bankDisplayLabel(it, *party.displayIdentifiers()) }?.takeIf(String::isNotBlank) ?: mask
    return listOf(label, mask, party.currency).distinct().joinToString(" · ")
}

private fun JsonObject.availableMinor(): Long? = pickerText("availableBalance")?.let { value ->
    runCatching { BigDecimal(value).movePointRight(2).longValueExact() }.getOrNull()
}

private fun availableDetail(currency: String, money: String?, hidden: Boolean): CharSequence = when {
    hidden -> "${currencyLabel(currency)} · ••••"
    money != null -> message(R.string.msg_available_6649b, money.replace("US$ ", "USD "))
    else -> currencyLabel(currency)
}

fun ownAccountOption(id: String, account: Account, hideBalance: Boolean = false): AccountPickerOption = AccountPickerOption(
    id, joinedText(compactAccountType(accountDisplayName(account)), " · ", maskedAccount(account.number)),
    availableDetail(account.currency.name, Money.format(account.balanceMinor, account.currency), hideBalance),
    message(R.string.msg_text_de461ad42077, account.name, account.number, account.currency.name, if (account.currency.name == "DOP") "RD pesos" else "dólares USD"),
)

fun liveAccountOption(id: String, party: LiveParty, own: Boolean, products: List<LiveAccountProduct> = emptyList(),
    hideBalance: Boolean = false, sameBank: Boolean = false, card: Boolean = false, service: Boolean = false): AccountPickerOption {
    val raw = party.raw
    val number = if (own) party.number else (if (service) raw.pickerText("contractNumber") else null)
        ?: raw.pickerText("payeeNumber") ?: party.number
    val currencyCode = transferCurrency(party.currency)
    val fullAccountNumber = party.number.trim().takeIf { it.matches(Regex("[0-9]+")) }
    val product = if (own && fullAccountNumber != null) products.filter { transferNumber(it.account.number) == transferNumber(fullAccountNumber) &&
        it.account.currency.name == currencyCode }.singleOrNull() else null
    val mask = livePartyMask(party, own, card || product?.type == LiveProductType.CREDIT_CARD, service = service)
    val type = raw.pickerText("typeName", "typeShortName", "accountType")
        ?: product?.raw?.pickerText("accountType", "productName") ?: raw.pickerText("alias") ?: product?.account?.name ?: message(R.string.msg_account)
    fun label(value: String) = bankDisplayLabel(value, *party.displayIdentifiers()).takeIf(String::isNotBlank)
    val name = if (own) compactAccountType(if (type is String) label(type) ?: message(R.string.msg_account) else type)
        else raw.pickerText("customerName", "name", "alias")?.let(::label)
            ?: message(if (service) R.string.msg_registered_service else R.string.msg_beneficiary)
    val bank = raw.pickerText("bankName")?.let { bankDisplayLabel(it) } ?: if (sameBank) "Banco Santa Cruz" else null
    val provider = if (service) raw.pickerText("companyName", "companyServiceName")?.let(::label)?.takeIf { it != name } else null
    val balance = if (own) {
        val minor = raw.availableMinor() ?: product?.raw?.availableMinor()
        val currency = com.santacruz.modern.data.Currency.entries.find { it.name == currencyCode }
        when {
            minor != null && currency != null -> Money.format(minor, currency)
            else -> null
        }
    } else null
    val detail = if (own) availableDetail(currencyCode, balance, hideBalance)
        else if (service && raw.pickerText("contractNumber") != null) joinedText(
            provider?.let { "$it · " }.orEmpty(), message(R.string.ux_service_contract_number), ": ", mask, " · ", currencyLabel(currencyCode))
        else listOfNotNull(provider, bank, mask, currencyLabel(currencyCode)).joinToString(" · ")
    return AccountPickerOption(id, if (own) joinedText(name, " · ", mask) else name, detail,
        listOfNotNull(number, party.currency, raw.pickerText("alias"), raw.pickerText("customerName"), raw.pickerText("name"), type, bank,
            raw.pickerText("contractNumber"), provider, product?.account?.name,
            if (currencyCode == "DOP") "RD pesos" else if (currencyCode == "USD") "dólares US$" else null).joinToString(" "))
}
