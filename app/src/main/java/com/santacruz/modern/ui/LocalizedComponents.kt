package com.santacruz.modern.ui

import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.LocalContentColor
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import com.santacruz.modern.i18n.localized

@Composable
fun LocalizedText(text: CharSequence, modifier: Modifier = Modifier, color: Color = Color.Unspecified,
    style: TextStyle = LocalTextStyle.current, fontWeight: FontWeight? = null,
    maxLines: Int = Int.MAX_VALUE, overflow: TextOverflow = TextOverflow.Clip,
    minLines: Int = 1, textAlign: androidx.compose.ui.text.style.TextAlign? = null) {
    androidx.compose.material3.Text(localized(text), modifier, color = color, style = style,
        fontWeight = fontWeight, maxLines = maxLines, overflow = overflow, minLines = minLines, textAlign = textAlign)
}

@Composable
fun LocalizedIcon(imageVector: ImageVector, contentDescription: CharSequence?, modifier: Modifier = Modifier,
    tint: Color = LocalContentColor.current) {
    androidx.compose.material3.Icon(imageVector, contentDescription?.let { localized(it) }, modifier, tint)
}
