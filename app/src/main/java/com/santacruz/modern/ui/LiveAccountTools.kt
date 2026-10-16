package com.santacruz.modern.ui

import com.santacruz.modern.R
import com.santacruz.modern.i18n.*
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.PersistableBundle
import android.widget.Toast
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import com.santacruz.modern.data.*
import java.io.File
import java.text.Normalizer
import java.util.Locale
import java.util.UUID

fun filterLiveHistory(rows: List<Transaction>, query: String, direction: String): List<Transaction> {
    fun normalize(value: String) = Normalizer.normalize(value, Normalizer.Form.NFD)
        .replace(Regex("\\p{M}+"), "").lowercase(Locale.ROOT)
    val term = normalize(query.trim())
    return rows.filter { row ->
        val matchesDirection = when (direction) {
            "IN" -> row.amountMinor > 0
            "OUT" -> row.amountMinor < 0
            else -> true
        }
        matchesDirection && (term.isEmpty() || term in normalize("${row.title} ${row.reference} ${row.detail}"))
    }
}

@Composable
fun LiveAccountDetails(account: Account) {
    val context = LocalContext.current
    var numberVisible by remember(account.id) { mutableStateOf(false) }
    Card(shape = RoundedCornerShape(20.dp), colors = CardDefaults.cardColors(containerColor = androidx.compose.ui.graphics.Color.White)) {
        Column(Modifier.fillMaxWidth().padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            LocalizedText(message(R.string.msg_account_number), style = MaterialTheme.typography.labelMedium, color = Muted)
            LocalizedText(if (numberVisible) account.number else "•••• ${account.number.takeLast(4)}", style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.testTag("live-account-number"))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                TextButton(onClick = { numberVisible = !numberVisible }, modifier = Modifier.testTag("live-account-reveal")) {
                    LocalizedText(if (numberVisible) message(R.string.msg_hide_number) else message(R.string.msg_show_number))
                }
                TextButton(onClick = {
                    val clip = ClipData.newPlainText(message(R.string.msg_santa_cruz_bank_account).resolve(context), account.number)
                    if (Build.VERSION.SDK_INT >= 33) {
                        clip.description.extras = PersistableBundle().apply { putBoolean("android.content.extra.IS_SENSITIVE", true) }
                    }
                    (context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager).setPrimaryClip(clip)
                    Toast.makeText(context, message(R.string.msg_copied_number).resolve(context), Toast.LENGTH_SHORT).show()
                }, modifier = Modifier.testTag("live-account-copy")) {
                    LocalizedIcon(Icons.Default.ContentCopy, null, Modifier.size(16.dp)); Spacer(Modifier.width(6.dp)); LocalizedText(message(R.string.msg_copy))
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun LiveHistoryTools(
    account: Account,
    rows: List<Transaction>,
    totalResults: Int,
    historyLoaded: Boolean,
    query: String,
    onQuery: (String) -> Unit,
    direction: String,
    onDirection: (String) -> Unit,
) {
    val context = LocalContext.current
    val focus = LocalFocusManager.current
    var exportError by remember(account.id) { mutableStateOf<CharSequence?>(null) }
    val visible = filterLiveHistory(rows, query, direction)
    LiveAccountDetails(account)
    Spacer(Modifier.height(14.dp))
    OutlinedTextField(query, onQuery, Modifier.fillMaxWidth().testTag("live-history-search"), label = { LocalizedText(message(R.string.msg_search_for_movement_or_reference)) },
        leadingIcon = { LocalizedIcon(Icons.Default.Search, null) }, singleLine = true, shape = RoundedCornerShape(16.dp))
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        listOf("ALL" to message(R.string.msg_all), "IN" to message(R.string.msg_tickets), "OUT" to message(R.string.msg_departures)).forEach { (id, label) ->
            FilterChip(selected = direction == id, onClick = { focus.clearFocus(); onDirection(id) }, label = { LocalizedText(label) },
                modifier = Modifier.testTag("live-history-$id"))
        }
    }
    if (historyLoaded) {
        LocalizedText(joinedText(pluralMessage(R.plurals.visible_count, visible.size, visible.size), " · ", pluralMessage(R.plurals.loaded_count, rows.size, rows.size), if (totalResults > rows.size) message(R.string.of_total, totalResults) else ""),
            style = MaterialTheme.typography.bodySmall, color = Muted)
        OutlinedButton(onClick = {
            try {
                shareMovementCsv(context, account, visible, ExportOrigin.BANK)
                exportError = null
            } catch (_: Exception) {
                exportError = message(R.string.msg_the_file_could_not_be_shared_try_again)
            }
        }, enabled = visible.isNotEmpty(), modifier = Modifier.fillMaxWidth().testTag("live-history-export"),
            shape = RoundedCornerShape(16.dp), contentPadding = PaddingValues(15.dp)) {
            LocalizedIcon(Icons.Default.Download, null, Modifier.size(18.dp)); Spacer(Modifier.width(8.dp)); LocalizedText(message(R.string.msg_export_visible_movements))
        }
        LocalizedText(message(R.string.msg_the_csv_contains_the_movements_uploaded_and_filtered_on), style = MaterialTheme.typography.bodySmall, color = Muted)
    }
    ErrorBanner(exportError)
}

fun cleanupMovementExports(context: Context) {
    val directory = File(context.cacheDir, "exports")
    val staleBefore = System.currentTimeMillis() - 24 * 60 * 60 * 1000L
    directory.listFiles()?.filter { it.isFile && it.lastModified() < staleBefore }?.forEach { it.delete() }
}

fun shareMovementCsv(context: Context, account: Account, rows: List<Transaction>, origin: ExportOrigin) {
    cleanupMovementExports(context)
    val directory = File(context.cacheDir, "exports").apply { check(mkdirs() || isDirectory) }
    val file = File(directory, "movimientos-${UUID.randomUUID()}.csv")
    file.writeText(StatementExport.csv(account, rows, origin), Charsets.UTF_8)
    val uri = FileProvider.getUriForFile(context, "${context.packageName}.exports", file)
    val intent = Intent(Intent.ACTION_SEND).apply {
        type = "text/csv"
        putExtra(Intent.EXTRA_SUBJECT, (if (origin == ExportOrigin.DEMO) message(R.string.msg_test_moves) else message(R.string.msg_bank_movements_loaded)).resolve(context))
        putExtra(Intent.EXTRA_STREAM, uri)
        clipData = ClipData.newUri(context.contentResolver, message(R.string.msg_csv_moves).resolve(context), uri)
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }
    context.startActivity(Intent.createChooser(intent, message(R.string.msg_share_moves).resolve(context)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
}
