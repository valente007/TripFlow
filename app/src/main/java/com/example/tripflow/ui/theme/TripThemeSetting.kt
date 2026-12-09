package com.example.tripflow.ui.theme

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import com.example.tripflow.R

internal enum class TripThemeMode(@StringRes val label: Int) {
    LIGHT(R.string.appearance_light_theme),
    DARK(R.string.appearance_dark_theme),
    SYSTEM(R.string.appearance_system_theme),
}

@Composable
internal fun TripThemeSetting(mode: TripThemeMode, onChange: (TripThemeMode) -> Unit) {
    TripOutlinedCard(Modifier.fillMaxWidth()) {
        Column(Modifier.fillMaxWidth().selectableGroup().padding(TripSpacing.small)) {
            TripThemeMode.entries.forEach { option ->
                Row(
                    Modifier.fillMaxWidth().heightIn(min = TripSpacing.touchTarget)
                        .selectable(mode == option, role = Role.RadioButton, onClick = { onChange(option) })
                        .padding(horizontal = TripSpacing.small),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    RadioButton(mode == option, onClick = null)
                    Text(stringResource(option.label), Modifier.padding(start = TripSpacing.medium))
                }
            }
        }
    }
}
