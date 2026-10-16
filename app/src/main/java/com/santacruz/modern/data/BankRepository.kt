package com.santacruz.modern.data

import com.santacruz.modern.R
import com.santacruz.modern.i18n.*
import java.util.UUID
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

/** Local demonstration ledger. This class performs no network calls. */
class BankRepository(private val persistence: Persistence) {
    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }
    private var state: BankState = load()

    @Synchronized
    fun snapshot(): BankState = state.detached()

    @Synchronized
    fun transfer(command: TransferCommand): Receipt {
        val operationId = validOperationId(command.operationId)
        state.receipts.firstOrNull { it.id == operationId }?.let { return it }
        validAmount(command.amountMinor)
        val note = validNote(command.note)
        val source = account(command.sourceAccountId)
        if ((command.destinationAccountId != null) == (command.beneficiaryId != null)) {
            throw BankException(message(R.string.msg_select_a_destination_account_or_beneficiary))
        }
        val targetAccount = command.destinationAccountId?.let { account(it) }
        val beneficiary = command.beneficiaryId?.let { id ->
            state.beneficiaries.find { it.id == id }
                ?: throw BankException(message(R.string.msg_the_beneficiary_is_no_longer_available))
        }
        if (targetAccount?.id == source.id || beneficiary?.accountNumber == source.number) {
            throw BankException(message(R.string.msg_the_source_and_destination_account_must_be_different))
        }
        // A saved beneficiary may not bypass the symmetric journal for an own account.
        if (beneficiary != null && state.accounts.any { it.number == beneficiary.accountNumber }) {
            throw BankException(message(R.string.msg_select_this_account_in_among_my_accounts))
        }
        val currency = targetAccount?.currency ?: beneficiary!!.currency
        matchingCurrency(source.currency, currency)
        availableFunds(source, command.amountMinor)
        val creditedBalance = targetAccount?.let {
            checkedAdd(it.balanceMinor, command.amountMinor, message(R.string.msg_the_destination_balance_exceeds_the_allowed_limit))
        }
        val time = System.currentTimeMillis()
        val reference = newReference()
        val destination = targetAccount?.name ?: "${beneficiary!!.name} · ${beneficiary.bank}"
        val title = if (targetAccount != null) "Entre mis cuentas" else "Transferencia a ${beneficiary!!.name}"
        val receipt = Receipt(operationId, reference, title, source.id, destination, command.amountMinor, 0L, source.currency, time, note)
        val accounts = state.accounts.map {
            when (it.id) {
                source.id -> it.copy(balanceMinor = it.balanceMinor - command.amountMinor)
                targetAccount?.id -> it.copy(balanceMinor = creditedBalance!!)
                else -> it
            }
        }
        val journal = mutableListOf(
            Transaction("$operationId:debit", source.id, title, demoDetail(destination, note), -command.amountMinor, TransactionKind.TRANSFER, time, reference),
        )
        if (targetAccount != null) {
            journal.add(Transaction("$operationId:credit", targetAccount.id, "Entre mis cuentas", demoDetail("Desde ${source.name}", note), command.amountMinor, TransactionKind.TRANSFER, time, reference))
        }
        commit(state.copy(accounts = accounts, transactions = journal + state.transactions, receipts = listOf(receipt) + state.receipts))
        return receipt
    }

    @Synchronized
    fun pay(command: PaymentCommand): Receipt {
        val operationId = validOperationId(command.operationId)
        state.receipts.firstOrNull { it.id == operationId }?.let { return it }
        validAmount(command.amountMinor)
        val note = validNote(command.note)
        val source = account(command.sourceAccountId)
        if ((command.billId != null) == (command.cardId != null)) {
            throw BankException(message(R.string.msg_select_a_service_or_card_to_pay))
        }
        val bill = command.billId?.let { id ->
            state.bills.find { it.id == id } ?: throw BankException(message(R.string.msg_the_service_is_no_longer_available))
        }
        val card = command.cardId?.let { id ->
            state.cards.find { it.id == id } ?: throw BankException(message(R.string.msg_the_card_is_no_longer_available))
        }
        matchingCurrency(source.currency, bill?.currency ?: card!!.currency)
        val pending = bill?.amountMinor ?: card!!.outstandingMinor
        if (bill?.paid == true || pending == 0L) throw BankException(message(R.string.msg_there_is_no_outstanding_balance_to_pay))
        if (command.amountMinor > pending) throw BankException(message(R.string.msg_the_amount_exceeds_the_outstanding_balance_of, moneyText(pending, source.currency)))
        availableFunds(source, command.amountMinor)
        val time = System.currentTimeMillis()
        val reference = newReference()
        val destination = bill?.let { "${it.name} · ${it.contract}" }
            ?: "${card!!.name} · •••• ${card.number.takeLast(4)}"
        val title = bill?.let { "Pago de ${it.name.lowercase()}" } ?: "Pago de tarjeta"
        val receipt = Receipt(operationId, reference, title, source.id, destination, command.amountMinor, 0L, source.currency, time, note)
        val remaining = pending - command.amountMinor
        val updated = state.copy(
            accounts = state.accounts.map { if (it.id == source.id) it.copy(balanceMinor = it.balanceMinor - command.amountMinor) else it },
            bills = state.bills.map { if (it.id == bill?.id) it.copy(amountMinor = remaining, paid = remaining == 0L) else it },
            cards = state.cards.map {
                if (it.id == card?.id) it.copy(outstandingMinor = remaining, minimumMinor = (it.minimumMinor - command.amountMinor).coerceAtLeast(0L)) else it
            },
            transactions = listOf(Transaction("$operationId:debit", source.id, title, demoDetail(destination, note), -command.amountMinor, TransactionKind.PAYMENT, time, reference)) + state.transactions,
            receipts = listOf(receipt) + state.receipts,
        )
        commit(updated)
        return receipt
    }

    @Synchronized
    fun addBeneficiary(name: String, bank: String, accountNumber: String, currency: Currency, kind: BeneficiaryKind): Beneficiary {
        val cleanName = validText(name, message(R.string.msg_write_the_name_of_the_beneficiary), 100)
        val cleanBank = validText(bank, message(R.string.msg_select_the_beneficiary_s_bank), 100)
        val cleanNumber = accountNumber.trim()
        if (!ACCOUNT_NUMBER.matches(cleanNumber)) throw BankException(message(R.string.msg_the_account_number_must_contain_to_digits))
        if (state.accounts.any { it.number == cleanNumber }) throw BankException(message(R.string.msg_your_own_account_already_appears_in_among_my_accounts))
        if (state.beneficiaries.any { it.bank.equals(cleanBank, ignoreCase = true) && it.accountNumber == cleanNumber }) {
            throw BankException(message(R.string.msg_this_account_is_already_saved_as_a_beneficiary))
        }
        val beneficiary = Beneficiary(UUID.randomUUID().toString(), cleanName, cleanBank, cleanNumber, currency, kind)
        commit(state.copy(beneficiaries = state.beneficiaries + beneficiary))
        return beneficiary
    }

    @Synchronized
    fun deleteBeneficiary(id: String) {
        if (state.beneficiaries.none { it.id == id }) throw BankException(message(R.string.msg_the_beneficiary_is_no_longer_available))
        commit(state.copy(beneficiaries = state.beneficiaries.filterNot { it.id == id }))
    }

    @Synchronized
    fun updateProfile(name: String, email: String, phone: String) {
        val cleanName = validText(name, message(R.string.msg_write_your_test_name), 100)
        val cleanEmail = validText(email, message(R.string.msg_write_a_test_email), 254)
        if (!EMAIL.matches(cleanEmail)) throw BankException(message(R.string.msg_write_a_valid_email))
        val cleanPhone = validText(phone, message(R.string.msg_write_a_test_phone), 30)
        if (!PHONE.matches(cleanPhone) || cleanPhone.count { it.isDigit() } !in 7..15) {
            throw BankException(message(R.string.msg_write_a_valid_telephone_number_of_to_digits))
        }
        commit(state.copy(profile = Profile(cleanName, cleanEmail, cleanPhone)))
    }

    @Synchronized
    fun reset(): BankState {
        commit(DemoFixtures.state())
        return state.detached()
    }

    private fun load(): BankState {
        val stored = try {
            persistence.read()
        } catch (cause: Exception) {
            throw BankException(message(R.string.msg_the_saved_test_data_could_not_be_read_try), cause)
        }
        if (stored == null) {
            val initial = DemoFixtures.state()
            persist(initial)
            return initial
        }
        return try {
            json.decodeFromString<BankState>(stored).also(::validateStoredState)
        } catch (cause: Exception) {
            throw BankException(message(R.string.msg_the_saved_test_data_is_corrupted_reset_the_demo), cause)
        }
    }

    private fun commit(next: BankState) {
        validateStoredState(next)
        persist(next)
        state = next
    }

    private fun persist(next: BankState) {
        try {
            persistence.write(json.encodeToString(next))
        } catch (cause: Exception) {
            throw BankException(message(R.string.msg_changes_could_not_be_saved_the_operation_was_not), cause)
        }
    }

    private fun account(id: String): Account = state.accounts.find { it.id == id }
        ?: throw BankException(message(R.string.msg_the_selected_account_is_no_longer_available))

    private fun validOperationId(id: String): String {
        val clean = id.trim()
        if (clean.isEmpty() || clean.length > 128) throw BankException(message(R.string.msg_the_operation_does_not_have_a_valid_identifier))
        if (state.transactions.any { it.id == "$clean:debit" || it.id == "$clean:credit" }) {
            if (state.receipts.none { it.id == clean }) throw BankException(message(R.string.msg_the_identifier_for_this_operation_is_already_in_use))
        }
        return clean
    }

    private fun validAmount(amount: Long) {
        if (amount <= 0L) throw BankException(message(R.string.msg_the_amount_must_be_greater_than_zero))
    }

    private fun availableFunds(source: Account, amount: Long) {
        if (amount > source.balanceMinor) throw BankException(message(R.string.msg_insufficient_balance_in_the_source_account))
    }

    private fun matchingCurrency(source: Currency, destination: Currency) {
        if (source != destination) throw BankException(message(R.string.msg_select_an_account_and_destination_in_the_same_currency))
    }

    private fun validNote(note: String): String {
        if (note.length > 200) throw BankException(message(R.string.msg_the_concept_can_have_up_to_characters))
        if (note.any { it.isISOControl() }) throw BankException(message(R.string.msg_the_concept_contains_invalid_characters))
        return note.trim()
    }

    private fun validText(value: String, blankMessage: CharSequence, maximum: Int): String {
        val clean = value.trim()
        if (clean.isEmpty()) throw BankException(blankMessage)
        if (clean.length > maximum || clean.any { it.isISOControl() }) throw BankException(message(R.string.msg_the_entered_text_is_too_long_or_contains_invalid))
        return clean
    }

    private fun checkedAdd(first: Long, second: Long, message: CharSequence): Long = try {
        Math.addExact(first, second)
    } catch (cause: ArithmeticException) {
        throw BankException(message, cause)
    }

    private fun newReference(): String = "PRUEBA-${UUID.randomUUID().toString().replace("-", "").uppercase()}"

    private fun demoDetail(destination: String, note: String): String = listOf(destination, note, "Operación de prueba").filter { it.isNotBlank() }.joinToString(" · ")

    private fun BankState.detached(): BankState = copy(
        accounts = accounts.toList(), transactions = transactions.toList(), beneficiaries = beneficiaries.toList(),
        cards = cards.toList(), bills = bills.toList(), receipts = receipts.toList(),
    )

    private fun validateStoredState(value: BankState) {
        fun invalidUnless(condition: Boolean) {
            if (!condition) throw BankException(message(R.string.msg_the_test_data_contains_an_invalid_record))
        }
        fun unique(ids: List<String>) {
            invalidUnless(ids.all { it.isNotBlank() } && ids.toSet().size == ids.size)
        }
        unique(value.accounts.map { it.id })
        unique(value.transactions.map { it.id })
        unique(value.beneficiaries.map { it.id })
        unique(value.cards.map { it.id })
        unique(value.bills.map { it.id })
        unique(value.receipts.map { it.id })
        unique(value.receipts.map { it.reference })
        invalidUnless(value.accounts.isNotEmpty())
        invalidUnless(value.accounts.map { it.number }.toSet().size == value.accounts.size)
        value.accounts.forEach { invalidUnless(it.balanceMinor >= 0L && ACCOUNT_NUMBER.matches(it.number) && it.name.isNotBlank()) }
        value.transactions.forEach {
            invalidUnless(value.accounts.any { account -> account.id == it.accountId } && it.amountMinor != 0L && it.amountMinor != Long.MIN_VALUE && it.timestamp >= 0L && it.title.isNotBlank() && it.reference.isNotBlank())
            invalidUnless(it.kind != TransactionKind.CREDIT || it.amountMinor > 0L)
            invalidUnless(it.kind != TransactionKind.PAYMENT || it.amountMinor < 0L)
        }
        value.beneficiaries.forEach { invalidUnless(it.name.isNotBlank() && it.bank.isNotBlank() && ACCOUNT_NUMBER.matches(it.accountNumber)) }
        invalidUnless(value.beneficiaries.map { "${it.bank.lowercase()}|${it.accountNumber}" }.toSet().size == value.beneficiaries.size)
        value.cards.forEach {
            invalidUnless(it.name.isNotBlank() && it.number.all(Char::isDigit) && it.number.length in 12..19 && it.limitMinor > 0L && it.outstandingMinor in 0..it.limitMinor && it.minimumMinor in 0..it.outstandingMinor && it.dueDate.isNotBlank())
        }
        value.bills.forEach { invalidUnless(it.name.isNotBlank() && it.contract.isNotBlank() && it.amountMinor >= 0L && (it.paid == (it.amountMinor == 0L))) }
        value.receipts.forEach { receipt ->
            val account = value.accounts.find { it.id == receipt.sourceAccountId }
            invalidUnless(account != null && account.currency == receipt.currency && receipt.amountMinor > 0L && receipt.feeMinor >= 0L && receipt.timestamp >= 0L && receipt.reference.isNotBlank() && receipt.title.isNotBlank() && receipt.destination.isNotBlank())
            invalidUnless(receipt.amountMinor <= Long.MAX_VALUE - receipt.feeMinor)
            val debit = value.transactions.find { it.id == "${receipt.id}:debit" }
            invalidUnless(debit != null && debit.accountId == receipt.sourceAccountId && debit.reference == receipt.reference && debit.timestamp == receipt.timestamp && debit.amountMinor == -(receipt.amountMinor + receipt.feeMinor))
            val credit = value.transactions.find { it.id == "${receipt.id}:credit" }
            if (receipt.title == "Entre mis cuentas") {
                val target = value.accounts.find { it.id == credit?.accountId }
                invalidUnless(debit?.kind == TransactionKind.TRANSFER && receipt.feeMinor == 0L && credit != null && target != null && target.id != receipt.sourceAccountId && target.currency == receipt.currency && credit.kind == TransactionKind.TRANSFER && credit.reference == receipt.reference && credit.timestamp == receipt.timestamp && credit.amountMinor == receipt.amountMinor)
            } else {
                invalidUnless(credit == null && (debit?.kind == TransactionKind.PAYMENT || debit?.kind == TransactionKind.TRANSFER))
            }
        }
        invalidUnless(value.profile.name.isNotBlank() && EMAIL.matches(value.profile.email) && PHONE.matches(value.profile.phone) && value.profile.phone.count(Char::isDigit) in 7..15)
    }

    private companion object {
        val ACCOUNT_NUMBER = Regex("^[0-9]{6,34}$")
        val EMAIL = Regex("^[^\\s@]+@[^\\s@]+\\.[^\\s@]+$")
        val PHONE = Regex("^[+0-9() .-]+$")
    }
}
