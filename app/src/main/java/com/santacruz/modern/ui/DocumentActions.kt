package com.santacruz.modern.ui

import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.OpenInNew
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.Print
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.santacruz.modern.R
import com.santacruz.modern.i18n.message

/** One document toolbar: the visual order is also the keyboard/TalkBack order. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun DocumentActions(
    tagPrefix: String, enabled: Boolean,
    onShare: () -> Unit, onPrint: () -> Unit, onDownload: () -> Unit, onOpen: () -> Unit,
    modifier: Modifier = Modifier,
) {
    data class Action(val label: Int, val icon: ImageVector, val tag: String, val click: () -> Unit)
    val actions = listOf(
        Action(R.string.document_share, Icons.Outlined.Share, "share", onShare),
        Action(R.string.document_print, Icons.Outlined.Print, "print", onPrint),
        Action(R.string.document_download, Icons.Outlined.Download, "save", onDownload),
        Action(R.string.document_open, Icons.AutoMirrored.Outlined.OpenInNew, "open", onOpen),
    )
    Row(modifier.fillMaxWidth().testTag("$tagPrefix-actions"), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        actions.forEach { action ->
            Box(Modifier.weight(1f)) {
                TooltipBox(
                    positionProvider = TooltipDefaults.rememberPlainTooltipPositionProvider(),
                    tooltip = { PlainTooltip { LocalizedText(message(action.label)) } },
                    state = rememberTooltipState(),
                ) {
                    FilledTonalButton(onClick = action.click, enabled = enabled,
                        shape = MaterialTheme.shapes.medium, contentPadding = PaddingValues(0.dp),
                        colors = ButtonDefaults.filledTonalButtonColors(
                            containerColor = MaterialTheme.colorScheme.primaryContainer,
                            contentColor = MaterialTheme.colorScheme.onPrimaryContainer),
                        modifier = Modifier.fillMaxWidth().heightIn(min = 64.dp).testTag("$tagPrefix-${action.tag}")) {
                        LocalizedIcon(action.icon, message(action.label), Modifier.size(28.dp))
                    }
                }
            }
        }
    }
}
