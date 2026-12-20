package com.groovycow.misionessecundarias.ui.profile.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Person
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil.compose.SubcomposeAsyncImage
import com.groovycow.misionessecundarias.domain.model.AvatarId
import com.groovycow.misionessecundarias.domain.model.Gender
import com.groovycow.misionessecundarias.ui.profile.ProfileMessages
import com.groovycow.misionessecundarias.ui.theme.PixelBodyStyle
import com.groovycow.misionessecundarias.ui.theme.PixelColors
import com.groovycow.misionessecundarias.ui.theme.pixelBlock

/**
 * Bloque cuadrado del kit pixel con la foto de perfil o, si no hay foto, el avatar elegido.
 * Variante pixel de [ProfilePhoto] / [ProfileAvatar] (que siguen siendo circulares para el resto de pantallas).
 *
 * @param photoUrl URL de la foto, o null.
 * @param avatar Avatar a mostrar cuando no hay foto, o null.
 * @param modifier Modificador del contenedor.
 * @param size Lado del bloque.
 */
@Composable
fun PixelAvatarBlock(
    photoUrl: String?,
    avatar: AvatarId?,
    modifier: Modifier = Modifier,
    size: Dp = 112.dp,
) {
    Box(
        modifier = modifier.size(size).pixelBlock(PixelColors.Diamond).clipToBounds(),
        contentAlignment = Alignment.Center,
    ) {
        when {
            photoUrl != null ->
                SubcomposeAsyncImage(
                    model = photoUrl,
                    contentDescription = "Foto de perfil",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.size(size),
                    loading = { PixelPhotoPlaceholder(size) },
                    error = { PixelPhotoPlaceholder(size) },
                )
            avatar != null -> ProfileAvatar(avatar = avatar, size = size * 0.7f)
            else -> PixelPhotoPlaceholder(size)
        }
    }
}

@Composable
private fun PixelPhotoPlaceholder(size: Dp) {
    Box(contentAlignment = Alignment.Center, modifier = Modifier.size(size)) {
        Icon(Icons.Default.Person, contentDescription = "Sin foto", tint = PixelColors.OnDiamond, modifier = Modifier.size(size * 0.5f))
    }
}

/**
 * Cuadrícula pixel de avatares con semántica de selección única; el elegido lleva borde dorado.
 *
 * @param selected Avatar elegido, o null.
 * @param onSelect Se invoca al tocar un avatar.
 * @param modifier Modificador del contenedor.
 * @param errorText Mensaje de error bajo la cuadrícula, o null.
 */
@OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
@Composable
fun PixelAvatarGrid(
    selected: AvatarId?,
    onSelect: (AvatarId) -> Unit,
    modifier: Modifier = Modifier,
    errorText: String? = null,
) {
    Column(modifier = modifier) {
        FlowRow(
            modifier = Modifier.selectableGroup(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            AvatarId.entries.forEach { avatar ->
                val isSelected = avatar == selected
                Box(
                    modifier =
                        Modifier
                            .border(BorderStroke(4.dp, if (isSelected) PixelColors.Gold else PixelColors.Panel))
                            .padding(4.dp)
                            .selectable(selected = isSelected, role = Role.RadioButton, onClick = { onSelect(avatar) })
                            .pixelBlock(PixelColors.Slot, depth = 2.dp)
                            .padding(6.dp),
                ) {
                    ProfileAvatar(avatar = avatar, size = 48.dp)
                }
            }
        }
        PixelFieldError(errorText)
    }
}

/**
 * Selector pixel de género: tres filas con casilla de bloque (verde con ✓ al elegir) y semántica de radio.
 *
 * @param selected Género elegido, o null.
 * @param onSelect Se invoca al elegir una opción.
 * @param modifier Modificador del contenedor.
 * @param errorText Mensaje de error bajo las opciones, o null.
 */
@Composable
fun PixelGenderSelector(
    selected: Gender?,
    onSelect: (Gender) -> Unit,
    modifier: Modifier = Modifier,
    errorText: String? = null,
) {
    Column(modifier = modifier) {
        Column(modifier = Modifier.selectableGroup(), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Gender.entries.forEach { gender ->
                val isSelected = gender == selected
                Row(
                    modifier =
                        Modifier
                            .fillMaxWidth()
                            .defaultMinSize(minHeight = 48.dp)
                            .selectable(selected = isSelected, role = Role.RadioButton, onClick = { onSelect(gender) }),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Box(
                        modifier = Modifier.size(28.dp).pixelBlock(if (isSelected) PixelColors.Grass else PixelColors.Slot, depth = 2.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        if (isSelected) Icon(Icons.Default.Check, contentDescription = null, tint = PixelColors.OnGrass)
                    }
                    Text(ProfileMessages.genderLabel(gender), style = PixelBodyStyle, color = PixelColors.Text)
                }
            }
        }
        PixelFieldError(errorText)
    }
}

/**
 * Campo de texto pixel: etiqueta dorada arriba, fondo oscuro hundido y borde de 4dp (rojo si hay error).
 *
 * @param value Texto actual.
 * @param onValueChange Se invoca al editar.
 * @param label Etiqueta visible y accesible.
 * @param modifier Modificador del contenedor.
 * @param singleLine `true` para una sola línea.
 * @param minLines Líneas mínimas cuando es multilínea.
 * @param errorText Mensaje de error bajo el campo, o null.
 * @param counterText Contador (por ejemplo "12/280") alineado a la derecha, o null.
 * @param visualTransformation Transformación visual del texto (por ejemplo, ocultar una contraseña).
 */
@Composable
fun PixelTextField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    modifier: Modifier = Modifier,
    singleLine: Boolean = true,
    minLines: Int = 1,
    errorText: String? = null,
    counterText: String? = null,
    visualTransformation: VisualTransformation = VisualTransformation.None,
) {
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(label, style = PixelBodyStyle, color = PixelColors.Gold)
        BasicTextField(
            value = value,
            onValueChange = onValueChange,
            singleLine = singleLine,
            minLines = if (singleLine) 1 else minLines,
            textStyle = PixelBodyStyle.copy(color = PixelColors.Text),
            cursorBrush = SolidColor(PixelColors.Gold),
            keyboardOptions = KeyboardOptions.Default,
            visualTransformation = visualTransformation,
            modifier =
                Modifier
                    .fillMaxWidth()
                    .semantics { contentDescription = label }
                    .background(PixelColors.Edge)
                    .border(4.dp, if (errorText != null) PixelColors.Redstone else PixelColors.Slot)
                    .defaultMinSize(minHeight = 48.dp)
                    .padding(horizontal = 12.dp, vertical = 12.dp),
        )
        if (counterText != null) {
            Text(counterText, style = PixelBodyStyle, color = PixelColors.MutedText, modifier = Modifier.align(Alignment.End))
        }
        PixelFieldError(errorText)
    }
}

@Composable
private fun PixelFieldError(text: String?) {
    if (text != null) {
        Text(text, style = PixelBodyStyle, color = PixelColors.Redstone, modifier = Modifier.padding(top = 4.dp))
    }
}
