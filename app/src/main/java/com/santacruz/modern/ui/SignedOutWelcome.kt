package com.santacruz.modern.ui

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import com.santacruz.modern.R
import com.santacruz.modern.i18n.*

/** Passive signed-out copy: no requests, credentials, biometrics or navigation. */
@Composable
internal fun SignedOutWelcome() {
    Surface(color = MaterialTheme.colorScheme.surfaceVariant, shape = RoundedCornerShape(16.dp),
        modifier = Modifier.fillMaxWidth().testTag("live-welcome")) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            LocalizedText(message(R.string.ux_welcome_bank), color = Teal, style = MaterialTheme.typography.labelLarge)
            LocalizedText(message(R.string.ux_welcome_headline), color = Forest,
                style = MaterialTheme.typography.titleLarge,
                modifier = Modifier.testTag("live-welcome-headline").semantics { heading() })
            LocalizedText(message(R.string.ux_welcome_tagline), color = Muted,
                style = MaterialTheme.typography.bodyMedium)
        }
    }
}

@Composable
internal fun SignedOutSupportingText() {
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        LocalizedText(message(R.string.ux_welcome_digital_title), color = Forest,
            style = MaterialTheme.typography.labelLarge, modifier = Modifier.semantics { heading() })
        LocalizedText(message(R.string.ux_welcome_digital_body), color = Muted,
            style = MaterialTheme.typography.bodySmall)
        Spacer(Modifier.height(10.dp))
        LocalizedText(message(R.string.msg_independent_application_of_banco_santa_cruz_the_bank_may),
            style = MaterialTheme.typography.bodySmall, color = Muted)
    }
}

/** The host supplies the viewport minimum height, with the list's padding removed.
 * Measure natural heights once, center the whole action group, and constrain that
 * position by the space each neighbouring region actually needs. Overflow grows
 * the item normally so the existing lazy list can scroll without scaling text.
 */
@Composable
internal fun SignedOutHomeRegions(
    modifier: Modifier = Modifier,
    actions: @Composable () -> Unit,
    supporting: @Composable () -> Unit,
) {
    Layout(modifier = modifier.testTag("live-home-regions"), content = {
        SignedOutWelcome()
        Column(Modifier.fillMaxWidth().testTag("live-home-actions"), verticalArrangement = Arrangement.spacedBy(8.dp)) { actions() }
        Column(Modifier.fillMaxWidth().testTag("live-home-supporting"), verticalArrangement = Arrangement.spacedBy(16.dp)) { supporting() }
    }) { measurables, constraints ->
        val regions = measurables.map { it.measure(constraints.copy(minHeight = 0, maxHeight = Constraints.Infinity)) }
        val (welcome, controls, support) = regions
        val gap = 24.dp.roundToPx()
        val height = maxOf(constraints.minHeight, regions.sumOf { it.height } + gap * 2)
        val controlsY = ((height - controls.height) / 2).coerceIn(
            welcome.height + gap, height - support.height - gap - controls.height)
        layout(constraints.maxWidth, height) {
            welcome.placeRelative(0, 0)
            controls.placeRelative(0, controlsY)
            support.placeRelative(0, height - support.height)
        }
    }
}
