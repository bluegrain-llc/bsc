package com.santacruz.modern.ui

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.PhoneAndroid
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.santacruz.modern.R
import com.santacruz.modern.i18n.*

/** Passive signed-out copy: no requests, credentials, biometrics or navigation. */
@Composable
internal fun SignedOutWelcome() {
    Column(Modifier.fillMaxWidth().testTag("live-welcome"), verticalArrangement = Arrangement.spacedBy(20.dp)) {
        Surface(color = Forest, shape = RoundedCornerShape(24.dp), modifier = Modifier.fillMaxWidth()) {
            Column(Modifier.padding(24.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                LocalizedText(message(R.string.ux_welcome_bank), color = Lime, style = MaterialTheme.typography.labelLarge)
                LocalizedText(message(R.string.ux_welcome_headline), color = Color.White,
                    style = MaterialTheme.typography.headlineLarge,
                    modifier = Modifier.testTag("live-welcome-headline").semantics { heading() })
                LocalizedText(message(R.string.ux_welcome_tagline), color = Color.White,
                    style = MaterialTheme.typography.bodyLarge)
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            Icon(Icons.Default.PhoneAndroid, contentDescription = null, tint = Teal, modifier = Modifier.size(26.dp))
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                LocalizedText(message(R.string.ux_welcome_digital_title), color = Forest,
                    style = MaterialTheme.typography.titleMedium, modifier = Modifier.semantics { heading() })
                LocalizedText(message(R.string.ux_welcome_digital_body), color = Muted,
                    style = MaterialTheme.typography.bodyMedium)
            }
        }
    }
}
