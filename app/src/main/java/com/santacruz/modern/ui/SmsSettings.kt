package com.santacruz.modern.ui

import com.santacruz.modern.R
import com.santacruz.modern.i18n.*
import android.content.Context
import android.content.SharedPreferences
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.platform.LocalContext

class SmsAccessSettings(context: Context) {
    private val app = context.applicationContext
    private val preferences = app.getSharedPreferences("santacruz_sms_settings", Context.MODE_PRIVATE)
    fun assistanceEnabled(): Boolean = preferences.getBoolean("sms_assistance", false)
    fun assistanceChosen(): Boolean = preferences.contains("sms_assistance")
    fun setAssistanceEnabled(enabled: Boolean) {
        check(preferences.edit().putBoolean("sms_assistance", enabled).apply { if (enabled) putString("verification_medium", "SMS") }.commit())
    }
    fun preferredMedium(): String? = preferences.getString("verification_medium", null)?.takeIf { it in setOf("SMS", "EMAIL") }
    fun setPreferredMedium(value: String?) {
        require(value == null || value in setOf("SMS", "EMAIL"))
        check(preferences.edit().apply { if (value == null) remove("verification_medium") else putString("verification_medium", value) }.commit())
    }
    fun observe(listener: SharedPreferences.OnSharedPreferenceChangeListener) = preferences.registerOnSharedPreferenceChangeListener(listener)
    fun stopObserving(listener: SharedPreferences.OnSharedPreferenceChangeListener) = preferences.unregisterOnSharedPreferenceChangeListener(listener)
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SmsSettingsScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val settings = remember { SmsAccessSettings(context) }
    var preferred by remember { mutableStateOf(settings.preferredMedium()) }
    var assistance by remember { mutableStateOf(settings.assistanceEnabled()) }
    var privacy by remember { mutableStateOf(false) }
    if (privacy) { PrivacyPolicyScreen { privacy = false }; return }
    Box(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding()) {
        Page(message(R.string.msg_settings), message(R.string.msg_banco_santa_cruz_codes), onBack) {
            LanguageSetting()
            TokenBscSettings()
            LocalizedText(message(R.string.sms_autofill_title), style = MaterialTheme.typography.titleMedium)
            LocalizedText(message(R.string.sms_autofill_help))
            Row(Modifier.fillMaxWidth(), verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                LocalizedText(message(R.string.sms_assistance_enable), modifier = Modifier.weight(1f))
                Switch(assistance, { settings.setAssistanceEnabled(it); assistance = it; preferred = settings.preferredMedium() }, modifier = Modifier.testTag("sms-assistance-switch"))
            }
            LocalizedText(message(R.string.msg_code_delivery), style = MaterialTheme.typography.titleMedium)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(null to message(R.string.msg_ask), "SMS" to "SMS", "EMAIL" to message(R.string.msg_email_81e1b)).forEach { (value, label) ->
                    FilterChip(selected = preferred == value, onClick = { settings.setPreferredMedium(value); preferred = value }, label = { LocalizedText(label) })
                }
            }
            LocalizedText(message(R.string.msg_we_will_use_your_choice_when_the_bank_offers), color = Muted)
            TextButton(onClick = { privacy = true }, modifier = Modifier.testTag("privacy-open-settings")) { LocalizedText(message(R.string.privacy_policy_title)) }
        }
    }
}


@Composable
fun FirstSmsAccess(onChosen: () -> Unit) {
    val context = LocalContext.current
    val settings = remember { SmsAccessSettings(context) }
    Box(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding()) {
        Page(message(R.string.sms_autofill_title), message(R.string.sms_first_access)) {
            LocalizedText(message(R.string.sms_autofill_help))
            LargeButton(message(R.string.sms_assistance_enable), { settings.setAssistanceEnabled(true); onChosen() }, Modifier.testTag("sms-assistance-enable"))
            OutlinedButton(onClick = { settings.setAssistanceEnabled(false); onChosen() }, modifier = Modifier.fillMaxWidth().testTag("sms-assistance-skip")) {
                LocalizedText(message(R.string.sms_assistance_manual))
            }
        }
    }
}
