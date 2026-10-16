package com.santacruz.modern.network

import javax.net.ssl.HttpsURLConnection

/** Use Android's trust store, certificate validity checks and hostname verifier. */
internal object BankTls {
    val socketFactory get() = HttpsURLConnection.getDefaultSSLSocketFactory()
}
