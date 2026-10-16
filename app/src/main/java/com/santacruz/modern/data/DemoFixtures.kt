package com.santacruz.modern.data

import java.time.Instant

/** Deterministic fictional fixtures. No record was fetched from a bank or a real customer. */
internal object DemoFixtures {
    fun state(): BankState = BankState(
        accounts = listOf(
            Account("dop-savings", "Ahorro en pesos", "900000001001", Currency.DOP, 18_425_075L),
            Account("dop-current", "Cuenta corriente", "900000001002", Currency.DOP, 4_268_000L),
            Account("usd-savings", "Ahorro en dólares", "900000001003", Currency.USD, 328_050L),
        ),
        transactions = listOf(
            transaction("sample-11", "dop-savings", "Ingreso de nómina", "Empresa de ejemplo · Ingreso ficticio", 8_500_000L, TransactionKind.CREDIT, "2026-10-12T13:00:00Z", "EJEMPLO-011"),
            transaction("sample-10", "dop-savings", "Compra de supermercado", "Comercio de ejemplo · Pago ficticio", -325_075L, TransactionKind.PAYMENT, "2026-10-11T18:20:00Z", "EJEMPLO-010"),
            transaction("sample-09", "dop-savings", "Entre mis cuentas", "A cuenta corriente · Transferencia ficticia", -1_000_000L, TransactionKind.TRANSFER, "2026-10-10T14:00:00Z", "EJEMPLO-009"),
            transaction("sample-08", "dop-current", "Entre mis cuentas", "Desde ahorro en pesos · Transferencia ficticia", 1_000_000L, TransactionKind.TRANSFER, "2026-10-10T14:00:00Z", "EJEMPLO-009"),
            transaction("sample-07", "dop-current", "Pago de tarjeta", "Tarjeta de ejemplo · Pago ficticio", -750_000L, TransactionKind.PAYMENT, "2026-10-09T15:30:00Z", "EJEMPLO-007"),
            transaction("sample-06", "usd-savings", "Ingreso en dólares", "Remesa de ejemplo · Ingreso ficticio", 50_000L, TransactionKind.CREDIT, "2026-10-08T16:00:00Z", "EJEMPLO-006"),
            transaction("sample-05", "dop-savings", "Pago de internet", "Servicio de ejemplo · Pago ficticio", -249_900L, TransactionKind.PAYMENT, "2026-10-07T12:10:00Z", "EJEMPLO-005"),
            transaction("sample-04", "dop-current", "Pago de restaurante", "Comercio de ejemplo · Pago ficticio", -182_000L, TransactionKind.PAYMENT, "2026-10-06T20:20:00Z", "EJEMPLO-004"),
            transaction("sample-03", "dop-savings", "Transferencia a Daniel", "Daniel Demo · Transferencia ficticia", -400_000L, TransactionKind.TRANSFER, "2026-10-05T11:00:00Z", "EJEMPLO-003"),
            transaction("sample-02", "dop-current", "Depósito recibido", "Depósito de ejemplo · Ingreso ficticio", 1_200_000L, TransactionKind.CREDIT, "2026-10-04T14:10:00Z", "EJEMPLO-002"),
            transaction("sample-01", "usd-savings", "Transferencia en dólares", "Elena Demo · Transferencia ficticia", -12_500L, TransactionKind.TRANSFER, "2026-10-03T17:00:00Z", "EJEMPLO-001"),
        ),
        beneficiaries = listOf(
            Beneficiary("beneficiary-daniel", "Daniel Demo", "Banco Santa Cruz", "900000002001", Currency.DOP, BeneficiaryKind.SAME_BANK),
            Beneficiary("beneficiary-luz", "Luz Demo", "Banco Popular Dominicano", "900000002002", Currency.DOP, BeneficiaryKind.OTHER_BANK),
            Beneficiary("beneficiary-elena", "Elena Demo", "Banco Santa Cruz", "900000002003", Currency.USD, BeneficiaryKind.SAME_BANK),
            Beneficiary("beneficiary-carlos", "Carlos Demo", "Banreservas", "900000002004", Currency.DOP, BeneficiaryKind.OTHER_BANK),
        ),
        cards = listOf(
            CreditCard("card-dop", "Visa Platinum", "4000000000001234", Currency.DOP, 15_000_000L, 1_875_025L, 187_503L, "2026-10-25"),
            CreditCard("card-usd", "Mastercard Gold", "5000000000005678", Currency.USD, 500_000L, 34_250L, 2_500L, "2026-10-28"),
        ),
        bills = listOf(
            Bill("bill-energy", "Electricidad", "DEMO-801245", "Energía", 235_075L, Currency.DOP, false),
            Bill("bill-internet", "Internet", "DEMO-901123", "Telecomunicaciones", 189_900L, Currency.DOP, false),
            Bill("bill-water", "Agua", "DEMO-501009", "Agua", 42_500L, Currency.DOP, false),
        ),
        receipts = emptyList(),
        profile = Profile("Mariana Demo", "mariana@example.test", "+1 809 555 0100"),
    )

    private fun transaction(
        id: String,
        accountId: String,
        title: String,
        detail: String,
        amountMinor: Long,
        kind: TransactionKind,
        time: String,
        reference: String,
    ) = Transaction(id, accountId, title, detail, amountMinor, kind, Instant.parse(time).toEpochMilli(), reference)
}
