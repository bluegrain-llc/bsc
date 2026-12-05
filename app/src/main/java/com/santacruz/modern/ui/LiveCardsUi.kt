package com.santacruz.modern.ui

import com.santacruz.modern.R
import com.santacruz.modern.i18n.*
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.santacruz.modern.data.Money
import com.santacruz.modern.network.*

// Test/accessibility markers must not expose a bank identifier that might be a PAN.
private fun cardTagKey(identity: String) = java.security.MessageDigest.getInstance("SHA-256")
    .digest(identity.toByteArray(Charsets.UTF_8)).take(8).joinToString("") { "%02x".format(it.toInt() and 0xff) }
fun cardPreviewTag(identity: String) = "live-card-preview-${cardTagKey(identity)}"
fun cardWidgetTag(identity: String) = "live-card-widget-${cardTagKey(identity)}"

@Composable
fun LiveCompactCards(cards: List<LiveCard>, onCard: (LiveCard) -> Unit, onMore: () -> Unit) {
    if (cards.isEmpty()) return
    Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).testTag("live-compact-cards"), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        cards.take(2).forEach { card ->
            TextButton(onClick = { onCard(card) }, modifier = Modifier.heightIn(min = 48.dp).testTag(cardPreviewTag(card.identity)), contentPadding = PaddingValues(8.dp)) {
                Column {
                    LocalizedText(joinedText(card.brand, " ", card.maskedNumber), style = MaterialTheme.typography.labelMedium)
                    LocalizedText(card.status, style = MaterialTheme.typography.labelSmall)
                }
            }
        }
        if (cards.size > 2) TextButton(onClick = onMore, modifier = Modifier.sizeIn(minWidth = 48.dp, minHeight = 48.dp).testTag("live-cards-more")) { LocalizedText("+${cards.size - 2}") }
    }
}

@Composable
fun LiveCardsPanel(cards: List<LiveCard>, onCard: (LiveCard) -> Unit, title: CharSequence = message(R.string.msg_cards_in_this_account)) {
    if (cards.isEmpty()) return
    Column(Modifier.fillMaxWidth().testTag(if (title == message(R.string.msg_other_cards_a00af)) "live-other-cards" else "live-account-cards"), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        LocalizedText(joinedText(title, " (${cards.size})"), style = MaterialTheme.typography.titleLarge)
        Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            cards.forEach { card ->
                Card(onClick = { onCard(card) }, modifier = Modifier.width(240.dp).heightIn(min = 48.dp).testTag(cardWidgetTag(card.identity)),
                    shape = RoundedCornerShape(20.dp), colors = CardDefaults.cardColors(containerColor = BrandSurface)) {
                    CardArtwork(card)
                }
            }
        }
    }
}

@Composable
fun LiveOtherCards(cards: List<LiveCard>, onCard: (LiveCard) -> Unit) {
    var expanded by remember { mutableStateOf(false) }
    Column(Modifier.fillMaxWidth().testTag("live-other-cards")) {
        if (expanded) LiveCardsPanel(cards, onCard, message(R.string.msg_your_other_cards))
        else {
            LocalizedText(pluralMessage(R.plurals.other_card_count, cards.size, cards.size), style = MaterialTheme.typography.titleLarge)
            LiveCompactCards(cards, onCard) { expanded = true }
        }
    }
}

@Composable
private fun CardArtwork(card: LiveCard) {
    Column(Modifier.fillMaxWidth().padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        LocalizedText(card.brand, color = BrandAccent, style = MaterialTheme.typography.titleLarge)
        LocalizedText(card.typeLabel, color = Color.White, style = MaterialTheme.typography.labelMedium)
        LocalizedText(card.maskedNumber, color = Color.White, style = MaterialTheme.typography.headlineSmall)
        LocalizedText(card.status, color = BrandAccent, style = MaterialTheme.typography.bodyMedium)
    }
}

@Composable
fun LiveCardDetails(card: LiveCard, products: List<LiveAccountProduct>, hidden: Boolean,
    onPay: () -> Unit, onHistory: () -> Unit, onManage: () -> Unit, onStatements: ((LiveAccountProduct) -> Unit)? = null) {
    Column(Modifier.fillMaxWidth().testTag("live-card-details"), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        LocalizedText(message(R.string.msg_your_card), style = MaterialTheme.typography.headlineMedium)
        Surface(shape = RoundedCornerShape(24.dp), color = BrandSurface) { CardArtwork(card) }
        CardBankDetails(card)
        val linked = card.linkedProducts(products)
        LocalizedText(message(R.string.msg_linked_account), style = MaterialTheme.typography.labelLarge, color = Muted)
        if (linked.isEmpty()) LocalizedText(message(R.string.msg_the_bank_did_not_confirm_a_linked_account))
        linked.forEach { LocalizedText(joinedText(accountDisplayName(it.account), " · •••• ${it.account.number.takeLast(4)} · ${it.account.currency}")) }
        if (card.type == LiveCardType.CREDIT) card.balances.filter { it.debtMinor != null || it.availableMinor != null || it.minimumMinor != null || it.dueDate != null }.forEach { balance ->
            Surface(shape = RoundedCornerShape(20.dp), color = MaterialTheme.colorScheme.surface) {
                Column(Modifier.fillMaxWidth().padding(18.dp)) {
                    LocalizedText(balance.currency.name, style = MaterialTheme.typography.titleMedium)
                    fun money(value: Long?) = if (value == null) message(R.string.msg_not_reported) else if (hidden) "••••••" else Money.format(value, balance.currency)
                    balance.debtMinor?.let { DetailLine(message(R.string.msg_pending_balance), money(it)) }
                    balance.availableMinor?.let { DetailLine(message(R.string.msg_credit_available), money(it)) }
                    balance.minimumMinor?.let { DetailLine(message(R.string.msg_minimum_payment), money(it)) }
                    balance.dueDate?.let { DetailLine(message(R.string.msg_payment_date), displayDate(it)) }
                }
            }
        }
        if (card.paymentEligible) LargeButton(message(R.string.msg_pay_card), onPay, Modifier.testTag("live-card-pay"))
        if (card.type == LiveCardType.CREDIT && linked.any { it.type == LiveProductType.CREDIT_CARD }) {
            OutlinedButton(onClick = onHistory, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("live-card-history")) { LocalizedText(message(R.string.msg_movements)) }
        } else CardOfficialAction(message(R.string.msg_movements), message(R.string.msg_the_bank_did_not_confirm_a_card_product_to))
        val statementProducts = linked.filter { it.supportsStatements }.distinctBy { it.profileId }
        if (onStatements != null && statementProducts.isNotEmpty()) {
            statementProducts.forEachIndexed { index, product ->
                OutlinedButton(onClick = { onStatements(product) }, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("live-card-statements-$index")) {
                    LocalizedText(message(R.string.st_for_account, accountDisplayName(product.account), product.account.currency.name))
                }
            }
        } else CardOfficialAction(message(R.string.msg_account_statements), message(R.string.msg_the_statuses_of_this_card_are_consulted_in_bsc))
        OutlinedButton(onClick = onManage, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("live-card-manage")) { LocalizedText(message(R.string.msg_manage_card)) }
    }
}

@Composable
fun CardOfficialAction(label: CharSequence, explanation: CharSequence, lost: Boolean = false) {
    val context = LocalContext.current
    var open by remember { mutableStateOf(false) }
    var channelError by remember { mutableStateOf<CharSequence?>(null) }
    OutlinedButton(onClick = { open = true }, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) { LocalizedText(label) }
    if (open) AlertDialog(onDismissRequest = { open = false }, title = { LocalizedText(label) }, text = {
        Column {
            LocalizedText(message(R.string.msg_continue_with_the_bank_to_find_out_the_conditions, explanation))
            channelError?.let { LocalizedText(it, color = MaterialTheme.colorScheme.error) }
        }
    }, confirmButton = {
        TextButton(onClick = {
            val url = if (lost) "https://wa.me/18097261000" else "https://bscenlinea.com.do/onlinebanking/"
            try { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url))); open = false }
            catch (_: Exception) { channelError = message(R.string.msg_we_could_not_open_the_link_contact_the_bank) }
        }) { LocalizedText(message(R.string.msg_open_official_channel)) }
    }, dismissButton = { TextButton(onClick = { open = false }) { LocalizedText(message(R.string.msg_cancel)) } })
}

@Composable
fun LiveCardManagement(card: LiveCard, controls: List<CardControl>, result: CardAdministrationResult,
    onReview: (CardControl) -> Unit, onConfirm: (String) -> Unit, onAnswer: (String, String, (Boolean) -> Unit) -> Unit,
    onRefresh: () -> Unit, onReconciled: () -> Unit, busy: Boolean = false,
    onOperation: (CardOperation) -> Unit = {}, onLoadContract: () -> Unit = {}, onAcceptContract: () -> Unit = {}) {
    var answer by remember(result) { mutableStateOf("") }
    var token by remember(result) { mutableStateOf("") }
    var checked by remember(result) { mutableStateOf(false) }
    val challenge = result as? CardAdministrationResult.Challenge
    val type = challenge?.data?.cardText("__type")
    val combinedChallenge = type == "CHALLENGE-QUESTIONS-PLUS-TOKEN"
    val question = type?.contains("QUESTIONS") == true
    var questionReady by remember(challenge?.verificationKey) { mutableStateOf(false) }
    val codeEligible = challenge?.supported == true && (!question || combinedChallenge) && type != "SII-TOTP"
    val smsVerification = rememberAutomaticBankCode(if (codeEligible) challenge?.verificationKey else null, !busy,
        emptyList(), true, directSms = codeEligible && type == "SMS",
        receivedSinceMillis = challenge?.receivedSinceMillis,
        onSend = { _, complete -> complete(false) },
    )
    Column(Modifier.fillMaxWidth().testTag("live-card-management"), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        LocalizedText(message(R.string.msg_manage_card), style = MaterialTheme.typography.headlineMedium)
        LocalizedText(joinedText(card.brand, " ", card.maskedNumber, " · ", card.typeLabel))
        when (result) {
            is CardAdministrationResult.Review -> {
                LocalizedText(message(R.string.msg_review_change), style = MaterialTheme.typography.titleLarge)
                DetailLine(result.review.control.label, joinedText(if (result.review.control.blocked == true) message(R.string.msg_suspended) else message(R.string.msg_enabled), " → ", if (result.review.block) message(R.string.msg_suspended) else message(R.string.msg_enabled)))
                LocalizedText(result.review.consequence)
                LocalizedText(message(R.string.msg_the_suspension_of_uses_is_independent_of_a_report))
                LargeButton(message(R.string.msg_confirm_change_with_the_bank), { onConfirm(result.review.id) }, Modifier.testTag("live-card-confirm"))
            }
            is CardAdministrationResult.Challenge -> {
                if (question || smsVerification.manualEntry) LocalizedText(plainBankText(result.description))
                val combined = combinedChallenge
                if (question || smsVerification.manualEntry) LocalizedText(plainText(result.data.cardText("__challengeContent") ?: message(R.string.msg_bank_validation_4044a)))
                if (result.supported) {
                    if (!question || combined) BankCodeVerificationStatus(smsVerification, emptyList(), !busy, "live-card")
                    if (question || smsVerification.manualEntry) OutlinedTextField(answer,
                        { answer = it; questionReady = false; if (!question) smsVerification.useManualCode() },
                        label = { LocalizedText(if (combined) message(R.string.msg_security_response) else message(R.string.msg_code_or_response)) }, visualTransformation = PasswordVisualTransformation(),
                        modifier = Modifier.fillMaxWidth().testTag("live-card-answer").bankSmsAutofill(challenge?.verificationKey, !busy && !question && smsVerification.selected?.shortName == "SMS", answer) { answer = it }, enabled = !busy)
                    if (combined && smsVerification.manualEntry) OutlinedTextField(token, { token = it; smsVerification.useManualCode() },
                        label = { LocalizedText(plainText(result.data.cardText("__challengeContentExt") ?: message(R.string.msg_bank_code))) }, visualTransformation = PasswordVisualTransformation(), modifier = Modifier.fillMaxWidth().bankSmsAutofill(challenge?.verificationKey, !busy && smsVerification.selected?.shortName == "SMS", token) { token = it }, enabled = !busy)
                    if (combined && !smsVerification.manualEntry && !questionReady) LargeButton(message(R.string.msg_continue), { questionReady = true },
                        Modifier.testTag("live-card-question-continue"), enabled = !busy && answer.isNotBlank() && answer.length <= 100)
                    if (smsVerification.manualEntry) LargeButton(message(R.string.msg_verify_change), {
                        val first = answer; val second = if (combined) token else first
                        answer = ""; token = ""; onAnswer(first, second) { }
                    }, enabled = !busy && answer.isNotBlank() && (!combined || token.isNotBlank()))
                }
                CardOfficialAction(message(R.string.msg_validate_on_the_official_channel), message(R.string.msg_use_the_official_channel_if_you_need_another_validation))
            }
            is CardAdministrationResult.Unknown -> {
                ErrorBanner(plainBankText(result.message))
                OutlinedButton(onClick = onRefresh, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) { LocalizedText(message(R.string.msg_update_card_status)) }
                Row { Checkbox(checked, { checked = it }); LocalizedText(message(R.string.msg_i_checked_the_status_of_the_exchange_with_the)) }
                LargeButton(message(R.string.msg_confirm_card_review), onReconciled, enabled = checked)
            }
            is CardAdministrationResult.Confirmed -> LocalizedText(result.message)
            is CardAdministrationResult.Rejected -> ErrorBanner(plainBankText(result.message))
            is CardAdministrationResult.Contract -> NativeBankContract(result.terms, busy, onLoadContract, onAcceptContract)
            is CardAdministrationResult.OfficialChannel -> CardOfficialAction(message(R.string.msg_complete_authorization_in_bsc_online), result.description)
            else -> Unit
        }
        if (result !is CardAdministrationResult.Review && result !is CardAdministrationResult.Challenge && result !is CardAdministrationResult.Unknown && result !is CardAdministrationResult.Contract) {
            val globalBlocked = controls.any { it.name == "TCT_GLOBAL" && it.blocked == true }
            controls.forEach { control ->
                LocalizedText(message(R.string.msg_text_13326cace603, control.label, when (control.blocked) { true -> message(R.string.msg_suspended); false -> message(R.string.msg_enabled); else -> message(R.string.msg_not_reported) }))
                if (globalBlocked && control.name != "TCT_GLOBAL" || controls.any { it.name == control.parentName && it.blocked == true }) LocalizedText(message(R.string.msg_global_control_keeps_this_option_suspended), color = Muted)
                else if (control.canEdit()) {
                    OutlinedButton(onClick = { onReview(control) }, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) { LocalizedText(if (control.blocked == true) message(R.string.msg_enable_70a09, control.label) else message(R.string.msg_suspend_67ad1, control.label)) }
                } else if (controls.none { it.parentName == control.name }) CardOfficialAction(message(R.string.msg_manage, control.label), message(R.string.msg_this_control_requires_the_official_channel))
            }
        }
        if (result !is CardAdministrationResult.Review && result !is CardAdministrationResult.Challenge && result !is CardAdministrationResult.Contract) {
            listOf(R.string.msg_activate_card to CardOperation.STATUS, R.string.msg_temporary_lock_unlock to CardOperation.STATUS,
                R.string.msg_report_loss to CardOperation.LOST, R.string.msg_report_theft to CardOperation.STOLEN,
                R.string.msg_travel_notice to CardOperation.TRAVEL).forEach { (label, operation) ->
                OutlinedButton(onClick = { onOperation(operation) }, enabled = !busy, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) { LocalizedText(message(label)) }
            }
        }
        if (controls.isEmpty()) CardOfficialAction(message(R.string.msg_usage_controls), message(R.string.msg_consult_the_usage_controls_available_for_this_card_in))
    }
}


/** Unverified administration is deliberately unreachable from the live UI. No bank request on entry. */
@Composable
fun UnavailableCardServices(card: LiveCard) {
    Column(Modifier.fillMaxWidth().testTag("live-card-services-unavailable"), verticalArrangement = Arrangement.spacedBy(16.dp)) {
        LocalizedText(message(R.string.msg_manage_card), style = MaterialTheme.typography.headlineMedium)
        LocalizedText(joinedText(card.brand, " ", card.maskedNumber))
        LocalizedText(message(R.string.card_services_unavailable))
        CardOfficialAction(message(R.string.msg_open_official_channel), message(R.string.card_services_official))
        CardOfficialAction(message(R.string.msg_report_loss), message(R.string.card_services_urgent), lost = true)
    }
}

@Composable
private fun CardBankDetails(card: LiveCard) {
    val context = LocalContext.current
    val clipboard = remember(context) { context.getSystemService(android.content.ClipboardManager::class.java) }
    var copiedMarker by remember(card.identity) { mutableStateOf<String?>(null) }
    var revealed by remember(card.identity) { mutableStateOf(false) }
    val lifecycle = androidx.lifecycle.compose.LocalLifecycleOwner.current.lifecycle
    fun clearClipboard() {
        if (copiedMarker != null && clipboard.primaryClipDescription?.label == copiedMarker) {
            if (android.os.Build.VERSION.SDK_INT >= 28) clipboard.clearPrimaryClip()
            else clipboard.setPrimaryClip(android.content.ClipData.newPlainText("", ""))
        }
    }
    DisposableEffect(card.identity, lifecycle) {
        val observer = androidx.lifecycle.LifecycleEventObserver { _, event ->
            if (event == androidx.lifecycle.Lifecycle.Event.ON_STOP) revealed = false
        }
        lifecycle.addObserver(observer)
        onDispose { lifecycle.removeObserver(observer); clearClipboard() }
    }
    fun copy(value: String) { copiedMarker = copySensitiveCardText(context.applicationContext, value) }

    card.holderName?.let { DetailLine(message(R.string.card_holder), it) }
    card.cardIdentifier?.let { identifier ->
        // Some banks also use the PAN as the identifier; that must stay masked too.
        val digits = identifier.filter(Char::isDigit)
        val displayIdentifier = if (digits.length in 13..19 && identifier.all { it.isDigit() || it.isWhitespace() || it == '-' }) "•••• ${digits.takeLast(4)}" else identifier
        DetailLine(message(R.string.card_identifier), if (revealed) displayIdentifier else "••••")
        if (revealed) OutlinedButton(onClick = { copy(identifier) }, modifier = Modifier.fillMaxWidth().testTag("live-card-copy-id")) { LocalizedText(message(R.string.card_copy_identifier)) }
    }
    if (card.cardIdentifier != null || card.fullCardNumber != null) {
        OutlinedButton(onClick = { revealed = !revealed; if (!revealed) clearClipboard() }, modifier = Modifier.fillMaxWidth().testTag("live-card-reveal")) {
            LocalizedText(message(if (revealed) R.string.card_hide_details else R.string.card_show_details))
        }
    }
    card.fullCardNumber?.let { number ->
        if (revealed) {
            DetailLine(message(R.string.card_number), "•••• ${number.takeLast(4)}")
            OutlinedButton(onClick = { copy(number) }, modifier = Modifier.fillMaxWidth().testTag("live-card-copy-number")) { LocalizedText(message(R.string.card_copy_number)) }
        }
    } ?: LocalizedText(message(R.string.card_number_unavailable), color = Muted)
}


/** Explicit copies remain usable across an app switch; a unique marker protects newer clipboard content. */
private fun copySensitiveCardText(context: android.content.Context, value: String): String {
    val clipboard = context.getSystemService(android.content.ClipboardManager::class.java)
    val marker = "santacruz-card-${java.util.UUID.randomUUID()}"
    val clip = android.content.ClipData.newPlainText(marker, value)
    if (android.os.Build.VERSION.SDK_INT >= 33) clip.description.extras = android.os.PersistableBundle().apply {
        putBoolean(android.content.ClipDescription.EXTRA_IS_SENSITIVE, true)
    }
    clipboard.setPrimaryClip(clip)
    // Best effort while the process is alive; platform clipboard retention applies after process death.
    android.os.Handler(android.os.Looper.getMainLooper()).postDelayed({
        if (clipboard.primaryClipDescription?.label == marker) {
            if (android.os.Build.VERSION.SDK_INT >= 28) clipboard.clearPrimaryClip()
            else clipboard.setPrimaryClip(android.content.ClipData.newPlainText("", ""))
        }
    }, 60_000)
    return marker
}
