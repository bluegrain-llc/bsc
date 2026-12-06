package com.santacruz.modern.ui

import com.santacruz.modern.R
import com.santacruz.modern.security.codeFor
import com.santacruz.modern.i18n.*
import android.content.Context
import android.os.Build
import android.os.SystemClock
import android.provider.Settings
import android.view.View
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.layout.widthIn
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.material.icons.filled.*
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.SecureFlagPolicy
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.People
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.Payments
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.HelpOutline
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.AccountBalance
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.santacruz.modern.data.Account
import com.santacruz.modern.data.Currency
import com.santacruz.modern.data.Transaction
import com.santacruz.modern.data.ScannedRecipient
import androidx.compose.foundation.layout.heightIn
import com.santacruz.modern.network.*
import com.santacruz.modern.network.LiveTransferKind
import com.santacruz.modern.network.LiveBeneficiaryKind
import com.santacruz.modern.network.BankApiException
import com.santacruz.modern.network.BankFaq
import com.santacruz.modern.network.BankProtocol
import com.santacruz.modern.network.BankTokenMedium
import com.santacruz.modern.network.VerificationPurpose
import com.santacruz.modern.network.ClientSigningConfiguration
import com.santacruz.modern.network.DeviceIdentity
import com.santacruz.modern.network.LoginResult
import com.santacruz.modern.network.MobileBankClient
import com.santacruz.modern.network.PersistentSubmissionGuard
import com.santacruz.modern.security.BankCredentials
import com.santacruz.modern.security.BiometricLogin
import com.santacruz.modern.security.SavedLogin
import java.math.BigDecimal
import java.text.NumberFormat
import java.util.Locale
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.launch
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive

/** Keeps the banking composition alive while native Token BSC is open. */
@Composable
fun LiveBankScreen(onExit: () -> Unit, clientFactory: (Context) -> MobileBankClient = ::createLiveClient,
    savedLoginFactory: (Context) -> SavedLogin = ::BiometricLogin,
    scannerFactory: ((Context) -> RecipientScanner)? = null,
    tokenStoreFactory: (Context) -> com.santacruz.modern.security.TokenStore = { com.santacruz.modern.security.EncryptedTokenStore(it) },
    revocationDispatcher: CoroutineDispatcher = Dispatchers.Main.immediate,
    elapsedRealtimeMillis: () -> Long = SystemClock::elapsedRealtime) {
    val context = LocalContext.current
    val setup = remember(context.applicationContext, clientFactory) { runCatching { clientFactory(context.applicationContext) } }
    val sharedFactory: (Context) -> MobileBankClient = remember(setup) { { setup.getOrThrow() } }
    var tokenOpen by remember { mutableStateOf(false) }
    var tokenRevision by remember { mutableStateOf(0) }
    var tokenLoginRequest by remember { mutableStateOf(0) }
    var returnToToken by remember { mutableStateOf(false) }
    var tokenSessionFailure by remember { mutableStateOf<Pair<Int, CharSequence>?>(null) }
    var tokenManagement by remember { mutableStateOf(false) }
    var tokenSettingsReturnRequest by remember { mutableStateOf(0) }
    fun closeToken() {
        tokenOpen = false; tokenRevision++
        if (tokenManagement) tokenSettingsReturnRequest++
    }
    val tokenStore = remember(context.applicationContext, tokenStoreFactory) { tokenStoreFactory(context.applicationContext) }
    val lifecycle = androidx.lifecycle.compose.LocalLifecycleOwner.current.lifecycle
    var tokenResumeRevision by remember { mutableStateOf(0) }
    var localTokenPresence by remember(tokenStore, tokenRevision, tokenResumeRevision) { mutableStateOf(TokenPresence.CHECKING) }
    LaunchedEffect(tokenStore, tokenRevision, tokenResumeRevision) {
        localTokenPresence = kotlinx.coroutines.withContext(Dispatchers.IO) { tokenPresence(tokenStore::read) }
    }
    DisposableEffect(lifecycle) {
        val observer = androidx.lifecycle.LifecycleEventObserver { _, event ->
            if (event == androidx.lifecycle.Lifecycle.Event.ON_RESUME) tokenResumeRevision++
        }
        lifecycle.addObserver(observer)
        onDispose { lifecycle.removeObserver(observer) }
    }
    SmsConsentProvider {
    androidx.compose.runtime.CompositionLocalProvider(
        LocalNativeTokenAction provides { tokenManagement = false; tokenOpen = true },
        LocalNativeTokenManageAction provides { tokenManagement = true; tokenOpen = true },
        LocalNativeTokenRevision provides tokenRevision, LocalTokenPresence provides localTokenPresence, LocalTokenStore provides tokenStore) {
        androidx.compose.runtime.CompositionLocalProvider(LocalSmsFlowVisible provides !tokenOpen) {
        LiveBankContent(onExit, sharedFactory, savedLoginFactory, scannerFactory, tokenLoginRequest, verificationVisible = !tokenOpen,
            tokenSessionFailure = tokenSessionFailure, tokenSettingsReturnRequest = tokenSettingsReturnRequest,
            revocationDispatcher = revocationDispatcher, elapsedRealtimeMillis = elapsedRealtimeMillis) { success ->
            if (returnToToken && success) tokenOpen = true
            if (!success && tokenOpen) { tokenOpen = false; tokenRevision++ }
            returnToToken = false
        }
        }
        if (tokenOpen) androidx.compose.ui.window.Dialog(onDismissRequest = ::closeToken,
            properties = androidx.compose.ui.window.DialogProperties(usePlatformDefaultWidth = false,
                dismissOnClickOutside = false, securePolicy = androidx.compose.ui.window.SecureFlagPolicy.SecureOn)) {
            NativeTokenScreen(setup.getOrNull(), onBack = ::closeToken, store = tokenStore,
                management = tokenManagement, onSignIn = {
                tokenOpen = false; tokenRevision++; returnToToken = true; tokenLoginRequest++
            }, onSessionFailure = { failure -> tokenOpen = false; returnToToken = false; tokenRevision++; tokenSessionFailure = tokenRevision to failure })
        }
    }
    }
}

/** Account data, credentials and bank sessions are deliberately never saved to instance state. */
@Composable
private fun LiveBankContent(onExit: () -> Unit, clientFactory: (Context) -> MobileBankClient = ::createLiveClient,
    savedLoginFactory: (Context) -> SavedLogin = ::BiometricLogin,
    scannerFactory: ((Context) -> RecipientScanner)? = null,
    tokenLoginRequest: Int = 0, verificationVisible: Boolean = true, tokenSessionFailure: Pair<Int, CharSequence>? = null,
    tokenSettingsReturnRequest: Int = 0,
    revocationDispatcher: CoroutineDispatcher = Dispatchers.Main.immediate,
    elapsedRealtimeMillis: () -> Long = SystemClock::elapsedRealtime,
    onTokenLoginFinished: (Boolean) -> Unit = {}) {
    val context = LocalContext.current
    val smsConsent = LocalSmsConsent.current
    val tokenStore = LocalTokenStore.current
    val focus = LocalFocusManager.current
    val view = LocalView.current
    val scope = rememberCoroutineScope()
    val lifetime = remember { LiveScreenLifetime() }
    val revocationScope = remember {
        // The client bounds logout by a timeout; closing the Activity must not cancel it.
        CoroutineScope(SupervisorJob() + revocationDispatcher)
    }
    val submissionGuard = remember(context.applicationContext) { PersistentSubmissionGuard(context.applicationContext) }
    val setup = remember(context.applicationContext, clientFactory) {
        runCatching { clientFactory(context.applicationContext) }
    }
    val client = setup.getOrNull()
    val transferOptionsCache = remember(client, scope) { client?.let { LiveTransferOptionsCache(it, scope) } }
    val cardService = remember(client) { client?.let(::LiveCardService) }
    val cardGuard = remember(context.applicationContext) { PersistentSubmissionGuard(context.applicationContext, "cards") }
    val cardAdministration = remember(client) { client?.let { LiveCardAdministration(it, cardGuard) } }
    var products by remember { mutableStateOf<List<LiveAccountProduct>>(emptyList()) }
    var cards by remember { mutableStateOf<List<LiveCard>>(emptyList()) }
    var cardLoadJob by remember { mutableStateOf<Job?>(null) }
    var cardLoadGeneration by remember { mutableStateOf(0) }
    var cardMetadataJob by remember { mutableStateOf<Job?>(null) }
    var cardMetadataGeneration by remember { mutableStateOf(0) }
    var selectedCard by remember { mutableStateOf<LiveCard?>(null) }
    var cardManagement by remember { mutableStateOf(false) }
    var cardHistory by remember { mutableStateOf<BankTransactions?>(null) }
    var cardHistoryOpen by remember { mutableStateOf(false) }
    var cardHistoryCurrency by remember { mutableStateOf<Currency?>(null) }
    var cardHistoryAccount by remember { mutableStateOf<Account?>(null) }
    var historyReceipt by remember { mutableStateOf<Pair<Transaction, Account>?>(null) }
    var historyReceiptValidation by remember { mutableStateOf<() -> Unit>({ error("No receipt session") }) }
    var cardControls by remember { mutableStateOf<List<CardControl>>(emptyList()) }
    var cardOperation by remember { mutableStateOf<CardOperation?>(null) }
    var loginSetup by remember { mutableStateOf<LoginResult.SetupRequired?>(null) }
    var setupQuestions by remember { mutableStateOf(emptyList<kotlinx.serialization.json.JsonElement>()) }
    var cardResult by remember { mutableStateOf<CardAdministrationResult>(CardAdministrationResult.Idle) }
    var focusCardPanel by remember { mutableStateOf(false) }
    val savedLogin = remember(context, savedLoginFactory) { savedLoginFactory(context) }
    var savedAccess by remember { mutableStateOf(savedLogin.hasSavedCredentials()) }
    var rememberAccess by remember { mutableStateOf(savedAccess || savedLogin.available()) }
    var biometricBusy by remember { mutableStateOf(false) }
    var loginOpen by remember { mutableStateOf(false) }
    var username by remember { mutableStateOf(savedLogin.savedUsername().orEmpty()) }
    var password by remember { mutableStateOf("") }
    var passwordVisible by remember { mutableStateOf(false) }
    var answer by remember { mutableStateOf("") }
    var questionReady by remember { mutableStateOf(false) }
    var tokenAnswer by remember { mutableStateOf("") }
    var authenticated by remember { mutableStateOf(false) }
    var challenge by remember { mutableStateOf<LoginResult.Challenge?>(null) }
    var tokenMedia by remember { mutableStateOf<List<BankTokenMedium>>(emptyList()) }
    var mediaLoaded by remember { mutableStateOf(false) }
    var mediaError by remember { mutableStateOf<CharSequence?>(null) }
    var devicePending by remember { mutableStateOf<LoginResult.DevicePending?>(null) }
    var accounts by remember { mutableStateOf<List<Account>>(emptyList()) }
    var selectedAccount by remember { mutableStateOf<Account?>(null) }
    var statementsAccount by remember { mutableStateOf<Account?>(null) }
    var historyOpen by remember { mutableStateOf(false) }
    var sharingQr by remember { mutableStateOf(false) }
    var scanningRecipient by remember { mutableStateOf(false) }
    var scannedRecipient by remember { mutableStateOf<ScannedRecipient?>(null) }
    var transferKind by remember { mutableStateOf(LiveTransferKind.OWN) }
    var transferBeneficiary by remember { mutableStateOf<BeneficiaryTransferTarget?>(null) }
    val activityCache = remember(client, scope) { client?.let { LiveActivityCache(it, scope) } }
    val homeState = remember { BankHomeState() }
    val historyCache = remember { mutableMapOf<Pair<String, Currency>, LiveHistorySnapshot>() }
    var transactions by remember { mutableStateOf<List<Transaction>>(emptyList()) }
    var page by remember { mutableStateOf(0) }
    var maxResults by remember { mutableStateOf(0) }
    var historyLoaded by remember { mutableStateOf(false) }
    var historyQuery by remember { mutableStateOf("") }
    var historyDirection by remember { mutableStateOf("ALL") }
    var balancesHidden by remember { mutableStateOf(false) }
    var accountsLoaded by remember { mutableStateOf(false) }
    var faqOpen by remember { mutableStateOf(false) }
    var settingsOpen by remember { mutableStateOf(false) }
    var moreActionsOpen by remember { mutableStateOf(false) }
    var faqs by remember { mutableStateOf<List<BankFaq>>(emptyList()) }
    var faqLoaded by remember { mutableStateOf(false) }
    var faqSearch by remember { mutableStateOf("") }
    var expandedFaq by remember { mutableStateOf<Int?>(null) }
    var busy by remember { mutableStateOf(false) }
    var busyLabel by remember { mutableStateOf<CharSequence>(message(R.string.msg_consulting_the_bank)) }
    var error by remember { mutableStateOf<CharSequence?>(null) }
    var readError by remember { mutableStateOf<CharSequence?>(null) }
    var retryRead by remember { mutableStateOf<(() -> Unit)?>(null) }
    var info by remember { mutableStateOf<CharSequence?>(null) }
    var requestJob by remember { mutableStateOf<Job?>(null) }
    var requestGeneration by remember { mutableStateOf(0) }
    var confirmExit by remember { mutableStateOf(false) }
    var confirmEnrollment by remember { mutableStateOf(false) }
    var transferOpen by remember { mutableStateOf(false) }
    var paymentMode by remember { mutableStateOf(false) }
    var beneficiariesOpen by remember { mutableStateOf(false) }
    var outstandingOperation by remember { mutableStateOf(false) }
    var confirmReconciliation by remember { mutableStateOf(false) }
    var reconciliationChecked by remember { mutableStateOf(false) }
    var terminating by remember { mutableStateOf(false) }
    var exitRequested by remember { mutableStateOf(false) }
    var terminationMessage by remember { mutableStateOf<CharSequence?>(null) }
    var sessionNotice by remember { mutableStateOf<CharSequence?>(null) }
    var exitAfterNoticeAck by remember { mutableStateOf(false) }
    var lastInteraction by remember { mutableStateOf(elapsedRealtimeMillis()) }
    var sessionTimeoutMillis by remember { mutableStateOf(5 * 60_000L) }
    val sessionActive = authenticated || challenge != null || devicePending != null || loginSetup != null

    fun restoreSavedLoginForm() {
        savedAccess = savedLogin.hasSavedCredentials()
        username = savedLogin.savedUsername().orEmpty()
        password = ""
        passwordVisible = false
        rememberAccess = savedAccess || savedLogin.available()
    }

    fun clearPrivateState() {
        onTokenLoginFinished(false)
        historyReceipt = null; cardHistoryAccount = null
        historyReceiptValidation = { error("No receipt session") }
        transferOptionsCache?.clear()
        readError = null; retryRead = null
        settingsOpen = false
        moreActionsOpen = false
        loginOpen = false
        statementsAccount = null
        password = ""
        passwordVisible = false
        answer = ""
        tokenAnswer = ""
        authenticated = false
        challenge = null
        tokenMedia = emptyList()
        mediaLoaded = false
        mediaError = null
        devicePending = null
        cardLoadGeneration++; cardLoadJob?.cancel(); cardLoadJob = null
        cardMetadataGeneration++; cardMetadataJob?.cancel(); cardMetadataJob = null
        cardService?.clear()
        cardAdministration?.clear()
        cardOperation = null
        loginSetup = null; setupQuestions = emptyList()
        products = emptyList(); cards = emptyList()
        selectedCard = null; cardManagement = false
        cardHistory = null; cardHistoryOpen = false; cardHistoryCurrency = null; cardControls = emptyList(); cardResult = CardAdministrationResult.Idle
        focusCardPanel = false
        accounts = emptyList()
        homeState.clear()
        selectedAccount = null
        historyOpen = false
        sharingQr = false
        scanningRecipient = false
        scannedRecipient = null
        transferKind = LiveTransferKind.OWN
        transferBeneficiary = null
        transactions = emptyList()
        historyCache.clear(); activityCache?.clear(); homeState.activityRevision++
        accountsLoaded = false
        homeState.accountsRefreshing = false
        historyLoaded = false
        historyQuery = ""
        historyDirection = "ALL"
        balancesHidden = false
        page = 0
        maxResults = 0
        transferOpen = false
        paymentMode = false
        beneficiariesOpen = false
        confirmExit = false
        confirmEnrollment = false
        outstandingOperation = false
        confirmReconciliation = false
        reconciliationChecked = false
    }

    fun closeSession(exit: Boolean, message: CharSequence? = null) {
        if (terminating) return
        savedLogin.cancel()
        biometricBusy = false
        requestGeneration += 1
        info = null
        error = null
        sessionNotice = null
        busy = false
        transferOpen = false
        beneficiariesOpen = false
        terminationMessage = message
        exitRequested = exit
        terminating = true
    }

    fun exitSession() = closeSession(exit = true)

    fun expireIdleSession(): Boolean {
        if (terminating) return true
        if (!sessionActive) return false
        val elapsed = elapsedRealtimeMillis() - lastInteraction
        if (elapsed >= 0L && elapsed < sessionTimeoutMillis) return false
        closeSession(exit = false, message = message(R.string.msg_your_session_was_closed_due_to_inactivity_log_in))
        return true
    }

    fun openHistoryReceipt(transaction: Transaction, account: Account) {
        val bank = client ?: return
        val session = try { bank.receiptSession() } catch (failure: Exception) {
            if (isSessionFailure(failure)) closeSession(exit = false, message = liveError(failure))
            else error = liveError(failure)
            return
        }
        historyReceiptValidation = {
            try { check(authenticated && !terminating && bank.receiptSession() == session) }
            catch (failure: Exception) {
                // Print/save writers may validate on IO; session closure belongs to the UI scope.
                if (isSessionFailure(failure)) scope.launch { closeSession(exit = false, message = liveError(failure)) }
                throw failure
            }
        }
        historyReceipt = transaction to account
    }

    fun perform(label: CharSequence = message(R.string.msg_consulting_the_bank), readRetry: (() -> Unit)? = null, action: suspend (MobileBankClient) -> Unit) {
        if (busy || terminating || client == null || expireIdleSession()) return
        focus.clearFocus()
        lastInteraction = elapsedRealtimeMillis()
        busyLabel = label
        busy = true
        error = null
        readError = null; retryRead = null
        info = null
        val generation = ++requestGeneration
        requestJob = scope.launch {
            try {
                action(client)
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (failure: Exception) {
                if (requestGeneration != generation) return@launch
                currentCoroutineContext().ensureActive()
                if (failure is BankApiException && failure.code in setOf("SESSION_EXPIRED", "SESSION_CLOSED", "LOGIN_REQUIRED", "NO_CHALLENGE", "NO_LOGIN", "SETUP_UNKNOWN", "SETUP_REJECTED")) {
                    clearPrivateState()
                    restoreSavedLoginForm()
                }
                if (readRetry != null && !isSessionFailure(failure)) {
                    readError = liveError(failure); retryRead = readRetry
                } else error = liveError(failure)
            } finally {
                if (requestGeneration == generation) busy = false
            }
        }
    }

    fun handleCardReadFailure(failure: Exception) {
        // Card reads are optional. Only a closed session changes private UI state.
        if (failure is BankApiException && failure.code in setOf("LOGIN_REQUIRED", "SESSION_CLOSED", "SESSION_EXPIRED")) {
            client?.clearSession()
            clearPrivateState()
            restoreSavedLoginForm()
        }
    }

    fun loadCardMetadata(card: LiveCard) {
        val generation = ++cardMetadataGeneration
        cardMetadataJob?.cancel()
        val currentProducts = products
        cardMetadataJob = scope.launch {
            try {
                val loaded = cardService?.details(card, currentProducts) ?: return@launch
                currentCoroutineContext().ensureActive()
                if (generation == cardMetadataGeneration && selectedCard?.identity == card.identity) selectedCard = loaded
            } catch (cancelled: CancellationException) { throw cancelled }
            catch (failure: Exception) {
                if (generation == cardMetadataGeneration) handleCardReadFailure(failure)
            } finally { if (generation == cardMetadataGeneration) cardMetadataJob = null }
        }
    }

    fun loadCards(refresh: Boolean = false) {
        val generation = ++cardLoadGeneration
        cardLoadJob?.cancel()
        val currentProducts = products
        cardLoadJob = scope.launch {
            try {
                val catalogue = cardService?.catalogue(currentProducts, refresh) ?: return@launch
                currentCoroutineContext().ensureActive()
                if (generation != cardLoadGeneration) return@launch
                // Product-only summaries and missing masked details are not card widgets.
                cards = catalogue.loadedCards()
                selectedCard?.let { previous ->
                    selectedCard = cards.firstOrNull { it.identity == previous.identity }
                    selectedCard?.let(::loadCardMetadata)
                }
            } catch (cancelled: CancellationException) { throw cancelled }
            catch (failure: Exception) {
                if (generation == cardLoadGeneration) {
                    cards = emptyList()
                    handleCardReadFailure(failure)
                }
            } finally { if (generation == cardLoadGeneration) cardLoadJob = null }
        }
    }

    suspend fun loadAccounts(bank: MobileBankClient) {
        homeState.accountsRefreshing = true
        busyLabel = message(R.string.msg_loading_your_accounts)
        val generation = requestGeneration
        historyCache.clear(); activityCache?.clear(); homeState.activityRevision++
        historyLoaded = false
        val loaded = try { bank.accountProducts() } catch (failure: Exception) {
            if (failure is CancellationException || isSessionFailure(failure)) throw failure
            currentCoroutineContext().ensureActive()
            if (generation != requestGeneration) throw CancellationException("Obsolete UI request")
            readError = liveError(failure)
            retryRead = { perform { current -> loadAccounts(current) } }
            homeState.accountsRefreshing = false
            return
        }
        currentCoroutineContext().ensureActive()
        if (generation != requestGeneration) throw CancellationException("Obsolete UI request")
        products = loaded
        accounts = loaded.map { it.account }
        val deposits = loaded.filter { it.type == LiveProductType.DEPOSIT }.map { it.account }
        homeState.homeAccount = deposits.firstOrNull { it.id == homeState.homeAccount?.id && it.currency == homeState.homeAccount?.currency }
            ?: deposits.firstOrNull()
        selectedAccount?.let { previous ->
            selectedAccount = accounts.firstOrNull { it.id == previous.id && it.currency == previous.currency }
        }
        accountsLoaded = true
        outstandingOperation = submissionGuard.isOutstanding()
        transferOptionsCache?.clear()
        transferOptionsCache?.preload()
        loadCards(refresh = true)
        homeState.accountsRefreshing = false
    }

    fun openCard(card: LiveCard) {
        if (busy) return
        selectedCard = card; cardHistoryOpen = false; cardHistory = null; cardHistoryCurrency = null; cardHistoryAccount = null; cardManagement = false
        loadCardMetadata(card)
    }

    fun refreshCardControls() {
        val card = selectedCard ?: return
        val generation = ++cardMetadataGeneration
        cardMetadataJob?.cancel()
        cardControls = emptyList()
        cardResult = cardAdministration?.snapshot() ?: CardAdministrationResult.Idle
        cardMetadataJob = scope.launch {
            try {
                val loaded = cardAdministration?.load(card) ?: return@launch
                currentCoroutineContext().ensureActive()
                if (generation == cardMetadataGeneration && selectedCard?.identity == card.identity) {
                    cardControls = loaded
                    cardResult = cardAdministration!!.snapshot()
                }
            } catch (cancelled: CancellationException) { throw cancelled }
            catch (failure: Exception) { if (generation == cardMetadataGeneration) handleCardReadFailure(failure) }
            finally { if (generation == cardMetadataGeneration) cardMetadataJob = null }
        }
    }

    suspend fun loadTokenMedia(bank: MobileBankClient) {
        busyLabel = message(R.string.msg_consulting_methods_to_receive_the_code)
        val generation = requestGeneration
        tokenMedia = emptyList()
        mediaLoaded = false
        mediaError = null
        try {
            val offered = bank.supportedMedia()
            currentCoroutineContext().ensureActive()
            if (generation != requestGeneration) throw CancellationException("Obsolete UI request")
            tokenMedia = offered
            mediaLoaded = true
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (failure: Exception) {
            currentCoroutineContext().ensureActive()
            if (generation != requestGeneration) throw CancellationException("Obsolete UI request")
            if (failure is BankApiException && failure.code in setOf("SESSION_EXPIRED", "SESSION_CLOSED", "LOGIN_REQUIRED", "NO_CHALLENGE")) throw failure
            mediaError = message(R.string.msg_we_were_unable_to_query_the_code_methods_you)
        }
    }

    suspend fun handleLogin(bank: MobileBankClient, result: LoginResult) {
        currentCoroutineContext().ensureActive()
        if (terminating) throw CancellationException("Session closing")
        loginOpen = false
        password = ""
        passwordVisible = false
        answer = ""
        tokenAnswer = ""
        loginSetup = null; setupQuestions = emptyList()
        when (result) {
            is LoginResult.SetupRequired -> {
                authenticated = false; challenge = null; devicePending = null; tokenMedia = emptyList()
                loginSetup = result
            }
            is LoginResult.Authenticated -> {
                val bankTimeout = result.metadata.entries.firstOrNull {
                    it.key.equals("SessionTimeout", ignoreCase = true)
                }?.value?.jsonPrimitive?.content?.let { value ->
                    runCatching { BigDecimal(value).multiply(BigDecimal(60_000)).longValueExact() }
                        .getOrNull()?.takeIf { it > 0 }
                }
                sessionTimeoutMillis = (bankTimeout ?: 5 * 60_000L).coerceAtMost(120 * 60_000L)
                lastInteraction = elapsedRealtimeMillis()
                authenticated = true
                username = ""
                challenge = null
                tokenMedia = emptyList()
                mediaError = null
                devicePending = null
                onTokenLoginFinished(true)
                loadAccounts(bank)
            }
            is LoginResult.Challenge -> {
                authenticated = false
                challenge = result
                devicePending = null
                tokenMedia = emptyList()
                mediaLoaded = false
                mediaError = null
                if (!result.contract && result.metadata?.supported != false && (result.type?.contains("QUESTIONS", ignoreCase = true) != true || result.type == "CHALLENGE-QUESTIONS-PLUS-TOKEN") &&
                    result.type?.contains("SII-TOTP", ignoreCase = true) != true) {
                    loadTokenMedia(bank)
                }
            }
            is LoginResult.DevicePending -> {
                if (result.restartLogin) {
                    bank.clearSession()
                    clearPrivateState()
                    info = plainText(result.description)
                    restoreSavedLoginForm()
                } else {
                    authenticated = false
                    challenge = null
                    devicePending = result
                }
            }
        }
    }

    suspend fun answerLogin(bank: MobileBankClient, primary: String, secondary: String? = null): LoginResult {
        smsConsent?.prepare(newRequest = true)
        return if (secondary == null) bank.answerChallenge(primary) else bank.answerChallenge(primary, secondary)
    }

    fun submitLogin(credentials: BankCredentials) {
        perform(message(R.string.msg_validating_your_access_with_the_bank)) { bank ->
            try {
                smsConsent?.prepare(newRequest = true)
                handleLogin(bank, bank.login(credentials.username, credentials.password))
            } finally {
                password = ""
                passwordVisible = false
            }
        }
    }

    fun unlockSavedLogin() {
        if (busy || biometricBusy || client == null || authenticated || challenge != null || devicePending != null) return
        biometricBusy = true
        error = null
        savedLogin.unlock(onCredentials = { credentials ->
            biometricBusy = false
            if (!lifetime.active || terminating || faqOpen) return@unlock
            username = credentials.username
            password = ""
            rememberAccess = true
            submitLogin(credentials)
        }, onError = { message ->
            biometricBusy = false
            savedAccess = savedLogin.hasSavedCredentials()
            password = ""
            passwordVisible = false
            rememberAccess = false
            loginOpen = true
            error = message
        })
    }

    LaunchedEffect(tokenLoginRequest) {
        if (tokenLoginRequest == 0) return@LaunchedEffect
        settingsOpen = false; faqOpen = false; moreActionsOpen = false
        if (authenticated) onTokenLoginFinished(true)
        else if (challenge == null && devicePending == null && loginSetup == null && !busy && !terminating) {
            error = null
            if (savedAccess) unlockSavedLogin() else loginOpen = true
        }
    }
    LaunchedEffect(tokenSessionFailure) {
        if (tokenSessionFailure != null) closeSession(exit = false, message = tokenSessionFailure.second)
    }
    LaunchedEffect(tokenSettingsReturnRequest) {
        if (tokenSettingsReturnRequest > 0 && !terminating) {
            settingsOpen = true; faqOpen = false; moreActionsOpen = false
        }
    }

    fun logIn() {
        if (busy || biometricBusy || client == null) return
        if (username.isBlank() || password.isEmpty()) {
            error = message(R.string.msg_enter_your_username_and_password)
            return
        }
        val credentials = BankCredentials(username.trim(), password)
        if (rememberAccess) {
            biometricBusy = true
            error = null
            savedLogin.save(credentials, onSaved = {
                biometricBusy = false
                if (!lifetime.active || terminating || faqOpen) return@save
                savedAccess = true
                submitLogin(credentials)
            }, onError = { message ->
                biometricBusy = false
                savedAccess = savedLogin.hasSavedCredentials()
                rememberAccess = savedAccess
                error = message
            })
        } else {
            submitLogin(credentials)
        }
    }

    DisposableEffect(savedLogin) {
        onDispose { savedLogin.cancel() }
    }

    fun invalidateUncertainHistory() {
        outstandingOperation = submissionGuard.isOutstanding()
        if (!outstandingOperation) return
        // Clear the active snapshot too: selecting another account must not cache old rows again.
        historyCache.clear(); activityCache?.clear(); homeState.activityRevision++
        transactions = emptyList()
        historyLoaded = false
        page = 0
        maxResults = 0
        historyQuery = ""
        historyDirection = "ALL"
        confirmReconciliation = false
        reconciliationChecked = false
    }

    fun rememberHistory() {
        val account = selectedAccount ?: return
        if (historyLoaded) historyCache[account.id to account.currency] = LiveHistorySnapshot(
            transactions, page, maxResults, historyQuery, historyDirection)
    }

    fun selectAccount(account: Account) {
        rememberHistory()
        readError = null; retryRead = null
        selectedAccount = account
        homeState.historyFromHome = false
        activityCache?.select(account)
        val cached = historyCache[account.id to account.currency]
        transactions = cached?.transactions.orEmpty()
        page = cached?.page ?: 0
        maxResults = cached?.maxResults ?: 0
        historyLoaded = cached != null
        historyQuery = cached?.query.orEmpty()
        historyDirection = cached?.direction ?: "ALL"
    }

    fun loadHistory(account: Account, more: Boolean = false) {
        val nextPage = if (more) page + 1 else 0
        perform(if (more) message(R.string.msg_loading_more_moves) else message(R.string.msg_loading_movements),
            readRetry = { loadHistory(account, more) }) { bank ->
            val generation = requestGeneration
            if (!more) {
                transactions = emptyList()
                historyLoaded = false
                maxResults = 0
                page = 0
            }
            val result = activityCache?.get(account, nextPage) ?: bank.transactions(account, page = nextPage)
            currentCoroutineContext().ensureActive()
            if (generation != requestGeneration) throw CancellationException("Obsolete UI request")
            transactions = if (more) transactions + result.transactions else result.transactions
            page = nextPage
            maxResults = if (result.transactions.isEmpty()) transactions.size else result.maxResults
            historyLoaded = true
            rememberHistory()
            outstandingOperation = submissionGuard.isOutstanding()
        }
    }

    fun loadCardHistory(account: Account) {
        cardHistory = null; cardHistoryCurrency = account.currency; cardHistoryAccount = account
        perform(message(R.string.msg_loading_card_movements), readRetry = { loadCardHistory(account) }) { bank -> cardHistory = bank.transactions(account) }
    }

    fun openFaq() {
        if (biometricBusy) return
        faqOpen = true
        faqSearch = ""
        expandedFaq = null
        perform(message(R.string.msg_loading_frequently_asked_questions), readRetry = { openFaq() }) { bank ->
            val generation = requestGeneration
            faqs = emptyList()
            faqLoaded = false
            val loaded = bank.faqs()
            currentCoroutineContext().ensureActive()
            if (generation != requestGeneration) throw CancellationException("Obsolete UI request")
            faqs = loaded
            faqLoaded = true
        }
    }

    fun navigateBack() {
        if (terminating) return
        readError = null; retryRead = null
        if (historyReceipt != null) { historyReceipt = null }
        else if (statementsAccount != null) { statementsAccount = null }
        else if (settingsOpen) { settingsOpen = false }
        else if (scanningRecipient) {
            scanningRecipient = false
        } else if (sharingQr) {
            sharingQr = false
        } else if (beneficiariesOpen) {
            beneficiariesOpen = false
            scannedRecipient = null
            error = null
        } else if (transferOpen) {
            invalidateUncertainHistory()
            transferOpen = false
            error = null
        } else if (cardManagement) {
            if (busy) return
            cardMetadataGeneration++; cardMetadataJob?.cancel(); cardMetadataJob = null
            cardAdministration?.clear(); cardManagement = false; cardControls = emptyList(); error = null
        } else if (cardHistoryOpen) {
            requestGeneration += 1; requestJob?.cancel(); busy = false
            cardHistoryOpen = false; cardHistory = null; error = null
        } else if (selectedCard != null) {
            requestGeneration += 1; requestJob?.cancel(); busy = false
            cardMetadataGeneration++; cardMetadataJob?.cancel(); cardMetadataJob = null
            selectedCard = null; error = null
        } else if (faqOpen) {
            requestGeneration += 1
            requestJob?.cancel()
            busy = false
            faqOpen = false
            error = null
        } else if (historyOpen) {
            requestGeneration += 1
            requestJob?.cancel()
            busy = false
            rememberHistory()
            historyOpen = false
            if (homeState.historyFromHome) { selectedAccount = null; homeState.historyFromHome = false }
            error = null
        } else if (selectedAccount != null) {
            requestGeneration += 1
            requestJob?.cancel()
            busy = false
            rememberHistory()
            selectedAccount = null
            error = null
        } else if (authenticated && homeState.destination != BankDestination.HOME) {
            homeState.destination = BankDestination.HOME
        } else if (authenticated || challenge != null || devicePending != null) {
            confirmExit = true
        } else {
            exitSession()
        }
    }

    val smsChallenge = challenge?.takeIf { current ->
        !current.contract && current.metadata?.supported == true &&
            (current.type != "CHALLENGE-QUESTIONS-PLUS-TOKEN" || !current.prompt.isNullOrBlank()) &&
            (current.type?.contains("QUESTIONS", ignoreCase = true) != true || current.type == "CHALLENGE-QUESTIONS-PLUS-TOKEN") &&
            current.type?.contains("SII-TOTP", ignoreCase = true) != true
    }
    LaunchedEffect(challenge?.verificationKey) { questionReady = false }
    val combinedSms = smsChallenge?.type == "CHALLENGE-QUESTIONS-PLUS-TOKEN"
    val smsVerification = rememberAutomaticBankCode(smsChallenge?.verificationKey,
        enabled = verificationVisible && !busy && !terminating && !settingsOpen && !faqOpen, media = tokenMedia, mediaLoaded = mediaLoaded,
        directSms = smsChallenge?.type == "SMS",
        receivedSinceMillis = smsChallenge?.receivedSinceMillis, mediaFailed = mediaError != null,
        purpose = smsChallenge?.verificationPurpose ?: VerificationPurpose.EXPLICIT,
        automaticDelivery = smsChallenge?.automaticContinuation != false,
        onSend = { medium, complete -> perform(message(R.string.msg_requesting_the_code_from_the_bank)) { bank ->
            try {
                val offered = bank.supportedMedia().singleOrNull { it.shortName == medium.shortName && it.supported }
                    ?: throw BankApiException("TOKEN_MEDIA_UNSUPPORTED", message(R.string.msg_the_bank_does_not_offer_that_channel_for_this))
                bank.requestToken(offered); if (!combinedSms) answer = ""; tokenAnswer = ""; complete(true) }
            catch (failure: Exception) { complete(false); throw failure }
        } },
    )

    DisposableEffect(client) {
        onDispose {
            transferOptionsCache?.clear()
            cardLoadGeneration++; cardLoadJob?.cancel()
            cardMetadataGeneration++; cardMetadataJob?.cancel()
            cardService?.clear(); cardAdministration?.clear(); client?.clearSession()
        }
    }
    DisposableEffect(lifetime) {
        onDispose { lifetime.active = false }
    }
    DisposableEffect(view) {
        val formerAutofill = view.importantForAutofill
        view.importantForAutofill = View.IMPORTANT_FOR_AUTOFILL_NO_EXCLUDE_DESCENDANTS
        onDispose { view.importantForAutofill = formerAutofill }
    }
    LaunchedEffect(terminating) {
        if (terminating) {
            // This effect starts after the transfer child has left composition and cancelled work.
            val generation = requestGeneration
            var logoutFailure: CharSequence? = null
            val logout = client?.let { bank ->
                // UNDISPATCHED captures and clears bank tokens before composition can leave.
                revocationScope.launch(start = CoroutineStart.UNDISPATCHED) {
                    try {
                        bank.signOut()
                    } catch (cancelled: CancellationException) {
                        if (cancelled is TimeoutCancellationException && lifetime.active && requestGeneration == generation) {
                            logoutFailure = message(R.string.msg_local_access_closed_we_could_not_confirm_the_closing)
                        }
                        throw cancelled
                    } catch (_: Exception) {
                        if (lifetime.active && requestGeneration == generation) {
                            logoutFailure = message(R.string.msg_local_access_closed_we_could_not_confirm_the_closing)
                        }
                    }
                }
            }
            requestJob?.cancel()
            clearPrivateState()
            restoreSavedLoginForm()
            logout?.join()
            if (!lifetime.active || requestGeneration != generation) return@LaunchedEffect
            // Local access is already closed. An unconfirmed remote revocation is
            // a session notice, not a failed login or generic API request error.
            sessionNotice = joinText(listOfNotNull(terminationMessage, logoutFailure), "\n\n").takeIf { it.isNotBlank() }
            error = null
            terminating = false
            exitAfterNoticeAck = exitRequested && logoutFailure != null
            if (exitRequested && logoutFailure == null) onExit()
            exitRequested = false
        }
    }
    val lifecycle = androidx.lifecycle.compose.LocalLifecycleOwner.current.lifecycle
    DisposableEffect(lifecycle, sessionActive, sessionTimeoutMillis) {
        val observer = androidx.lifecycle.LifecycleEventObserver { _, event ->
            if (event == androidx.lifecycle.Lifecycle.Event.ON_RESUME) expireIdleSession()
        }
        lifecycle.addObserver(observer)
        onDispose { lifecycle.removeObserver(observer) }
    }
    LaunchedEffect(sessionActive, lastInteraction, sessionTimeoutMillis) {
        while (sessionActive && !expireIdleSession()) {
            val remaining = sessionTimeoutMillis - (elapsedRealtimeMillis() - lastInteraction)
            delay(remaining.coerceAtLeast(0L))
        }
    }
    LaunchedEffect(authenticated, homeState.homeAccount?.id, homeState.homeAccount?.currency, selectedAccount?.id, selectedAccount?.currency, homeState.accountsRefreshing, homeState.activityRevision, terminating) {
        val account = homeState.homeAccount
        homeState.recentActivity = emptyList(); homeState.activityError = null
        homeState.recentAccountKey = account?.let { it.id to it.currency }
        if (!authenticated || terminating || homeState.accountsRefreshing || selectedAccount != null || account == null || activityCache == null) {
            homeState.activityLoading = false
            return@LaunchedEffect
        }
        homeState.activityLoading = true
        activityCache.select(account)
        try {
            val result = activityCache.get(account)
            currentCoroutineContext().ensureActive()
            homeState.recentActivity = result.transactions
        } catch (cancelled: CancellationException) { throw cancelled }
        catch (failure: Exception) {
            if (isSessionFailure(failure)) closeSession(exit = false, message = liveError(failure))
            else homeState.activityError = liveError(failure)
        } finally { homeState.activityLoading = false }
    }
    DisposableEffect(activityCache) { onDispose { activityCache?.clear() } }
    BackHandler { navigateBack() }

    if (confirmExit) {
        AlertDialog(
            onDismissRequest = { confirmExit = false },
            title = { LocalizedText(message(R.string.msg_log_out)) },
            text = { LocalizedText(message(R.string.msg_your_account_details_will_no_longer_be_displayed_in)) },
            confirmButton = { TextButton(onClick = { confirmExit = false; closeSession(exit = false) }, modifier = Modifier.testTag("live-logout-confirm")) { LocalizedText(message(R.string.msg_sign_out)) } },
            dismissButton = { TextButton(onClick = { confirmExit = false }) { LocalizedText(message(R.string.msg_continue_here)) } },
        )
    }
    if (confirmEnrollment) {
        AlertDialog(
            onDismissRequest = { confirmEnrollment = false },
            title = { LocalizedText(message(R.string.msg_register_this_device)) },
            text = { LocalizedText(message(R.string.msg_the_bank_will_verify_this_device_before_enabling_your)) },
            confirmButton = {
                TextButton(onClick = {
                    confirmEnrollment = false
                    perform(message(R.string.msg_registering_this_device)) { bank -> smsConsent?.prepare(newRequest = true); handleLogin(bank, bank.enrollDevice()) }
                }) { LocalizedText(message(R.string.msg_request_registration)) }
            },
            dismissButton = { TextButton(onClick = { confirmEnrollment = false }) { LocalizedText(message(R.string.msg_cancel)) } },
        )
    }
    if (confirmReconciliation && historyLoaded && selectedAccount != null && authenticated) {
        AlertDialog(
            onDismissRequest = { confirmReconciliation = false },
            title = { LocalizedText(message(R.string.msg_confirm_operation_review)) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    LocalizedText(message(R.string.msg_review_the_source_account_its_movements_and_the_reference))
                    LocalizedText(message(R.string.msg_this_confirmation_enables_a_new_operation_it_does_not))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(reconciliationChecked, { reconciliationChecked = it },
                            modifier = Modifier.testTag("live-history-reconcile-checked"))
                        LocalizedText(message(R.string.msg_i_have_already_checked_with_the_bank_the_status), modifier = Modifier.weight(1f),
                            style = MaterialTheme.typography.bodyMedium)
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    try {
                        if (historyLoaded && !busy && selectedAccount != null) {
                            submissionGuard.acknowledgeReconciled()
                            outstandingOperation = submissionGuard.isOutstanding()
                            confirmReconciliation = false
                            reconciliationChecked = false
                            info = message(R.string.msg_your_review_was_registered_the_previous_operation_is_not)
                        }
                    } catch (failure: Exception) {
                        error = liveError(failure)
                        confirmReconciliation = false
                    }
                }, enabled = !busy && reconciliationChecked,
                    modifier = Modifier.testTag("live-history-reconcile-confirm")) { LocalizedText(message(R.string.msg_confirm_review)) }
            },
            dismissButton = { TextButton(onClick = { confirmReconciliation = false }) { LocalizedText(message(R.string.msg_continue_checking)) } },
        )
    }

    val interactionModifier = Modifier.pointerInput(sessionActive) {
        awaitEachGesture {
            awaitFirstDown(requireUnconsumed = false)
            if (sessionActive && !expireIdleSession()) lastInteraction = elapsedRealtimeMillis()
        }
    }
    if (cardOperation != null && authenticated && client != null && !terminating) {
        val operationService = remember(client, cardOperation) { LiveCardOperations(cardOperation!!, client, cardGuard) }
        Box(Modifier.fillMaxSize().then(interactionModifier)) {
            LiveCardOperationsScreen(operationService, onBack = { cardOperation = null; refreshCardControls() }, onChanged = { loadCards(refresh = true) })
        }
        return
    }
    if (statementsAccount != null && authenticated && client != null && !terminating) {
        Box(Modifier.fillMaxSize().then(interactionModifier)) {
            LiveStatementsScreen(client, statementsAccount!!, onBack = { statementsAccount = null },
                onSessionFailure = { closeSession(exit = false, message = liveError(it)) })
        }
        return
    }
    if (settingsOpen && !terminating) {
        SmsSettingsScreen(onBack = { settingsOpen = false })
        return
    }
    if (scanningRecipient && authenticated && !terminating) {
        ForestStatusBar(forestNavigationBar = true)
        Box(Modifier.fillMaxSize().background(BrandSurface).safeDrawingPadding().then(interactionModifier)) {
            RecipientScanScreen(demoMode = false, scannerFactory = scannerFactory, onBack = { scanningRecipient = false }, onRecipient = {
                scannedRecipient = it; scanningRecipient = false; beneficiariesOpen = true
            })
        }
        return
    }
    if (sharingQr && selectedAccount != null && authenticated && !terminating) {
        ForestStatusBar(forestNavigationBar = true)
        Box(Modifier.fillMaxSize().background(BrandSurface).safeDrawingPadding().then(interactionModifier)) {
            RecipientShareScreen(selectedAccount!!, demoMode = false, onBack = { sharingQr = false })
        }
        return
    }
    if (beneficiariesOpen && authenticated && client != null && !terminating) {
        ForestStatusBar(forestNavigationBar = true)
        Box(Modifier.fillMaxSize().background(BrandSurface).safeDrawingPadding().then(interactionModifier)) {
            LiveBeneficiariesScreen(client = client,
                initialRecipient = scannedRecipient,
                onScan = { scanningRecipient = true },
                onTransfer = { target ->
                    transferOptionsCache?.clear()
                    transferOptionsCache?.preload()
                    beneficiariesOpen = false; scannedRecipient = null; paymentMode = false
                    transferBeneficiary = target
                    transferKind = if (target.kind == LiveBeneficiaryKind.SAME_BANK) LiveTransferKind.SAME_BANK else LiveTransferKind.OTHER_BANK
                    transferOpen = true
                },
                onBack = { transferOptionsCache?.clear(); transferOptionsCache?.preload(); beneficiariesOpen = false; scannedRecipient = null; error = null },
                onChanged = { beneficiariesOpen = false; scannedRecipient = null; perform { bank -> loadAccounts(bank) } },
                onSessionExpired = { closeSession(exit = false, message = message(R.string.msg_your_banking_session_has_been_closed_log_in_again)) })
        }
        return
    }
    if (transferOpen && authenticated && client != null && !terminating) {
        Box(Modifier.fillMaxSize().then(interactionModifier)) {
            LiveTransferScreen(client = client, paymentMode = paymentMode, initialSourceAccount = selectedAccount ?: homeState.homeTransferSource, initialKind = transferKind, initialBeneficiary = transferBeneficiary,
                onSessionExpired = { closeSession(exit = false, message = message(R.string.msg_your_banking_session_has_been_closed_log_in_again)) },
                optionsCache = transferOptionsCache, accountProducts = products, balancesHidden = balancesHidden,
                onUncertainResult = { invalidateUncertainHistory() },
                onReviewHistory = { account ->
                    invalidateUncertainHistory()
                    transferOpen = false; transferBeneficiary = null
                    selectedCard = null; cardHistoryOpen = false; cardManagement = false
                    if (account != null) {
                        selectAccount(account)
                        historyOpen = true
                        loadHistory(account)
                    } else { selectedAccount = null; historyOpen = false }
                },
                initialCard = if (paymentMode) selectedCard else null,
                initialFundingProduct = if (paymentMode && selectedCard != null) selectedCard!!.linkedProducts(products).filter { it.type == LiveProductType.DEPOSIT }.singleOrNull() else null,
                onBack = { invalidateUncertainHistory(); transferOpen = false; transferBeneficiary = null; homeState.homeTransferSource = null },
                onCommitted = {
                    transferOpen = false
                    homeState.homeTransferSource = null
                    transferBeneficiary = null
                    if (selectedCard == null) selectedAccount = null
                    historyOpen = false
                    transactions = emptyList()
                    historyLoaded = false
                    perform { bank ->
                        loadAccounts(bank)
                    }
                })
        }
        return
    }

    BankFeedbackHost(busy || terminating, if (terminating) message(R.string.msg_closing_session_with_the_bank) else busyLabel,
        sessionNotice ?: error ?: mediaError, requestGeneration,
        errorTitle = if (sessionNotice != null) message(R.string.msg_signed_out_of_this_device) else if (cardResult is CardAdministrationResult.Unknown) message(R.string.msg_result_to_be_confirmed) else message(R.string.msg_the_request_could_not_be_completed),
        onErrorAcknowledged = {
            sessionNotice = null
            if (exitAfterNoticeAck) { exitAfterNoticeAck = false; onExit() }
        }) {
    val signedOutHome = !authenticated && !faqOpen && challenge == null && devicePending == null && loginSetup == null && setup.isSuccess && !terminating
    val rootDestination = authenticated && !terminating && !faqOpen && !settingsOpen &&
        selectedAccount == null && selectedCard == null && historyReceipt == null && !historyOpen
    val useRail = LocalConfiguration.current.screenWidthDp >= 600
    fun chooseDestination(value: BankDestination) {
        homeState.destination = value
        readError = null; retryRead = null; homeState.homeTransferSource = null
    }
    Scaffold(
        modifier = interactionModifier,
        bottomBar = { if (rootDestination && !useRail) BankNavigation(homeState.destination, false, !busy, ::chooseDestination) },
        containerColor = if (signedOutHome) BrandSurface else Ivory,
        topBar = {
            ForestStatusBar(forestNavigationBar = signedOutHome)
            Surface(color = BrandSurface, contentColor = BrandOnSurface,
                modifier = Modifier.background(BrandSurface).statusBarsPadding()) {
                Row(
                    Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (!rootDestination) IconButton(onClick = { navigateBack() }) {
                        LocalizedIcon(Icons.AutoMirrored.Filled.ArrowBack, message(R.string.msg_back))
                    }
                    if (historyReceipt != null) LocalizedText(message(R.string.receipt_short_title),
                        Modifier.weight(1f), style = MaterialTheme.typography.headlineLarge.copy(fontSize = 24.sp))
                    else BrandMark(Modifier.weight(1f), dark = true)
                    if (authenticated && !faqOpen && historyReceipt == null) IconButton(onClick = {
                        val account = selectedAccount
                        historyCache.clear(); activityCache?.clear(); homeState.activityRevision++
                        if (cardHistoryOpen) cardHistoryAccount?.let { loadCardHistory(it) }
                        else if (account != null && historyOpen) loadHistory(account)
                        else perform { bank -> loadAccounts(bank) }
                    }, enabled = !busy && !terminating, modifier = Modifier.testTag("live-refresh")) {
                        LocalizedIcon(Icons.Default.Refresh, message(R.string.msg_update))
                    }
                    if (authenticated && !faqOpen && historyReceipt == null && (!rootDestination || homeState.destination == BankDestination.PRODUCTS)) {
                        IconButton(onClick = { balancesHidden = !balancesHidden }, modifier = Modifier.testTag("live-balance-privacy")) {
                            LocalizedIcon(if (balancesHidden) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                                if (balancesHidden) message(R.string.msg_show_balances) else message(R.string.msg_hide_balances))
                        }
                    }
                    if (historyReceipt == null && (!rootDestination || homeState.destination == BankDestination.PRODUCTS)) Box {
                        IconButton(onClick = { moreActionsOpen = true }, enabled = !busy && !terminating && !biometricBusy,
                            modifier = Modifier.testTag("live-more-actions")) {
                            LocalizedIcon(Icons.Default.MoreVert, message(R.string.ux_more_actions))
                        }
                        DropdownMenu(expanded = moreActionsOpen, onDismissRequest = { moreActionsOpen = false }) {
                            DropdownMenuItem(text = { LocalizedText(message(R.string.msg_settings)) },
                                leadingIcon = { LocalizedIcon(Icons.Default.Settings, null) },
                                onClick = { moreActionsOpen = false; settingsOpen = true }, modifier = Modifier.testTag("live-settings"))
                            DropdownMenuItem(text = { LocalizedText(message(R.string.msg_bank_faq)) },
                                leadingIcon = { LocalizedIcon(Icons.AutoMirrored.Filled.HelpOutline, null) }, enabled = !faqOpen,
                                onClick = { moreActionsOpen = false; openFaq() }, modifier = Modifier.testTag("live-faq"))
                            if (authenticated) DropdownMenuItem(text = { LocalizedText(message(R.string.msg_sign_out)) },
                                leadingIcon = { LocalizedIcon(Icons.AutoMirrored.Filled.Logout, null) },
                                onClick = { moreActionsOpen = false; confirmExit = true }, modifier = Modifier.testTag("live-logout"))
                        }
                    }
                }
            }
        },
    ) { scaffoldPadding ->
        val listState = rememberLazyListState()
        LaunchedEffect(homeState.destination, authenticated, challenge?.type, devicePending != null, loginSetup != null, selectedAccount?.id, historyOpen, faqOpen, selectedCard?.identity, cardManagement, cardHistoryOpen, historyReceipt) { listState.scrollToItem(0) }
        LaunchedEffect(focusCardPanel) {
            if (focusCardPanel) { listState.scrollToItem(1); focusCardPanel = false }
        }
        Row(Modifier.fillMaxSize().padding(scaffoldPadding).imePadding()) {
        if (rootDestination && useRail) BankNavigation(homeState.destination, true, !busy, ::chooseDestination)
        BoxWithConstraints(Modifier.weight(1f).fillMaxHeight(),
            contentAlignment = Alignment.TopCenter) {
        val homeMinHeight = (maxHeight - 32.dp).coerceAtLeast(0.dp)
        LazyColumn(
            state = listState,
            modifier = Modifier.widthIn(max = 720.dp).fillMaxSize()
                .then(if (authenticated && !terminating && !faqOpen && selectedAccount == null && selectedCard == null && homeState.destination == BankDestination.PRODUCTS) Modifier.testTag("live-accounts") else Modifier),
            contentPadding = if (rootDestination && homeState.destination == BankDestination.HOME) PaddingValues(0.dp) else PaddingValues(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            if (readError != null && !terminating) item {
                Card(Modifier.fillMaxWidth().testTag("live-read-error"),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer)) {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        LocalizedText(readError!!, color = MaterialTheme.colorScheme.onErrorContainer)
                        OutlinedButton(onClick = { retryRead?.invoke() }, enabled = !busy,
                            modifier = Modifier.testTag("live-read-retry")) { LocalizedText(message(R.string.msg_try_again)) }
                    }
                }
            }
            if (terminating) {
                // The modal is the only progress indicator during session closure.
            } else if (setup.isFailure) {
                item {
                    LiveIntro(message(R.string.msg_connect_with_your_bank),
                        if (setup.exceptionOrNull() is MissingBankIntegrationException) message(R.string.msg_bank_configuration_missing)
                        else message(R.string.msg_we_could_not_prepare_the_connection_reopen_the_app))
                    Spacer(Modifier.height(22.dp))
                    PortalButton(context)
                }
            } else if (faqOpen) {
                item {
                    LiveIntro(message(R.string.msg_bank_faq), message(R.string.msg_responses_from_banco_santa_cruz))
                    Spacer(Modifier.height(20.dp))
                    OutlinedTextField(
                        value = faqSearch,
                        onValueChange = { faqSearch = it; expandedFaq = null },
                        label = { LocalizedText(message(R.string.msg_search_for_a_question)) },
                        leadingIcon = { LocalizedIcon(Icons.Default.Search, null) },
                        modifier = Modifier.fillMaxWidth().testTag("live-faq-search"),
                        singleLine = true,
                        shape = RoundedCornerShape(16.dp),
                    )
                }
                if (!busy && !faqLoaded && readError == null) item {
                    OutlinedButton(onClick = { openFaq() }, modifier = Modifier.fillMaxWidth()) { LocalizedText(message(R.string.msg_try_again)) }
                }
                val visibleFaqs = faqs.mapIndexed { index, faq -> index to faq }.filter { (_, faq) ->
                    faqSearch.isBlank() || plainText(faq.question).contains(faqSearch, ignoreCase = true) ||
                        plainText(faq.answerHtml).contains(faqSearch, ignoreCase = true)
                }
                if (faqLoaded && visibleFaqs.isEmpty()) item { LocalizedText(message(R.string.msg_we_did_not_find_any_questions_with_that_search), color = Muted) }
                itemsIndexed(visibleFaqs, key = { _, pair -> pair.first }) { _, (index, faq) ->
                    Card(
                        onClick = { expandedFaq = if (expandedFaq == index) null else index },
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        shape = RoundedCornerShape(20.dp),
                    ) {
                        Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                LocalizedText(plainText(faq.question), style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                                LocalizedIcon(if (expandedFaq == index) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                                    if (expandedFaq == index) message(R.string.msg_close_reply) else message(R.string.msg_see_answer))
                            }
                            if (expandedFaq == index) {
                                HorizontalDivider(color = Border)
                                LocalizedText(plainText(faq.answerHtml), style = MaterialTheme.typography.bodyMedium)
                            }
                        }
                    }
                }
            } else if (authenticated && historyReceipt != null) {
                val (transaction, receiptAccount) = historyReceipt!!
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                        TransactionReceipt(transaction, receiptAccount, demo = false, validate = historyReceiptValidation)
                    }
                }
            } else if (authenticated && selectedCard != null) {
                val card = selectedCard!!
                if (cardManagement) {
                    item { UnavailableCardServices(card) }
                } else if (cardHistoryOpen) {
                    item { LocalizedText(message(R.string.msg_card_movements), style = MaterialTheme.typography.headlineMedium, modifier = Modifier.testTag("live-card-movements")) }
                    val creditProducts = card.linkedProducts(products).filter { it.type == LiveProductType.CREDIT_CARD }
                    item {
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            creditProducts.forEach { product ->
                                OutlinedButton(onClick = {
                                    loadCardHistory(product.account)
                                }, enabled = !busy, modifier = Modifier.heightIn(min = 48.dp)) { LocalizedText(product.account.currency.name) }
                            }
                        }
                    }
                    val currency = cardHistoryCurrency
                    if (currency != null) itemsIndexed(cardHistory?.transactions.orEmpty()) { _, row -> LiveTransactionRow(row, currency, balancesHidden) { cardHistoryAccount?.let { openHistoryReceipt(row, it) } } }
                    if (cardHistory?.transactions?.isEmpty() == true) item { LocalizedText(message(R.string.msg_there_are_no_movements_in_this_period)) }
                } else {
                    item { LiveCardDetails(card, products, balancesHidden,
                        onPay = { transferKind = LiveTransferKind.CREDIT_CARD; paymentMode = true; transferOpen = true },
                        onHistory = {
                            val creditProducts = card.linkedProducts(products).filter { it.type == LiveProductType.CREDIT_CARD }
                            cardHistoryOpen = true; cardHistory = null; cardHistoryCurrency = null; cardHistoryAccount = null
                            creditProducts.singleOrNull()?.let { product ->
                                loadCardHistory(product.account)
                            }
                        }, onManage = { cardManagement = true },
                        onStatements = { statementsAccount = it.account }) }
                    item { OutlinedButton(onClick = { balancesHidden = !balancesHidden }, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("live-card-privacy")) { LocalizedText(if (balancesHidden) message(R.string.msg_show_balances_8117e) else message(R.string.msg_hide_balance_sheets)) } }
                }
            } else if (rootDestination && homeState.destination == BankDestination.HOME) {
                item {
                    val key = homeState.homeAccount?.let { it.id to it.currency }
                    BankHome(products.filter { it.type == LiveProductType.DEPOSIT }.map { it.account },
                        homeState.homeAccount, balancesHidden, !busy, homeState.activityLoading || key != homeState.recentAccountKey,
                        if (key == homeState.recentAccountKey) homeState.recentActivity else emptyList(), if (key == homeState.recentAccountKey) homeState.activityError else null,
                        products.any { it.account == homeState.homeAccount && it.supportsStatements },
                        onSelect = { if (homeState.homeAccount != it) { homeState.homeAccount = it; activityCache?.select(it) } },
                        onPrivacy = { balancesHidden = !balancesHidden },
                        onTransfer = { homeState.homeTransferSource = homeState.homeAccount; transferBeneficiary = null; paymentMode = false; transferKind = LiveTransferKind.OWN; transferOpen = true },
                        onPay = { homeState.homeTransferSource = homeState.homeAccount; transferBeneficiary = null; paymentMode = true; transferKind = LiveTransferKind.CREDIT_CARD; transferOpen = true },
                        onHistory = { homeState.homeAccount?.let { selectAccount(it); homeState.historyFromHome = true; historyOpen = true; if (!historyLoaded) loadHistory(it) } },
                        onStatements = { statementsAccount = homeState.homeAccount }, onRetry = { homeState.activityRevision++ },
                        onReceipt = ::openHistoryReceipt)
                }
                if (outstandingOperation) item { InfoBanner(message(R.string.msg_there_is_an_operation_whose_result_you_must_check_cf929), Modifier.padding(16.dp)) }
            } else if (rootDestination && homeState.destination == BankDestination.SERVICES) {
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        SectionTitle(message(R.string.nav_services))
                        listOf(LiveTransferKind.SERVICE, LiveTransferKind.TAX, LiveTransferKind.CREDIT_CARD).forEach { kind ->
                            DestinationRow(message(when (kind) {
                                LiveTransferKind.SERVICE -> R.string.nav_service_payments
                                LiveTransferKind.TAX -> R.string.nav_tax_payments
                                else -> R.string.nav_card_payments
                            }), Icons.Default.Payments, "service-entry-${kind.name.lowercase()}", !busy) {
                                homeState.homeTransferSource = null; transferBeneficiary = null
                                paymentMode = true; transferKind = kind; transferOpen = true
                            }
                        }
                    }
                }
            } else if (rootDestination && homeState.destination == BankDestination.MORE) {
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        SectionTitle(message(R.string.nav_more))
                        DestinationRow(message(R.string.msg_beneficiaries), Icons.Default.People, "live-beneficiaries-entry", !busy) { beneficiariesOpen = true }
                        DestinationRow(message(R.string.msg_settings), Icons.Default.Settings, "live-settings", !busy) { settingsOpen = true }
                        DestinationRow(message(R.string.msg_bank_faq), Icons.AutoMirrored.Filled.HelpOutline, "live-faq", !busy) { openFaq() }
                        DestinationRow(message(R.string.msg_sign_out), Icons.AutoMirrored.Filled.Logout, "live-logout", !busy) { confirmExit = true }
                    }
                }
                item {
                    val tokenRevision = LocalNativeTokenRevision.current
                    var tokenStatus by remember(client, tokenRevision) { mutableStateOf(TokenNoticeStatus.GUIDANCE) }
                    LaunchedEffect(client, tokenRevision) {
                        try { tokenStatus = tokenNoticeStatus(authenticated, owner = { client?.tokenAccount() }, readRecord = { tokenStore?.read() }) }
                        catch (failure: Exception) {
                            if (isSessionFailure(failure)) closeSession(exit = false, message = liveError(failure))
                            else tokenStatus = TokenNoticeStatus.UNAVAILABLE
                        }
                    }
                    TokenBscNotice(compact = true, status = tokenStatus)
                }
            } else if (authenticated) {
                val account = selectedAccount
                item {
                    if (account == null) {
                        Surface(color = BrandSurface, contentColor = BrandOnSurface, modifier = Modifier.fillMaxWidth()) {
                            LocalizedText(message(R.string.msg_your_accounts), modifier = Modifier.padding(12.dp), style = MaterialTheme.typography.titleLarge)
                        }
                    } else {
                        LocalizedText(accountDisplayName(account), style = MaterialTheme.typography.headlineLarge, color = Forest)
                        if (historyOpen) LocalizedText(message(R.string.msg_movements_of_this_account),
                            style = MaterialTheme.typography.titleLarge, modifier = Modifier.testTag("live-history"))
                        LiveBalanceCard(account, balancesHidden, products.firstOrNull { it.account == account }?.type == LiveProductType.CREDIT_CARD)
                    }
                }
                val accountCards = if (account != null) cards.filter { card -> card.linkedProducts(products).any { it.account == account } } else emptyList()
                if (account != null && !historyOpen && accountCards.isNotEmpty()) item {
                    LiveCardsPanel(accountCards, ::openCard)
                }
                if (info != null) item { LiveMessageCard(info!!) }
                if (outstandingOperation) item {
                    LiveMessageCard(message(R.string.msg_there_is_an_operation_whose_result_you_must_check_cf929))
                    if (account != null && historyOpen && historyLoaded && !busy) {
                        Spacer(Modifier.height(12.dp))
                        OutlinedButton(onClick = { reconciliationChecked = false; confirmReconciliation = true },
                            modifier = Modifier.fillMaxWidth().testTag("live-history-reconcile")) {
                            LocalizedText(message(R.string.msg_i_have_already_reviewed_the_status_of_my_operation))
                        }
                    }
                }
                if (account == null) {
                    if (accountsLoaded && accounts.isEmpty()) item { LocalizedText(message(R.string.msg_the_bank_did_not_return_available_accounts_for_this), color = Muted) }
                    itemsIndexed(accounts, key = { index, entry -> "${entry.id}:$index" }) { _, entry ->
                        Card(
                            onClick = {
                                if (!busy) {
                                    selectAccount(entry)
                                    historyOpen = false
                                }
                            },
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                            shape = MaterialTheme.shapes.medium,
                        ) {
                            Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Box(Modifier.size(32.dp).background(Lime, MaterialTheme.shapes.small), contentAlignment = Alignment.Center) {
                                        LocalizedIcon(Icons.Default.AccountBalance, null, tint = Forest, modifier = Modifier.size(22.dp))
                                    }
                                    Spacer(Modifier.width(10.dp))
                                    Column(Modifier.weight(1f)) {
                                        LocalizedText(bankAccountTitle(entry, products), style = MaterialTheme.typography.titleMedium)
                                        LocalizedText(maskAccount(entry.number), color = Muted, style = MaterialTheme.typography.bodySmall)
                                    }
                                    LocalizedIcon(Icons.Default.ChevronRight, message(R.string.msg_view_account), tint = Muted)
                                }
                                LocalizedText(if (balancesHidden) "••••••" else liveMoney(entry.balanceMinor, entry.currency),
                                    style = MaterialTheme.typography.headlineLarge, color = Forest)
                                LocalizedText(message(R.string.msg_text_fed2d9b8a028, if (products.firstOrNull { it.account == entry }?.type == LiveProductType.CREDIT_CARD) message(R.string.msg_credit_available) else message(R.string.msg_available), entry.currency.name), color = Muted, style = MaterialTheme.typography.labelSmall)
                                TextButton(onClick = {
                                    selectAccount(entry)
                                    historyOpen = true
                                    if (!historyLoaded) loadHistory(entry)
                                }, enabled = !busy, modifier = Modifier.fillMaxWidth().testTag("live-account-history-${entry.id}")) {
                                    LocalizedIcon(Icons.Default.History, null, Modifier.size(20.dp))
                                    Spacer(Modifier.width(10.dp))
                                    LocalizedText(message(R.string.msg_see_movements))
                                }
                                LiveCompactCards(cards.filter { card -> card.linkedProducts(products).any { it.account == entry } }, ::openCard,
                                    onMore = { selectAccount(entry); historyOpen = false; focusCardPanel = true })
                            }
                        }
                    }
                    item { DestinationRow(message(R.string.msg_transfer), Icons.AutoMirrored.Filled.Send,
                        "live-general-transfer", !busy) {
                        homeState.homeTransferSource = null; transferBeneficiary = null; paymentMode = false
                        transferKind = LiveTransferKind.OWN; transferOpen = true
                    } }
                    val otherCards = cards.filter { it.linkedProducts(products).isEmpty() }
                    if (otherCards.isNotEmpty()) item { LiveOtherCards(otherCards, ::openCard) }
                } else if (!historyOpen) {
                    val product = products.firstOrNull { it.account == account }
                    if (product?.type != LiveProductType.CREDIT_CARD) item { LiveAccountDetails(account) }
                    item {
                        LocalizedText(message(R.string.msg_actions), style = MaterialTheme.typography.titleLarge, modifier = Modifier.testTag("live-account-actions"))
                        Spacer(Modifier.height(14.dp))
                        if (product?.type != LiveProductType.CREDIT_CARD) TransferActionButton(
                            onTransfer = { paymentMode = false; transferKind = LiveTransferKind.OWN; transferOpen = true },
                            onScan = { scanningRecipient = true }, enabled = !busy,
                            transferModifier = Modifier.testTag("live-account-transfer"),
                            scanModifier = Modifier.testTag("live-account-scan-transfer"))
                        Spacer(Modifier.height(12.dp))
                        if (product?.type != LiveProductType.CREDIT_CARD) OutlinedButton(onClick = { paymentMode = true; transferOpen = true }, enabled = !busy,
                            modifier = Modifier.fillMaxWidth().testTag("live-account-payment"), contentPadding = PaddingValues(18.dp)) {
                            LocalizedIcon(Icons.Default.Payments, null, Modifier.size(20.dp)); Spacer(Modifier.width(10.dp)); LocalizedText(message(R.string.msg_pay))
                        }
                        Spacer(Modifier.height(12.dp))
                        OutlinedButton(onClick = { historyOpen = true; if (!historyLoaded) loadHistory(account) }, enabled = !busy,
                            modifier = Modifier.fillMaxWidth().testTag("live-history-entry"), contentPadding = PaddingValues(18.dp)) {
                            LocalizedIcon(Icons.Default.History, null, Modifier.size(20.dp)); Spacer(Modifier.width(10.dp)); LocalizedText(message(R.string.msg_see_movements))
                        }
                        Spacer(Modifier.height(12.dp))
                        if (product?.supportsStatements == true) {
                            OutlinedButton(onClick = { statementsAccount = account }, enabled = !busy,
                                modifier = Modifier.fillMaxWidth().testTag("live-statements-entry"), contentPadding = PaddingValues(18.dp)) {
                                LocalizedText(message(R.string.st_title))
                            }
                            Spacer(Modifier.height(12.dp))
                        }
                        if (product?.type != LiveProductType.CREDIT_CARD) OutlinedButton(onClick = { sharingQr = true }, enabled = !busy,
                            modifier = Modifier.fillMaxWidth().testTag("live-account-share-qr"), contentPadding = PaddingValues(18.dp)) {
                            LocalizedText(message(R.string.msg_share_my_qr))
                        }
                    }
                } else {
                    item {
                        LiveHistoryTools(account, transactions, maxResults, historyLoaded, historyQuery, { historyQuery = it }, historyDirection, { historyDirection = it })
                    }
                    if (historyLoaded && transactions.isEmpty()) item { LocalizedText(message(R.string.msg_there_are_no_movements_in_this_period), color = Muted) }
                    val visibleTransactions = filterLiveHistory(transactions, historyQuery, historyDirection)
                    if (historyLoaded && transactions.isNotEmpty() && visibleTransactions.isEmpty()) item { LocalizedText(message(R.string.msg_there_are_no_movements_that_match_these_filters), color = Muted) }
                    itemsIndexed(visibleTransactions, key = { _, entry -> entry.id }) { _, entry ->
                        LiveTransactionRow(entry, account.currency, balancesHidden) { openHistoryReceipt(entry, account) }
                    }
                    if (historyLoaded && transactions.size < maxResults) item {
                        OutlinedButton(onClick = { loadHistory(account, more = true) }, enabled = !busy,
                            modifier = Modifier.fillMaxWidth()) { LocalizedText(message(R.string.msg_see_more_movements)) }
                    }
                }
            } else if (loginSetup != null) {
                item {
                    LoginSetupFields(loginSetup!!.password, setupQuestions, busy,
                        onLoad = { perform(message(R.string.co_loading)) { bank -> setupQuestions = bank.loginSecurityQuestions() } },
                        onPassword = { old, new -> perform(message(R.string.co_loading)) { bank ->
                            // A forced password change invalidates the remembered old password.
                            savedLogin.forget(); savedAccess = false
                            handleLogin(bank, bank.changeRequiredPassword(old, new))
                        } },
                        onQuestions = { answers -> perform(message(R.string.co_loading)) { bank -> handleLogin(bank, bank.saveRequiredQuestions(answers)) } })
                    TextButton(onClick = { closeSession(exit = false) }, enabled = !busy) { LocalizedText(message(R.string.msg_return_to_access)) }
                }
            } else if (devicePending != null) {
                item {
                    LiveIntro(message(R.string.msg_validate_this_device), message(R.string.msg_the_bank_needs_to_confirm_that_it_is_you))
                    Spacer(Modifier.height(24.dp))
                    LiveMessageCard(plainText(devicePending!!.description))
                    Spacer(Modifier.height(20.dp))
                    LocalizedText(message(R.string.msg_approval_and_waiting_time_are_determined_by_the_bank),
                        style = MaterialTheme.typography.bodyMedium, color = Muted)
                    Spacer(Modifier.height(22.dp))
                    if (devicePending!!.enrollmentAvailable) {
                        Button(onClick = { confirmEnrollment = true }, enabled = !busy,
                            modifier = Modifier.fillMaxWidth().testTag("live-enroll"), contentPadding = PaddingValues(18.dp)) {
                            LocalizedText(message(R.string.msg_register_this_device))
                        }
                    } else {
                        Button(onClick = { perform(message(R.string.msg_checking_device_approval)) { bank -> handleLogin(bank, bank.checkDeviceApproval()) } },
                            enabled = !busy, modifier = Modifier.fillMaxWidth(), contentPadding = PaddingValues(18.dp)) {
                            LocalizedText(message(R.string.msg_check_approval))
                        }
                    }
                    Spacer(Modifier.height(12.dp))
                    PortalButton(context)
                    TextButton(onClick = { closeSession(exit = false) }, enabled = !busy) {
                        LocalizedText(message(R.string.msg_return_to_access))
                    }
                }
            } else if (challenge != null) {
                val required = challenge!!
                val securityQuestion = required.type?.contains("QUESTIONS", ignoreCase = true) == true
                val combinedChallenge = required.type == "CHALLENGE-QUESTIONS-PLUS-TOKEN"
                val prompt = required.prompt?.let(::plainText)?.takeIf(CharSequence::isNotBlank)
                item {
                    LiveIntro(if (required.contract) message(R.string.msg_review_the_bank_contract) else if (!smsVerification.manualEntry && !securityQuestion) message(R.string.signing_in) else message(R.string.msg_confirm_your_access),
                        message(R.string.msg_validation_requested_by_banco_santa_cruz))
                    Spacer(Modifier.height(24.dp))
                    if (securityQuestion && prompt != null) {
                        val description = descriptionWithoutPrompt(plainText(required.description), prompt)
                        if (description.isNotBlank()) {
                            LocalizedText(description, style = MaterialTheme.typography.bodyMedium, color = Muted)
                            Spacer(Modifier.height(10.dp))
                        }
                        LiveMessageCard(prompt)
                    } else if (smsVerification.manualEntry) {
                        LiveMessageCard(plainText(required.description))
                    }
                    Spacer(Modifier.height(22.dp))
                    if (required.contract) {
                        var terms by remember(required) { mutableStateOf<String?>(null) }
                        NativeBankContract(terms, busy,
                            onLoad = { perform(message(R.string.msg_loading_bank_terms)) { bank -> terms = bank.loginContractTerms() } },
                            onAccept = { perform(message(R.string.msg_confirming_acceptance_with_the_bank)) { bank ->
                                try { smsConsent?.prepare(newRequest = true); handleLogin(bank, bank.acceptLoginContract()) }
                                catch (failure: Exception) { clearPrivateState(); restoreSavedLoginForm(); throw failure }
                            } })
                    } else if (required.metadata?.supported != true || (securityQuestion && prompt == null)) {
                        LocalizedText(if (required.contract) message(R.string.msg_complete_the_reading_and_acceptance_in_bsc_online_here)
                            else if (securityQuestion && prompt == null) message(R.string.msg_the_bank_security_question_was_not_received_complete_this)
                            else message(R.string.msg_this_bank_validation_is_not_available_on_this_client),
                            color = Muted, style = MaterialTheme.typography.bodyMedium)
                        Spacer(Modifier.height(20.dp))
                        PortalButton(context)
                    } else {
                        if (!securityQuestion || combinedChallenge) BankCodeVerificationStatus(smsVerification, tokenMedia, !busy, "live", autoSubmit = !securityQuestion && smsVerification.allowsAutomatic)
                        if (securityQuestion || smsVerification.manualEntry) {
                        OutlinedTextField(
                            value = answer, onValueChange = { smsConsent?.invalidatePendingConsent(); answer = it; error = null; questionReady = false; if (!securityQuestion) smsVerification.useManualCode() },
                            label = { LocalizedText(if (securityQuestion) message(R.string.msg_answer_to_the_question) else message(R.string.msg_verification_code)) },
                            modifier = Modifier.fillMaxWidth().testTag("live-challenge-answer").bankSmsAutofill(smsVerification.attempt, verificationVisible && !settingsOpen && !faqOpen && !busy && !smsVerification.sending && smsVerification.scope == required.verificationKey && !securityQuestion && smsVerification.selected?.shortName == "SMS", answer, onConsentFill = { code ->
                                answer = code
                                if (smsVerification.allowsAutomatic && challenge?.verificationKey == required.verificationKey && !busy) perform(message(R.string.msg_verifying_your_code_or_response)) { bank ->
                                    handleLogin(bank, answerLogin(bank, code))
                                }
                            }) { smsConsent?.invalidatePendingConsent(); answer = it }, enabled = !busy, singleLine = true,
                            shape = RoundedCornerShape(16.dp), visualTransformation = PasswordVisualTransformation(),
                            keyboardOptions = KeyboardOptions(autoCorrectEnabled = false, imeAction = if (combinedChallenge) ImeAction.Next else ImeAction.Done),
                            keyboardActions = KeyboardActions(onDone = {
                                if (!combinedChallenge && answer.isNotBlank() && !busy) {
                                    val enteredAnswer = answer.trim()
                                    perform(message(R.string.msg_verifying_your_code_or_response)) { bank -> handleLogin(bank, answerLogin(bank, enteredAnswer)) }
                                }
                            }),
                        )
                        }
                        if (combinedChallenge && smsVerification.manualEntry) {
                            Spacer(Modifier.height(14.dp))
                            required.tokenPrompt?.let(::plainText)?.takeIf(CharSequence::isNotBlank)?.let { tokenPrompt ->
                                LiveMessageCard(tokenPrompt)
                                Spacer(Modifier.height(12.dp))
                            }
                            OutlinedTextField(value = tokenAnswer, onValueChange = { tokenAnswer = it; error = null; smsVerification.useManualCode() },
                                label = { LocalizedText(message(R.string.msg_bank_token_code)) }, modifier = Modifier.fillMaxWidth().testTag("live-challenge-token").bankSmsAutofill(smsChallenge?.verificationKey, !busy && smsVerification.selected?.shortName == "SMS", tokenAnswer) { tokenAnswer = it },
                                enabled = !busy, singleLine = true, shape = RoundedCornerShape(16.dp), visualTransformation = PasswordVisualTransformation(),
                                keyboardOptions = KeyboardOptions(autoCorrectEnabled = false, keyboardType = KeyboardType.NumberPassword, imeAction = ImeAction.Done),
                                supportingText = { LocalizedText(message(R.string.msg_numeric_code_of_up_to_digits_sent_or_generated)) },
                                keyboardActions = KeyboardActions(onDone = {
                                    if (!busy && answer.isNotBlank() && answer.length <= 100 && tokenAnswer.matches(Regex("^[0-9]{1,6}$"))) {
                                        val enteredAnswer = answer.trim()
                                        val enteredToken = tokenAnswer
                                        perform(message(R.string.msg_verifying_your_code_or_response)) { bank -> handleLogin(bank, answerLogin(bank, enteredAnswer, enteredToken)) }
                                    }
                                }))
                        }
                        if (combinedChallenge && !smsVerification.manualEntry && !questionReady) {
                            LargeButton(message(R.string.msg_continue), { questionReady = true; focus.clearFocus() }, Modifier.testTag("live-question-continue"), enabled = !busy && answer.isNotBlank() && answer.length <= 100)
                        }
                        if (smsVerification.manualEntry) {
                        Spacer(Modifier.height(18.dp))
                        Button(onClick = {
                            val enteredAnswer = answer.trim()
                            val enteredToken = tokenAnswer
                            perform(message(R.string.msg_verifying_your_code_or_response)) { bank -> handleLogin(bank, if (combinedChallenge) answerLogin(bank, enteredAnswer, enteredToken) else answerLogin(bank, enteredAnswer)) }
                        }, enabled = !busy && answer.isNotBlank() && (!combinedChallenge || (answer.length <= 100 && tokenAnswer.matches(Regex("^[0-9]{1,6}$")))), modifier = Modifier.fillMaxWidth().testTag("live-challenge-submit"),
                            contentPadding = PaddingValues(18.dp)) { LocalizedText(message(R.string.msg_verify_with_the_bank)) }
                        }
                    }
                    TextButton(onClick = { closeSession(exit = false) }, enabled = !busy) {
                        LocalizedText(message(R.string.msg_return_to_access))
                    }
                }
                if (info != null) item { LiveMessageCard(info!!) }
            } else {
                item {
                    SignedOutHomeRegions(Modifier.heightIn(min = homeMinHeight), actions = {
                        val savedUsername = savedLogin.savedUsername()?.takeIf { it.isNotBlank() }
                        Button(onClick = {
                            error = null
                            if (savedAccess) unlockSavedLogin() else loginOpen = true
                        }, enabled = !busy && !biometricBusy,
                            colors = androidx.compose.material3.ButtonDefaults.buttonColors(containerColor = BrandAccent, contentColor = BrandSurface),
                            shape = MaterialTheme.shapes.small, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("live-login-entry"), contentPadding = PaddingValues(20.dp)) {
                            LocalizedText(if (savedAccess && savedUsername != null) message(R.string.ux_login_as, savedUsername)
                                else message(R.string.msg_log_in), style = MaterialTheme.typography.titleMedium,
                                modifier = if (savedAccess) Modifier.testTag("live-login-preview") else Modifier)
                        }
                        if (savedAccess) TextButton(onClick = {
                            error = null; username = ""; password = ""; passwordVisible = false
                            rememberAccess = false; loginOpen = true
                        }, colors = androidx.compose.material3.ButtonDefaults.textButtonColors(contentColor = BrandOnSurface), enabled = !busy && !biometricBusy, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("live-use-another-account")) {
                            LocalizedText(message(R.string.ux_use_another_account))
                        }
                    }, supporting = {
                        if (info != null) LiveMessageCard(info!!)
                        SignedOutSupportingText()
                    })
                }
            }
        }
        }
    }
    }
    if (loginOpen && !authenticated && challenge == null && devicePending == null && loginSetup == null && !terminating && !faqOpen && client != null) {
        fun dismissLogin() {
            if (!busy && !biometricBusy) {
                focus.clearFocus()
                restoreSavedLoginForm()
                loginOpen = false
                onTokenLoginFinished(false)
            }
        }
        val loginDensity = LocalDensity.current
        Dialog(onDismissRequest = ::dismissLogin, properties = DialogProperties(
            usePlatformDefaultWidth = false, dismissOnBackPress = !busy && !biometricBusy,
            dismissOnClickOutside = !busy && !biometricBusy, securePolicy = SecureFlagPolicy.SecureOn)) {
            androidx.compose.runtime.CompositionLocalProvider(LocalDensity provides loginDensity) {
                val loginView = LocalView.current
                DisposableEffect(loginView) {
                    val formerAutofill = loginView.importantForAutofill
                    loginView.importantForAutofill = View.IMPORTANT_FOR_AUTOFILL_NO_EXCLUDE_DESCENDANTS
                    onDispose { loginView.importantForAutofill = formerAutofill }
                }
                ForestStatusBar()
                BoxWithConstraints(Modifier.fillMaxSize().background(BrandSurface).testTag("live-login-viewport"),
                    contentAlignment = Alignment.TopCenter) {
                    val gutter = with(loginDensity) { ((maxWidth - 560.dp).coerceAtLeast(0.dp) / 2).toPx() }
                    Box(Modifier.fillMaxSize().pointerInput(gutter, busy, biometricBusy) {
                        awaitEachGesture {
                            val down = awaitFirstDown(requireUnconsumed = false)
                            if (!busy && !biometricBusy && (down.position.x < gutter || down.position.x > size.width - gutter)) {
                                down.consume()
                                dismissLogin()
                            }
                        }
                    })
                Surface(Modifier.widthIn(max = 560.dp).fillMaxWidth().fillMaxHeight().imePadding().testTag("live-login-dialog"),
                    shape = androidx.compose.ui.graphics.RectangleShape, color = Ivory, contentColor = Forest) {
                    Column(Modifier.verticalScroll(rememberScrollState())) {
                        Column(Modifier.fillMaxWidth().background(BrandSurface).padding(start = 24.dp, end = 24.dp, top = 8.dp, bottom = 28.dp)) {
                        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                            Spacer(Modifier.weight(1f))
                            TextButton(onClick = ::dismissLogin, enabled = !busy && !biometricBusy,
                                colors = androidx.compose.material3.ButtonDefaults.textButtonColors(contentColor = BrandOnSurface),
                                modifier = Modifier.testTag("live-login-close")) {
                                LocalizedText(message(R.string.msg_cancel))
                            }
                        }
                            BrandMark(Modifier.padding(top = 12.dp), dark = true,
                                textStyle = MaterialTheme.typography.headlineMedium.copy(lineHeight = 26.sp))
                        }
                        Box(Modifier.fillMaxWidth().background(BrandSurface)) {
                            Surface(Modifier.fillMaxWidth(), color = Ivory, contentColor = Forest,
                                shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)) {
                                Column(Modifier.padding(start = 24.dp, end = 24.dp, top = 28.dp, bottom = 24.dp)) {
                        LocalizedText(message(R.string.msg_log_in), style = MaterialTheme.typography.headlineLarge.copy(fontSize = 28.sp, lineHeight = 35.sp), color = Forest)
                        Spacer(Modifier.height(28.dp))
                        val credentialColors = androidx.compose.material3.TextFieldDefaults.colors(
                            focusedContainerColor = MaterialTheme.colorScheme.surfaceContainer,
                            unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainer,
                            disabledContainerColor = MaterialTheme.colorScheme.surfaceContainer,
                            focusedTextColor = Forest, unfocusedTextColor = Forest,
                            focusedLabelColor = Muted, unfocusedLabelColor = Muted,
                            focusedIndicatorColor = Color.Transparent, unfocusedIndicatorColor = Color.Transparent, disabledIndicatorColor = Color.Transparent,
                            cursorColor = Teal)
                        TextField(
                            value = username, onValueChange = {
                                if (it != username) { password = ""; passwordVisible = false }
                                username = it; error = null
                            },
                            label = { LocalizedText(message(R.string.msg_user), style = MaterialTheme.typography.bodySmall) }, modifier = Modifier.fillMaxWidth().heightIn(min = 64.dp).testTag("live-username"),
                            enabled = !busy && !biometricBusy, singleLine = true, shape = RoundedCornerShape(12.dp), colors = credentialColors,
                            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.None,
                                autoCorrectEnabled = false, imeAction = ImeAction.Next),
                        )
                        Spacer(Modifier.height(14.dp))
                        TextField(
                            value = password,
                            onValueChange = { password = it; error = null },
                            label = { LocalizedText(message(R.string.msg_password), style = MaterialTheme.typography.bodySmall) }, modifier = Modifier.fillMaxWidth().heightIn(min = 64.dp).testTag("live-password"),
                            enabled = !busy && !biometricBusy, singleLine = true, shape = RoundedCornerShape(12.dp), colors = credentialColors,
                            visualTransformation = if (passwordVisible) VisualTransformation.None else PasswordVisualTransformation(),
                            trailingIcon = {
                                IconButton(onClick = { passwordVisible = !passwordVisible }, enabled = !busy && !biometricBusy) {
                                    LocalizedIcon(if (passwordVisible) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                                        if (passwordVisible) message(R.string.msg_hide_password) else message(R.string.msg_show_password))
                                }
                            },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password, autoCorrectEnabled = false, imeAction = ImeAction.Done),
                            keyboardActions = KeyboardActions(onDone = { if (!busy) logIn() }),
                        )
                        Row(Modifier.padding(top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                            Checkbox(colors = androidx.compose.material3.CheckboxDefaults.colors(checkedColor = Teal, checkmarkColor = MaterialTheme.colorScheme.onPrimary, uncheckedColor = Muted, disabledUncheckedColor = Muted.copy(alpha = .5f)), checked = rememberAccess, onCheckedChange = {
                                rememberAccess = it
                            },
                                enabled = !busy && !biometricBusy && savedLogin.available(), modifier = Modifier.testTag("live-remember-access"))
                            LocalizedText(message(R.string.msg_remember_user), style = MaterialTheme.typography.bodyMedium)
                        }
                        Spacer(Modifier.height(20.dp))
                        Button(onClick = { logIn() }, enabled = !busy && !biometricBusy &&
                            username.isNotBlank() && password.isNotEmpty(),
                            shape = RoundedCornerShape(50),
                            colors = androidx.compose.material3.ButtonDefaults.buttonColors(containerColor = BrandAccent, contentColor = BrandSurface, disabledContainerColor = BrandAccent.copy(alpha = .45f), disabledContentColor = BrandSurface),
                            modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp).testTag("live-login"), contentPadding = PaddingValues(12.dp)) {
                            LocalizedText(message(R.string.login_submit), style = MaterialTheme.typography.headlineSmall.copy(fontSize = 18.sp))
                        }
                        if (savedAccess) {
                            TextButton(onClick = {
                                try {
                                    savedLogin.forget()
                                    savedAccess = false
                                    rememberAccess = false
                                    username = ""
                                    password = ""
                                    passwordVisible = false
                                    biometricBusy = false
                                    info = message(R.string.msg_saved_access_removed_from_this_device)
                                } catch (_: Exception) {
                                    savedAccess = savedLogin.hasSavedCredentials()
                                    error = message(R.string.msg_failed_to_delete_saved_access_try_again)
                                }
                            }, colors = androidx.compose.material3.ButtonDefaults.textButtonColors(contentColor = Teal), enabled = !busy && !biometricBusy, modifier = Modifier.fillMaxWidth().testTag("live-forget-access")) {
                                LocalizedText(message(R.string.msg_delete_saved_access))
                            }
                        }
                        Spacer(Modifier.height(12.dp))
                        TextButton(onClick = { openOfficial(context, BANK_RECOVERY) }, colors = androidx.compose.material3.ButtonDefaults.textButtonColors(contentColor = Teal), modifier = Modifier.fillMaxWidth()) {
                            LocalizedText(message(R.string.msg_recover_access_to_bsc_online))
                        }
                        Spacer(Modifier.height(24.dp))
                        HorizontalDivider(color = MaterialTheme.colorScheme.outline)
                        Spacer(Modifier.height(8.dp))
                        var securityDetails by remember { mutableStateOf(false) }
                        val securityExpansion = localized(message(if (securityDetails) R.string.ux_expanded else R.string.ux_collapsed))
                        TextButton(onClick = { securityDetails = !securityDetails },
                            colors = androidx.compose.material3.ButtonDefaults.textButtonColors(contentColor = Teal),
                            modifier = Modifier.fillMaxWidth().testTag("login-security-details").semantics { stateDescription = securityExpansion }) {
                            LocalizedText(message(R.string.login_security_details), Modifier.weight(1f), color = Muted)
                            LocalizedIcon(if (securityDetails) Icons.Default.ExpandLess else Icons.Default.ExpandMore, null, tint = Muted)
                        }
                        if (securityDetails) {
                        LocalizedText(message(R.string.msg_encrypted_access_on_this_device_every_startup_requires_biometrics),
                            style = MaterialTheme.typography.bodyMedium, color = Muted)
                        if (!savedLogin.available()) {
                            LocalizedText(message(R.string.msg_set_up_a_secure_fingerprint_or_biometric_in_settings_95d41),
                                style = MaterialTheme.typography.bodyMedium, color = Muted)
                        }
                        }

                                }
                            }
                        }
                    }
                }
                }
            }
        }
    }

    }
}

internal fun isSessionFailure(failure: Exception): Boolean = failure is BankApiException &&
    failure.code in setOf("SESSION_EXPIRED", "SESSION_CLOSED", "LOGIN_REQUIRED", "NO_CHALLENGE", "NO_LOGIN", "SETUP_UNKNOWN", "SETUP_REJECTED")

private data class LiveHistorySnapshot(
    val transactions: List<Transaction>, val page: Int, val maxResults: Int,
    val query: String, val direction: String,
)

private class LiveScreenLifetime(var active: Boolean = true)

internal class MissingBankIntegrationException : IllegalStateException("Bank connection configuration is missing")

private fun createLiveClient(context: Context): MobileBankClient {
    val integration = try { context.assets.open("bank-integration.json") }
        catch (_: java.io.FileNotFoundException) { throw MissingBankIntegrationException() }
    val configuration = integration.bufferedReader().use { reader ->
        val json = BankProtocol.json.parseToJsonElement(reader.readText()).jsonObject
        ClientSigningConfiguration(json.getValue("appId").jsonPrimitive.content,
            json.getValue("signingSecret").jsonPrimitive.content)
    }
    val identity = Settings.Secure.getString(context.contentResolver, Settings.Secure.ANDROID_ID)
        ?.takeIf(String::isNotBlank) ?: error("Device identifier unavailable")
    return MobileBankClient(configuration, DeviceIdentity(identity, Build.MODEL, Build.MANUFACTURER,
        osVersion = "Android", applicationVersion = Build.VERSION.RELEASE),
        tokenCode = { username, customer, deviceId ->
            com.santacruz.modern.security.EncryptedTokenStore(context).codeFor(username, customer, deviceId)
        }, tokenRecoveryMarker = {
            com.santacruz.modern.security.EncryptedTokenStore(context).read()?.let { it.localId to it.phase }
        }, onTokenRequestDiagnostic = { diagnostic -> android.util.Log.i("BscTokenRequest", diagnostic); Unit })
}

internal fun plainText(html: CharSequence): CharSequence = plainBankText(html)

private fun descriptionWithoutPrompt(description: CharSequence, prompt: CharSequence): CharSequence = when (description) {
    is ResourceText -> description
    is JoinedText -> {
        val parts = description.parts.toMutableList()
        if (parts.lastOrNull() == prompt) parts.removeAt(parts.lastIndex)
        while (parts.lastOrNull()?.isBlank() == true) parts.removeAt(parts.lastIndex)
        JoinedText(parts)
    }
    else -> description.removeSuffix(prompt).trim()
}

private fun liveError(failure: Exception): CharSequence = when (failure) {
    is BankApiException -> joinedText(plainText(failure.displayMessage).let { if (it.isBlank()) message(R.string.msg_the_bank_was_unable_to_complete_the_request) else it }, " (${failure.code})")
    else -> bankConnectionError(failure)
}

private fun bankAccountTitle(account: Account, products: List<LiveAccountProduct>): CharSequence {
    val raw = products.firstOrNull { it.account == account }?.raw ?: return accountDisplayName(account)
    val alias = (raw["alias"] as? kotlinx.serialization.json.JsonPrimitive)?.contentOrNull?.takeIf { it.isNotBlank() }
    val productName = (raw["productName"] as? kotlinx.serialization.json.JsonPrimitive)?.contentOrNull
    return if (alias == null && productName == null) message(R.string.msg_account) else accountDisplayName(account)
}

private fun maskAccount(number: String): String = "•••• ${number.takeLast(4)}"

internal fun liveMoney(minor: Long, currency: Currency): String {
    val formatter = NumberFormat.getNumberInstance(DisplayLocale.current).apply {
        minimumFractionDigits = 2
        maximumFractionDigits = 2
    }
    val amount = BigDecimal.valueOf(minor, 2)
    return (if (minor < 0) "−" else "") + (if (currency == Currency.DOP) "RD$ " else "US$ ") + formatter.format(amount.abs())
}

private fun openOfficialPortal(context: Context) {
    openOfficial(context, BANK_PORTAL)
}

@Composable
private fun PortalButton(context: Context) {
    OutlinedButton(onClick = { openOfficialPortal(context) }, modifier = Modifier.fillMaxWidth(), contentPadding = PaddingValues(16.dp)) {
        LocalizedText(message(R.string.msg_open_bsc_online))
        Spacer(Modifier.width(10.dp))
        LocalizedIcon(Icons.AutoMirrored.Filled.OpenInNew, null, Modifier.size(18.dp))
    }
}

@Composable
private fun LiveIntro(title: CharSequence, description: CharSequence, modifier: Modifier = Modifier) {
    Column(modifier, verticalArrangement = Arrangement.spacedBy(10.dp)) {
        LocalizedText(title, style = MaterialTheme.typography.headlineLarge, color = Forest)
        LocalizedText(description, style = MaterialTheme.typography.bodyMedium, color = Muted)
    }
}

@Composable
private fun LiveMessageCard(message: CharSequence) {
    Surface(color = MaterialTheme.colorScheme.surface, shape = RoundedCornerShape(20.dp), modifier = Modifier.fillMaxWidth()) {
        LocalizedText(message, Modifier.padding(22.dp), style = MaterialTheme.typography.bodyLarge)
    }
}

@Composable
private fun LiveBalanceCard(account: Account, hidden: Boolean = false, credit: Boolean = false) {
    Surface(color = BrandSurface, shape = RoundedCornerShape(24.dp), modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(24.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            if (credit) LocalizedText(message(R.string.msg_credit_available), color = BrandAccent, style = MaterialTheme.typography.labelLarge)
            LocalizedText(if (hidden) "••••••" else liveMoney(account.balanceMinor, account.currency), color = Color.White,
                style = MaterialTheme.typography.headlineLarge)
            LocalizedText(account.currency.name, color = BrandAccent, style = MaterialTheme.typography.labelMedium)
        }
    }
}

@Composable
internal fun LiveTransactionRow(transaction: Transaction, currency: Currency, hidden: Boolean = false, showReference: Boolean = true, onReceipt: () -> Unit) {
    Surface(onClick = onReceipt, color = MaterialTheme.colorScheme.surface,
        modifier = Modifier.fillMaxWidth().heightIn(min = 64.dp).testTag("history-receipt-${transaction.id}")) {
        Row(Modifier.padding(horizontal = 12.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            LocalizedIcon(if (transaction.amountMinor > 0) Icons.Default.SouthWest else Icons.Default.NorthEast,
                message(R.string.history_receipt_view), Modifier.size(22.dp), tint = Teal)
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                LocalizedText(transaction.title, style = MaterialTheme.typography.bodyLarge)
                LocalizedText(transaction.detail.takeUnless { it == transaction.timestamp.toString() || runCatching { java.time.Instant.parse(it) }.isSuccess } ?: dateText(transaction.timestamp), style = MaterialTheme.typography.bodySmall, color = Muted)
                if (showReference && transaction.reference.isNotBlank()) LocalizedText(message(R.string.msg_ref, transaction.reference),
                    style = MaterialTheme.typography.labelSmall, color = Muted)
            }
            LocalizedText(if (hidden) "••••••" else liveMoney(transaction.amountMinor, currency),
                Modifier.weight(.75f), style = MaterialTheme.typography.titleSmall,
                color = if (transaction.amountMinor > 0) Teal else Forest)
        }
    }
}
