package com.groovycow.misionessecundarias.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.groovycow.misionessecundarias.ui.theme.PixelBodyStyle
import com.groovycow.misionessecundarias.ui.theme.PixelColors
import java.time.OffsetDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

private val appealDateFormat = DateTimeFormatter.ofPattern("d 'de' MMMM 'a las' HH:mm", Locale("es", "CO"))

/** Fecha del servidor en la hora del dispositivo; vacía si no se puede leer. */
fun formatAppealDate(value: String?): String =
    value
        ?.let { runCatching { OffsetDateTime.parse(it) }.getOrNull() }
        ?.atZoneSameInstant(ZoneId.systemDefault())
        ?.format(appealDateFormat)
        .orEmpty()

/** Texto citado con su rótulo (descargo o respuesta). */
@Composable
fun PixelQuote(
    label: String,
    value: String,
) {
    Column(
        modifier = Modifier.fillMaxWidth().background(PixelColors.Edge).padding(10.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Text(label, style = PixelBodyStyle, color = PixelColors.Gold)
        Text(value, style = PixelBodyStyle, color = PixelColors.Text)
    }
}

/** Campo de texto de varias líneas con rótulo y ayuda. */
@Composable
fun PixelTextArea(
    label: String,
    value: String,
    onValueChange: (String) -> Unit,
    hint: String,
    minHeight: Dp,
    enabled: Boolean = true,
) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(label, style = PixelBodyStyle, color = PixelColors.Gold)
        BasicTextField(
            value = value,
            onValueChange = onValueChange,
            enabled = enabled,
            textStyle = PixelBodyStyle.copy(color = PixelColors.Text),
            cursorBrush = SolidColor(PixelColors.Gold),
            modifier =
                Modifier
                    .fillMaxWidth()
                    .heightIn(min = minHeight, max = minHeight * 2)
                    .background(PixelColors.Night)
                    .border(3.dp, PixelColors.Slot)
                    .padding(10.dp)
                    .semantics { contentDescription = label },
        )
        Text(hint, style = PixelBodyStyle, color = PixelColors.Stone)
    }
}
