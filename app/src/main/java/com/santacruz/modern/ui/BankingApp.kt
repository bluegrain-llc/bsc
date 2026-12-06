package com.santacruz.modern.ui

import com.santacruz.modern.R
import com.santacruz.modern.i18n.*
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.santacruz.modern.AppViewModel
import com.santacruz.modern.Destination
import com.santacruz.modern.data.*

@Composable
fun BankingApp(vm: AppViewModel, onLive: (() -> Unit)? = null) {
    val context = LocalContext.current
    var extra by rememberSaveable { mutableStateOf<String?>(null) }
    var transactionReturn by rememberSaveable { mutableStateOf<String?>(null) }
    var actionAccountId by rememberSaveable { mutableStateOf<String?>(null) }
    var scanReturn by rememberSaveable { mutableStateOf<String?>(null) }
    var scannedRecipient by remember { mutableStateOf<ScannedRecipient?>(null) }
    var actionBeneficiary by remember { mutableStateOf<Beneficiary?>(null) }
    var confirm by remember { mutableStateOf<String?>(null) }
    val screenStates = rememberSaveableStateHolder()
    val state = vm.state
    fun closeExtra() {
        extra = when {
            extra?.startsWith("account-history:") == true -> "account:${extra!!.removePrefix("account-history:")}"
            extra?.startsWith("transaction:") == true -> transactionReturn
            extra == "scan-recipient" -> scanReturn
            else -> null
        }
        transactionReturn = null
    }
    fun openTransaction(id: String) { transactionReturn = extra; extra = "transaction:$id" }
    fun accountAction(id: String, destination: Destination) {
        actionAccountId = id
        actionBeneficiary = null
        screenStates.removeState(if (destination == Destination.TRANSFER) "transfer" else "payments")
        vm.destination = destination
        extra = null
        vm.clearError()
    }
    fun scanRecipient() { scanReturn = extra; scannedRecipient = null; extra = "scan-recipient" }
    LaunchedEffect(vm.receipt?.id) {
        if (vm.receipt != null) {
            screenStates.removeState("transfer")
            screenStates.removeState("payments")
        }
    }
    BackHandler(enabled = extra != null || vm.pending != null || vm.receipt != null) {
        when {
            vm.busy -> Unit
            vm.receipt != null -> { vm.receipt = null; vm.destination = Destination.HOME }
            vm.pending != null -> vm.cancelPending()
            else -> closeExtra()
        }
    }
    if (!vm.entered) {
        WelcomeScreen(vm::enterDemo, { openOfficial(context, BANK_PORTAL) }, onLive)
        return
    }
    Scaffold(
        containerColor = Ivory,
        topBar = {
            Column(Modifier.background(Ivory).statusBarsPadding()) {
                Row(Modifier.fillMaxWidth().padding(horizontal = 22.dp, vertical = 13.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                    BrandMark()
                    DemoLabel()
                }
                if (vm.busy) LinearProgressIndicator(Modifier.fillMaxWidth(), color = Teal, trackColor = Border)
            }
        },
        bottomBar = {
            if (state != null && extra == null && vm.pending == null && vm.receipt == null &&
                LocalConfiguration.current.screenWidthDp < 600) DemoNavigation(vm, rail = false)
        },
    ) { padding ->
        Row(Modifier.fillMaxSize().padding(padding)) {
        if (state != null && extra == null && vm.pending == null && vm.receipt == null &&
            LocalConfiguration.current.screenWidthDp >= 600) DemoNavigation(vm, rail = true)
        Box(Modifier.weight(1f).fillMaxHeight()) {
            when {
                state == null -> Page(message(R.string.msg_retrieve_demo)) {
                    ErrorBanner(vm.startupError ?: message(R.string.msg_test_data_could_not_be_loaded))
                    InfoBanner(message(R.string.msg_you_can_reset_only_the_dummy_data_of_this))
                    LargeButton(message(R.string.msg_reset_test_data), { confirm = "reset" })
                    TextButton(onClick = vm::logout) { LocalizedText(message(R.string.msg_back_to_top)) }
                }
                vm.receipt != null -> ReceiptScreen(vm.receipt!!, state, { vm.receipt = null; extra = null; vm.destination = Destination.HOME })
                vm.pending != null -> ReviewScreen(vm, state)
                extra != null -> when {
                    extra!!.startsWith("account:") -> {
                        val id = extra!!.removePrefix("account:")
                        AccountDetailScreen(state, id, vm.balanceHidden, ::closeExtra,
                            onHistory = { extra = "account-history:$id" },
                            onTransfer = { accountAction(id, Destination.TRANSFER) },
                            onPayment = { accountAction(id, Destination.PAYMENTS) },
                            onShare = { extra = "share-qr:$id" },
                            onScan = { actionAccountId = id; scanRecipient() })
                    }
                    extra!!.startsWith("share-qr:") -> {
                        val account = state.accounts.first { it.id == extra!!.removePrefix("share-qr:") }
                        RecipientShareScreen(account, true, { extra = "account:${account.id}" }, state.profile.name)
                    }
                    extra == "scan-recipient" -> RecipientScanScreen(true, ::closeExtra, {
                        scannedRecipient = it; extra = "beneficiaries"
                    })
                    extra!!.startsWith("account-history:") -> AccountHistoryScreen(state, extra!!.removePrefix("account-history:"), vm.balanceHidden,
                        ::closeExtra, ::openTransaction)
                    extra!!.startsWith("transaction:") -> TransactionScreen(state, extra!!.removePrefix("transaction:"), ::closeExtra, { vm.receipt = it })
                    extra == "beneficiaries" -> BeneficiariesScreen(vm, state, {
                        scannedRecipient = null; extra = null
                    }, initialRecipient = scannedRecipient, onScan = ::scanRecipient, onTransfer = {
                        actionBeneficiary = it; screenStates.removeState("transfer")
                        scannedRecipient = null; extra = null; vm.destination = Destination.TRANSFER
                    })
                    extra == "profile" -> ProfileScreen(vm, state) { extra = null }
                    else -> InformationScreen(extra!!, { extra = null }, onLive)
                }
                else -> when (vm.destination) {
                    Destination.HOME -> screenStates.SaveableStateProvider("home") { HomeScreen(vm, state, { extra = "account:$it" }, ::openTransaction, { extra = "beneficiaries" }) }
                    Destination.HISTORY -> screenStates.SaveableStateProvider("history") { HistoryScreen(state, vm.balanceHidden, ::openTransaction) }
                    Destination.TRANSFER -> screenStates.SaveableStateProvider("transfer") { TransferScreen(vm, state, { extra = "beneficiaries" }, actionAccountId, actionBeneficiary) }
                    Destination.PAYMENTS -> screenStates.SaveableStateProvider("payments") { PaymentsScreen(vm, state, actionAccountId) }
                    Destination.MORE -> MoreScreen(state, { extra = it; vm.clearError() }, { confirm = "logout" }, { confirm = "reset" })
                }
            }
        }
        }
    }
    if (confirm != null) {
        val reset = confirm == "reset"
        AlertDialog(onDismissRequest = { if (!vm.busy) confirm = null },
            title = { LocalizedText(if (reset) message(R.string.msg_reset_demo) else message(R.string.msg_close_test_session)) },
            text = { LocalizedText(if (reset) message(R.string.msg_movements_beneficiaries_and_test_profile_changes_will_be_deleted) else message(R.string.msg_your_test_changes_will_be_saved_on_this_device)) },
            confirmButton = { TextButton(onClick = {
                if (reset) vm.resetDemo() else vm.logout()
                screenStates.removeState("transfer"); screenStates.removeState("payments"); screenStates.removeState("history")
                extra = null; confirm = null
            }, enabled = !vm.busy) { LocalizedText(if (reset) message(R.string.msg_reset) else message(R.string.msg_sign_out)) } },
            dismissButton = { TextButton(onClick = { confirm = null }) { LocalizedText(message(R.string.msg_cancel)) } })
    }
}

@Composable
private fun DemoNavigation(vm: AppViewModel, rail: Boolean) {
    val items = listOf(
        Triple(Destination.HOME, message(R.string.msg_home), Icons.Default.Home),
        Triple(Destination.HISTORY, message(R.string.msg_movements), Icons.Default.ReceiptLong),
        Triple(Destination.MORE, message(R.string.msg_more), Icons.Default.GridView),
    )
    val tags = listOf("nav-home", "nav-history", "nav-more")
    if (rail) NavigationRail(containerColor = MaterialTheme.colorScheme.surface,
        modifier = Modifier.fillMaxHeight()) {
        items.forEachIndexed { index, (destination, label, icon) ->
            NavigationRailItem(selected = vm.destination == destination,
                onClick = { vm.destination = destination; vm.clearError() },
                icon = { LocalizedIcon(icon, null, Modifier.size(24.dp)) },
                label = { LocalizedText(label, style = MaterialTheme.typography.labelSmall) },
                modifier = Modifier.testTag(tags[index]),
                colors = NavigationRailItemDefaults.colors(indicatorColor = Lime,
                    selectedIconColor = MaterialTheme.colorScheme.onPrimaryContainer,
                    selectedTextColor = Forest, unselectedIconColor = Muted, unselectedTextColor = Muted))
        }
    } else NavigationBar(containerColor = MaterialTheme.colorScheme.surface, tonalElevation = 0.dp) {
        items.forEachIndexed { index, (destination, label, icon) ->
            NavigationBarItem(selected = vm.destination == destination,
                onClick = { vm.destination = destination; vm.clearError() },
                icon = { LocalizedIcon(icon, null, Modifier.size(24.dp)) },
                label = { LocalizedText(label, style = MaterialTheme.typography.labelSmall) },
                modifier = Modifier.testTag(tags[index]),
                colors = NavigationBarItemDefaults.colors(indicatorColor = Lime,
                    selectedIconColor = MaterialTheme.colorScheme.onPrimaryContainer,
                    selectedTextColor = Forest, unselectedIconColor = Muted, unselectedTextColor = Muted))
        }
    }
}

@Composable
fun Page(title: CharSequence, subtitle: CharSequence? = null, onBack: (() -> Unit)? = null, modifier: Modifier = Modifier,
    sectionTitle: CharSequence? = null, footer: (@Composable () -> Unit)? = null,
    titleStyle: androidx.compose.ui.text.TextStyle = MaterialTheme.typography.titleLarge,
    roundedSheet: Boolean = false, content: @Composable ColumnScope.() -> Unit) {
    Surface(modifier = modifier.fillMaxSize(), color = if (roundedSheet) BrandSurface else Ivory, contentColor = MaterialTheme.colorScheme.onBackground) {
    Column(Modifier.fillMaxSize()) {
        TaskHeader(sectionTitle ?: title, onBack, showBrand = sectionTitle != null)
        Surface(Modifier.weight(1f).fillMaxWidth(), color = Ivory,
            shape = if (roundedSheet) RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp) else androidx.compose.ui.graphics.RectangleShape) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
            Column(Modifier.widthIn(max = 720.dp).fillMaxSize().verticalScroll(rememberScrollState()).imePadding()
                .padding(horizontal = 16.dp, vertical = 14.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                if (sectionTitle != null) LocalizedText(title, style = titleStyle)
                if (subtitle != null) LocalizedText(subtitle, style = MaterialTheme.typography.bodySmall, color = Muted)
                content()
                Spacer(Modifier.height(8.dp))
            }
        }
        }
        if (footer != null) Surface(Modifier.fillMaxWidth(), color = MaterialTheme.colorScheme.surface) {
            Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.TopCenter) {
            Box(Modifier.widthIn(max = 720.dp).fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 12.dp)) { footer() }
            }
        }
    }
}
}

@Composable
fun HomeScreen(vm: AppViewModel, state: BankState, onAccount: (String) -> Unit, onTransaction: (String) -> Unit, onBeneficiaries: () -> Unit) {
    var currency by rememberSaveable { mutableStateOf("DOP") }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 22.dp, vertical = 13.dp), verticalArrangement = Arrangement.spacedBy(20.dp)) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                LocalizedText(message(R.string.msg_hello, state.profile.name.substringBefore(' ')), color = Muted, style = MaterialTheme.typography.bodyLarge)
            }
            IconButton(onClick = vm::togglePrivacy, modifier = Modifier.clip(CircleShape).background(MaterialTheme.colorScheme.surface).testTag("balance-privacy")) {
                LocalizedIcon(if (vm.balanceHidden) Icons.Default.VisibilityOff else Icons.Default.Visibility, if (vm.balanceHidden) message(R.string.msg_show_balances) else message(R.string.msg_hide_balances), tint = Forest)
            }
        }
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Spacer(Modifier.weight(1f))
            FilterChip(selected = currency == "DOP", onClick = { currency = "DOP" }, label = { LocalizedText("DOP") })
            FilterChip(selected = currency == "USD", onClick = { currency = "USD" }, label = { LocalizedText("USD") })
        }
        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            state.accounts.filter { it.currency.name == currency }.forEach { account ->
                WalletCard(account, vm.balanceHidden, { onAccount(account.id) }, Modifier.width(302.dp))
            }
        }
        state.cards.firstOrNull { it.currency.name == currency }?.let { card ->
            Card(onClick = { vm.destination = Destination.PAYMENTS }, shape = RoundedCornerShape(22.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                Row(Modifier.fillMaxWidth().padding(18.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                    Box(Modifier.size(58.dp, 43.dp).clip(RoundedCornerShape(10.dp)).background(BrandSurface), contentAlignment = Alignment.Center) {
                        LocalizedIcon(Icons.Default.CreditCard, null, tint = BrandAccent, modifier = Modifier.size(28.dp))
                    }
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        LocalizedText(card.name, style = MaterialTheme.typography.titleMedium)
                        LocalizedText(message(R.string.msg_expires, card.number.takeLast(4), displayDate(card.dueDate)), style = MaterialTheme.typography.bodySmall, color = Muted)
                    }
                    LocalizedText(if (vm.balanceHidden) "••••" else Money.format(card.outstandingMinor, card.currency), style = MaterialTheme.typography.labelLarge)
                }
            }
        }
        SectionTitle(message(R.string.msg_last_moves), message(R.string.msg_see_all), { vm.destination = Destination.HISTORY })
        Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(22.dp)).background(MaterialTheme.colorScheme.surface).padding(horizontal = 16.dp)) {
            state.transactions.sortedByDescending { it.timestamp }.filter { tx -> state.accounts.find { it.id == tx.accountId }?.currency?.name == currency }.take(4).forEachIndexed { index, transaction ->
                if (index > 0) HorizontalDivider(color = Border)
                MovementRow(transaction, state.accounts.first { it.id == transaction.accountId }.currency, vm.balanceHidden) { onTransaction(transaction.id) }
            }
        }
        LocalizedText(message(R.string.home_services), style = MaterialTheme.typography.titleLarge)
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            QuickAction(message(R.string.msg_transfer), Icons.AutoMirrored.Filled.Send, { vm.destination = Destination.TRANSFER }, Modifier.weight(1f))
            QuickAction(message(R.string.msg_pay), Icons.Default.Payments, { vm.destination = Destination.PAYMENTS }, Modifier.weight(1f))
        }
        HorizontalDivider(color = Border)
        LocalizedText(message(R.string.home_recipients), style = MaterialTheme.typography.titleLarge)
        Row(Modifier.fillMaxWidth()) {
            QuickAction(message(R.string.msg_beneficiaries), Icons.Default.PeopleOutline, onBeneficiaries, Modifier.weight(1f))
        }
        ErrorBanner(vm.error, vm::clearError)
        LocalizedText(message(R.string.msg_dummy_data_saved_on_this_device), color = Muted, style = MaterialTheme.typography.bodySmall)
        Spacer(Modifier.height(10.dp))
    }
}

@Composable
fun HistoryScreen(state: BankState, hidden: Boolean, onTransaction: (String) -> Unit) {
    var search by rememberSaveable { mutableStateOf("") }
    var accountId by rememberSaveable { mutableStateOf("") }
    var kind by rememberSaveable { mutableStateOf("") }
    val filtered = state.transactions.sortedByDescending { it.timestamp }.filter {
        (accountId.isBlank() || accountId == it.accountId) && (kind.isBlank() || kind == it.kind.name) &&
            (search.isBlank() || "${it.title} ${it.detail} ${it.reference}".contains(search, ignoreCase = true))
    }
    Page(message(R.string.msg_movements)) {
        OutlinedTextField(search, { search = it }, Modifier.fillMaxWidth(), label = { LocalizedText(message(R.string.msg_search_movements)) },
            leadingIcon = { LocalizedIcon(Icons.Default.Search, null) }, singleLine = true, shape = RoundedCornerShape(16.dp))
        AccountPicker(message(R.string.msg_account), accountId, listOf(AccountPickerOption("", message(R.string.msg_all_accounts), "", "")) +
            state.accounts.map { ownAccountOption(it.id, it, hidden) }, { accountId = it })
        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf("" to message(R.string.msg_all), "CREDIT" to message(R.string.msg_income), "TRANSFER" to message(R.string.msg_transfers), "PAYMENT" to message(R.string.msg_payments)).forEach { (id, label) ->
                FilterChip(selected = kind == id, onClick = { kind = id }, label = { LocalizedText(label) })
            }
        }
        LocalizedText(pluralMessage(R.plurals.movement_count, filtered.size, filtered.size), color = Muted, style = MaterialTheme.typography.bodySmall)
        if (filtered.isEmpty()) EmptyState(message(R.string.msg_no_moves), message(R.string.msg_try_another_text_or_filter))
        else Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(22.dp)).background(MaterialTheme.colorScheme.surface).padding(horizontal = 16.dp)) {
            filtered.forEachIndexed { index, transaction ->
                if (index > 0) HorizontalDivider(color = Border)
                MovementRow(transaction, state.accounts.first { it.id == transaction.accountId }.currency, hidden) { onTransaction(transaction.id) }
            }
        }
    }
}

@Composable
fun AccountDetailScreen(state: BankState, accountId: String, hidden: Boolean, onBack: () -> Unit,
    onHistory: () -> Unit, onTransfer: () -> Unit, onPayment: () -> Unit, onShare: () -> Unit, onScan: () -> Unit) {
    val account = state.accounts.find { it.id == accountId }
    var fullNumber by rememberSaveable { mutableStateOf(false) }
    if (account == null) { Page(message(R.string.msg_account_not_available), onBack = onBack) { EmptyState(message(R.string.msg_account_not_available), message(R.string.msg_return_to_your_accounts)) }; return }
    Page(accountDisplayName(account, demo = true), message(R.string.msg_test_account_data), onBack) {
        WalletCard(account, hidden, {}, Modifier.fillMaxWidth())
        Card(shape = RoundedCornerShape(20.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
            Column(Modifier.padding(20.dp)) {
                DetailLine(message(R.string.msg_currency), account.currency.name)
                DetailLine(message(R.string.msg_fictitious_account_number), if (fullNumber) account.number else "•••• •••• ${account.number.takeLast(4)}")
                TextButton(onClick = { fullNumber = !fullNumber }) { LocalizedText(if (fullNumber) message(R.string.msg_hide_number) else message(R.string.msg_show_number)) }
                DetailLine(message(R.string.msg_test_holder), state.profile.name)
            }
        }
        SectionTitle(message(R.string.msg_actions))
        TransferActionButton(onTransfer, onScan,
            transferModifier = Modifier.testTag("account-transfer-entry"),
            scanModifier = Modifier.testTag("account-scan-transfer"))
        OutlinedButton(onClick = onPayment, modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp).testTag("account-payment-entry"),
            shape = RoundedCornerShape(17.dp)) { LocalizedIcon(Icons.Default.Payments, null); Spacer(Modifier.width(8.dp)); LocalizedText(message(R.string.msg_pay)) }
        OutlinedButton(onClick = onHistory, modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp).testTag("account-history-entry"),
            shape = RoundedCornerShape(17.dp)) { LocalizedIcon(Icons.Default.History, null); Spacer(Modifier.width(8.dp)); LocalizedText(message(R.string.msg_see_movements)) }
        OutlinedButton(onClick = onShare, modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp).testTag("account-share-qr"),
            shape = RoundedCornerShape(17.dp)) { LocalizedText(message(R.string.msg_share_my_qr)) }
    }
}

@Composable
fun AccountHistoryScreen(state: BankState, accountId: String, hidden: Boolean, onBack: () -> Unit, onTransaction: (String) -> Unit) {
    val account = state.accounts.find { it.id == accountId }
    val context = LocalContext.current
    var exportError by remember { mutableStateOf<CharSequence?>(null) }
    if (account == null) { Page(message(R.string.msg_account_not_available), onBack = onBack) { EmptyState(message(R.string.msg_account_not_available), message(R.string.msg_return_to_your_accounts)) }; return }
    val ledger = state.transactions.filter { it.accountId == account.id }.sortedByDescending { it.timestamp }
    Page(message(R.string.msg_movements), message(R.string.msg_test_data, accountDisplayName(account, demo = true)), onBack,
        modifier = Modifier.testTag("account-history")) {
        OutlinedButton(onClick = {
            try {
                shareMovementCsv(context, account, ledger, ExportOrigin.DEMO)
                exportError = null
            } catch (_: Exception) {
                exportError = message(R.string.msg_the_file_could_not_be_shared_try_again)
            }
        }, modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp), shape = RoundedCornerShape(17.dp)) { LocalizedIcon(Icons.Default.IosShare, null); Spacer(Modifier.width(8.dp)); LocalizedText(message(R.string.msg_share_csv_status)) }
        ErrorBanner(exportError)
        if (ledger.isEmpty()) EmptyState(message(R.string.msg_no_moves))
        else Column(Modifier.clip(RoundedCornerShape(20.dp)).background(MaterialTheme.colorScheme.surface).padding(horizontal = 16.dp)) {
            ledger.forEachIndexed { index, tx ->
                if (index > 0) HorizontalDivider(color = Border)
                MovementRow(tx, account.currency, hidden) { onTransaction(tx.id) }
            }
        }
    }
}

@Composable
fun TransactionScreen(state: BankState, id: String, onBack: () -> Unit, onReceipt: (Receipt) -> Unit = {}) {
    val tx = state.transactions.find { it.id == id }
    val context = LocalContext.current
    if (tx == null) { Page(message(R.string.msg_movement_not_available), onBack = onBack) { EmptyState(message(R.string.msg_movement_not_available), message(R.string.msg_return_to_your_movements)) }; return }
    val account = state.accounts.first { it.id == tx.accountId }
    var historyReceipt by remember(id) { mutableStateOf(false) }
    if (historyReceipt) {
        androidx.activity.compose.BackHandler { historyReceipt = false }
        Page(message(R.string.history_receipt_title), onBack = { historyReceipt = false }) {
            TransactionReceipt(tx, account, demo = true)
        }
        return
    }
    Page(message(R.string.msg_motion_detail), message(R.string.msg_local_test_registration), onBack) {
        LocalizedText((if (tx.amountMinor > 0) "+" else "−") + Money.format(kotlin.math.abs(tx.amountMinor), account.currency), style = MaterialTheme.typography.headlineLarge)
        Card(shape = RoundedCornerShape(22.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
            Column(Modifier.padding(20.dp)) {
                DetailLine(message(R.string.msg_motion), demoText(tx.title))
                DetailLine(message(R.string.msg_account), joinedText(accountDisplayName(account, demo = true), " · •••• ${account.number.takeLast(4)}"))
                DetailLine(message(R.string.msg_date), dateText(tx.timestamp, true))
                DetailLine(message(R.string.msg_detail), demoText(tx.detail))
                DetailLine(message(R.string.msg_reference), tx.reference)
            }
        }
        InfoBanner(message(R.string.msg_this_movement_is_fictitious_no_real_money_was_moved))
        OutlinedButton(onClick = {
            val receipt = state.receipts.firstOrNull { it.reference == tx.reference }
            if (receipt != null) onReceipt(receipt) else historyReceipt = true
        }, modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp).testTag("transaction-receipt"), shape = RoundedCornerShape(17.dp)) {
            LocalizedText(message(R.string.history_receipt_view))
        }
        LargeButton(message(R.string.msg_share_detail), { shareText(context, message(R.string.msg_test_movement), message(R.string.msg_trial_mode_no_real_money, demoText(tx.title), Money.format(tx.amountMinor, account.currency), dateText(tx.timestamp, true), tx.reference, demoText(tx.detail))) })
    }
}

@Composable
fun MoreScreen(state: BankState, onExtra: (String) -> Unit, onLogout: () -> Unit, onReset: () -> Unit) {
    val context = LocalContext.current
    val versionName = remember(context) { context.packageManager.getPackageInfo(context.packageName, 0).versionName.orEmpty() }
    Page(message(R.string.msg_your_space)) {
        LanguageSetting()
        Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(23.dp)).background(BrandSurface).padding(22.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(15.dp)) {
            Box(Modifier.size(52.dp).clip(CircleShape).background(Lime), contentAlignment = Alignment.Center) {
                LocalizedText(state.profile.name.split(" ").take(2).joinToString("") { it.take(1) }, style = MaterialTheme.typography.titleLarge)
            }
            Column { LocalizedText(state.profile.name, color = Color.White, style = MaterialTheme.typography.titleLarge); LocalizedText(message(R.string.msg_test_profile), color = BrandOnSurface, style = MaterialTheme.typography.bodySmall) }
        }
        Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(22.dp)).background(MaterialTheme.colorScheme.surface).padding(horizontal = 16.dp)) {
            MenuRow(message(R.string.msg_my_profile), message(R.string.msg_test_name_and_contact), Icons.Default.PersonOutline) { onExtra("profile") }
            HorizontalDivider(color = Border)
            MenuRow(message(R.string.msg_beneficiaries), null, Icons.Default.PeopleOutline) { onExtra("beneficiaries") }
            HorizontalDivider(color = Border)
            MenuRow(message(R.string.msg_security), message(R.string.msg_privacy_and_local_data), Icons.Default.Shield) { onExtra("security") }
            HorizontalDivider(color = Border)
            MenuRow(message(R.string.msg_devices), message(R.string.msg_test_session_of_this_equipment), Icons.Default.Smartphone) { onExtra("devices") }
        }
        Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(22.dp)).background(MaterialTheme.colorScheme.surface).padding(horizontal = 16.dp)) {
            MenuRow(message(R.string.msg_connection), message(R.string.msg_access_to_your_personal_account), Icons.Default.Cloud) { onExtra("connection") }
            HorizontalDivider(color = Border)
            MenuRow(message(R.string.msg_help), message(R.string.msg_official_channels_of_the_bank), Icons.Default.HelpOutline) { onExtra("help") }
        }
        OutlinedButton(onClick = onLogout, modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp), shape = RoundedCornerShape(17.dp)) { LocalizedText(message(R.string.msg_close_trial_session)) }
        TextButton(onClick = onReset, modifier = Modifier.fillMaxWidth()) { LocalizedText(message(R.string.msg_reset_test_data), color = Muted) }
        LocalizedText(message(R.string.msg_santa_cruz_modern_independent_concept_version, versionName), style = MaterialTheme.typography.bodySmall, color = Muted)
    }
}

@Composable
fun InformationScreen(type: String, onBack: () -> Unit, onLive: (() -> Unit)? = null) {
    val context = LocalContext.current
    when (type) {
        "connection" -> Page(message(R.string.msg_connection), onBack = onBack) {
            InfoBanner(message(R.string.msg_you_are_using_test_data_no_balance_shown_comes))
            SectionTitle(message(R.string.msg_online_banking))
            LocalizedText(message(R.string.msg_open_the_official_banco_santa_cruz_portal_in_your), color = Muted)
            LargeButton(message(R.string.msg_open_online_banking), { openOfficial(context, BANK_PORTAL) })
            SectionTitle(message(R.string.msg_native_connection))
            LocalizedText(message(R.string.msg_access_this_app_to_check_your_accounts_and_carry), color = Muted)
            if (onLive != null) LargeButton(message(R.string.msg_connect_my_account), onLive)
            else InfoBanner(message(R.string.msg_native_banking_setup_is_pending_the_demo_does_not))
        }
        "devices" -> Page(message(R.string.msg_devices), message(R.string.msg_local_demo_information), onBack) {
            Card(shape = RoundedCornerShape(22.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                Column(Modifier.padding(20.dp)) {
                    LocalizedIcon(Icons.Default.Smartphone, null, tint = Forest, modifier = Modifier.size(35.dp))
                    DetailLine(message(R.string.msg_this_device), "${android.os.Build.MANUFACTURER} ${android.os.Build.MODEL}")
                    DetailLine(message(R.string.msg_system), message(R.string.msg_android, android.os.Build.VERSION.RELEASE))
                    DetailLine(message(R.string.msg_status), message(R.string.msg_local_test_session))
                }
            }
            InfoBanner(message(R.string.msg_this_device_was_not_registered_as_a_banking_device))
        }
        "security" -> Page(message(R.string.msg_security), onBack = onBack) {
            LocalizedIcon(Icons.Default.Shield, null, tint = Teal, modifier = Modifier.size(44.dp))
            SectionTitle(message(R.string.msg_test_data_on_your_device))
            LocalizedText(message(R.string.msg_the_accounts_movements_and_beneficiaries_are_fictitious_and_are), color = Muted)
            SectionTitle(message(R.string.msg_test_authorization))
            LocalizedText(message(R.string.msg_operations_use_test_code_it_is_not_a_banking), color = Muted)
            SectionTitle(message(R.string.msg_biometrics_and_wallets))
            LocalizedText(message(R.string.msg_biometric_access_and_onboarding_to_google_wallet_requires_an), color = Muted)
        }
        else -> Page(message(R.string.msg_help), message(R.string.msg_always_use_official_channels), onBack) {
            LocalizedIcon(Icons.Default.SupportAgent, null, tint = Teal, modifier = Modifier.size(44.dp))
            LocalizedText(message(R.string.msg_find_contact_branches_and_assistance_on_the_official_banco), color = Muted)
            LargeButton(message(R.string.msg_visit_official_site), { openOfficial(context, BANK_WEBSITE) })
            OutlinedButton(onClick = { openOfficial(context, BANK_PORTAL) }, modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp), shape = RoundedCornerShape(17.dp)) { LocalizedText(message(R.string.msg_open_online_banking)) }
            InfoBanner(message(R.string.msg_this_application_is_an_independent_concept_it_does_not))
        }
    }
}
