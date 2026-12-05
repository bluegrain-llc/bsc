package com.santacruz.modern.ui

import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.santacruz.modern.i18n.*

/** A prominent monetary input with a currency that stays visible even when empty. */
@Composable
fun AmountField(
    value: String,
    onValueChange: (String) -> Unit,
    label: CharSequence,
    currency: String?,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    supportingText: (@Composable () -> Unit)? = null,
) {
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        modifier = modifier.fillMaxWidth().heightIn(min = 96.dp),
        label = { LocalizedText(label) },
        textStyle = MaterialTheme.typography.headlineLarge.copy(fontFeatureSettings = "tnum"),
        trailingIcon = {
            Surface(
                modifier = Modifier.padding(horizontal = 12.dp),
                color = if (enabled) Lime else Border,
                contentColor = Forest,
                shape = RoundedCornerShape(10.dp),
            ) {
                LocalizedText(currency ?: "—", modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                    style = MaterialTheme.typography.titleMedium)
            }
        },
        singleLine = true,
        enabled = enabled,
        shape = MaterialTheme.shapes.medium,
        colors = OutlinedTextFieldDefaults.colors(
            focusedContainerColor = MaterialTheme.colorScheme.surface,
            unfocusedContainerColor = MaterialTheme.colorScheme.surface,
            unfocusedBorderColor = MaterialTheme.colorScheme.outline,
        ),
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal, imeAction = ImeAction.Next),
        supportingText = supportingText,
    )
}
