package com.santacruz.modern.data

import kotlinx.serialization.Serializable

@Serializable
enum class Currency { DOP, USD }

@Serializable
enum class TransactionKind { CREDIT, TRANSFER, PAYMENT }

@Serializable
enum class BeneficiaryKind { SAME_BANK, OTHER_BANK }

@Serializable
data class Account(
    val id: String,
    val name: String,
    val number: String,
    val currency: Currency,
    val balanceMinor: Long,
)

@Serializable
data class Transaction(
    val id: String,
    val accountId: String,
    val title: String,
    val detail: String,
    val amountMinor: Long,
    val kind: TransactionKind,
    val timestamp: Long,
    val reference: String,
)

@Serializable
data class Beneficiary(
    val id: String,
    val name: String,
    val bank: String,
    val accountNumber: String,
    val currency: Currency,
    val kind: BeneficiaryKind,
)

@Serializable
data class CreditCard(
    val id: String,
    val name: String,
    val number: String,
    val currency: Currency,
    val limitMinor: Long,
    val outstandingMinor: Long,
    val minimumMinor: Long,
    val dueDate: String,
)

@Serializable
data class Bill(
    val id: String,
    val name: String,
    val contract: String,
    val category: String,
    val amountMinor: Long,
    val currency: Currency,
    val paid: Boolean,
)

@Serializable
data class Profile(val name: String, val email: String, val phone: String)

@Serializable
data class Receipt(
    val id: String,
    val reference: String,
    val title: String,
    val sourceAccountId: String,
    val destination: String,
    val amountMinor: Long,
    val feeMinor: Long,
    val currency: Currency,
    val timestamp: Long,
    val note: String,
)

@Serializable
data class BankState(
    val accounts: List<Account> = emptyList(),
    val transactions: List<Transaction> = emptyList(),
    val beneficiaries: List<Beneficiary> = emptyList(),
    val cards: List<CreditCard> = emptyList(),
    val bills: List<Bill> = emptyList(),
    val receipts: List<Receipt> = emptyList(),
    val profile: Profile,
)

@Serializable
data class TransferCommand(
    val operationId: String,
    val sourceAccountId: String,
    val destinationAccountId: String? = null,
    val beneficiaryId: String? = null,
    val amountMinor: Long,
    val note: String = "",
)

@Serializable
data class PaymentCommand(
    val operationId: String,
    val sourceAccountId: String,
    val billId: String? = null,
    val cardId: String? = null,
    val amountMinor: Long,
    val note: String = "",
)
