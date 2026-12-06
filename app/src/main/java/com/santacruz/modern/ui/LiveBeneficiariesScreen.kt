package com.santacruz.modern.ui

import com.santacruz.modern.R
import com.santacruz.modern.i18n.*
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.filled.QrCodeScanner
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.santacruz.modern.network.*
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.launch
import kotlinx.serialization.json.*

/** Real recipients stay in memory. Reads, identity checks and writes remain separate owner actions. */
@Composable
fun LiveBeneficiariesScreen(client: MobileBankClient, onBack: () -> Unit, onChanged: () -> Unit, onSessionExpired: (() -> Unit)? = null,
    initialRecipient: com.santacruz.modern.data.ScannedRecipient? = null,
    onTransfer: ((BeneficiaryTransferTarget) -> Unit)? = null,
    onAdded: ((BeneficiaryTransferTarget) -> Unit)? = null,
    scannerFactory: ((android.content.Context) -> RecipientScanner)? = null,
    startAdding: Boolean = false, initialKind: LiveBeneficiaryKind = LiveBeneficiaryKind.SAME_BANK) {
    val context = LocalContext.current
    val service = remember(client) { LiveBeneficiaryService(client, PersistentSubmissionGuard(context.applicationContext, scope = "beneficiaries")) }
    val scope = rememberCoroutineScope()
    val focus = LocalFocusManager.current
    val lifetime = remember(service) { BeneficiaryUiLifetime() }
    var receivedRecipient by remember { mutableStateOf(initialRecipient) }
    var scanning by remember { mutableStateOf(false) }
    var kind by remember { mutableStateOf(if (initialRecipient?.kind == com.santacruz.modern.data.BeneficiaryKind.OTHER_BANK) LiveBeneficiaryKind.OTHER_BANK else initialKind) }
    var rows by remember { mutableStateOf<List<LiveBankBeneficiary>>(emptyList()) }
    var loaded by remember { mutableStateOf(false) }
    var search by remember { mutableStateOf("") }
    var adding by remember { mutableStateOf(startAdding || initialRecipient != null) }
    var options by remember { mutableStateOf<LiveBeneficiaryOptions?>(null) }
    var contractNumber by remember { mutableStateOf(initialRecipient?.accountNumber ?: "") }
    var alias by remember { mutableStateOf(initialRecipient?.holder ?: "") }
    var comment by remember { mutableStateOf("") }
    var notifyRecipient by remember { mutableStateOf(false) }
    var recipientEmail by remember { mutableStateOf("") }
    var additionalDetails by remember { mutableStateOf(false) }
    var stagedTransferTarget by remember { mutableStateOf<BeneficiaryTransferTarget?>(null) }
    var bankKey by remember { mutableStateOf("") }
    var accountTypeKey by remember { mutableStateOf("") }
    var currencyKeys by remember { mutableStateOf<Set<Int>>(emptySet()) }
    var identificationKey by remember { mutableStateOf("") }
    var identificationNumber by remember { mutableStateOf("") }
    var customerName by remember { mutableStateOf(initialRecipient?.holder ?: "") }
    var answer by remember { mutableStateOf("") }
    var questionReady by remember { mutableStateOf(false) }
    var tokenAnswer by remember { mutableStateOf("") }
    var media by remember { mutableStateOf<List<BankTokenMedium>>(emptyList()) }
    var mediaLoaded by remember { mutableStateOf(false) }
    var mediaError by remember { mutableStateOf<CharSequence?>(null) }
    var result by remember { mutableStateOf(service.snapshot()) }
    var busy by remember { mutableStateOf(false) }
    var busyLabel by remember { mutableStateOf<CharSequence>(message(R.string.msg_consulting_the_bank)) }
    var error by remember { mutableStateOf<CharSequence?>(null) }
    var info by remember { mutableStateOf<CharSequence?>(null) }
    var job by remember { mutableStateOf<Job?>(null) }
    var generation by remember { mutableStateOf(0) }
    var confirming by remember { mutableStateOf<LiveBeneficiaryReview?>(null) }
    var reconciliationRows by remember { mutableStateOf<Map<LiveBeneficiaryKind, List<LiveBankBeneficiary>>>(emptyMap()) }
    var confirmingReconciliation by remember { mutableStateOf(false) }
    var reconciled by remember { mutableStateOf(false) }

    suspend fun ensureScreen() {
        currentCoroutineContext().ensureActive()
        if (!lifetime.active) throw CancellationException("Beneficiary screen closed")
    }

    fun request(label: CharSequence = message(R.string.msg_consulting_the_bank), action: suspend () -> Unit) {
        if (busy || !lifetime.active) return
        focus.clearFocus()
        busyLabel = label
        busy = true
        error = null
        val current = ++generation
        job = scope.launch {
            try {
                action()
                ensureScreen()
                if (generation == current) {
                    val latest = service.snapshot()
                    if (latest is LiveBeneficiaryResult.Rejected && latest.code in setOf("SESSION_EXPIRED", "SESSION_CLOSED", "LOGIN_REQUIRED") && onSessionExpired != null) {
                        onSessionExpired()
                        return@launch
                    }
                    result = latest
                    if (latest is LiveBeneficiaryResult.Rejected && latest.code in setOf("INVALID_TEXT", "INVALID_EMAIL")) additionalDetails = true
                }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (failure: Exception) {
                ensureScreen()
                if (generation == current) {
                    if (failure is BankApiException && failure.code in setOf("SESSION_EXPIRED", "SESSION_CLOSED", "LOGIN_REQUIRED") && onSessionExpired != null) {
                        onSessionExpired()
                        return@launch
                    }
                    error = if (failure is BankApiException) message(R.string.msg_text_e3ab0dba67b3, plainBankText(failure.displayMessage ?: message(R.string.msg_the_bank_was_unable_to_process_the_request)), failure.code)
                        else message(R.string.msg_the_bank_query_could_not_be_completed_check_your)
                    if (failure is BankApiException && failure.code in setOf("INVALID_TEXT", "INVALID_EMAIL")) additionalDetails = true
                    result = service.snapshot()
                }
            } finally {
                if (lifetime.active && generation == current) { busy = false; job = null }
            }
        }
    }

    suspend fun reloadList() {
        busyLabel = message(R.string.msg_loading_beneficiaries_from_the_bank)
        val fetched = service.list(kind)
        ensureScreen()
        rows = fetched
        loaded = true
    }

    fun leave() {
        if (busy) return
        if (result is LiveBeneficiaryResult.Completed) onChanged() else onBack()
    }

    fun cancelAdding() {
        if (busy) return
        if (startAdding) onBack() else { adding = false; error = null }
    }

    fun editAgain() {
        if (!busy) {
            val previousOptions = options
            val selectedBank = previousOptions?.banks?.getOrNull(bankKey.toIntOrNull() ?: -1)
            val selectedType = previousOptions?.accountTypes?.getOrNull(accountTypeKey.toIntOrNull() ?: -1)
            val selectedDocument = previousOptions?.identificationTypes?.getOrNull(identificationKey.toIntOrNull() ?: -1)
            val selectedCurrencies = (result as? LiveBeneficiaryResult.Review)?.review?.draft?.currencies
                ?.mapNotNull { it.beneficiaryText("shortName") }?.toSet()
                ?.takeIf { it.isNotEmpty() }
                ?: currencyKeys.mapNotNull { previousOptions?.currencies?.getOrNull(it)?.beneficiaryText("shortName") }.toSet()
            service.cancel(); result = service.snapshot(); answer = ""; tokenAnswer = ""; info = null; error = null
            stagedTransferTarget = null
            options = null; bankKey = ""; accountTypeKey = ""; currencyKeys = emptySet(); identificationKey = ""
            if (!adding) { loaded = false; rows = emptyList() }
            request {
                busyLabel = message(R.string.msg_consulting_banks_and_recipient_options)
                val fetched = service.options(kind)
                ensureScreen(); options = fetched
                bankKey = selectedBank?.let(fetched.banks::indexOf)?.takeIf { it >= 0 }?.toString().orEmpty()
                accountTypeKey = selectedType?.let(fetched.accountTypes::indexOf)?.takeIf { it >= 0 }?.toString().orEmpty()
                identificationKey = selectedDocument?.let(fetched.identificationTypes::indexOf)?.takeIf { it >= 0 }?.toString().orEmpty()
                currencyKeys = fetched.currencies.mapIndexedNotNull { index, row -> index.takeIf { row.beneficiaryText("shortName") in selectedCurrencies } }.toSet()
                if (!adding) reloadList()
            }
        }
    }

    DisposableEffect(service) {
        onDispose {
            lifetime.active = false
            generation++
            job?.cancel()
            service.cancel()
        }
    }
    BackHandler {
        if (!busy && adding && result is LiveBeneficiaryResult.Idle) cancelAdding()
        else if (!busy && result is LiveBeneficiaryResult.Review) editAgain()
        else leave()
    }

    LaunchedEffect(kind) {
        if (result is LiveBeneficiaryResult.Unknown || result is LiveBeneficiaryResult.Completed) return@LaunchedEffect
        rows = emptyList(); loaded = false; options = null; currencyKeys = emptySet()
        request {
            reloadList()
            busyLabel = message(R.string.msg_consulting_banks_and_recipient_options)
                val fetched = service.options(kind)
            ensureScreen()
            options = fetched
        }
    }

    LaunchedEffect(options, receivedRecipient) {
        val recipient = receivedRecipient ?: return@LaunchedEffect
        val catalogs = options ?: return@LaunchedEffect
        if (kind == LiveBeneficiaryKind.OTHER_BANK && bankKey.isBlank() && recipient.bankName.isNotBlank()) {
            val matches = catalogs.banks.withIndex().filter { (lookupLabel(it.value) as? String)?.equals(recipient.bankName, ignoreCase = true) == true }
            bankKey = matches.singleOrNull()?.index?.toString() ?: ""
        }
        if (currencyKeys.isEmpty() && recipient.currency != null) {
            val matches = catalogs.currencies.withIndex().filter { row ->
                listOf("value", "currency", "shortName", "code").any { row.value.beneficiaryText(it) == recipient.currency.name }
            }
            matches.singleOrNull()?.let { currencyKeys = setOf(it.index) }
        }
    }

    LaunchedEffect(result is LiveBeneficiaryResult.Contract) {
        val contract = result as? LiveBeneficiaryResult.Contract
        if (contract != null && contract.termsHtml == null) request(message(R.string.msg_loading_bank_terms)) { service.contractTerms() }
    }

    val pending = result as? LiveBeneficiaryResult.Challenge
    val pendingSms = pending?.takeIf { current ->
        val type = current.data["__type"]?.let { (it as? JsonPrimitive)?.content }.orEmpty()
        current.supported && (!type.contains("QUESTIONS", true) || type == "CHALLENGE-QUESTIONS-PLUS-TOKEN") && !type.contains("SII-TOTP", true)
    }
    LaunchedEffect(pending?.verificationKey) { questionReady = false }
    val combinedSms = pending?.data?.beneficiaryText("__type") == "CHALLENGE-QUESTIONS-PLUS-TOKEN"
    val smsVerification = rememberAutomaticBankCode(pendingSms?.verificationKey, !busy, media, mediaLoaded,
        directSms = pendingSms?.data?.beneficiaryText("__type") == "SMS",
        receivedSinceMillis = pendingSms?.receivedSinceMillis, mediaFailed = mediaError != null,
        onSend = { medium, complete -> request(message(R.string.msg_requesting_the_code_from_the_bank)) {
            try {
                val offered = service.supportedMedia().singleOrNull { it.shortName == medium.shortName && it.supported }
                    ?: throw BankApiException("TOKEN_MEDIA_UNSUPPORTED", message(R.string.msg_the_bank_does_not_offer_that_channel_for_this))
                service.requestToken(offered); ensureScreen(); if (!combinedSms) answer = ""; tokenAnswer = ""; complete(true) }
            catch (failure: Exception) { complete(false); throw failure }
        } },
        )
    LaunchedEffect(pending?.verificationKey) {
        media = emptyList(); mediaLoaded = false; mediaError = null
        if (pending != null && pending.supported) request(message(R.string.msg_consulting_methods_to_receive_the_code)) {
            try {
                val fetched = service.supportedMedia()
                ensureScreen(); media = fetched
            } catch (cancelled: CancellationException) { throw cancelled }
            catch (failure: Exception) {
                ensureScreen()
                if (failure is BankApiException && failure.code in setOf("SESSION_EXPIRED", "SESSION_CLOSED", "LOGIN_REQUIRED")) throw failure
                mediaError = if (failure is BankApiException) joinedText(plainBankText(failure.displayMessage), " (${failure.code})") else message(R.string.msg_the_validation_channels_could_not_be_consulted)
            }
            mediaLoaded = true
        }
    }

    val uncertain = result as? LiveBeneficiaryResult.Unknown
    val rejected = result as? LiveBeneficiaryResult.Rejected
    val partial = (result as? LiveBeneficiaryResult.Completed)?.partial == true
    val correctable = rejected?.code in setOf("INVALID_ACCOUNT", "INVALID_TEXT", "INVALID_EMAIL", "INVALID_BANK_OPTIONS", "INVALID_CURRENCY", "INVALID_DOCUMENT", "NAME_REQUIRED", "OPTIONS_REQUIRED")
    val responseError = uncertain?.message ?: error?.takeIf { result is LiveBeneficiaryResult.Challenge || result is LiveBeneficiaryResult.Contract }
        ?: mediaError ?: rejected?.takeUnless { correctable }?.let { joinedText(plainBankText(it.message), " (${it.code})") }
        ?: if (partial) message(R.string.msg_the_bank_returned_different_responses_for_various_records_review) else null
    if (scanning) {
        RecipientScanScreen(false, onBack = { scanning = false }, scannerFactory = scannerFactory,
            onRecipient = { recipient ->
                scanning = false
                receivedRecipient = recipient
                contractNumber = recipient.accountNumber
                if (alias.isBlank()) alias = recipient.holder
                customerName = recipient.holder
                kind = if (recipient.kind == com.santacruz.modern.data.BeneficiaryKind.OTHER_BANK) LiveBeneficiaryKind.OTHER_BANK else LiveBeneficiaryKind.SAME_BANK
                bankKey = ""; accountTypeKey = ""; currencyKeys = emptySet(); error = null
            })
        return
    }

    BankFeedbackHost(busy, busyLabel, responseError, generation,
        errorTitle = if (uncertain != null) message(R.string.msg_result_to_be_confirmed) else if (partial) message(R.string.msg_check_the_bank_s_response) else message(R.string.msg_the_request_could_not_be_completed)) {
    Column(Modifier.fillMaxSize().background(Ivory)) {
        when (val current = result) {
            is LiveBeneficiaryResult.Review -> {
                val review = current.review
                val deleting = review.operation == LiveBeneficiaryOperation.DELETE
                Page(if (deleting) message(R.string.msg_delete_beneficiary) else message(R.string.msg_review_recipient), onBack = ::editAgain) {
                    if (review.beneficiary != null) BeneficiaryRow(review.beneficiary, null)
                    review.draft?.let { draft ->
                        if (draft.kind == LiveBeneficiaryKind.OTHER_BANK && review.validated == null) InfoBanner(message(R.string.msg_the_name_and_id_of_this_recipient_are_data))
                        Card(shape = RoundedCornerShape(20.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                            Column(Modifier.fillMaxWidth().padding(20.dp)) {
                                DetailLine(message(R.string.msg_destination_account), draft.contractNumber)
                                if (draft.alias.isNotBlank()) DetailLine(message(R.string.msg_aliases), bankDisplayLabel(draft.alias, draft.contractNumber))
                                if (draft.kind == LiveBeneficiaryKind.OTHER_BANK) {
                                    draft.bank?.let { DetailLine(message(R.string.msg_bank), lookupLabel(it)) }
                                    draft.accountType?.let { DetailLine(message(R.string.msg_account_type), lookupLabel(it)) }
                                    DetailLine(message(R.string.msg_identification), "${draft.identificationType} · ${draft.identificationNumber}")
                                    if (draft.customerName.isNotBlank()) DetailLine(message(R.string.msg_name_entered), bankDisplayLabel(draft.customerName, draft.contractNumber))
                                }
                                if (draft.currencies.isNotEmpty()) DetailLine(message(R.string.msg_selected_currencies), joinText(draft.currencies.map(::lookupLabel), " · "))
                                if (draft.comment.isNotBlank()) DetailLine(message(R.string.msg_comment), draft.comment)
                                if (draft.sendNotification) DetailLine(message(R.string.msg_notification_requested), draft.notificationInfo)
                            }
                        }
                    }
                    review.validated?.let { verified ->
                        SectionTitle(message(R.string.msg_data_verified_by_the_bank))
                        validatedRecipientDetails(verified).forEach { (label, value) -> DetailLine(label, value) }
                    }
                    if (review.validated?.get("PayeesInfo")?.let { it as? JsonObject }?.beneficiaryText("type") == "CREDITCARD" && review.availableCurrencies.isNotEmpty()) {
                        LocalizedText(message(R.string.msg_card_currencies), style = MaterialTheme.typography.titleMedium)
                        review.availableCurrencies.forEach { row ->
                            val selected = review.draft?.currencies?.contains(row) == true
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Checkbox(selected, { checked ->
                                    if (!busy) {
                                        try {
                                            val chosen = review.draft?.currencies.orEmpty().toMutableList()
                                            if (checked && row !in chosen) chosen.add(row) else if (!checked) chosen.remove(row)
                                            service.selectCurrencies(review.id, chosen)
                                            result = service.snapshot(); error = null
                                        } catch (failure: BankApiException) { error = joinedText(plainBankText(failure.displayMessage), " (${failure.code})") }
                                    }
                                }, enabled = !busy)
                                LocalizedText(lookupLabel(row), style = MaterialTheme.typography.bodyMedium)
                            }
                        }
                    }
                    ErrorBanner(error)
                    InfoBanner(if (deleting) message(R.string.msg_this_banked_destination_will_be_deleted_no_transactions_will)
                        else message(R.string.msg_save_will_send_this_data_to_banco_santa_cruz))
                    LargeButton(if (deleting) message(R.string.msg_delete_bank_beneficiary) else message(R.string.msg_save_beneficiary_in_the_bank), {
                        if (deleting) confirming = review else {
                            stagedTransferTarget = beneficiaryTransferTarget(review)
                            request(message(R.string.msg_saving_beneficiary_in_the_bank)) { service.submit(review.id) }
                        }
                    },
                        Modifier.testTag(if (deleting) "live-beneficiaries-delete" else "live-beneficiaries-save"), enabled = !busy && review.canSubmit, loading = busy)
                }
            }
            is LiveBeneficiaryResult.Challenge -> {
                val type = current.data.beneficiaryText("__type")
                val combined = type == "CHALLENGE-QUESTIONS-PLUS-TOKEN"
                val question = type?.contains("QUESTIONS") == true
                Page(if (smsVerification.manualEntry || question) message(R.string.msg_bank_validation) else message(R.string.msg_confirming_with_the_bank), null, onBack = ::leave) {
                    if (question || smsVerification.manualEntry) {
                        LocalizedText(plainBankText(current.description), style = MaterialTheme.typography.bodyLarge)
                        current.data.beneficiaryText("__challengeContent")?.takeIf(String::isNotBlank)?.let { InfoBanner(plainBankText(it)) }
                    }
                    if (current.supported) {
                        if (!question || combined) BankCodeVerificationStatus(smsVerification, media, !busy, "live-beneficiaries")
                        if (question || smsVerification.manualEntry) {
                        OutlinedTextField(answer, { answer = it; error = null; questionReady = false; if (!question) smsVerification.useManualCode() }, Modifier.fillMaxWidth().testTag("live-beneficiaries-code").bankSmsAutofill(pendingSms?.verificationKey, !busy && !question && smsVerification.selected?.shortName == "SMS", answer) { answer = it },
                            label = { LocalizedText(if (question) message(R.string.msg_answer_to_the_question) else message(R.string.msg_bank_authorization_code)) }, shape = RoundedCornerShape(17.dp), singleLine = true, enabled = !busy,
                            visualTransformation = PasswordVisualTransformation(), keyboardOptions = KeyboardOptions(autoCorrectEnabled = false, imeAction = if (combined) ImeAction.Next else ImeAction.Done))
                        }
                        if (combined && smsVerification.manualEntry) {
                            current.data.beneficiaryText("__challengeContentExt")?.takeIf(String::isNotBlank)?.let { InfoBanner(plainBankText(it)) }
                            OutlinedTextField(tokenAnswer, { tokenAnswer = it; error = null; smsVerification.useManualCode() }, Modifier.fillMaxWidth().testTag("live-beneficiaries-token").bankSmsAutofill(pendingSms?.verificationKey, !busy && smsVerification.selected?.shortName == "SMS", tokenAnswer) { tokenAnswer = it },
                                label = { LocalizedText(message(R.string.msg_bank_token_code)) }, shape = RoundedCornerShape(17.dp), singleLine = true, enabled = !busy,
                                visualTransformation = PasswordVisualTransformation(), keyboardOptions = KeyboardOptions(autoCorrectEnabled = false, keyboardType = KeyboardType.NumberPassword, imeAction = ImeAction.Done))
                        }
                        if (combined && !smsVerification.manualEntry && !questionReady) LargeButton(message(R.string.msg_continue), { questionReady = true }, Modifier.testTag("live-beneficiaries-question-continue"), enabled = !busy && answer.isNotBlank() && answer.length <= 100)
                        if (smsVerification.manualEntry) {
                        ErrorBanner(error)
                        LargeButton(message(R.string.msg_verify_with_the_bank), {
                            val enteredAnswer = answer
                            val enteredToken = tokenAnswer
                            request(message(R.string.msg_verifying_your_code_or_response)) {
                                if (combined) service.answerChallenge(enteredAnswer, enteredToken) else service.answerChallenge(enteredAnswer)
                                ensureScreen(); answer = ""; tokenAnswer = ""
                            }
                        }, Modifier.testTag("live-beneficiaries-code-submit"), enabled = !busy && answer.isNotBlank() && (!combined || (answer.length <= 100 && tokenAnswer.matches(Regex("^[0-9]{1,6}$")))))
                        }
                    } else InfoBanner(message(R.string.msg_this_validation_requires_the_bank_s_official_channel_it))
                    TextButton(onClick = { openOfficial(context, BANK_PORTAL) }) { LocalizedText(message(R.string.msg_open_bsc_online)) }
                }
            }
            is LiveBeneficiaryResult.Contract -> BeneficiaryContract(current, busy, error, ::leave,
                { request(message(R.string.msg_loading_bank_terms)) { service.contractTerms() } }, { request(message(R.string.msg_confirming_acceptance_with_the_bank)) { service.acceptContract() } })
            is LiveBeneficiaryResult.Completed -> Page(message(R.string.msg_bank_response), onBack = ::leave) {
                LocalizedText(if (current.operation == LiveBeneficiaryOperation.DELETE) message(R.string.msg_the_bank_responded_to_the_recipient_s_deletion) else message(R.string.msg_the_bank_responded_to_the_recipient_s_registration), style = MaterialTheme.typography.titleLarge)
                current.bankCode?.let { DetailLine(message(R.string.msg_bank_response_code), it) }
                if (current.partial) InfoBanner(message(R.string.msg_the_result_includes_different_answers_for_several_records_review))
                beneficiaryAcknowledgment(current.raw).forEach { (label, value) -> DetailLine(label, value) }
                val target = confirmedBeneficiaryTransferTarget(current, stagedTransferTarget)
                val continueTransfer = onAdded ?: onTransfer
                if (target != null && continueTransfer != null) {
                    LargeButton(message(R.string.ux_continue_transfer), { continueTransfer(target) },
                        Modifier.testTag("live-beneficiaries-transfer"), enabled = !busy)
                }
                LargeButton(message(R.string.msg_back_to_my_accounts), ::leave)
            }
            is LiveBeneficiaryResult.Unknown -> Page(message(R.string.msg_result_to_be_confirmed), message(R.string.msg_do_not_repeat_the_procedure_without_checking_the_bank), onBack = ::leave) {
                ErrorBanner(current.message)
                InfoBanner(message(R.string.msg_the_beneficiary_could_have_been_saved_or_deleted_consult))
                ErrorBanner(error)
                LargeButton(message(R.string.msg_consult_bank_lists), {
                    request {
                        val same = service.list(LiveBeneficiaryKind.SAME_BANK)
                        val other = service.list(LiveBeneficiaryKind.OTHER_BANK)
                        ensureScreen(); reconciliationRows = mapOf(LiveBeneficiaryKind.SAME_BANK to same, LiveBeneficiaryKind.OTHER_BANK to other)
                    }
                }, Modifier.testTag("live-beneficiaries-reconcile-read"), enabled = !busy)
                reconciliationRows.forEach { (rowKind, entries) ->
                    SectionTitle(if (rowKind == LiveBeneficiaryKind.SAME_BANK) "Banco Santa Cruz" else message(R.string.msg_other_banks))
                    if (entries.isEmpty()) LocalizedText(message(R.string.msg_the_bank_returned_an_empty_list), color = Muted)
                    entries.forEach { BeneficiaryRow(it, null) }
                }
                if (reconciliationRows.size == 2) OutlinedButton(onClick = { reconciled = false; confirmingReconciliation = true }, modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp), shape = RoundedCornerShape(17.dp), enabled = !busy) {
                    LocalizedText(message(R.string.msg_i_already_checked_the_result))
                }
                TextButton(onClick = ::leave, enabled = !busy) { LocalizedText(message(R.string.msg_back_to_my_accounts)) }
            }
            else -> {
                if (adding) {
                    Page(message(R.string.msg_new_beneficiary), onBack = ::cancelAdding) {
                        if (receivedRecipient != null) InfoBanner(message(R.string.msg_data_received_from_a_code_check_bank_account_type))
                        OutlinedButton(onClick = { scanning = true }, enabled = !busy,
                            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("live-beneficiaries-scan")) {
                            LocalizedIcon(Icons.Default.QrCodeScanner, null)
                            Spacer(Modifier.width(8.dp))
                            LocalizedText(message(R.string.msg_scan_qr))
                        }
                        BeneficiaryKinds(kind, !busy) { selected ->
                            service.cancel(); result = service.snapshot(); kind = selected; options = null; bankKey = ""; accountTypeKey = ""; currencyKeys = emptySet(); identificationKey = ""; error = null
                        }
                        if (current is LiveBeneficiaryResult.Rejected) ErrorBanner(joinedText(plainBankText(current.message), " (${current.code})"))
                        if (options == null) {
                            ErrorBanner(error)
                            LocalizedText(if (busy) message(R.string.msg_consulting_bank_options) else message(R.string.msg_the_bank_options_could_not_be_consulted), color = Muted)
                            LargeButton(message(R.string.msg_consult_options), { request { busyLabel = message(R.string.msg_consulting_banks_and_recipient_options)
                val fetched = service.options(kind); ensureScreen(); options = fetched } }, enabled = !busy)
                        } else {
                            val catalogs = options!!
                            if (kind == LiveBeneficiaryKind.OTHER_BANK) {
                                ChoiceField(message(R.string.msg_destination_bank), bankKey, catalogs.banks.mapIndexed { index, row -> index.toString() to lookupLabel(row) }, { bankKey = it; error = null }, Modifier.testTag("live-beneficiaries-bank"))
                                ChoiceField(message(R.string.msg_account_type), accountTypeKey, catalogs.accountTypes.mapIndexed { index, row -> index.toString() to lookupLabel(row) }, { accountTypeKey = it; error = null }, Modifier.testTag("live-beneficiaries-account-type"))
                                LocalizedText(message(R.string.msg_account_currencies), style = MaterialTheme.typography.titleMedium)
                                CurrencyChoices(catalogs.currencies, currencyKeys, !busy) { currencyKeys = it; error = null }
                                ChoiceField(message(R.string.msg_identification_type), identificationKey, catalogs.identificationTypes.mapIndexed { index, row -> index.toString() to documentLabel(row) }, { identificationKey = it; error = null }, Modifier.testTag("live-beneficiaries-identification-type"))
                                OutlinedTextField(identificationNumber, { identificationNumber = it; error = null }, Modifier.fillMaxWidth().testTag("live-beneficiaries-identification"), label = { LocalizedText(message(R.string.msg_recipient_identification)) }, singleLine = true, enabled = !busy, shape = RoundedCornerShape(17.dp))
                                OutlinedTextField(customerName, { customerName = it; error = null }, Modifier.fillMaxWidth().testTag("live-beneficiaries-name"), label = { LocalizedText(message(R.string.msg_recipient_s_name)) }, singleLine = true, enabled = !busy, shape = RoundedCornerShape(17.dp),
                                    supportingText = { LocalizedText(message(R.string.msg_for_documents_without_identity_validation_this_name_will_be)) })
                            }
                            OutlinedTextField(contractNumber, { contractNumber = it; error = null }, Modifier.fillMaxWidth().testTag("live-beneficiaries-number"), label = { LocalizedText(message(R.string.msg_recipient_account_number)) }, singleLine = true, enabled = !busy, shape = RoundedCornerShape(17.dp), keyboardOptions = KeyboardOptions(autoCorrectEnabled = false, keyboardType = KeyboardType.Number))
                            DetailsToggle(message(R.string.ux_additional_details), additionalDetails,
                                { additionalDetails = !additionalDetails },
                                modifier = Modifier.fillMaxWidth().testTag("live-beneficiaries-additional-details"), enabled = !busy)
                            if (additionalDetails) {
                                OutlinedTextField(alias, { alias = it; error = null }, Modifier.fillMaxWidth().testTag("live-beneficiaries-alias"), label = { LocalizedText(message(R.string.msg_alias_optional)) }, singleLine = true, enabled = !busy, shape = RoundedCornerShape(17.dp))
                                OutlinedTextField(comment, { comment = it; error = null }, Modifier.fillMaxWidth(), label = { LocalizedText(message(R.string.msg_comment_optional)) }, enabled = !busy, shape = RoundedCornerShape(17.dp), maxLines = 3)
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Switch(notifyRecipient, { notifyRecipient = it; error = null }, enabled = !busy,
                                        modifier = Modifier.testTag("live-beneficiaries-notify"))
                                    Spacer(Modifier.width(10.dp)); LocalizedText(message(R.string.msg_request_notification_by_mail), style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
                                }
                                if (notifyRecipient) OutlinedTextField(recipientEmail, { recipientEmail = it; error = null }, Modifier.fillMaxWidth().testTag("live-beneficiaries-email"), label = { LocalizedText(message(R.string.msg_recipient_s_email)) }, singleLine = true, enabled = !busy, shape = RoundedCornerShape(17.dp), keyboardOptions = KeyboardOptions(autoCorrectEnabled = false, keyboardType = KeyboardType.Email))
                            }
                            ErrorBanner(error)
                            InfoBanner(message(R.string.msg_validate_query_only_the_recipient_you_indicated_registration_with))
                            LargeButton(message(R.string.msg_validate_recipient), {
                                val document = catalogs.identificationTypes.getOrNull(identificationKey.toIntOrNull() ?: -1)?.beneficiaryText("value") ?: ""
                                val draft = LiveBeneficiaryDraft(kind = kind, contractNumber = contractNumber, alias = alias, comment = comment,
                                    sendNotification = notifyRecipient, notificationInfo = if (notifyRecipient) recipientEmail else "",
                                    bank = catalogs.banks.getOrNull(bankKey.toIntOrNull() ?: -1), accountType = catalogs.accountTypes.getOrNull(accountTypeKey.toIntOrNull() ?: -1),
                                    currencies = currencyKeys.sorted().mapNotNull { catalogs.currencies.getOrNull(it) }, identificationType = document, identificationNumber = identificationNumber, customerName = customerName)
                                request(message(R.string.msg_validating_recipient_with_the_bank)) { service.validate(draft); ensureScreen(); answer = ""; tokenAnswer = ""; info = null }
                            }, Modifier.testTag("live-beneficiaries-validate"), enabled = !busy, loading = busy)
                        }
                    }
                } else {
                    Page(message(R.string.msg_beneficiaries), message(R.string.msg_banked_destinations), onBack = ::leave) {
                        BeneficiaryKinds(kind, !busy) { selected -> service.cancel(); result = service.snapshot(); kind = selected; search = ""; error = null }
                        OutlinedTextField(search, { search = it }, Modifier.fillMaxWidth().testTag("live-beneficiaries-search"), label = { LocalizedText(message(R.string.msg_search_beneficiary)) }, singleLine = true, shape = RoundedCornerShape(17.dp), leadingIcon = { LocalizedIcon(Icons.Default.Search, null) })
                        LargeButton(message(R.string.msg_add_beneficiary), { adding = true; error = null }, Modifier.testTag("live-beneficiaries-add"), enabled = !busy)
                        if (current is LiveBeneficiaryResult.Rejected) ErrorBanner(joinedText(plainBankText(current.message), " (${current.code})"))
                        ErrorBanner(error)
                        if (!loaded && !busy) OutlinedButton(onClick = { request { reloadList() } }, modifier = Modifier.fillMaxWidth()) { LocalizedText(message(R.string.msg_check_list_again)) }
                        val visible = rows.filter { search.isBlank() || "${it.name} ${it.alias} ${it.bankName} ${it.maskedNumber}".contains(search, true) }
                        if (loaded && visible.isEmpty()) EmptyState(message(R.string.msg_no_recipients), message(R.string.msg_there_are_no_beneficiaries_that_match_this_selection))
                        Column(Modifier.testTag("live-beneficiaries-list"), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            visible.forEachIndexed { index, beneficiary ->
                                BeneficiaryRow(beneficiary, if (busy) null else fun() {
                                    try { service.reviewDelete(beneficiary); result = service.snapshot(); error = null }
                                    catch (failure: BankApiException) { error = joinedText(plainBankText(failure.displayMessage), " (${failure.code})") }
                                }, "live-beneficiaries-delete-entry-$index")
                            }
                        }
                    }
                }
            }
        }
    }

    confirming?.let { review ->
        val deleting = review.operation == LiveBeneficiaryOperation.DELETE
        AlertDialog(onDismissRequest = { confirming = null }, title = { LocalizedText(if (deleting) message(R.string.msg_delete_this_destination_in_the_bank) else message(R.string.msg_save_this_recipient_in_the_bank)) },
            text = { LocalizedText(if (deleting) message(R.string.msg_you_will_delete_a_saved_beneficiary_your_previous_movements) else message(R.string.msg_the_revised_data_will_be_sent_to_the_bank)) },
            confirmButton = { TextButton(onClick = { confirming = null; request(if (deleting) message(R.string.msg_deleting_beneficiary) else message(R.string.msg_saving_beneficiary_in_the_bank)) { service.submit(review.id) } }, enabled = !busy && review.canSubmit, modifier = Modifier.testTag("live-beneficiaries-confirm")) { LocalizedText(if (deleting) message(R.string.msg_delete_in_bank) else message(R.string.msg_save_to_bank)) } },
            dismissButton = { TextButton(onClick = { confirming = null }) { LocalizedText(message(R.string.msg_cancel)) } })
    }
    if (confirmingReconciliation) {
        AlertDialog(onDismissRequest = { confirmingReconciliation = false }, title = { LocalizedText(message(R.string.msg_confirm_bank_review)) },
            text = { Row(verticalAlignment = Alignment.CenterVertically) {
                Checkbox(reconciled, { reconciled = it }, modifier = Modifier.testTag("live-beneficiaries-reconcile-checked"))
                LocalizedText(message(R.string.msg_i_have_already_checked_the_bank_lists_and_the), style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
            } },
            confirmButton = { TextButton(onClick = {
                try { service.acknowledgeReconciled(); result = service.snapshot(); rows = reconciliationRows[kind].orEmpty(); loaded = true; adding = false; confirmingReconciliation = false; error = null }
                catch (failure: BankApiException) { error = joinedText(plainBankText(failure.displayMessage), " (${failure.code})"); confirmingReconciliation = false }
            }, enabled = !busy && reconciled && reconciliationRows.size == 2, modifier = Modifier.testTag("live-beneficiaries-reconcile-confirm")) { LocalizedText(message(R.string.msg_confirm_review)) } },
            dismissButton = { TextButton(onClick = { confirmingReconciliation = false }) { LocalizedText(message(R.string.msg_continue_checking)) } })
    }
    }
}

@Composable
private fun BeneficiaryKinds(kind: LiveBeneficiaryKind, enabled: Boolean, onChange: (LiveBeneficiaryKind) -> Unit) {
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.testTag("live-beneficiaries-kind")) {
        FilterChip(kind == LiveBeneficiaryKind.SAME_BANK, { if (kind != LiveBeneficiaryKind.SAME_BANK) onChange(LiveBeneficiaryKind.SAME_BANK) }, label = { LocalizedText("Banco Santa Cruz") }, enabled = enabled)
        FilterChip(kind == LiveBeneficiaryKind.OTHER_BANK, { if (kind != LiveBeneficiaryKind.OTHER_BANK) onChange(LiveBeneficiaryKind.OTHER_BANK) }, label = { LocalizedText(message(R.string.msg_other_banks)) }, enabled = enabled)
    }
}

@Composable
private fun CurrencyChoices(currencies: List<JsonObject>, selected: Set<Int>, enabled: Boolean, onChange: (Set<Int>) -> Unit) {
    Column(Modifier.testTag("live-beneficiaries-currency")) {
        currencies.forEachIndexed { index, row ->
            Row(verticalAlignment = Alignment.CenterVertically) {
                Checkbox(index in selected, { checked -> onChange(if (checked) selected + index else selected - index) }, enabled = enabled)
                LocalizedText(lookupLabel(row), style = MaterialTheme.typography.bodyMedium)
            }
        }
    }
}

@Composable
private fun BeneficiaryRow(beneficiary: LiveBankBeneficiary, onDelete: (() -> Unit)?, deleteTag: String = "live-beneficiaries-delete-entry") {
    val identifiers = listOfNotNull(beneficiary.number, beneficiary.raw.beneficiaryText("payeeNumber"),
        beneficiary.raw.beneficiaryText("contractNumber"), beneficiary.raw.beneficiaryText("accountNumber")).toTypedArray()
    val name = bankDisplayLabel(beneficiary.name, *identifiers)
    val title = bankDisplayLabel(beneficiary.alias, *identifiers).ifBlank { name }.ifBlank { beneficiary.maskedNumber }
    Card(shape = RoundedCornerShape(20.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
        Row(Modifier.fillMaxWidth().padding(18.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                LocalizedText(title, style = MaterialTheme.typography.titleMedium)
                if (name.isNotBlank() && name != title) LocalizedText(name, style = MaterialTheme.typography.bodyMedium)
                if (beneficiary.bankName.isNotBlank()) LocalizedText(bankDisplayLabel(beneficiary.bankName), color = Muted, style = MaterialTheme.typography.bodySmall)
                LocalizedText("${beneficiary.maskedNumber}${beneficiary.currency.takeIf(String::isNotBlank)?.let { " · $it" } ?: ""}", color = Muted, style = MaterialTheme.typography.bodySmall)
            }
            if (onDelete != null) IconButton(onClick = onDelete, modifier = Modifier.testTag(deleteTag)) { LocalizedIcon(Icons.Default.DeleteOutline, message(R.string.msg_delete_83a8a, title), tint = Muted) }
        }
    }
}

@Composable
private fun BeneficiaryContract(contract: LiveBeneficiaryResult.Contract, busy: Boolean, error: CharSequence?, onBack: () -> Unit, onLoad: () -> Unit, onAccept: () -> Unit) {
    val scroll = rememberScrollState()
    var accepted by remember(contract.termsHtml) { mutableStateOf(false) }
    var laidOut by remember(contract.termsHtml) { mutableStateOf(false) }
    val text = remember(contract.termsHtml) { contract.termsHtml?.let(::plainBankText)?.takeIf(CharSequence::isNotBlank) }
    val readToEnd = laidOut && !scroll.canScrollForward
    Column(Modifier.fillMaxSize().imePadding().padding(22.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        TextButton(onClick = onBack, enabled = !busy) { LocalizedText(message(R.string.msg_back)) }
        LocalizedText(message(R.string.msg_bank_contract), style = MaterialTheme.typography.headlineMedium)
        LocalizedText(plainBankText(contract.description), color = Muted, style = MaterialTheme.typography.bodyMedium)
        Card(Modifier.fillMaxWidth().weight(1f), shape = RoundedCornerShape(18.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
            SelectionContainer { LocalizedText(text ?: message(R.string.msg_consulting_bank_terms), Modifier.fillMaxSize().verticalScroll(scroll).padding(18.dp).onGloballyPositioned { laidOut = true }, style = MaterialTheme.typography.bodyMedium) }
        }
        ErrorBanner(error)
        if (text == null && !busy) TextButton(onClick = onLoad) { LocalizedText(message(R.string.msg_consult_terms)) }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Checkbox(accepted, { accepted = it }, enabled = !busy && text != null && readToEnd)
            LocalizedText(message(R.string.msg_i_have_read_and_accept_the_terms_sent_by), style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f))
        }
        LargeButton(message(R.string.msg_accept_contract_and_continue), onAccept, enabled = !busy && text != null && readToEnd && accepted)
    }
}

private class BeneficiaryUiLifetime { var active = true }
private fun JsonObject.beneficiaryText(key: String): String? = (this[key] as? JsonPrimitive)?.contentOrNull
private fun lookupLabel(row: JsonObject): CharSequence = listOf("label", "name", "typeName", "description", "shortName", "value", "bankID", "ID").firstNotNullOfOrNull { row.beneficiaryText(it)?.takeIf(String::isNotBlank) }?.let { bankDisplayLabel(plainBankText(it).toString()) } ?: message(R.string.msg_data_without_label)
private fun validatedRecipientDetails(raw: JsonObject): List<Pair<CharSequence, CharSequence>> {
    val info = (raw["PayeesInfo"] as? JsonObject) ?: raw
    val fields = listOf("customerName" to message(R.string.msg_name_verified), "FullName" to message(R.string.msg_name_verified), "name" to message(R.string.msg_name), "typeName" to message(R.string.msg_account_type), "type" to message(R.string.msg_type_code), "currency" to message(R.string.msg_verified_currency), "contractNumber" to message(R.string.msg_verified_account))
    return fields.mapNotNull { (key, label) -> info.entries.firstOrNull { it.key.equals(key, true) }?.value?.let { it as? JsonPrimitive }?.contentOrNull?.takeIf(String::isNotBlank)?.let {
        val text = plainBankText(it)
        label to if (key in setOf("customerName", "FullName", "name", "typeName")) bankDisplayLabel(text.toString(), info.beneficiaryText("contractNumber").orEmpty()) else text
    } }
}
private fun beneficiaryAcknowledgment(raw: JsonElement): List<Pair<CharSequence, CharSequence>> {
    val objects = when (raw) { is JsonObject -> listOf(raw); is JsonArray -> raw.mapNotNull { it as? JsonObject }; else -> emptyList() }
    val keys = listOf("Message" to message(R.string.msg_message_from_the_bank), "Description" to message(R.string.msg_bank_description), "reference" to message(R.string.msg_bank_reference), "statusDescription" to message(R.string.msg_bank_statement), "errorCode" to message(R.string.msg_code_per_record), "errorDescription" to message(R.string.msg_response_per_record), "currency" to message(R.string.msg_registry_currency))
    return objects.flatMap { row -> keys.mapNotNull { (key, label) -> row.beneficiaryText(key)?.takeIf(String::isNotBlank)?.let { label to plainBankText(it) } } }
}

/** These labels belong to the app's fixed document catalogue; its wire records stay Spanish. */
private fun documentLabel(row: JsonObject): CharSequence = when (row.beneficiaryText("value")) {
    "CEDULA" -> message(R.string.document_id)
    "PASAPORTE" -> message(R.string.document_passport)
    "CEDULA_EXT" -> message(R.string.document_foreign_id)
    "PASAPORTE_EXT" -> message(R.string.document_foreign_passport)
    else -> lookupLabel(row)
}
