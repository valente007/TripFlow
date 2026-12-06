package com.example.tripflow.ui.theme

import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import com.example.tripflow.R

@Composable
internal fun TripThemeSetting(darkTheme: Boolean, onDarkThemeChange: (Boolean) -> Unit) {
    TripSurfaceCard(Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth()
                .heightIn(min = TripSpacing.touchTarget)
                .toggleable(darkTheme, role = Role.Switch, onValueChange = onDarkThemeChange)
                .padding(TripSpacing.card),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                stringResource(R.string.appearance_dark_theme),
                Modifier.weight(1f).padding(end = TripSpacing.small),
            )
            Switch(checked = darkTheme, onCheckedChange = null)
        }
    }
}
