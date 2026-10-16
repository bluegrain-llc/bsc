package com.santacruz.modern.i18n

import com.santacruz.modern.R

/** Presentation of legacy fictional journal text; saved records and CSV remain stable.
 * Never apply this mapping to bank-supplied or user-authored names and descriptions. */
fun demoText(value: String): CharSequence = when (value.lowercase(java.util.Locale.ROOT)) {
    "ahorro en pesos" -> message(R.string.demo_savings_pesos)
    "cuenta corriente" -> message(R.string.demo_current_account)
    "ahorro en dólares" -> message(R.string.demo_savings_dollars)
    "ingreso de nómina" -> message(R.string.demo_salary)
    "empresa de ejemplo · ingreso ficticio" -> message(R.string.demo_company_credit)
    "compra de supermercado" -> message(R.string.demo_groceries)
    "comercio de ejemplo · pago ficticio" -> message(R.string.demo_merchant_payment)
    "a cuenta corriente · transferencia ficticia" -> message(R.string.demo_to_current)
    "desde ahorro en pesos · transferencia ficticia" -> message(R.string.demo_from_savings)
    "pago de tarjeta" -> message(R.string.demo_card_payment)
    "tarjeta de ejemplo · pago ficticio" -> message(R.string.demo_card_demo_payment)
    "ingreso en dólares" -> message(R.string.demo_dollar_credit)
    "remesa de ejemplo · ingreso ficticio" -> message(R.string.demo_remittance_credit)
    "pago de internet" -> message(R.string.demo_internet_payment)
    "servicio de ejemplo · pago ficticio" -> message(R.string.demo_service_payment)
    "pago de restaurante" -> message(R.string.demo_restaurant_payment)
    "depósito recibido" -> message(R.string.demo_deposit_received)
    "depósito de ejemplo · ingreso ficticio" -> message(R.string.demo_sample_deposit)
    "transferencia en dólares" -> message(R.string.demo_dollar_transfer)
    "electricidad" -> message(R.string.demo_electricity)
    "energía" -> message(R.string.demo_energy)
    "telecomunicaciones" -> message(R.string.demo_telecoms)
    "agua" -> message(R.string.demo_water)
    "transferencia ficticia" -> message(R.string.demo_demo_transfer)
    "operación de prueba" -> message(R.string.demo_demo_operation)
    "crédito" -> message(R.string.demo_credit_card)
    "débito" -> message(R.string.demo_debit_card)
    "entre mis cuentas" -> message(R.string.msg_among_my_accounts)
    else -> when {
        value.startsWith("Transferencia a ") -> message(R.string.demo_transfer_to, value.removePrefix("Transferencia a "))
        value.startsWith("Pago de ") -> message(R.string.demo_payment_of, demoText(value.removePrefix("Pago de ")))
        value.endsWith(" · Operación de prueba") -> joinedText(
            value.removeSuffix(" · Operación de prueba"), " · ", message(R.string.demo_demo_operation))
        else -> value
    }
}
