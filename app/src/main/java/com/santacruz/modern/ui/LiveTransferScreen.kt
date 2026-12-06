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
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.AccountBalance
import androidx.compose.material.icons.filled.ReceiptLong
import androidx.compose.material.icons.filled.Payments
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.PersonAddAlt
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.santacruz.modern.data.Money
import com.santacruz.modern.network.*
import java.math.BigDecimal
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import kotlinx.serialization.json.*

/** Real account context only. Bank requests, quotes and receipts never enter the demo ledger. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun LiveTransferScreen(client: MobileBankClient, onBack: () -> Unit, onCommitted: () -> Unit,
    paymentMode: Boolean = false, initialSourceAccount: com.santacruz.modern.data.Account? = null,
    initialKind: LiveTransferKind = LiveTransferKind.OWN,
    initialCard: LiveCard? = null, initialFundingProduct: LiveAccountProduct? = null,
    optionsCache: LiveTransferOptionsCache? = null, accountProducts: List<LiveAccountProduct> = emptyList(),
    balancesHidden: Boolean = false, onSessionExpired: (() -> Unit)? = null,
    initialBeneficiary: BeneficiaryTransferTarget? = null,
    scannerFactory: ((android.content.Context) -> RecipientScanner)? = null,
    onReviewHistory: ((com.santacruz.modern.data.Account?) -> Unit)? = null,
    onUncertainResult: (() -> Unit)? = null) {
    val context = LocalContext.current
    val service = remember(client, paymentMode, optionsCache) { LivePaymentService(client, PersistentSubmissionGuard(context.applicationContext), optionsCache) }
    val scope = rememberCoroutineScope()
    val focus = LocalFocusManager.current
    var kind by remember(paymentMode, initialKind, initialCard) { mutableStateOf(
        if (paymentMode && (initialCard != null || initialKind !in listOf(LiveTransferKind.CREDIT_CARD, LiveTransferKind.SERVICE, LiveTransferKind.TAX)))
            LiveTransferKind.CREDIT_CARD else initialKind) }
    var options by remember { mutableStateOf<LiveTransferOptions?>(null) }
    var contexts by remember { mutableStateOf<Map<LiveTransferKind, LiveTransferOptions>>(emptyMap()) }
    var contextFailures by remember { mutableStateOf<Map<LiveTransferKind, CharSequence>>(emptyMap()) }
    var destinationFilter by remember { mutableStateOf<LiveTransferKind?>(null) }
    var destinationUnavailable by remember { mutableStateOf(false) }
    var pendingBeneficiary by remember { mutableStateOf(initialBeneficiary) }
    var additionalDetails by remember { mutableStateOf(false) }
    var quoteDetails by remember { mutableStateOf(false) }
    var optionsGeneration by remember { mutableStateOf(0) }
    var optionsLoadJob by remember { mutableStateOf<Job?>(null) }
    var optionsLoading by remember { mutableStateOf(true) }
    var optionsLoadRevision by remember { mutableIntStateOf(0) }
    var optionsLoadFailed by remember { mutableStateOf(false) }
    var sourceKey by remember { mutableStateOf("") }
    var retainedSource by remember { mutableStateOf<LiveParty?>(null) }
    var retainedPayerIdentity by remember { mutableStateOf<TransferPayerIdentity?>(null) }
    var sourceExplicitlySelected by remember { mutableStateOf(false) }
    var payeeKey by remember { mutableStateOf("") }
    var amount by remember { mutableStateOf("") }
    var amountError by remember { mutableStateOf<CharSequence?>(null) }
    var noteError by remember { mutableStateOf<CharSequence?>(null) }
    var selectionError by remember { mutableStateOf<CharSequence?>(null) }
    var reviewedSource by remember { mutableStateOf<LiveParty?>(null) }
    var note by remember { mutableStateOf("") }
    var answer by remember { mutableStateOf("") }
    var result by remember(service) { mutableStateOf(service.snapshot()) }
    var busy by remember { mutableStateOf(false) }
    var busyLabel by remember { mutableStateOf<CharSequence>(message(R.string.msg_consulting_the_bank)) }
    var securityError by remember { mutableStateOf<CharSequence?>(null) }
    var error by remember { mutableStateOf<CharSequence?>(null) }
    var requestJob by remember { mutableStateOf<Job?>(null) }
    var generation by remember { mutableStateOf(0) }
    var confirmingReconciliation by remember { mutableStateOf(false) }
    var reconciliationChecked by remember { mutableStateOf(false) }
    var taxCompanyId by remember { mutableStateOf("") }
    var taxReference by remember { mutableStateOf("") }
    var taxAssessment by remember { mutableStateOf<LiveTaxAssessment?>(null) }
    fun invalidateTax() { taxAssessment = null; service.clearTaxAssessment(); error = null; selectionError = null }
    var selectedBalance by remember { mutableStateOf<JsonObject?>(null) }
    var balanceError by remember { mutableStateOf<CharSequence?>(null) }
    var tokenMedia by remember { mutableStateOf<List<BankTokenMedium>>(emptyList()) }
    var tokenMediaLoaded by remember { mutableStateOf(false) }
    var tokenMediaError by remember { mutableStateOf<CharSequence?>(null) }
    var tokenInfo by remember { mutableStateOf<String?>(null) }
    var scanning by remember { mutableStateOf(false) }
    var scannedForRegistration by remember { mutableStateOf<com.santacruz.modern.data.ScannedRecipient?>(null) }
    var addingBeneficiary by remember { mutableStateOf<LiveBeneficiaryKind?>(null) }
    var beneficiaryRevision by remember { mutableStateOf(0) }
    val operation = if (paymentMode) message(R.string.msg_payment) else message(R.string.msg_transfer_78bfa)
    val tagPrefix = if (paymentMode) "live-payment" else "live-transfer"
    val accountSourceLocked = initialSourceAccount != null && initialCard == null

    var restoreDraft: () -> Unit = {}
    fun leave() {
        if (busy) return
        if (result is LivePaymentResult.Review) {
            service.cancel(); result = service.snapshot(); error = null
            restoreDraft()
        } else if (result is LivePaymentResult.Completed) onCommitted() else onBack()
    }

    fun request(label: CharSequence = message(R.string.msg_consulting_the_bank), action: suspend () -> Unit) {
        if (busy) return
        busyLabel = label
        busy = true
        error = null
        val currentGeneration = ++generation
        requestJob = scope.launch {
            try {
                action()
                if (generation == currentGeneration) {
                    result = service.snapshot()
                    (result as? LivePaymentResult.Rejected)?.takeIf {
                        it.bankCode in setOf("SESSION_EXPIRED", "SESSION_CLOSED", "INVALID_SESSION", "LOGIN_REQUIRED")
                    }?.let { rejected ->
                        securityError = joinedText(plainBankText(rejected.message), " (${rejected.bankCode})")
                        onSessionExpired?.invoke()
                    }
                }
            } catch (cancellation: CancellationException) {
                throw cancellation
            } catch (failure: BankApiException) {
                if (generation == currentGeneration) {
                    error = message(R.string.msg_text_e3ab0dba67b3, failure.displayMessage ?: message(R.string.msg_the_bank_was_unable_to_process_the_request), failure.code)
                    if (failure.code in setOf("SESSION_EXPIRED", "SESSION_CLOSED", "INVALID_SESSION", "LOGIN_REQUIRED")) { securityError = error; onSessionExpired?.invoke() }
                    result = service.snapshot()
                }
            } catch (_: Exception) {
                if (generation == currentGeneration) {
                    error = message(R.string.msg_the_bank_query_could_not_be_completed_check_your)
                    result = service.snapshot()
                }
            } finally {
                if (generation == currentGeneration) { busy = false; requestJob = null }
            }
        }
    }

    fun applyContext(selected: LiveTransferOptions) {
        val previous = retainedSource ?: options?.accounts?.let { uniqueTransferParty(it, sourceKey) }
        val identity = retainedPayerIdentity ?: previous?.let(TransferPayerIdentity::from)
        val resolved = when {
            accountSourceLocked -> accountSourceIndex(initialSourceAccount, selected)?.let { selected.accounts[it] }
                ?.takeIf { identity == null || identity.resolve(selected.accounts) == it }
            identity != null -> identity.resolve(selected.accounts)
            initialCard != null -> if (optionsGeneration == 0) eligibleCardFunding(initialFundingProduct, selected)?.let { selected.accounts[it] } else null
            else -> eligibleTransferPayers(selected).singleOrNull()
        }
        val resolvedIdentity = when {
            resolved == null -> null
            identity == null -> TransferPayerIdentity.from(resolved)
            else -> identity.enrichedBy(resolved)
        }
        options = selected
        sourceKey = resolved?.takeIf { resolvedIdentity != null }?.let(::transferPartyKey).orEmpty()
        retainedSource = resolved ?: previous
        retainedPayerIdentity = resolvedIdentity ?: identity
        if (initialCard != null && selected.payees.size == 1) payeeKey = transferPartyKey(selected.payees.single())
        selectedBalance = null; balanceError = null; taxAssessment = null; optionsGeneration++
    }

    suspend fun loadOptions() {
        val kinds = if (paymentMode) listOf(kind) else listOf(LiveTransferKind.OWN, LiveTransferKind.SAME_BANK, LiveTransferKind.OTHER_BANK)
        var loaded = contexts
        var failed = emptyMap<LiveTransferKind, CharSequence>()
        coroutineScope { for (requestedKind in kinds) launch {
            try {
                val bankOptions = service.options(requestedKind)
                loaded = loaded + (requestedKind to if (initialCard != null) cardPaymentOptions(initialCard, bankOptions) else bankOptions)
                contexts = loaded
                if (requestedKind == kind) applyContext(loaded.getValue(requestedKind))
            } catch (cancelled: CancellationException) { throw cancelled }
            catch (failure: Exception) {
                if (failure is BankApiException && failure.code in setOf("SESSION_EXPIRED", "SESSION_CLOSED", "INVALID_SESSION", "LOGIN_REQUIRED")) {
                    if (securityError == null) {
                        securityError = joinedText(plainBankText(failure.displayMessage), " (${failure.code})")
                        onSessionExpired?.invoke()
                    }
                    throw failure
                }
                loaded = loaded - requestedKind
                val detail = if (failure is BankApiException) joinedText(plainBankText(failure.displayMessage), " (${failure.code})")
                    else message(R.string.msg_the_bank_query_could_not_be_completed_check_your)
                failed = failed + (requestedKind to detail)
            }
        } }
        contexts = loaded; contextFailures = failed
        pendingBeneficiary?.let { target ->
            val candidates = loaded.values.mapNotNull { choice -> beneficiaryTransferKey(target, choice)?.let { choice to it } }
            candidates.singleOrNull()?.let { (choice, key) -> kind = choice.kind; payeeKey = key }
            destinationUnavailable = candidates.size != 1
            val targetKind = if (target.kind == LiveBeneficiaryKind.OTHER_BANK) LiveTransferKind.OTHER_BANK else LiveTransferKind.SAME_BANK
            if (targetKind in loaded) pendingBeneficiary = null
        }
        val activeOptions = loaded[kind]
        if (activeOptions == null) options = null
        else if (options !== activeOptions) applyContext(activeOptions)
        optionsLoadFailed = failed.isNotEmpty()
    }

    fun startOptionsLoad() {
        val revision = ++optionsLoadRevision
        optionsLoadJob?.cancel()
        optionsLoading = true
        optionsLoadJob = scope.launch {
            try { loadOptions() }
            catch (cancelled: CancellationException) { throw cancelled }
            catch (_: Exception) { optionsLoadFailed = true }
            finally { if (optionsLoadRevision == revision) optionsLoading = false }
        }
    }
    restoreDraft = ::startOptionsLoad

    fun openPicker() {
        // The picker retains its opening intent while the inline read progresses.
        // Preparing read-only choices must never trap Back behind the request modal.
        if (options == null && !optionsLoading && !optionsLoadFailed) startOptionsLoad()
    }

    DisposableEffect(service) {
        onDispose {
            generation++
            requestJob?.cancel()
            optionsLoadJob?.cancel()
            service.cancel()
        }
    }
    BackHandler { leave() }

    LaunchedEffect(result is LivePaymentResult.Unknown) {
        if (result is LivePaymentResult.Unknown) onUncertainResult?.invoke()
    }

    LaunchedEffect(if (paymentMode) kind else null, beneficiaryRevision) {
        if (result is LivePaymentResult.Unknown || result is LivePaymentResult.Completed) return@LaunchedEffect
        startOptionsLoad()
    }

    LaunchedEffect(result is LivePaymentResult.Contract) {
        val contract = result as? LivePaymentResult.Contract
        if (contract != null && contract.termsHtml == null) request(message(R.string.msg_loading_bank_terms)) { service.contractTerms() }
    }

    LaunchedEffect(kind, payeeKey, options, optionsGeneration) {
        val payee = options?.payees?.let { uniqueTransferParty(it, payeeKey) }
        if (paymentMode && kind != LiveTransferKind.TAX && payee != null && (result is LivePaymentResult.Idle || result is LivePaymentResult.Rejected)) {
            request(message(R.string.msg_checking_destination_balance)) {
                try {
                    selectedBalance = checkedPaymentBalance(kind, payee, service.balance(kind, payee))
                    balanceError = null
                }
                catch (cancellation: CancellationException) { throw cancellation }
                catch (failure: BankApiException) { balanceError = joinedText(plainBankText(failure.displayMessage), " (${failure.code})") }
                catch (_: Exception) { balanceError = message(R.string.msg_the_balance_of_this_destination_could_not_be_consulted) }
            }
        }
    }

    val pendingChallenge = result as? LivePaymentResult.Challenge
    val smsChallenge = pendingChallenge?.takeIf { current ->
        val type = current.data.liveString("__type").orEmpty()
        current.supported && !type.contains("QUESTIONS", true) && !type.contains("SII-TOTP", true)
    }
    val smsVerification = rememberAutomaticBankCode(smsChallenge?.verificationKey, !busy, tokenMedia, tokenMediaLoaded,
        directSms = smsChallenge?.data?.liveString("__type") == "SMS", receivedSinceMillis = smsChallenge?.receivedSinceMillis, mediaFailed = tokenMediaError != null,
        onSend = { medium, complete -> request(message(R.string.msg_requesting_the_code_from_the_bank)) {
            try {
                val offered = service.supportedMedia().singleOrNull { it.shortName == medium.shortName && it.supported }
                    ?: throw BankApiException("TOKEN_MEDIA_UNSUPPORTED", message(R.string.msg_the_bank_does_not_offer_that_channel_for_this))
                service.requestToken(offered); answer = ""; complete(true)
            }
            catch (failure: Exception) { complete(false); throw failure }
        } },
        )

    LaunchedEffect(pendingChallenge?.verificationKey, kind) {
        tokenMedia = emptyList()
        tokenMediaLoaded = false
        tokenMediaError = null
        if (pendingChallenge != null && pendingChallenge.supported) {
            request(message(R.string.msg_consulting_methods_to_receive_the_code)) {
                try { tokenMedia = service.supportedMedia() }
                catch (cancellation: CancellationException) { throw cancellation }
                catch (failure: BankApiException) { tokenMediaError = joinedText(plainBankText(failure.displayMessage), " (${failure.code})") }
                catch (_: Exception) { tokenMediaError = message(R.string.msg_the_bank_s_validation_channels_could_not_be_consulted) }
                tokenMediaLoaded = true
            }
        }
    }

    if (scanning) {
        RecipientScanScreen(false, onBack = { scanning = false }, scannerFactory = scannerFactory,
            forTransfer = true, onRecipient = { recipient ->
                scanning = false
                val bankContext = contexts[LiveTransferKind.SAME_BANK]
                val match = if (recipient.kind == com.santacruz.modern.data.BeneficiaryKind.SAME_BANK &&
                    recipient.currency != null && bankContext != null)
                    beneficiaryTransferKey(BeneficiaryTransferTarget(LiveBeneficiaryKind.SAME_BANK,
                        recipient.accountNumber, setOf(recipient.currency.name)), bankContext) else null
                if (match != null && bankContext != null) {
                    applyContext(bankContext)
                    kind = LiveTransferKind.SAME_BANK; payeeKey = match
                    pendingBeneficiary = null; destinationUnavailable = false; selectionError = null; error = null
                    if (destinationFilter != null) destinationFilter = kind
                } else {
                    scannedForRegistration = recipient
                    addingBeneficiary = if (recipient.kind == com.santacruz.modern.data.BeneficiaryKind.OTHER_BANK)
                        LiveBeneficiaryKind.OTHER_BANK else LiveBeneficiaryKind.SAME_BANK
                }
            })
        return
    }

    addingBeneficiary?.let { beneficiaryKind ->
        fun returnToTransfer() {
            addingBeneficiary = null
            scannedForRegistration = null
            service.cancel(); result = service.snapshot()
            optionsCache?.clear(); optionsCache?.preload()
            contexts = emptyMap(); options = null; selectedBalance = null; balanceError = null
            beneficiaryRevision++
        }
        LiveBeneficiariesScreen(client, onBack = ::returnToTransfer, onChanged = ::returnToTransfer,
            onSessionExpired = onSessionExpired, startAdding = true, initialKind = beneficiaryKind,
            initialRecipient = scannedForRegistration, scannerFactory = scannerFactory,
            onAdded = { target ->
                payeeKey = ""; pendingBeneficiary = target
                if (destinationFilter != null) destinationFilter = when (target.kind) {
                    LiveBeneficiaryKind.SAME_BANK -> LiveTransferKind.SAME_BANK
                    LiveBeneficiaryKind.OTHER_BANK -> LiveTransferKind.OTHER_BANK
                }
                returnToTransfer()
            })
        return
    }

    val uncertain = result as? LivePaymentResult.Unknown
    BankFeedbackHost(busy, busyLabel, uncertain?.message ?: securityError ?: tokenMediaError, generation,
        errorTitle = if (uncertain != null) message(R.string.msg_result_to_be_confirmed) else message(R.string.msg_the_request_could_not_be_completed)) {
    ForestStatusBar(forestNavigationBar = true)
    Column(Modifier.fillMaxSize().background(BrandSurface).safeDrawingPadding()) {
        when (val current = result) {
            is LivePaymentResult.Review -> {
                val quote = current.quote
                val details = remember(quote) { runCatching { LiveQuoteDisplay.from(quote) } }
                Page(if (paymentMode) message(R.string.msg_review_payment) else message(R.string.msg_review_transfer), onBack = ::leave, sectionTitle = if (paymentMode) message(R.string.review_payment_title) else message(R.string.review_transfer_title), footer = {
                        details.getOrNull()?.let { display ->
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        display.totalDebit?.let { total ->
                            LocalizedText(message(R.string.review_debit_consequence, display.money(total, display.currencyFrom)),
                                Modifier.testTag("$tagPrefix-review-consequence"), style = MaterialTheme.typography.bodyMedium, color = Muted)
                        }
                        LargeButton(if (paymentMode) message(R.string.msg_send_payment) else message(R.string.msg_send_transfer), {
                            request(if (paymentMode) message(R.string.msg_sending_payment_to_bank) else message(R.string.msg_sending_transfer_to_bank)) { reviewedSource = quote.draft.source; service.submit(quote.id) }
                        }, Modifier.testTag("$tagPrefix-submit"),
                            enabled = !busy && display.totalDebit != null && (quote.networks.isEmpty() || quote.selectedNetwork != null), loading = busy,
                            labelStyle = MaterialTheme.typography.headlineLarge.copy(fontSize = 24.sp), shape = RoundedCornerShape(50))
                        }
                        }
                    }, titleStyle = MaterialTheme.typography.displayMedium, roundedSheet = true) {
                    Card(shape = MaterialTheme.shapes.medium, colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                        Column(Modifier.fillMaxWidth().padding(8.dp)) {
                            quote.draft.taxAssessment?.let { TaxAssessmentDetails(it) }
                            if (quote.draft.kind == LiveTransferKind.SERVICE) {
                                val serviceName = quote.draft.payee.raw.liveString("companyName")?.takeIf { it.isNotBlank() }
                                ReviewParty(message(R.string.ux_review_service), serviceName?.let(::plainBankText) ?: quotedDestination(quote), Icons.Default.ReceiptLong)
                                quote.payeeInfo.liveString("payeeNumber")?.takeIf { it.isNotBlank() }?.let {
                                    ReviewParty(message(R.string.ux_review_contract), plainBankText(it), Icons.Default.Description)
                                }
                                if (serviceName != null) ReviewLine(message(R.string.msg_towards), quotedDestination(quote))
                                ReviewLine(message(R.string.msg_from), partyDescription(quote.draft.source))
                            } else {
                                ReviewParty(message(R.string.msg_from), partyDescription(quote.draft.source), Icons.Default.AccountBalance, MaterialTheme.typography.bodyLarge)
                                ReviewParty(message(R.string.msg_towards), quotedDestination(quote), Icons.Default.Person, MaterialTheme.typography.bodyLarge)
                            }
                        }
                    }
                    if (quote.networks.isNotEmpty()) {
                        val networkOptions = quote.networks.mapNotNull { network ->
                            val name = network.liveString("name") ?: return@mapNotNull null
                            name to (network.liveString("caption") ?: name)
                        }
                        ChoiceField(message(R.string.msg_network, operation), quote.selectedNetwork?.liveString("name") ?: "", networkOptions,
                            { name ->
                                if (!busy) {
                                    try { service.selectNetwork(quote.id, name); result = service.snapshot(); error = null }
                                    catch (failure: BankApiException) { error = joinedText(plainBankText(failure.displayMessage), " (${failure.code})") }
                                }
                            }, Modifier.testTag("$tagPrefix-network"))
                        quote.selectedNetwork?.liveString("transferPolicyMessage")?.takeIf { it.isNotBlank() }?.let { InfoBanner(plainBankText(it)) }
                    }
                    details.fold(onSuccess = { display ->
                        Card(shape = MaterialTheme.shapes.medium, colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                            Column(Modifier.fillMaxWidth().padding(8.dp)) {
                                ReviewParty(if (quote.raw.containsKey("amountTo")) message(R.string.msg_quoted_destination_amount) else message(R.string.msg_target_amount_requested),
                                    display.money(display.amountTo, display.currencyTo), Icons.Default.Payments,
                                    valueStyle = MaterialTheme.typography.headlineLarge)
                                if (quote.draft.note.isNotBlank()) ReviewParty(message(R.string.msg_concept), quote.draft.note, Icons.Default.Description)
                                val differentSource = transferCurrency(display.currencyFrom) != transferCurrency(display.currencyTo) || display.amountFrom.compareTo(display.amountTo) != 0
                                if (differentSource) ReviewLine(if (quote.raw.containsKey("amountFrom")) message(R.string.msg_source_amount_quoted) else message(R.string.msg_origin_amount_requested), display.money(display.amountFrom, display.currencyFrom))
                                DetailsToggle(message(R.string.ux_quote_details), quoteDetails, { quoteDetails = !quoteDetails }, Modifier.testTag("$tagPrefix-quote-details"), enabled = !busy)
                                if (quoteDetails) {
                                LocalizedText(message(R.string.msg_quote_sent_by_the_bank), style = MaterialTheme.typography.bodySmall, color = Muted)
                                if (!differentSource) ReviewLine(if (quote.raw.containsKey("amountFrom")) message(R.string.msg_source_amount_quoted) else message(R.string.msg_origin_amount_requested), display.money(display.amountFrom, display.currencyFrom))
                                ReviewLine(message(R.string.msg_source_tax_quoted), display.taxFrom?.let { display.money(it, display.currencyFrom) } ?: message(R.string.msg_not_reported_by_the_bank))
                                ReviewLine(message(R.string.msg_destination_tax_quoted), display.taxTo?.let { display.money(it, display.currencyTo) } ?: message(R.string.msg_not_reported_by_the_bank))
                                ReviewLine(message(R.string.msg_quoted_exchange_rate), display.exchangeRate?.let { decimalText(it, "") } ?: message(R.string.msg_not_reported_by_the_bank))
                                }
                                ReviewLine(message(R.string.msg_electronic_tax), display.electronicTax?.let { display.money(it, display.currencyFrom) } ?: message(R.string.msg_not_reported_by_the_bank))
                                if (quoteDetails) ReviewLine(message(R.string.msg_percentage_of_electronic_tax), display.electronicTaxPercent?.let { decimalText(it, "") } ?: message(R.string.msg_not_reported_by_the_bank))
                                ReviewLine(message(R.string.msg_commission), display.commission?.let { display.money(it, display.currencyFrom) } ?: message(R.string.msg_select_the_network_to_know_the_commission))
                                display.explicitNetCredit?.let { ReviewLine(message(R.string.msg_net_to_be_received_reported_by_the_bank), display.money(it, display.currencyTo)) }
                                HorizontalDivider(color = Border, modifier = Modifier.padding(vertical = 10.dp))
                                ReviewLine(message(R.string.msg_total_to_be_debited), display.totalDebit?.let { display.money(it, display.currencyFrom) } ?: message(R.string.msg_missing_charges_quoted_by_the_bank),
                                    emphasized = true, valueStyle = MaterialTheme.typography.headlineMedium)
                            }
                        }
                        ErrorBanner(error)

                    }, onFailure = {
                        ErrorBanner(message(R.string.msg_the_bank_quote_is_incomplete_or_cannot_be_displayed))
                    })
                }
            }
            is LivePaymentResult.Challenge -> Page(if (smsVerification.manualEntry) message(R.string.msg_bank_validation) else message(R.string.msg_confirming_with_the_bank), null, onBack = ::leave) {
                val question = current.data.liveString("__type") in setOf("QUESTIONS", "CHALLENGE-QUESTIONS")
                if (smsVerification.manualEntry) LocalizedText(plainBankText(current.description), style = MaterialTheme.typography.bodyLarge)
                if (smsVerification.manualEntry) DetailLine(message(R.string.msg_bank_validation_code), current.code)
                // Only bank-provided, readable instructions are rendered; opaque challenge IDs stay private.
                if (question || smsVerification.manualEntry) current.data.liveString("__challengeContent")?.takeIf { it.isNotBlank() }?.let { LocalizedText(plainBankText(it), color = Muted) }
                if (current.supported) {
                    if (!question) BankCodeVerificationStatus(smsVerification, tokenMedia, !busy, tagPrefix)
                    if (smsVerification.manualEntry) {
                    OutlinedTextField(answer, { answer = it; error = null; smsVerification.useManualCode() }, Modifier.fillMaxWidth().testTag(if (paymentMode) "live-payment-code" else "live-transaction-code").bankSmsAutofill(pendingChallenge?.verificationKey, !busy && !question && smsVerification.selected?.shortName == "SMS", answer) { answer = it },
                        label = { LocalizedText(if (question) message(R.string.msg_answer_to_the_question) else message(R.string.msg_bank_code_or_response)) }, singleLine = true, enabled = !busy,
                        visualTransformation = PasswordVisualTransformation(), keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password, imeAction = ImeAction.Done),
                        shape = RoundedCornerShape(17.dp))
                    ErrorBanner(error)
                    LargeButton(message(R.string.msg_send_bank_validation), {
                        focus.clearFocus()
                        val submittedAnswer = answer
                        request(message(R.string.msg_verifying_your_code_or_response)) { service.answerChallenge(submittedAnswer); answer = "" }
                    }, Modifier.testTag(if (paymentMode) "live-payment-code-submit" else "live-transaction-code-submit"), enabled = !busy && answer.isNotBlank())
                    }
                } else {
                    InfoBanner(message(R.string.msg_this_validation_is_not_available_on_this_client_complete))
                    LargeButton(message(R.string.msg_back_to_my_accounts), ::leave, enabled = !busy)
                }
            }
            is LivePaymentResult.Contract -> LiveContractScreen(current, busy, error, ::leave,
                { request(message(R.string.msg_loading_bank_terms)) { service.contractTerms() } }, { request(message(R.string.msg_confirming_acceptance_with_the_bank)) { service.acceptContract() } })
            is LivePaymentResult.Completed -> {
                val transactionId = current.receipt.liveString("transactionID") ?: current.receipt.liveString("transactionId")
                Page(message(R.string.msg_bank_receipt), message(R.string.msg_response_received_from_the_bank), onBack = ::leave) {
                    if (transactionId.isNullOrBlank() || transactionId == "0") {
                        ErrorBanner(message(R.string.msg_a_valid_bank_reference_is_missing_review_the_movements))
                    } else {
                        val receiptSession = remember(current) { runCatching { client.receiptSession() }.getOrNull() }
                        Surface(color = Lime, contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                            shape = MaterialTheme.shapes.medium, modifier = Modifier.fillMaxWidth()) {
                            Row(Modifier.padding(14.dp), horizontalArrangement = Arrangement.spacedBy(12.dp),
                                verticalAlignment = Alignment.CenterVertically) {
                                LocalizedIcon(Icons.Default.CheckCircle, null, Modifier.size(30.dp))
                                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    LocalizedText(message(R.string.msg_bank_reference), style = MaterialTheme.typography.bodySmall)
                                    SelectionContainer {
                                        LocalizedText(transactionId, style = MaterialTheme.typography.titleMedium)
                                    }
                                }
                            }
                        }
                        InfoBanner(message(R.string.msg_keep_the_reference_and_consult_your_movements_to_verify))
                        ReceiptPdf(message(R.string.msg_bank_receipt),
                            message(if (paymentMode) R.string.msg_payment_273f9 else R.string.msg_transfer_27713), buildList {
                                add(message(R.string.msg_bank_reference) to transactionId)
                                current.bankCode?.let { add(message(R.string.msg_response_code_7039c) to it) }
                                addAll(receiptFields(current.receipt, displayLabels = false))
                            }, message(R.string.msg_keep_the_reference_and_consult_your_movements_to_verify),
                            validate = { check(receiptSession != null && client.receiptSession() == receiptSession) })
                    }
                    OutlinedButton(onClick = ::leave, modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp), shape = RoundedCornerShape(17.dp)) { LocalizedText(message(R.string.msg_back_to_my_accounts)) }
                }
            }
            is LivePaymentResult.Unknown -> Page(message(R.string.msg_result_to_be_confirmed), message(R.string.msg_review_your_movements_before_sending_again), onBack = ::leave) {
                ErrorBanner(current.message)
                current.bankReceipt?.let { acknowledged ->
                    val reference = acknowledged.liveString("transactionID") ?: acknowledged.liveString("transactionId")
                    if (!reference.isNullOrBlank() && reference != "0") {
                        val receiptSession = remember(current) { runCatching { client.receiptSession() }.getOrNull() }
                        ReceiptPdf(message(R.string.msg_bank_reference_to_be_confirmed), message(R.string.msg_result_to_be_confirmed), buildList {
                            add(message(R.string.msg_reference_received_from_bank) to reference)
                            current.bankCode?.let { add(message(R.string.msg_response_code_received) to it) }
                            addAll(receiptFields(acknowledged, displayLabels = false))
                        }, message(R.string.msg_the_request_may_have_been_completed_do_not_send),
                            validate = { check(receiptSession != null && client.receiptSession() == receiptSession) })
                    }
                }
                InfoBanner(message(R.string.msg_the_request_may_have_been_completed_do_not_send))
                LargeButton(message(R.string.msg_return_to_my_accounts_and_review), {
                    if (onReviewHistory == null) leave() else {
                        val payer = reviewedSource
                        val sourceAccount = payer?.let { selected -> accountProducts.map { it.account }.filter {
                            transferNumber(it.number) == transferNumber(selected.number) && it.currency.name == transferCurrency(selected.currency)
                        }.singleOrNull() }
                        onReviewHistory(sourceAccount)
                    }
                })
                ErrorBanner(error)
                OutlinedButton(onClick = { reconciliationChecked = false; confirmingReconciliation = true }, modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp).testTag("$tagPrefix-reconcile"), shape = RoundedCornerShape(17.dp), enabled = !busy) {
                    LocalizedText(message(R.string.msg_i_already_reviewed_the_result_with_the_bank))
                }
            }
            else -> {
                val source = options?.accounts?.let { uniqueTransferParty(it, sourceKey) }
                val selectedPayee = if (kind == LiveTransferKind.TAX) taxAssessment?.payee else options?.payees?.let { uniqueTransferParty(it, payeeKey) }
                // Keep the last choice for its own tab/All, but never quote a recipient hidden by another tab.
                val payee = selectedPayee?.takeIf { paymentMode || destinationFilter == null || destinationFilter == kind }
                val recipientCurrency = (if (kind == LiveTransferKind.SERVICE) selectedBalance?.liveString("currency")?.takeIf { it.isNotBlank() } ?: payee?.currency else payee?.currency)
                    ?.let(::normalizeLiveCurrency)
                Page(if (paymentMode) message(R.string.msg_payment_dcc07) else message(R.string.msg_transfer_bd4f8), onBack = ::leave) {
                    if (optionsLoading) Row(Modifier.fillMaxWidth().testTag("$tagPrefix-options-loading")
                        .semantics { liveRegion = LiveRegionMode.Polite }, verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        CircularProgressIndicator(Modifier.size(24.dp), color = Forest)
                        LocalizedText(message(R.string.msg_loading_accounts_and_recipients), Modifier.weight(1f))
                    }
                    if (current is LivePaymentResult.Rejected) ErrorBanner(joinedText(plainBankText(current.message), " (${current.bankCode})"))
                    ErrorBanner(error)
                    val categoryChips: @Composable () -> Unit = {
                        val choices = if (initialCard != null) listOf(LiveTransferKind.CREDIT_CARD to message(R.string.msg_selected_card)) else if (paymentMode) listOf(LiveTransferKind.CREDIT_CARD to message(R.string.msg_my_cards), LiveTransferKind.SERVICE to message(R.string.msg_services), LiveTransferKind.TAX to message(R.string.tax_payments))
                            else listOf(LiveTransferKind.OWN to message(R.string.msg_among_my_accounts), LiveTransferKind.SAME_BANK to "Banco Santa Cruz", LiveTransferKind.OTHER_BANK to message(R.string.msg_other_banks))
                        if (!paymentMode) FilterChip(selected = destinationFilter == null, onClick = { destinationFilter = null; selectionError = null },
                            label = { LocalizedText(message(R.string.ux_all_destinations)) }, enabled = !busy)
                        choices.forEach { (value, label) ->
                            FilterChip(selected = if (paymentMode) kind == value else destinationFilter == value, onClick = {
                                if (!paymentMode) { destinationFilter = value; selectionError = null }
                                else if (!busy && kind != value) { optionsLoadJob?.cancel(); service.cancel(); result = service.snapshot(); options = null; taxAssessment = null; kind = value; payeeKey = ""; error = null; selectedBalance = null; balanceError = null; amountError = null; selectionError = null; optionsLoadFailed = false }
                            }, label = { LocalizedText(label) }, enabled = !busy, modifier = Modifier.testTag("$tagPrefix-category-${value.name}"))
                        }
                    }
                    if (paymentMode) FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) { categoryChips() }
                    else Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) { categoryChips() }
                    val destinationContexts = if (paymentMode) listOfNotNull(options) else contexts.values.filter { destinationFilter == null || it.kind == destinationFilter }
                    val destinationOptions = destinationContexts.flatMap { bankContext -> bankContext.payees.filter { uniqueTransferParty(bankContext.payees, transferPartyKey(it)) != null }.map { party ->
                        val item = liveAccountOption(bankContext.kind.name + ":" + transferPartyKey(party), party, own = bankContext.kind == LiveTransferKind.OWN,
                            products = accountProducts, hideBalance = balancesHidden, sameBank = bankContext.kind == LiveTransferKind.SAME_BANK,
                            card = bankContext.kind == LiveTransferKind.CREDIT_CARD, service = bankContext.kind == LiveTransferKind.SERVICE)
                        val category = when (bankContext.kind) { LiveTransferKind.OWN -> message(R.string.msg_among_my_accounts); LiveTransferKind.SAME_BANK -> "Banco Santa Cruz"; LiveTransferKind.OTHER_BANK -> message(R.string.msg_other_banks); else -> "" }
                        if (paymentMode) item else item.copy(
                            detail = if (bankContext.kind == LiveTransferKind.SAME_BANK) item.detail else joinedText(category, " · ", item.detail),
                            searchText = joinedText(item.searchText, " ", category))
                    } }
                    key(if (paymentMode) kind else null) {
                        if (!accountSourceLocked) AccountPicker(message(R.string.msg_origin_account), sourceKey, options?.let(::eligibleTransferPayers).orEmpty().map { party ->
                            liveAccountOption(transferPartyKey(party), party, own = true, products = accountProducts, hideBalance = balancesHidden)
                        }, { if (!busy) { sourceKey = it; retainedSource = options?.accounts?.let { parties -> uniqueTransferParty(parties, it) }; retainedPayerIdentity = retainedSource?.let(TransferPayerIdentity::from); sourceExplicitlySelected = retainedSource != null; error = null; selectionError = null } }, Modifier.testTag("$tagPrefix-source"),
                            ready = options != null, onLoad = ::openPicker, enabled = !busy)
                        val selectedDestinationId = if (payee == null) "" else kind.name + ":" + payeeKey
                        key("account-summaries") {
                            if (accountSourceLocked && source != null) {
                                val account = liveAccountOption(sourceKey, source, own = true,
                                    products = accountProducts, hideBalance = balancesHidden)
                                Surface(color = MaterialTheme.colorScheme.surface, shape = MaterialTheme.shapes.medium,
                                    modifier = Modifier.fillMaxWidth().testTag("$tagPrefix-fixed-source")) {
                                    Row(Modifier.padding(16.dp), horizontalArrangement = Arrangement.spacedBy(12.dp),
                                        verticalAlignment = Alignment.CenterVertically) {
                                        Surface(color = Lime, shape = MaterialTheme.shapes.small) {
                                            LocalizedIcon(Icons.Default.Lock, null, tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                                modifier = Modifier.padding(10.dp).size(22.dp))
                                        }
                                        Column(Modifier.weight(1f)) {
                                            DetailLine(message(R.string.msg_origin_account), account.title)
                                            LocalizedText(account.detail, style = MaterialTheme.typography.bodySmall, color = Muted)
                                        }
                                    }
                                }
                            }
                            if (paymentMode && kind != LiveTransferKind.TAX && payee != null && destinationOptions.none { it.id == selectedDestinationId }) DetailLine(message(R.string.msg_destination), livePartySummary(payee, own = false, card = kind == LiveTransferKind.CREDIT_CARD, service = kind == LiveTransferKind.SERVICE))
                        }
                        if (kind == LiveTransferKind.TAX) {
                            val companies = options?.taxCompanies.orEmpty()
                            val company = companies.singleOrNull { it.id == taxCompanyId }
                            AccountPicker(message(R.string.tax_authority), taxCompanyId, companies.map {
                                AccountPickerOption(it.id, plainBankText(it.name), it.currency, joinedText(it.name, " ", it.currency))
                            }, { taxCompanyId = it; invalidateTax() }, Modifier.testTag("live-tax-company"),
                                ready = options != null, onLoad = ::openPicker, enabled = !busy)
                            if (company != null) {
                                OutlinedTextField(taxReference, { taxReference = it; invalidateTax() },
                                    Modifier.fillMaxWidth().testTag("live-tax-reference"), enabled = !busy,
                                    label = { LocalizedText(company.referenceLabel?.let(::plainBankText) ?: message(R.string.tax_reference)) },
                                    keyboardOptions = KeyboardOptions(keyboardType = if (company.allowLetters) KeyboardType.Text else KeyboardType.Number, imeAction = ImeAction.Done),
                                    singleLine = true, shape = RoundedCornerShape(17.dp), supportingText = {
                                        LocalizedText(message(if (company.allowLetters) R.string.tax_reference_text else R.string.tax_reference_digits,
                                            company.minLength, company.maxLength))
                                    })
                                LargeButton(message(R.string.tax_validate), {
                                    focus.clearFocus()
                                    taxAssessment = null
                                    request { taxAssessment = service.taxBalance(company, taxReference) }
                                }, Modifier.testTag("live-tax-validate"), enabled = !busy && company.accepts(taxReference))
                            }
                            taxAssessment?.let { TaxAssessmentDetails(it, includeInput = false) }
                        } else key("destination-picker", if (paymentMode) null else destinationFilter) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                AccountPicker(if (paymentMode) (if (kind == LiveTransferKind.CREDIT_CARD) message(R.string.msg_card) else message(R.string.msg_registered_service)) else message(R.string.msg_destination),
                                    selectedDestinationId, destinationOptions,
                                    { selected -> if (!busy && (selected.isEmpty() || selected != selectedDestinationId)) {
                                        pendingBeneficiary = null; destinationUnavailable = false
                                        if (selected.isEmpty()) payeeKey = "" else {
                                            val selectedKind = LiveTransferKind.valueOf(selected.substringBefore(':'))
                                            val selectedKey = selected.substringAfter(':')
                                            contexts[selectedKind]?.let { bankContext ->
                                                if (kind != selectedKind || options !== bankContext) applyContext(bankContext)
                                                kind = selectedKind; payeeKey = selectedKey
                                            }
                                        }
                                        error = null; selectionError = null; selectedBalance = null; balanceError = null
                                    } },
                                    Modifier.weight(1f).testTag("$tagPrefix-destination"), ready = if (paymentMode) options != null else destinationContexts.isNotEmpty(), onLoad = ::openPicker, enabled = !busy)
                                if (!paymentMode) IconButton(onClick = { focus.clearFocus(); scanning = true },
                                    enabled = !busy, modifier = Modifier.size(48.dp).testTag("live-transfer-scan")) {
                                    LocalizedIcon(Icons.Default.QrCodeScanner, message(R.string.msg_scan_qr), Modifier.size(20.dp))
                                }
                                if (!paymentMode) IconButton(onClick = {
                                    focus.clearFocus()
                                    optionsLoadJob?.cancel()
                                    addingBeneficiary = if ((destinationFilter ?: kind) == LiveTransferKind.OTHER_BANK) LiveBeneficiaryKind.OTHER_BANK else LiveBeneficiaryKind.SAME_BANK
                                }, enabled = !busy, modifier = Modifier.size(48.dp).testTag("live-transfer-add-beneficiary")) {
                                    LocalizedIcon(Icons.Default.PersonAddAlt, message(R.string.msg_add_beneficiary), Modifier.size(20.dp))
                                }
                            }
                        }
                    }
                    ErrorBanner(selectionError)
                    if (destinationUnavailable || (payeeKey.isNotEmpty() && selectedPayee == null)) ErrorBanner(message(R.string.ux_destination_unavailable))
                    if (optionsLoadFailed) {
                        contextFailures.forEach { (failed, detail) ->
                            ErrorBanner(joinedText(message(R.string.ux_destination_load_failed, when (failed) { LiveTransferKind.OWN -> message(R.string.msg_among_my_accounts); LiveTransferKind.SAME_BANK -> "Banco Santa Cruz"; LiveTransferKind.OTHER_BANK -> message(R.string.msg_other_banks); else -> message(R.string.ux_payment_destinations) }), "\n", detail))
                        }
                        TextButton(onClick = { restoreDraft() }, enabled = !busy && !optionsLoading, modifier = Modifier.testTag("$tagPrefix-retry-destinations")) { LocalizedText(message(R.string.ux_retry_destinations)) }
                    }
                    if (options != null) {
                        if ((accountSourceLocked || sourceExplicitlySelected) && source == null) ErrorBanner(message(R.string.msg_selected_source_unavailable))
                        val destinationReadFailed = contextFailures.keys.any { paymentMode || destinationFilter == null || it == destinationFilter }
                        if (options!!.accounts.isEmpty() || ((if (kind == LiveTransferKind.TAX) options!!.taxCompanies.isEmpty() else destinationOptions.isEmpty()) && !destinationReadFailed && !optionsLoading)) InfoBanner(message(R.string.msg_the_bank_did_not_return_any_accounts_or_destinations, operation))
                        if (paymentMode && kind != LiveTransferKind.TAX && payee != null) {
                            LiveBalanceCard(selectedBalance, balanceError, recipientCurrency ?: payee.currency, kind == LiveTransferKind.CREDIT_CARD, !busy,
                                { request(message(R.string.msg_checking_destination_balance)) { selectedBalance = checkedPaymentBalance(kind, payee, service.balance(kind, payee)); balanceError = null } },
                                { value -> amount = value; error = null }, loading = busy && busyLabel == message(R.string.msg_checking_destination_balance))
                        }
                        if (kind != LiveTransferKind.TAX) AmountField(amount, { amount = it; error = null; amountError = null },
                            if (paymentMode) message(R.string.msg_amount_to_pay) else message(R.string.msg_amount_to_transfer), recipientCurrency,
                            Modifier.testTag("$tagPrefix-amount"), enabled = !busy, supportingText = {
                                LocalizedText(message(R.string.msg_without_thousands_separators_the_bank_quotes_the_debit_before, source?.currency?.let { joinedText(" ", message(R.string.msg_in, it)) } ?: ""))
                            })
                        ErrorBanner(amountError)
                        DetailsToggle(message(R.string.ux_additional_details), additionalDetails, { additionalDetails = !additionalDetails }, Modifier.testTag("$tagPrefix-additional-details"), enabled = !busy)
                        if (additionalDetails) OutlinedTextField(note, { note = it; error = null; noteError = null }, Modifier.fillMaxWidth().testTag("$tagPrefix-note"), label = { LocalizedText(message(R.string.msg_concept_optional)) },
                            shape = RoundedCornerShape(17.dp), maxLines = 3, enabled = !busy, isError = noteError != null, supportingText = { LocalizedText(message(R.string.msg_if_you_write_a_concept_use_to_characters)) })
                        ErrorBanner(noteError)
                        InfoBanner(message(R.string.msg_continue_request_a_quote_from_the_bank_review_the))
                        LargeButton(if (paymentMode) message(R.string.msg_pay) else message(R.string.msg_continue_and_check_quote), {
                            focus.clearFocus()
                            val parsedAmount = if (kind == LiveTransferKind.TAX) taxAssessment?.amountMinor else runCatching { Money.parseMinor(amount) }.getOrNull()
                            amountError = if (parsedAmount == null) message(R.string.msg_check_the_amount_of_the_operation) else null
                            noteError = if ((note.isNotBlank() && note.trim().length !in 3..100) || note.any(Char::isISOControl)) message(R.string.msg_if_you_write_a_concept_use_to_characters) else null
                            if (noteError != null) additionalDetails = true
                            if (source == null || payee == null) selectionError = message(R.string.msg_select_a_source_and_destination_account)
                            else if (parsedAmount != null && noteError == null) {
                                try {
                                    val draft = LiveTransferDraft(kind, source, payee, parsedAmount, note, taxAssessment = if (kind == LiveTransferKind.TAX) taxAssessment else null)
                                    request(message(R.string.msg_consulting_amount_charges_and_quote)) { service.preflight(draft); answer = ""; tokenInfo = null }
                                } catch (failure: Exception) { error = failure.displayMessage ?: message(R.string.msg_check_the_amount_of_the_operation) }
                            }
                        }, Modifier.testTag("$tagPrefix-next"), enabled = !busy && !optionsLoading && (!accountSourceLocked || source != null) && (!paymentMode || (if (kind == LiveTransferKind.TAX) taxAssessment != null else selectedBalance != null)), loading = busy)
                    }
                }
            }
        }
    }

    if (confirmingReconciliation) {
        AlertDialog(onDismissRequest = { confirmingReconciliation = false }, title = { LocalizedText(message(R.string.msg_confirm_result_review)) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    LocalizedText(message(R.string.msg_confirm_only_after_reviewing_account_transactions_or_receiving_confirmation))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(reconciliationChecked, { reconciliationChecked = it }, modifier = Modifier.testTag("live-reconciliation-checked"))
                        LocalizedText(message(R.string.msg_i_have_already_verified_the_result_of_the_previous), style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    try {
                        service.acknowledgeReconciled()
                        result = service.snapshot()
                        options = null; sourceKey = ""; retainedSource = null; retainedPayerIdentity = null; reviewedSource = null
                        sourceExplicitlySelected = false
                        payeeKey = ""; amount = ""; note = ""; selectedBalance = null; error = null
                        confirmingReconciliation = false
                        startOptionsLoad()
                    } catch (failure: BankApiException) { error = joinedText(plainBankText(failure.displayMessage), " (${failure.code})"); confirmingReconciliation = false }
                }, enabled = !busy && reconciliationChecked, modifier = Modifier.testTag("live-reconciliation-confirm")) { LocalizedText(message(R.string.msg_confirm_review)) }
            }, dismissButton = { TextButton(onClick = { confirmingReconciliation = false }, modifier = Modifier.testTag("live-reconciliation-cancel")) { LocalizedText(message(R.string.msg_cancel)) } })
    }
    }
}

@Composable
private fun LiveBalanceCard(balance: JsonObject?, error: CharSequence?, selectedCurrency: String, isCard: Boolean, enabled: Boolean, onReload: () -> Unit, onAmount: (String) -> Unit, loading: Boolean = false) {
    Card(shape = RoundedCornerShape(20.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
        Column(Modifier.fillMaxWidth().padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            LocalizedText(message(R.string.msg_balance_sent_by_the_bank), style = MaterialTheme.typography.titleMedium)
            when {
                loading -> LocalizedText(message(R.string.msg_checking_destination_balance), color = Muted)
                error != null -> {
                    ErrorBanner(error)
                    TextButton(onClick = onReload, enabled = enabled) { LocalizedText(message(R.string.msg_check_balance_again)) }
                }
                balance == null -> {
                    LocalizedText(message(R.string.msg_there_is_no_balance_available_yet), color = Muted)
                    TextButton(onClick = onReload, enabled = enabled) { LocalizedText(message(R.string.msg_check_balance)) }
                }
                else -> {
                    val currency = balance.liveString("currency")?.takeIf { it.isNotBlank() } ?: selectedCurrency
                    val fields = listOf(
                        Triple("minPayment", message(R.string.msg_minimum_payment), if (isCard) "activateMinPayment" else "activateMinimalPayment"),
                        Triple("currentBalance", message(R.string.msg_total_balance), "activateCurrentBalance"),
                        Triple("duePayment", if (isCard) message(R.string.msg_cash_payment) else message(R.string.msg_balance_at_cut_off), "activateDuePayment"),
                        Triple("balanceAtCutoff", message(R.string.msg_balance_at_cut_off), "activateBalanceAtCutoff"),
                    )
                    fields.forEach { (key, label, activation) ->
                        balance.liveSignedDecimal(key)?.let { value ->
                            val allowed = !balance.containsKey(activation) || (balance[activation] as? JsonPrimitive)?.booleanOrNull == true
                            val payable = runCatching { Money.parseMinor(value.toPlainString()) > 0 }.getOrDefault(false)
                            OutlinedButton(onClick = { onAmount(value.toPlainString()) },
                                modifier = Modifier.fillMaxWidth().heightIn(min = 64.dp).testTag("live-balance-$key"),
                                enabled = enabled && allowed && payable, shape = RoundedCornerShape(14.dp),
                                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp)) {
                                Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    LocalizedText(label, style = MaterialTheme.typography.bodyMedium)
                                    LocalizedText(decimalText(value, currency), style = MaterialTheme.typography.titleLarge)
                                }
                            }
                        }
                    }
                    LocalizedText(message(R.string.msg_you_can_also_write_an_amount_the_bank_will), color = Muted, style = MaterialTheme.typography.bodySmall)
                }
            }
        }
    }
}

@Composable
private fun LiveContractScreen(contract: LivePaymentResult.Contract, busy: Boolean, error: CharSequence?, onBack: () -> Unit, onReload: () -> Unit, onAccept: () -> Unit) {
    val scroll = rememberScrollState()
    var accepted by remember(contract.termsHtml) { mutableStateOf(false) }
    var laidOut by remember(contract.termsHtml) { mutableStateOf(false) }
    val plainTerms = remember(contract.termsHtml) { contract.termsHtml?.let(::plainBankText)?.takeIf { it.isNotBlank() } }
    val reachedEnd = laidOut && !scroll.canScrollForward
    Column(Modifier.fillMaxSize().background(Ivory).imePadding().padding(22.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
        TextButton(onClick = onBack, enabled = !busy) { LocalizedText(message(R.string.msg_back)) }
        LocalizedText(message(R.string.msg_bank_contract), style = MaterialTheme.typography.headlineMedium)
        LocalizedText(plainBankText(contract.description), style = MaterialTheme.typography.bodyMedium, color = Muted)
        Card(Modifier.fillMaxWidth().weight(1f), shape = RoundedCornerShape(18.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
            SelectionContainer {
                LocalizedText(plainTerms ?: if (busy) message(R.string.msg_loading_terms_sent_by_the_bank) else message(R.string.msg_could_not_obtain_terms_from_bank),
                    modifier = Modifier.fillMaxSize().verticalScroll(scroll).padding(18.dp).onGloballyPositioned { laidOut = true }, style = MaterialTheme.typography.bodyMedium)
            }
        }
        ErrorBanner(error)
        if (plainTerms == null && !busy) TextButton(onClick = onReload) { LocalizedText(message(R.string.msg_consult_bank_terms)) }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Checkbox(checked = accepted, onCheckedChange = { accepted = it }, enabled = !busy && plainTerms != null && reachedEnd, modifier = Modifier.testTag("live-contract-accept"))
            LocalizedText(message(R.string.msg_i_have_read_and_accept_the_terms_sent_by), style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f))
        }
        if (plainTerms != null && !reachedEnd) LocalizedText(message(R.string.msg_read_until_the_end_to_enable_acceptance), color = Muted, style = MaterialTheme.typography.bodySmall)
        LargeButton(message(R.string.msg_accept_contract_and_continue), onAccept, Modifier.testTag("live-contract-submit"), enabled = !busy && plainTerms != null && reachedEnd && accepted)
    }
}

/** Financial arithmetic mirrors the packaged getTotalDebigBalance, deobfuscated.js:189805.
 * Source/destination taxes are separately displayed; their net-credit semantics were not established.
 */
private data class LiveQuoteDisplay(
    val currencyFrom: String, val currencyTo: String,
    val amountFrom: BigDecimal, val amountTo: BigDecimal,
    val taxFrom: BigDecimal?, val taxTo: BigDecimal?, val exchangeRate: BigDecimal?,
    val electronicTax: BigDecimal?, val electronicTaxPercent: BigDecimal?,
    val commission: BigDecimal?, val explicitNetCredit: BigDecimal?,
) {
    val totalDebit: BigDecimal? get() {
        val fee = commission ?: return null
        val tax = electronicTax ?: return null
        return (if (normalizeLiveCurrency(currencyFrom) == normalizeLiveCurrency(currencyTo)) amountTo else amountFrom).add(fee).add(tax)
    }
    fun money(value: BigDecimal, currency: String): CharSequence = decimalText(value, currency)
    companion object {
        fun from(quote: LivePaymentQuote): LiveQuoteDisplay {
            val raw = quote.raw
            val info = quote.transactionInfo
            fun principal(key: String): BigDecimal = info.liveDecimal(key) ?: throw IllegalArgumentException("Incomplete quote")
            val from = raw.liveString("currencyFrom")?.takeIf { it.isNotBlank() } ?: quote.draft.source.currency
            val to = raw.liveString("currencyTo")?.takeIf { it.isNotBlank() } ?: quote.destinationCurrency
            return LiveQuoteDisplay(from, to, principal("amountFrom"), principal("amountTo"), info.liveDecimal("taxAmountFrom"), info.liveDecimal("taxAmountTo"),
                info.liveDecimal("exchangeRate"), info.liveDecimal("electronicTaxAmount"), info.liveDecimal("electronicTaxPercent"), info.liveDecimal("commissionAmount"),
                raw.liveDecimal("netAmountTo"))
        }
    }
}

@Composable
private fun TaxAssessmentDetails(assessment: LiveTaxAssessment, includeInput: Boolean = true) {
    Column(Modifier.fillMaxWidth().testTag("live-tax-details"), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        if (includeInput) {
            DetailLine(message(R.string.tax_authority), plainBankText(assessment.company.name))
            DetailLine(message(R.string.tax_reference), assessment.reference)
        }
        if (assessment.contractNumber != assessment.reference) DetailLine(message(R.string.msg_destination), assessment.contractNumber)
        assessment.customerName?.let { DetailLine(message(R.string.tax_taxpayer), plainBankText(it)) }
        assessment.dueDate?.let { DetailLine(message(R.string.tax_due_date), displayDate(it)) }
        DetailLine(message(R.string.msg_amount_to_pay), decimalText(BigDecimal.valueOf(assessment.amountMinor, 2), assessment.currency))
    }
}

private fun JsonObject.liveString(key: String): String? = (this[key] as? JsonPrimitive)?.contentOrNull
private fun JsonObject.liveDecimal(key: String): BigDecimal? = liveString(key)?.let {
    try { BigDecimal(it).also { amount -> require(amount.signum() >= 0) } } catch (_: Exception) { null }
}
private fun JsonObject.liveSignedDecimal(key: String): BigDecimal? = liveString(key)?.let {
    try { BigDecimal(it) } catch (_: Exception) { null }
}
private fun normalizeLiveCurrency(value: String): String = when (val normalized = value.trim().uppercase(java.util.Locale.ROOT)) { "RD$", "PESOS" -> "DOP"; "US$", "DÓLARES", "DOLARES" -> "USD"; else -> normalized }
private fun partyDescription(party: LiveParty): String = livePartySummary(party)
private fun checkedPaymentBalance(kind: LiveTransferKind, payee: LiveParty, balance: JsonObject): JsonObject {
    val currency = balance.liveString("currency")
    if (kind == LiveTransferKind.CREDIT_CARD && !currency.isNullOrBlank() && normalizeLiveCurrency(currency) != normalizeLiveCurrency(payee.currency)) {
        throw BankApiException("BALANCE_CURRENCY_MISMATCH", message(R.string.msg_the_bank_returned_the_card_balance_in_another_currency))
    }
    return balance
}
private fun quotedDestination(quote: LivePaymentQuote): String {
    val name = quote.payeeInfo.liveString("name")?.takeIf { it.isNotBlank() }
        ?: quote.payeeInfo.liveString("alias")?.takeIf { it.isNotBlank() }
        ?: quote.draft.payee.raw.liveString("alias")?.takeIf { it.isNotBlank() }
        ?: quote.draft.payee.raw.liveString("name")?.takeIf { it.isNotBlank() }
    val resolvedNumber = quote.payeeInfo.liveString("payeeNumber")
    val masked = quote.raw.liveString("payeeMaskedNumber")?.takeIf { it.isNotBlank() }
        ?: if (resolvedNumber != null && resolvedNumber != quote.draft.payee.number) "•••• ${resolvedNumber.takeLast(4)}" else quote.draft.payee.maskedNumber
    val display = LiveParty(JsonObject(quote.draft.payee.raw + buildJsonObject {
        put("maskedNumber", masked)
        resolvedNumber?.let { put("payeeNumber", it) }
    }))
    val safeMask = livePartyMask(display, own = false, card = quote.draft.kind == LiveTransferKind.CREDIT_CARD,
        fallbackDigits = 4, service = quote.draft.kind == LiveTransferKind.SERVICE)
    val label = name?.let { bankDisplayLabel(plainBankText(it).toString(), quote.draft.payee.number,
        resolvedNumber.orEmpty(), quote.draft.payee.raw.liveString("contractNumber").orEmpty()) }?.takeIf(String::isNotBlank)
    return listOf(label ?: safeMask, safeMask, quote.destinationCurrency).distinct().joinToString(" · ")
}

/** Explicit whitelist prevents sharing tokens, opaque challenge data or arbitrary server fields. */
private fun receiptFields(receipt: JsonObject, displayLabels: Boolean = true): List<Pair<CharSequence, CharSequence>> {
    val fields = listOf("transactionDate" to message(R.string.msg_bank_date), "transactionTypeDescription" to message(R.string.msg_operation),
        "accountMaskedNumber" to message(R.string.msg_origin_account), "payeeMaskedNumber" to message(R.string.msg_destination_account), "payeeAlias" to message(R.string.msg_recipient),
        "currencyFrom" to message(R.string.msg_currency_of_origin), "amountFrom" to message(R.string.msg_original_amount), "currencyTo" to message(R.string.msg_target_currency), "amountTo" to message(R.string.msg_target_amount),
        "commissionAmount" to message(R.string.msg_commission), "electronicTaxAmount" to message(R.string.msg_electronic_tax), "statusDescription" to message(R.string.msg_bank_statement), "comment" to message(R.string.msg_concept))
    return fields.mapNotNull { (field, label) -> receipt.liveString(field)?.takeIf(String::isNotBlank)?.let { label to when (field) {
            "transactionDate" -> displayDate(it)
            "payeeAlias" -> if (displayLabels) bankDisplayLabel(plainBankText(it).toString(), receipt.liveString("payeeNumber").orEmpty()) else plainBankText(it)
            "amountFrom", "amountTo", "commissionAmount", "electronicTaxAmount" -> runCatching {
                decimalText(BigDecimal(it), receipt.liveString(if (field == "amountTo") "currencyTo" else "currencyFrom").orEmpty())
            }.getOrElse { _ -> plainBankText(it) }
            else -> plainBankText(it)
        } } }
}
