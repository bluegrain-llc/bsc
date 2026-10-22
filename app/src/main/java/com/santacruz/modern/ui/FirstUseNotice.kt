package com.santacruz.modern.ui

import com.santacruz.modern.R
import com.santacruz.modern.i18n.*
import android.content.Context
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Info
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp

class TermsAcceptanceStore(context: Context) {
    private val preferences = context.applicationContext.getSharedPreferences("santacruz_terms", Context.MODE_PRIVATE)
    fun hasAccepted(): Boolean = preferences.getString("accepted_version", null) == VERSION
    fun accept(): Boolean = preferences.edit().putString("accepted_version", VERSION).commit()
    companion object { const val VERSION = "2026-10-22.2" }
}

private val termsSections = listOf(
    message(R.string.msg_a_standalone_application) to message(R.string.msg_santa_cruz_modern_is_an_application_created_by_an),
    message(R.string.msg_purpose_and_availability) to message(R.string.msg_the_developer_has_dedicated_his_best_effort_to_creating),
    message(R.string.msg_responsible_use_and_operations) to message(R.string.msg_use_the_application_only_lawfully_and_with_accounts_that),
    message(R.string.msg_your_access_and_your_data) to message(R.string.msg_protect_your_device_username_password_and_bank_codes_remember),
    message(R.string.token_bsc_title) to message(R.string.nt_terms),
    message(R.string.st_title) to message(R.string.st_terms),
    message(R.string.msg_liability_and_legal_limits) to message(R.string.msg_to_the_maximum_extent_permitted_by_applicable_law_the),
    message(R.string.msg_contact_comments_and_changes) to message(R.string.msg_responsible_for_this_application_its_independent_developer_contact_for),
    message(R.string.msg_acceptance_and_legislation) to message(R.string.msg_by_checking_the_acceptance_box_and_clicking_continue_you)
)

@Composable
fun FirstUseNotice(onAccepted: () -> Boolean) {
    var privacyOpen by rememberSaveable { mutableStateOf(false) }
    if (privacyOpen) { PrivacyPolicyScreen { privacyOpen = false }; return }
    var termsOpen by rememberSaveable { mutableStateOf(false) }
    var termsOpened by rememberSaveable { mutableStateOf(false) }
    var agreed by rememberSaveable { mutableStateOf(false) }
    var error by remember { mutableStateOf<CharSequence?>(null) }
    Box(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding()) {
        if (termsOpen) {
            BackHandler { termsOpen = false }
            Page(message(R.string.msg_terms_and_conditions), message(R.string.msg_santa_cruz_modern_standalone_application), { termsOpen = false }) {
                termsSections.forEach { (title, body) ->
                    LocalizedText(title, style = MaterialTheme.typography.titleLarge)
                    LocalizedText(body, style = MaterialTheme.typography.bodyLarge)
                }
                LargeButton(message(R.string.msg_return_to_notice), { termsOpen = false }, Modifier.testTag("terms-return"))
            }
        } else {
            Page(message(R.string.msg_this_is_not_an_official_bank_app), message(R.string.msg_before_you_start)) {
                LanguageSetting()
                LocalizedIcon(Icons.Default.Info, null, Modifier.size(48.dp), tint = Forest)
                LocalizedText(message(R.string.msg_it_was_created_by_a_single_developer_who_wanted),
                    style = MaterialTheme.typography.bodyLarge)
                LocalizedText(message(R.string.msg_i_have_put_my_best_effort_into_offering_a),
                    style = MaterialTheme.typography.bodyLarge)
                LocalizedText(message(R.string.msg_is_something_missing_share_your_suggestions_in_a_review),
                    style = MaterialTheme.typography.bodyLarge)
                OutlinedButton(onClick = { termsOpened = true; termsOpen = true },
                    modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp).testTag("terms-open")) {
                    LocalizedText(message(R.string.msg_read_terms_and_conditions))
                }
                TextButton(onClick = { privacyOpen = true }, modifier = Modifier.testTag("privacy-open-notice")) { LocalizedText(message(R.string.privacy_policy_title)) }
                Row {
                    Checkbox(checked = agreed, onCheckedChange = { agreed = it }, enabled = termsOpened,
                        modifier = Modifier.testTag("terms-agree"))
                    LocalizedText(message(R.string.msg_i_have_read_and_accept_the_terms_and_conditions), modifier = Modifier.weight(1f).padding(top = 12.dp))
                }
                ErrorBanner(error)
                LargeButton(message(R.string.msg_continue), {
                    if (!onAccepted()) error = message(R.string.msg_your_acceptance_could_not_be_saved_try_again)
                }, Modifier.testTag("terms-continue"), enabled = termsOpened && agreed)
            }
        }
    }
}
