package com.santacruz.modern.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.santacruz.modern.R
import com.santacruz.modern.i18n.*
import com.santacruz.modern.network.*
import java.time.LocalDate
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import kotlinx.serialization.json.JsonObject

@Composable
fun LiveCardOperationsScreen(service: LiveCardOperations, onBack: () -> Unit, onChanged: () -> Unit) {
    val scope = rememberCoroutineScope()
    var state by remember(service) { mutableStateOf(service.snapshot()) }
    var cards by remember(service) { mutableStateOf(emptyList<JsonObject>()) }
    var selected by remember(service) { mutableStateOf<JsonObject?>(null) }
    var countries by remember(service) { mutableStateOf(emptyList<JsonObject>()) }
    var country by remember(service) { mutableStateOf<JsonObject?>(null) }
    var destinations by remember(service) { mutableStateOf(emptyList<CardDestination>()) }
    var from by remember { mutableStateOf("") }
    var to by remember { mutableStateOf("") }
    var phone by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    var requestId by remember { mutableStateOf(0) }
    var error by remember { mutableStateOf<CharSequence?>(null) }
    var loaded by remember { mutableStateOf(false) }
    var checked by remember { mutableStateOf(false) }
    fun request(action: suspend () -> Unit) {
        if (busy) return
        busy = true; requestId++; error = null
        scope.launch {
            try { action(); state = service.snapshot(); if (state is CardOperationState.Completed) onChanged() }
            catch (cancelled: CancellationException) { throw cancelled }
            catch (failure: Exception) { state = service.snapshot(); error = failure.displayMessage ?: bankConnectionError(failure) }
            finally { busy = false }
        }
    }
    fun load() = request {
        selected = null; checked = false; loaded = false
        cards = service.load(); loaded = true
        if (service.operation == CardOperation.TRAVEL) countries = service.countries()
    }
    DisposableEffect(service) { onDispose { service.clear() } }
    LaunchedEffect(service) { load() }
    BackHandler { if (!busy) onBack() }
    BankFeedbackHost(busy, message(R.string.co_loading), error, requestId) {
        Surface(color = Ivory, modifier = Modifier.fillMaxSize()) {
            Box(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding().testTag("card-operation-screen")) {
                Page(message(service.operation.title), onBack = { if (!busy) onBack() }) {
                    when (val current = state) {
                        CardOperationState.Editing -> {
                            LocalizedText(message(R.string.co_select_card))
                            if (loaded && cards.isEmpty()) LocalizedText(message(R.string.co_no_cards))
                            cards.forEachIndexed { index, card ->
                                OutlinedButton(onClick = { selected = card }, enabled = !busy,
                                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("card-operation-card-$index")) {
                                    LocalizedText(joinedText(if (selected == card) "✓ " else "", cardSummary(card)))
                                }
                            }
                            selected?.let { card ->
                                if (service.operation == CardOperation.STATUS) {
                                    val uses = service.uses(card)
                                    if (uses.isEmpty()) LocalizedText(message(R.string.co_no_actions))
                                    uses.forEachIndexed { index, use ->
                                        val active = use.cardBoolean("active") == true
                                        LocalizedText(joinedText(use.cardText("description").orEmpty(), " · ", message(if (active) R.string.msg_enabled else R.string.msg_suspended)))
                                        LargeButton(message(if (active) R.string.msg_suspend_67ad1 else R.string.msg_enable_70a09, use.cardText("description").orEmpty()),
                                            { request { service.review(card, use) } }, Modifier.testTag("card-operation-use-$index"), enabled = !busy)
                                    }
                                } else if (service.operation == CardOperation.TRAVEL) {
                                    var expanded by remember { mutableStateOf(false) }
                                    Box {
                                        OutlinedButton(onClick = { expanded = true }, enabled = !busy, modifier = Modifier.testTag("card-operation-country")) { LocalizedText(country?.cardText("description") ?: message(R.string.co_country)) }
                                        DropdownMenu(expanded, { expanded = false }) {
                                            countries.forEach { option -> DropdownMenuItem(text = { LocalizedText(option.cardText("description").orEmpty()) }, onClick = { country = option; expanded = false }) }
                                        }
                                    }
                                    OutlinedTextField(from, { from = it }, label = { LocalizedText(message(R.string.co_from)) }, modifier = Modifier.fillMaxWidth().testTag("card-operation-from"), enabled = !busy)
                                    OutlinedTextField(to, { to = it }, label = { LocalizedText(message(R.string.co_to)) }, modifier = Modifier.fillMaxWidth().testTag("card-operation-to"), enabled = !busy)
                                    OutlinedTextField(phone, { phone = it }, label = { LocalizedText(message(R.string.co_phone)) }, modifier = Modifier.fillMaxWidth().testTag("card-operation-phone"), enabled = !busy)
                                    OutlinedButton(onClick = {
                                        val start = runCatching { LocalDate.parse(from) }.getOrNull()
                                        val end = runCatching { LocalDate.parse(to) }.getOrNull()
                                        if (country == null || start == null || end == null || start < LocalDate.now() || end < start || !phone.matches(Regex("[+0-9 ()-]{5,30}"))) {
                                            error = message(R.string.co_invalid_travel); requestId++
                                        } else { destinations = destinations + CardDestination(country!!, start, end, phone); country = null; from = ""; to = ""; phone = "" }
                                    }, enabled = !busy, modifier = Modifier.testTag("card-operation-add-destination")) { LocalizedText(message(R.string.co_add_destination)) }
                                    destinations.forEachIndexed { index, destination ->
                                        LocalizedText(destinationSummary(destination))
                                        TextButton(onClick = { destinations = destinations.filterIndexed { i, _ -> i != index } }, enabled = !busy) { LocalizedText(message(R.string.msg_delete)) }
                                    }
                                    LargeButton(message(R.string.msg_review_change), { request { service.review(card, destinations = destinations) } }, Modifier.testTag("card-operation-review"), enabled = destinations.isNotEmpty() && !busy)
                                } else LargeButton(message(R.string.msg_review_change), { request { service.review(card) } }, Modifier.testTag("card-operation-review"), enabled = !busy)
                            }
                            TextButton(onClick = { load() }, enabled = !busy) { LocalizedText(message(R.string.msg_update_card_status)) }
                        }
                        is CardOperationState.Review -> {
                            LocalizedText(current.review.label, style = MaterialTheme.typography.titleLarge)
                            LocalizedText(cardSummary(current.review.card))
                            LocalizedText(message(if (service.operation in setOf(CardOperation.LOST, CardOperation.STOLEN)) R.string.co_loss_warning else R.string.co_review))
                            current.review.destinations.forEach { LocalizedText(destinationSummary(it)) }
                            LargeButton(message(R.string.msg_confirm_change_with_the_bank), { request { service.submit(current.review.id) } }, Modifier.testTag("card-operation-confirm"), enabled = !busy)
                            TextButton(onClick = { request { service.edit() } }, enabled = !busy) { LocalizedText(message(R.string.msg_cancel)) }
                        }
                        is CardOperationState.Challenge -> CardOperationChallenge(current.challenge, busy) { first, second, complete ->
                            request { try { service.answer(first, second); complete(service.snapshot() is CardOperationState.Completed) } catch (error: Exception) { complete(false); throw error } }
                        }
                        is CardOperationState.Contract -> NativeBankContract(current.terms, busy,
                            onLoad = { request { service.contractTerms() } }, onAccept = { request { service.acceptContract() } })
                        is CardOperationState.Completed -> LocalizedText(plainBankText(current.text), Modifier.testTag("card-operation-completed"))
                        CardOperationState.Unknown -> {
                            LocalizedText(message(R.string.msg_the_result_of_the_card_change_is_to_be))
                            cards.forEach { LocalizedText(cardSummary(it)) }
                            TextButton(onClick = { load() }, enabled = !busy) { LocalizedText(message(R.string.msg_update_card_status)) }
                            Row { Checkbox(checked, { checked = it }, enabled = loaded && !busy); LocalizedText(message(R.string.msg_i_have_already_checked_with_the_bank_the_status)) }
                            LargeButton(message(R.string.msg_confirm_card_review), { request { service.acknowledgeReconciled() } }, enabled = checked && loaded && !busy)
                        }
                    }
                }
            }
        }
    }
}

private fun cardSummary(card: JsonObject): CharSequence = joinText(listOfNotNull(card.cardText("creditCardType"),
    "•••• ${card.cardText("number").orEmpty().takeLast(4)}", card.cardText("currency"), card.cardText("status")), " · ")
private fun destinationSummary(destination: CardDestination): CharSequence = "${destination.country.cardText("description")} · ${destination.from} → ${destination.to} · ${destination.phone}"

@Composable
internal fun NativeBankContract(terms: String?, busy: Boolean, onLoad: () -> Unit, onAccept: () -> Unit) {
    var accepted by remember(terms) { mutableStateOf(false) }
    var laidOut by remember(terms) { mutableStateOf(false) }
    val scroll = rememberScrollState()
    val plain = terms?.let(::plainBankText)?.takeIf { it.isNotBlank() }
    LocalizedText(message(R.string.msg_bank_contract), style = MaterialTheme.typography.titleLarge)
    if (plain == null) TextButton(onClick = onLoad, enabled = !busy) { LocalizedText(message(R.string.msg_consult_bank_terms)) }
    else {
        LocalizedText(plain, Modifier.fillMaxWidth().heightIn(max = 300.dp).verticalScroll(scroll).onGloballyPositioned { laidOut = true })
        Row { Checkbox(accepted, { accepted = it }, enabled = !busy && laidOut && !scroll.canScrollForward); LocalizedText(message(R.string.msg_i_have_read_and_accept_the_terms_sent_by)) }
        LargeButton(message(R.string.msg_accept_contract_and_continue), onAccept, enabled = accepted && laidOut && !scroll.canScrollForward && !busy)
    }
}

@Composable
private fun CardOperationChallenge(challenge: CardAdministrationResult.Challenge, busy: Boolean, answer: (String, String, (Boolean) -> Unit) -> Unit) {
    var first by remember(challenge.verificationKey) { mutableStateOf("") }
    var second by remember(challenge.verificationKey) { mutableStateOf("") }
    val type = challenge.data.cardText("__type")
    val combined = type == "CHALLENGE-QUESTIONS-PLUS-TOKEN"
    val question = type?.contains("QUESTIONS") == true
    var questionReady by remember(challenge.verificationKey) { mutableStateOf(false) }
    val codeEligible = challenge.supported && (!question || combined) && type != "SII-TOTP"
    val sms = rememberAutomaticBankCode(if (codeEligible) challenge.verificationKey else null, !busy, emptyList(), true,
        directSms = type == "SMS", receivedSinceMillis = challenge.receivedSinceMillis,
        onSend = { _, complete -> complete(false) }, )
    LocalizedText(plainBankText(challenge.description))
    LocalizedText(plainBankText(challenge.data.cardText("__challengeContent").orEmpty()))
    if (challenge.supported) {
        if (!question || combined) BankCodeVerificationStatus(sms, emptyList(), !busy, "card-operation")
        if (question || sms.manualEntry) OutlinedTextField(first, { first = it; questionReady = false; if (!question) sms.useManualCode() }, label = { LocalizedText(message(R.string.msg_code_or_response)) }, visualTransformation = PasswordVisualTransformation(), enabled = !busy, modifier = Modifier.fillMaxWidth().testTag("card-operation-answer").bankSmsAutofill(challenge.verificationKey, !busy && !question && sms.selected?.shortName == "SMS", first) { first = it })
        if (combined && sms.manualEntry) OutlinedTextField(second, { second = it; sms.useManualCode() }, label = { LocalizedText(message(R.string.msg_bank_code)) }, visualTransformation = PasswordVisualTransformation(), enabled = !busy, modifier = Modifier.fillMaxWidth().bankSmsAutofill(challenge.verificationKey, !busy && sms.selected?.shortName == "SMS", second) { second = it })
        if (combined && !sms.manualEntry && !questionReady) LargeButton(message(R.string.msg_continue), { questionReady = true }, enabled = first.isNotBlank() && first.length <= 100 && !busy)
        if (sms.manualEntry) LargeButton(message(R.string.msg_verify_change), {
            val value = first; val token = if (combined) second else first; first = ""; second = ""; answer(value, token) { }
        }, enabled = !busy && first.isNotBlank() && (!combined || second.isNotBlank()))
    } else CardOfficialAction(message(R.string.msg_validate_on_the_official_channel), message(R.string.msg_use_the_official_channel_if_you_need_another_validation))
}
