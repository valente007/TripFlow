package com.example.tripflow.ui.info

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.example.tripflow.R
import com.example.tripflow.domain.model.TripInformation

@Composable
fun InformationScreen(information: List<TripInformation>) {
    LazyColumn(
        contentPadding = PaddingValues(20.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        if (information.isEmpty()) {
            item { Text(stringResource(R.string.no_information)) }
        }
        items(information) { entry ->
            Card(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(entry.title, style = MaterialTheme.typography.titleLarge)
                    Text(entry.text)
                    entry.actions.forEach { action ->
                        Text(stringResource(R.string.action_unavailable, action.label))
                    }
                }
            }
        }
        item { Text(stringResource(R.string.import_unavailable)) }
    }
}
