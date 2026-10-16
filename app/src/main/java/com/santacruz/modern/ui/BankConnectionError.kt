package com.santacruz.modern.ui

import com.santacruz.modern.R
import com.santacruz.modern.i18n.*
import java.net.SocketTimeoutException
import java.net.UnknownHostException
import java.security.cert.CertPathValidatorException
import java.security.cert.CertificateExpiredException
import javax.net.ssl.SSLException

/** Only fixed messages and codes: exception messages may contain private request data. */
internal fun bankConnectionError(failure: Exception): CharSequence {
    val causes = generateSequence<Throwable>(failure) { it.cause }.take(16).toList()
    return when {
        causes.any { it is CertificateExpiredException ||
            it is CertPathValidatorException && it.reason == CertPathValidatorException.BasicReason.EXPIRED } ->
            message(R.string.msg_the_bank_s_security_certificate_has_expired_we_cannot)
        causes.any { it is SSLException } ->
            message(R.string.msg_we_were_unable_to_verify_the_secure_connection_with)
        causes.any { it is UnknownHostException } ->
            message(R.string.msg_we_could_not_locate_the_bank_s_server_please)
        causes.any { it is SocketTimeoutException } ->
            message(R.string.msg_the_connection_with_the_bank_took_too_long_please)
        else -> message(R.string.msg_we_could_not_connect_with_the_bank_please_check)
    }
}
