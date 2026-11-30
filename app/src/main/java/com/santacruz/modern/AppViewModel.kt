package com.santacruz.modern

import com.santacruz.modern.R
import com.santacruz.modern.i18n.*
import android.app.Application
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.santacruz.modern.data.*
import com.santacruz.modern.ui.AndroidPersistence
import java.util.UUID
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

enum class Destination { HOME, HISTORY, TRANSFER, PAYMENTS, MORE }

sealed interface PendingOperation {
    val amountMinor: Long
    val sourceId: String
    val destination: String
    val note: String
    data class Transfer(val command: TransferCommand, override val destination: String) : PendingOperation {
        override val amountMinor get() = command.amountMinor
        override val sourceId get() = command.sourceAccountId
        override val note get() = command.note
    }
    data class Payment(val command: PaymentCommand, override val destination: String) : PendingOperation {
        override val amountMinor get() = command.amountMinor
        override val sourceId get() = command.sourceAccountId
        override val note get() = command.note
    }
}

class AppViewModel(application: Application) : AndroidViewModel(application) {
    private companion object { val repositoryLock = Any() }
    private val preferences = application.getSharedPreferences("santacruz_demo", 0)
    private var repository: BankRepository? = null
    var state: BankState? by mutableStateOf(null)
        private set
    var entered by mutableStateOf(preferences.getBoolean("entered", false))
        private set
    var destination by mutableStateOf(Destination.HOME)
    var balanceHidden by mutableStateOf(preferences.getBoolean("balance_hidden", false))
        private set
    var pending: PendingOperation? by mutableStateOf(null)
        private set
    var receipt: Receipt? by mutableStateOf(null)
    var error: CharSequence? by mutableStateOf(null)
        private set
    var startupError: CharSequence? by mutableStateOf(null)
        private set
    var busy by mutableStateOf(false)
        private set

    init { loadRepository() }

    private fun loadRepository() {
        try {
            repository = BankRepository(AndroidPersistence(preferences))
            state = repository!!.snapshot()
            startupError = null
        } catch (failure: Exception) {
            startupError = failure.displayMessage ?: message(R.string.msg_could_not_open_demo_reset_data_to_continue)
        }
    }

    fun enterDemo() {
        if (!preferences.edit().putBoolean("entered", true).commit()) {
            error = message(R.string.msg_your_test_session_could_not_be_saved_try_again)
            return
        }
        entered = true
        destination = Destination.HOME
        error = null
    }

    fun togglePrivacy() {
        val next = !balanceHidden
        if (preferences.edit().putBoolean("balance_hidden", next).commit()) balanceHidden = next
        else error = message(R.string.msg_the_privacy_preference_could_not_be_saved)
    }

    fun clearError() { error = null }
    fun cancelPending() { if (!busy) { pending = null; error = null } }

    fun stageTransfer(sourceId: String, targetAccountId: String?, beneficiaryId: String?, amount: String, note: String): Boolean = checked {
        val current = requireState()
        val source = current.accounts.find { it.id == sourceId } ?: throw BankException(message(R.string.msg_select_a_source_account))
        val target = targetAccountId?.let { id -> current.accounts.find { it.id == id } }
        val beneficiary = beneficiaryId?.let { id -> current.beneficiaries.find { it.id == id } }
        if ((target != null) == (beneficiary != null)) throw BankException(message(R.string.msg_select_a_destination_for_the_transfer))
        if (target?.id == source.id) throw BankException(message(R.string.msg_the_source_and_destination_account_must_be_different))
        val currency = target?.currency ?: beneficiary!!.currency
        val amountMinor = Money.parseMinor(amount)
        validateOperation(source, currency, amountMinor, note)
        pending = PendingOperation.Transfer(
            TransferCommand(UUID.randomUUID().toString(), source.id, target?.id, beneficiary?.id, amountMinor, note.trim()),
            target?.name ?: "${beneficiary!!.name} · ${beneficiary.bank}",
        )
    }

    fun stagePayment(sourceId: String, billId: String?, cardId: String?, amount: String, note: String): Boolean = checked {
        val current = requireState()
        val source = current.accounts.find { it.id == sourceId } ?: throw BankException(message(R.string.msg_select_a_source_account))
        val bill = billId?.let { id -> current.bills.find { it.id == id } }
        val card = cardId?.let { id -> current.cards.find { it.id == id } }
        if ((bill != null) == (card != null)) throw BankException(message(R.string.msg_select_a_service_or_card))
        val amountMinor = Money.parseMinor(amount)
        val outstanding = bill?.amountMinor ?: card!!.outstandingMinor
        if (bill?.paid == true || outstanding == 0L) throw BankException(message(R.string.msg_there_is_no_outstanding_balance_to_pay))
        if (amountMinor > outstanding) throw BankException(message(R.string.msg_the_amount_exceeds_the_outstanding_balance_of, moneyText(outstanding, bill?.currency ?: card!!.currency)))
        validateOperation(source, bill?.currency ?: card!!.currency, amountMinor, note)
        pending = PendingOperation.Payment(
            PaymentCommand(UUID.randomUUID().toString(), source.id, bill?.id, card?.id, amountMinor, note.trim()),
            bill?.let { "${it.name} · ${it.contract}" } ?: "${card!!.name} · •••• ${card.number.takeLast(4)}",
        )
    }

    private fun validateOperation(source: Account, currency: Currency, amount: Long, note: String) {
        if (source.currency != currency) throw BankException(message(R.string.msg_select_an_account_and_destination_in_the_same_currency))
        if (amount > source.balanceMinor) throw BankException(message(R.string.msg_insufficient_balance_in_the_source_account))
        if (note.length > 200) throw BankException(message(R.string.msg_the_concept_can_have_up_to_characters))
        if (note.any { it.isISOControl() }) throw BankException(message(R.string.msg_the_concept_contains_invalid_characters))
    }

    fun authorize(code: String) {
        if (busy) return
        if (code != "123456") { error = message(R.string.msg_wrong_code_the_test_code_is); return }
        val operation = pending ?: return
        mutate({
            when (operation) {
                is PendingOperation.Transfer -> it.transfer(operation.command)
                is PendingOperation.Payment -> it.pay(operation.command)
            }
        }) { result ->
            receipt = result
            pending = null
        }
    }

    fun addBeneficiary(name: String, bank: String, number: String, currency: Currency, kind: BeneficiaryKind, onSuccess: () -> Unit) {
        mutate({ it.addBeneficiary(name, bank, number, currency, kind) }) { onSuccess() }
    }
    fun deleteBeneficiary(id: String, onSuccess: () -> Unit) { mutate({ it.deleteBeneficiary(id) }) { onSuccess() } }
    fun updateProfile(name: String, email: String, phone: String, onSuccess: () -> Unit) {
        mutate({ it.updateProfile(name, email, phone) }) { onSuccess() }
    }

    fun logout() {
        if (busy) return
        if (!preferences.edit().putBoolean("entered", false).commit()) { error = message(R.string.msg_the_test_session_could_not_be_closed); return }
        entered = false
        pending = null
        receipt = null
        error = null
    }

    fun resetDemo() {
        if (busy) return
        if (repository == null) {
            if (!preferences.edit().remove(AndroidPersistence.STATE_KEY).commit()) { error = message(R.string.msg_data_could_not_be_reset); return }
            loadRepository()
        } else mutate({ it.reset() }) { pending = null; receipt = null; destination = Destination.HOME }
    }

    private fun requireState(): BankState = state ?: throw BankException(message(R.string.msg_reset_the_test_data_to_continue))
    private fun checked(action: () -> Unit): Boolean = try { action(); error = null; true } catch (failure: Exception) { error = failure.displayMessage ?: message(R.string.msg_the_operation_could_not_be_prepared); false }

    private fun <T> mutate(action: (BankRepository) -> T, onSuccess: (T) -> Unit) {
        if (busy) return
        if (repository == null) return
        busy = true
        error = null
        viewModelScope.launch {
            try {
                val (result, updated) = withContext(Dispatchers.IO) {
                    synchronized(repositoryLock) {
                        // Other Activities may have committed since this ViewModel loaded.
                        val current = BankRepository(AndroidPersistence(preferences))
                        action(current) to current.snapshot()
                    }
                }
                state = updated
                onSuccess(result)
            } catch (failure: Exception) {
                error = failure.displayMessage ?: message(R.string.msg_the_operation_could_not_be_saved_try_again)
            } finally { busy = false }
        }
    }
}
