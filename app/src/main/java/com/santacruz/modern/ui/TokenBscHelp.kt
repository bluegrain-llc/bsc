package com.santacruz.modern.ui

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.Alignment
import com.santacruz.modern.R
import com.santacruz.modern.i18n.*
import com.santacruz.modern.security.TokenAccount
import com.santacruz.modern.security.TokenPhase
import com.santacruz.modern.security.TokenRecord
import java.util.concurrent.CancellationException

internal val LocalNativeTokenRevision = staticCompositionLocalOf { 0 }
internal val LocalNativeTokenManageAction = staticCompositionLocalOf<(() -> Unit)?> { null }
internal val LocalTokenStore = staticCompositionLocalOf<com.santacruz.modern.security.TokenStore?> { null }

internal enum class TokenPresence { CHECKING, ABSENT, ACTIVE, PENDING, RECOVERY, UNAVAILABLE }
internal val LocalTokenPresence = staticCompositionLocalOf { TokenPresence.ABSENT }

/** Presentation only. The bank client still independently checks account/device binding for use. */
internal fun tokenPresence(readRecord: () -> TokenRecord?): TokenPresence = try {
    val record = readRecord()
    when (record?.phase) {
        null -> TokenPresence.ABSENT
        TokenPhase.ACTIVE -> if (record.parameters != null) TokenPresence.ACTIVE else TokenPresence.UNAVAILABLE
        TokenPhase.PROOF, TokenPhase.READY -> TokenPresence.PENDING
        else -> TokenPresence.RECOVERY
    }
} catch (cancelled: CancellationException) { throw cancelled }
catch (_: Exception) { TokenPresence.UNAVAILABLE }

enum class TokenNoticeStatus { GUIDANCE, READY, NEEDS_ATTENTION, UNAVAILABLE }

/** Local enrollment status; session failures propagate, while other failed reads do not imply absence. */
internal fun tokenNoticeStatus(authenticated: Boolean, owner: () -> TokenAccount?, readRecord: () -> TokenRecord?): TokenNoticeStatus {
    if (!authenticated) return TokenNoticeStatus.GUIDANCE
    return try {
        val account = owner() ?: return TokenNoticeStatus.UNAVAILABLE
        val record = readRecord()
        if (record?.phase == TokenPhase.ACTIVE && record.parameters == null) TokenNoticeStatus.UNAVAILABLE
        else if (record?.phase == TokenPhase.ACTIVE && record.account.matches(account)) TokenNoticeStatus.READY
        else TokenNoticeStatus.NEEDS_ATTENTION
    } catch (cancellation: CancellationException) {
        throw cancellation
    } catch (failure: com.santacruz.modern.network.BankApiException) {
        if (failure.code in setOf("SESSION_EXPIRED", "SESSION_CLOSED", "LOGIN_REQUIRED")) throw failure
        TokenNoticeStatus.UNAVAILABLE
    } catch (_: Exception) {
        TokenNoticeStatus.UNAVAILABLE
    }
}

/** Full guidance in Settings/help; compact home status retains the original notice on expansion. */
@Composable
fun TokenBscNotice(compact: Boolean = false, status: TokenNoticeStatus = TokenNoticeStatus.GUIDANCE, homeAction: Boolean = false) {
    val presence = LocalTokenPresence.current
    if (presence in setOf(TokenPresence.ACTIVE, TokenPresence.CHECKING) || status == TokenNoticeStatus.READY) return
    if (!compact) {
        Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            LocalizedText(message(R.string.token_bsc_notice), style = MaterialTheme.typography.bodyMedium)
            TokenBscHelpButton()
        }
        return
    }
    var expanded by remember { mutableStateOf(false) }
    val expansionState = localized(message(if (expanded) R.string.ux_expanded else R.string.ux_collapsed))
    Surface(Modifier.fillMaxWidth().testTag("token-bsc-notice"), shape = RoundedCornerShape(16.dp),
        border = if (homeAction) BorderStroke(1.dp, Teal.copy(alpha = 0.25f)) else null,
        color = if (homeAction || status == TokenNoticeStatus.NEEDS_ATTENTION) Lime else MaterialTheme.colorScheme.surfaceContainerLow) {
        Column(Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                if (homeAction) {
                    TokenBscHelpButton(modifier = Modifier.weight(1f), status = status)
                } else {
                    LocalizedText(message(when (status) {
                        TokenNoticeStatus.GUIDANCE -> R.string.token_bsc_title
                        TokenNoticeStatus.READY -> R.string.ux_token_ready
                        TokenNoticeStatus.NEEDS_ATTENTION -> R.string.ux_token_attention
                        TokenNoticeStatus.UNAVAILABLE -> R.string.ux_token_status_unavailable
                    }), style = MaterialTheme.typography.labelLarge, modifier = Modifier.weight(1f).testTag("token-bsc-status"), color = Forest)
                }
                IconButton(onClick = { expanded = !expanded }, modifier = Modifier.then(if (homeAction) Modifier.sizeIn(minWidth = 48.dp, minHeight = 48.dp) else Modifier).testTag("token-bsc-notice-expand").semantics { stateDescription = expansionState }) {
                    LocalizedIcon(if (expanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                        message(R.string.token_bsc_notice))
                }
            }
            LocalizedText(message(when (presence) {
                TokenPresence.PENDING -> R.string.nt_not_active
                TokenPresence.RECOVERY -> R.string.nt_state_uncertain
                TokenPresence.UNAVAILABLE -> R.string.ux_token_status_unavailable
                else -> if (status == TokenNoticeStatus.UNAVAILABLE) R.string.ux_token_status_unavailable else R.string.nt_not_active
            }), style = MaterialTheme.typography.bodySmall)
            if (expanded) LocalizedText(message(R.string.token_bsc_notice), style = MaterialTheme.typography.bodySmall)
            if (!homeAction) TokenBscHelpButton()
        }
    }
}

@Composable
fun TokenBscHelpButton(enabled: Boolean = true, modifier: Modifier = Modifier, status: TokenNoticeStatus? = null) {
    val presence = LocalTokenPresence.current
    if (presence in setOf(TokenPresence.ACTIVE, TokenPresence.CHECKING) || status == TokenNoticeStatus.READY) return
    var open by remember { mutableStateOf(false) }
    val openNative = LocalNativeTokenAction.current
    val actionLabel = message(when (presence) {
        TokenPresence.PENDING -> R.string.nt_finish_setup
        TokenPresence.RECOVERY, TokenPresence.UNAVAILABLE -> R.string.nt_review_state
        else -> R.string.token_bsc_help
    })
    TextButton(onClick = { if (openNative != null) openNative() else { open = true } }, enabled = enabled,
        modifier = modifier.heightIn(min = 48.dp).testTag("token-bsc-help")) {
        if (status != null) {
            Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                LocalizedText(message(when (status) {
                    TokenNoticeStatus.GUIDANCE -> R.string.token_bsc_title
                    TokenNoticeStatus.READY -> R.string.ux_token_ready
                    TokenNoticeStatus.NEEDS_ATTENTION -> R.string.ux_token_attention
                    TokenNoticeStatus.UNAVAILABLE -> R.string.ux_token_status_unavailable
                }), style = MaterialTheme.typography.labelLarge, modifier = Modifier.testTag("token-bsc-status"), color = Forest)
                LocalizedText(actionLabel, style = MaterialTheme.typography.bodySmall, color = Teal)
            }
        } else LocalizedText(actionLabel)
    }
    if (open) AlertDialog(
        onDismissRequest = { open = false },
        title = { LocalizedText(message(R.string.token_bsc_title)) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()).testTag("token-bsc-guidance"),
                verticalArrangement = Arrangement.spacedBy(16.dp)) {
                LocalizedText(message(R.string.token_bsc_notice))
                LocalizedText(message(R.string.token_bsc_activation))
                LocalizedText(message(R.string.token_bsc_code_help))
            }
        },
        confirmButton = {
            TextButton(onClick = { open = false; openNative?.invoke() }, enabled = openNative != null, modifier = Modifier.testTag("token-bsc-open-native")) {
                LocalizedText(message(R.string.nt_manage))
            }
        },
        dismissButton = { TextButton(onClick = { open = false }) { LocalizedText(message(R.string.msg_back)) } },
    )
}

/** Token settings are the only persistent active-token surface; no setup advertising after activation. */
@Composable
internal fun TokenBscSettings(showHelp: Boolean = true) {
    val presence = LocalTokenPresence.current
    val manage = LocalNativeTokenManageAction.current
    Column(Modifier.fillMaxWidth().testTag("token-settings"), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        LocalizedText(message(R.string.token_bsc_title), style = MaterialTheme.typography.titleMedium)
        when (presence) {
            TokenPresence.ACTIVE -> {
                LocalizedText(message(R.string.nt_active), Modifier.testTag("token-settings-active"), color = Forest)
                TextButton(onClick = { manage?.invoke() }, enabled = manage != null,
                    modifier = Modifier.heightIn(min = 48.dp).testTag("token-settings-revoke")) {
                    LocalizedText(message(R.string.nt_disable), color = MaterialTheme.colorScheme.error)
                }
            }
            TokenPresence.CHECKING -> LocalizedText(message(R.string.nt_loading))
            else -> {
                LocalizedText(message(when (presence) {
                    TokenPresence.UNAVAILABLE -> R.string.ux_token_status_unavailable
                    TokenPresence.RECOVERY -> R.string.nt_state_uncertain
                    else -> R.string.nt_not_active
                }), Modifier.testTag("token-settings-inactive"))
                if (showHelp) TokenBscHelpButton()
            }
        }
    }
}
