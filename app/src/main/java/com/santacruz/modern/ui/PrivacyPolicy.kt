package com.santacruz.modern.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.*
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import com.santacruz.modern.R
import com.santacruz.modern.i18n.*

/** Available offline before authentication and from Settings. No bank requests. */
@Composable
fun PrivacyPolicyScreen(onBack: () -> Unit) {
    BackHandler(onBack = onBack)
    Box(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding()) {
        Page(message(R.string.privacy_policy_title), onBack = onBack) {
            LocalizedText(message(R.string.privacy_policy_body), Modifier.testTag("privacy-policy-body"), style = MaterialTheme.typography.bodyLarge)
        }
    }
}
