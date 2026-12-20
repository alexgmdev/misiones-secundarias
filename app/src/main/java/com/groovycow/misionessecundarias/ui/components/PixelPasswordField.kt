package com.groovycow.misionessecundarias.ui.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import com.groovycow.misionessecundarias.ui.profile.components.PixelTextField
import com.groovycow.misionessecundarias.ui.theme.PixelBodyStyle
import com.groovycow.misionessecundarias.ui.theme.PixelColors

/**
 * Campo de contraseña pixel con etiqueta, mensaje de error y alternador "MOSTRAR"/"OCULTAR".
 *
 * La visibilidad es estado local y sobrevive a rotaciones.
 *
 * @param value Valor actual.
 * @param onValueChange Se invoca al editar.
 * @param label Etiqueta del campo.
 * @param modifier Modificador del contenedor.
 * @param errorText Mensaje de error bajo el campo, o null.
 */
@Composable
fun PixelPasswordField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    modifier: Modifier = Modifier,
    errorText: String? = null,
) {
    var showPassword by rememberSaveable { mutableStateOf(false) }
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(6.dp)) {
        PixelTextField(
            value = value,
            onValueChange = onValueChange,
            label = label,
            errorText = errorText,
            visualTransformation = if (showPassword) VisualTransformation.None else PasswordVisualTransformation(),
        )
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End, verticalAlignment = Alignment.CenterVertically) {
            Text(
                if (showPassword) "OCULTAR" else "MOSTRAR",
                style = PixelBodyStyle,
                color = PixelColors.Gold,
                modifier =
                    Modifier
                        .clickable(role = Role.Button, onClick = { showPassword = !showPassword })
                        .padding(vertical = 12.dp, horizontal = 4.dp),
            )
        }
    }
}
