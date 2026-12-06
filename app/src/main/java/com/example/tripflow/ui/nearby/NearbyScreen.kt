package com.example.tripflow.ui.nearby

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.example.tripflow.R

@Composable
fun NearbyScreen(categories: List<String>) {
    LazyColumn(
        contentPadding = PaddingValues(20.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item { Text(stringResource(R.string.nearby_unavailable)) }
        if (categories.isNotEmpty()) {
            item {
                Text(
                    stringResource(R.string.demo_categories),
                    style = MaterialTheme.typography.titleLarge,
                )
            }
            items(categories) { Text(it) }
        }
    }
}
