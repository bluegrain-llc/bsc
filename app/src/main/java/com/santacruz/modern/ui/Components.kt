package com.santacruz.modern.ui

import com.santacruz.modern.R
import com.santacruz.modern.i18n.*
import android.content.Context
import android.content.Intent
import android.content.ActivityNotFoundException
import android.net.Uri
import android.widget.Toast
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.outlined.AccountBalance
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.platform.LocalDensity
import com.santacruz.modern.data.*
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

const val BANK_PORTAL = "https://bscenlinea.com.do/onlinebanking/"
const val BANK_RECOVERY = "https://bscenlinea.com.do/onlinebanking/PasswordReset"
const val BANK_WEBSITE = "https://bsc.com.do"

fun openOfficial(context: Context, url: String) {
    try {
        context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
    } catch (_: ActivityNotFoundException) {
        Toast.makeText(context, message(R.string.msg_there_is_no_browser_available_to_open_the_official).resolve(context), Toast.LENGTH_LONG).show()
    } catch (_: SecurityException) {
        Toast.makeText(context, message(R.string.msg_we_could_not_open_the_link_contact_the_bank).resolve(context), Toast.LENGTH_LONG).show()
    }
}

fun shareText(context: Context, title: CharSequence, value: CharSequence, type: String = "text/plain") {
    val intent = Intent(Intent.ACTION_SEND).apply {
        this.type = type
        putExtra(Intent.EXTRA_SUBJECT, title.resolve(context))
        putExtra(Intent.EXTRA_TEXT, value.resolve(context))
    }
    try {
        context.startActivity(Intent.createChooser(intent, title.resolve(context)))
    } catch (_: ActivityNotFoundException) {
        Toast.makeText(context, message(R.string.msg_there_is_no_app_available_to_share).resolve(context), Toast.LENGTH_LONG).show()
    }
}

fun dateText(timestamp: Long, includeTime: Boolean = false): String = Instant.ofEpochMilli(timestamp)
    .atZone(ZoneId.systemDefault()).format(DateTimeFormatter.ofPattern(if (includeTime) "d MMM yyyy · HH:mm" else "d MMM yyyy", DisplayLocale.current))

@Composable
fun BrandMark(modifier: Modifier = Modifier, dark: Boolean = false,
    textStyle: TextStyle = MaterialTheme.typography.titleLarge.copy(lineHeight = 23.sp)) {
    val color = if (dark) BrandOnSurface else BrandSurface
    Row(modifier, verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        LocalizedIcon(Icons.Outlined.AccountBalance, null, tint = color, modifier = Modifier.size(44.dp))
        LocalizedText("Santa Cruz\nModern", style = textStyle, color = color)
    }
}

@Composable
fun StackedBrandMark(modifier: Modifier = Modifier) {
    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        LocalizedIcon(Icons.Outlined.AccountBalance, null, tint = BrandOnSurface, modifier = Modifier.size(56.dp))
        LocalizedText("Santa Cruz\nModern", style = MaterialTheme.typography.headlineLarge.copy(textAlign = androidx.compose.ui.text.style.TextAlign.Center),
            color = BrandOnSurface)
    }
}

@Composable
fun DemoLabel() {
    Row(Modifier.clip(RoundedCornerShape(50)).background(Lime.copy(alpha = .55f)).padding(horizontal = 11.dp, vertical = 5.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
        Box(Modifier.size(5.dp).clip(CircleShape).background(Teal))
        LocalizedText(message(R.string.msg_test_mode), style = MaterialTheme.typography.labelSmall, color = Forest)
    }
}

/** Compact, shared forest chrome; navigation keeps the caller's Back handler. */
@Composable
fun TaskHeader(title: CharSequence, onBack: (() -> Unit)? = null, modifier: Modifier = Modifier, backModifier: Modifier = Modifier,
    titleStyle: TextStyle = MaterialTheme.typography.titleLarge, showBrand: Boolean = false) {
    Surface(color = BrandSurface, contentColor = BrandOnSurface, modifier = modifier.fillMaxWidth()) {
        Column {
            if (showBrand) BrandMark(Modifier.align(Alignment.CenterHorizontally).padding(top = 12.dp, bottom = 8.dp), dark = true)
            Row(Modifier.heightIn(min = 56.dp).padding(horizontal = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                if (onBack != null) IconButton(onClick = onBack, modifier = backModifier) {
                    LocalizedIcon(Icons.AutoMirrored.Filled.ArrowBack, message(R.string.msg_back), Modifier.size(24.dp))
                }
                LocalizedText(title, Modifier.weight(1f).padding(horizontal = 8.dp), style = titleStyle)
            }
        }
    }
}

@Composable
fun ReviewParty(label: CharSequence, value: CharSequence, icon: ImageVector,
    labelStyle: TextStyle = MaterialTheme.typography.bodyLarge,
    valueStyle: TextStyle = MaterialTheme.typography.bodyLarge) {
    Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(48.dp).background(Lime, MaterialTheme.shapes.medium), contentAlignment = Alignment.Center) {
            LocalizedIcon(icon, null, Modifier.size(28.dp), tint = MaterialTheme.colorScheme.onPrimaryContainer)
        }
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            LocalizedText(label, style = labelStyle, fontWeight = FontWeight.Normal, color = Muted)
            LocalizedText(value, style = valueStyle, color = Forest)
        }
    }
}

@Composable
fun ReviewLine(label: CharSequence, value: CharSequence, verticalPadding: Dp = 7.dp,
    emphasized: Boolean = false, valueStyle: TextStyle = MaterialTheme.typography.bodyLarge) {
    val resolvedStyle = if (emphasized) valueStyle.copy(fontWeight = FontWeight.Bold) else valueStyle
    val measurer = rememberTextMeasurer()
    val valueWidth = measurer.measure(localized(value), resolvedStyle, softWrap = false, maxLines = 1).size.width
    val density = LocalDensity.current
    BoxWithConstraints(Modifier.fillMaxWidth().padding(vertical = verticalPadding)) {
        val columnWidth = with(density) { ((maxWidth - 12.dp) * .575f).toPx() }
        // Large text and long money use the whole line; never truncate financial evidence.
        if (maxWidth < 320.dp || density.fontScale > 1.2f || valueWidth > columnWidth) {
            Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                LocalizedText(label, style = MaterialTheme.typography.bodyLarge,
                    fontWeight = if (emphasized) FontWeight.Bold else FontWeight.Normal, color = Muted)
                LocalizedText(value, style = resolvedStyle, color = Forest)
            }
        } else Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            LocalizedText(label, Modifier.weight(.85f), style = MaterialTheme.typography.bodyLarge,
                fontWeight = if (emphasized) FontWeight.Bold else FontWeight.Normal, color = Muted)
            LocalizedText(value, Modifier.weight(1.15f), style = resolvedStyle,
                color = Forest, textAlign = androidx.compose.ui.text.style.TextAlign.End)
        }
    }
}

@Composable
fun SectionTitle(title: CharSequence, action: CharSequence? = null, onAction: (() -> Unit)? = null) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
        LocalizedText(title, style = MaterialTheme.typography.titleLarge, modifier = Modifier.weight(1f))
        if (action != null && onAction != null) TextButton(onClick = onAction) { LocalizedText(action) }
    }
}

@Composable
fun InfoBanner(text: CharSequence, modifier: Modifier = Modifier) {
    Row(modifier.fillMaxWidth().clip(MaterialTheme.shapes.medium).background(MaterialTheme.colorScheme.secondaryContainer).padding(12.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        LocalizedIcon(Icons.Default.Info, null, tint = MaterialTheme.colorScheme.onSecondaryContainer, modifier = Modifier.size(20.dp))
        LocalizedText(text, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSecondaryContainer)
    }
}

@Composable
fun ErrorBanner(text: CharSequence?, onDismiss: (() -> Unit)? = null) {
    if (text != null) {
        Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(MaterialTheme.colorScheme.errorContainer).padding(14.dp),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            LocalizedText(text, color = MaterialTheme.colorScheme.onErrorContainer, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
            if (onDismiss != null) IconButton(onClick = onDismiss) { LocalizedIcon(Icons.Default.Close, message(R.string.msg_close_notice)) }
        }
    }
}

@Composable
fun EmptyState(title: CharSequence, description: CharSequence? = null) {
    Column(Modifier.fillMaxWidth().padding(32.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp)) {
        LocalizedIcon(Icons.Default.Inbox, null, tint = Muted, modifier = Modifier.size(36.dp))
        LocalizedText(title, style = MaterialTheme.typography.titleMedium)
        if (description != null) LocalizedText(description, color = Muted, style = MaterialTheme.typography.bodyMedium)
    }
}

@Composable
fun WalletCard(account: Account, hidden: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val isDollar = account.currency == Currency.USD
    Card(onClick = onClick, modifier = modifier.heightIn(min = 168.dp), shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(containerColor = if (isDollar) MaterialTheme.colorScheme.tertiaryContainer else BrandSurface)) {
        Box(Modifier.fillMaxSize()) {
            val textColor = if (isDollar) MaterialTheme.colorScheme.onTertiaryContainer else BrandOnSurface
            Column(Modifier.fillMaxWidth().padding(22.dp), verticalArrangement = Arrangement.spacedBy(22.dp)) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    LocalizedText(accountDisplayName(account, demo = true), color = textColor, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                    LocalizedText(account.currency.name, color = textColor.copy(alpha = .75f), style = MaterialTheme.typography.labelMedium)
                }
                Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                    LocalizedText(if (hidden) "••••••" else Money.format(account.balanceMinor, account.currency), color = textColor,
                        style = MaterialTheme.typography.headlineMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                        LocalizedText(message(R.string.msg_available_f15a1, account.number.takeLast(4)), color = textColor.copy(alpha = .7f), style = MaterialTheme.typography.bodySmall)
                        LocalizedIcon(Icons.Default.ArrowOutward, null, tint = textColor, modifier = Modifier.size(18.dp))
                    }
                }
            }
        }
    }
}

@Composable
fun QuickAction(label: CharSequence, icon: ImageVector, onClick: () -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true,
    iconSize: Dp = 44.dp, labelStyle: TextStyle? = null) {
    Column(modifier.heightIn(min = 64.dp).clip(MaterialTheme.shapes.medium).clickable(enabled = enabled, onClick = onClick).padding(vertical = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Box(Modifier.size(iconSize).clip(MaterialTheme.shapes.small).background(Lime), contentAlignment = Alignment.Center) {
            LocalizedIcon(icon, null, tint = MaterialTheme.colorScheme.onPrimaryContainer, modifier = Modifier.size(24.dp))
        }
        LocalizedText(label, style = (labelStyle ?: MaterialTheme.typography.labelSmall).copy(textAlign = androidx.compose.ui.text.style.TextAlign.Center), color = Forest)
    }
}

@Composable
fun MovementRow(transaction: Transaction, currency: Currency, hidden: Boolean = false, onClick: () -> Unit) {
    val incoming = transaction.amountMinor > 0
    val icon = when (transaction.kind) { TransactionKind.CREDIT -> Icons.Default.SouthWest; TransactionKind.TRANSFER -> Icons.Default.NorthEast; TransactionKind.PAYMENT -> Icons.Default.ReceiptLong }
    Row(Modifier.fillMaxWidth().clickable(onClick = onClick).padding(vertical = 14.dp), verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Box(Modifier.size(44.dp).clip(MaterialTheme.shapes.medium).background(if (incoming) Lime else MaterialTheme.colorScheme.surfaceVariant), contentAlignment = Alignment.Center) {
            LocalizedIcon(icon, null, tint = Teal, modifier = Modifier.size(20.dp))
        }
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            LocalizedText(demoText(transaction.title), style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
            LocalizedText(dateText(transaction.timestamp), style = MaterialTheme.typography.bodySmall, color = Muted)
        }
        LocalizedText(if (hidden) "••••" else (if (incoming) "+" else "−") + Money.format(kotlin.math.abs(transaction.amountMinor), currency),
            style = MaterialTheme.typography.labelLarge, color = if (incoming) Teal else Forest)
    }
}

/** Consistent optional-detail disclosure with an explicit accessible expansion state. */
@Composable
fun DetailsToggle(text: CharSequence, expanded: Boolean, onClick: () -> Unit,
    modifier: Modifier = Modifier, enabled: Boolean = true) {
    val description = localized(message(if (expanded) R.string.ux_expanded else R.string.ux_collapsed))
    TextButton(onClick = onClick, enabled = enabled,
        modifier = modifier.heightIn(min = 48.dp).semantics { stateDescription = description }) {
        LocalizedText(text)
        Spacer(Modifier.width(8.dp))
        LocalizedIcon(if (expanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore, null)
    }
}

@Composable
fun DetailLine(label: CharSequence, value: CharSequence) {
    Column(Modifier.fillMaxWidth().padding(vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        LocalizedText(label, style = MaterialTheme.typography.bodySmall, color = Muted)
        LocalizedText(value, style = MaterialTheme.typography.bodyLarge, color = Forest)
    }
}

/** A financial total keeps its currency and complete value visible at enlarged text sizes. */
@Composable
fun MoneySummary(label: CharSequence, value: CharSequence, modifier: Modifier = Modifier) {
    Surface(modifier.fillMaxWidth(), shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.primaryContainer,
        contentColor = MaterialTheme.colorScheme.onPrimaryContainer) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            LocalizedText(label, style = MaterialTheme.typography.labelLarge)
            LocalizedText(value, style = MaterialTheme.typography.titleLarge)
        }
    }
}

@Composable
fun LargeButton(text: CharSequence, onClick: () -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true,
    loading: Boolean = false, labelStyle: TextStyle = MaterialTheme.typography.labelLarge,
    shape: androidx.compose.ui.graphics.Shape = MaterialTheme.shapes.medium) {
    Button(onClick = onClick, enabled = enabled && !loading, modifier = modifier.fillMaxWidth().heightIn(min = 56.dp), shape = shape,
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 16.dp)) {
        if (loading) {
            CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp, color = LocalContentColor.current)
            Spacer(Modifier.width(10.dp))
        }
        LocalizedText(text, style = labelStyle)
    }
}

/** One visual control with separately accessible transfer and scan actions. */
@Composable
fun TransferActionButton(onTransfer: () -> Unit, onScan: (() -> Unit)?, modifier: Modifier = Modifier,
    enabled: Boolean = true, transferModifier: Modifier = Modifier, scanModifier: Modifier = Modifier) {
    Surface(modifier.fillMaxWidth(), shape = MaterialTheme.shapes.medium, color = Color.Transparent) {
        Row(Modifier.height(IntrinsicSize.Min)) {
            Button(onClick = onTransfer, enabled = enabled, shape = RectangleShape,
                modifier = transferModifier.weight(1f).heightIn(min = 54.dp), contentPadding = PaddingValues(18.dp)) {
                LocalizedIcon(Icons.Default.NorthEast, null, Modifier.size(20.dp))
                Spacer(Modifier.width(10.dp))
                LocalizedText(message(R.string.msg_transfer))
            }
            VerticalDivider(Modifier.fillMaxHeight(), color = MaterialTheme.colorScheme.onPrimary.copy(alpha = .3f))
            Button(onClick = { onScan?.invoke() }, enabled = enabled && onScan != null, shape = RectangleShape,
                modifier = scanModifier.width(60.dp).fillMaxHeight(), contentPadding = PaddingValues(0.dp)) {
                LocalizedIcon(Icons.Default.QrCodeScanner, message(R.string.msg_transfer_with_qr_or_code), Modifier.size(24.dp))
            }
        }
    }
}

@Composable
fun MenuRow(title: CharSequence, description: CharSequence?, icon: ImageVector, onClick: () -> Unit) {
    Row(Modifier.fillMaxWidth().clickable(onClick = onClick).padding(vertical = 15.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(13.dp)) {
        Box(Modifier.size(43.dp).clip(RoundedCornerShape(14.dp)).background(Ivory), contentAlignment = Alignment.Center) { LocalizedIcon(icon, null, tint = Forest, modifier = Modifier.size(21.dp)) }
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            LocalizedText(title, style = MaterialTheme.typography.titleMedium)
            if (description != null) LocalizedText(description, style = MaterialTheme.typography.bodySmall, color = Muted)
        }
        LocalizedIcon(Icons.Default.ChevronRight, null, tint = Muted, modifier = Modifier.size(18.dp))
    }
}

@Composable
fun WelcomeScreen(onEnter: () -> Unit, onOnline: () -> Unit, onLive: (() -> Unit)? = null) {
    Column(Modifier.fillMaxSize().background(Ivory).safeDrawingPadding().verticalScroll(rememberScrollState()).padding(horizontal = 26.dp), verticalArrangement = Arrangement.spacedBy(24.dp)) {
        Spacer(Modifier.height(12.dp))
        BrandMark()
        Spacer(Modifier.height(6.dp))
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            if (onLive != null) LargeButton(message(R.string.msg_connect_my_account), onLive, Modifier.testTag("welcome-live"))
            LargeButton(message(R.string.msg_explore_with_test_data), onEnter, Modifier.testTag("welcome-enter"))
            OutlinedButton(onClick = onOnline, modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp), shape = RoundedCornerShape(17.dp)) {
                LocalizedText(message(R.string.msg_online_banking))
                Spacer(Modifier.width(8.dp))
                LocalizedIcon(Icons.Default.OpenInNew, null, modifier = Modifier.size(16.dp))
            }
            LocalizedText(message(R.string.msg_the_demo_uses_dummy_data_it_does_not_ask),
                color = Muted, style = MaterialTheme.typography.bodySmall)
            LocalizedText(message(R.string.msg_independent_concept_not_an_official_app), color = Muted, style = MaterialTheme.typography.labelSmall)
        }
        Spacer(Modifier.height(12.dp))
    }
}
