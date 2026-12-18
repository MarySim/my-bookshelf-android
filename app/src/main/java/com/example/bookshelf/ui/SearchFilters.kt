package com.example.bookshelf.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.Alignment
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.bookshelf.R
import com.example.bookshelf.domain.CatalogGenre
import com.example.bookshelf.label
import com.example.bookshelf.domain.PublicationPeriod
import com.example.bookshelf.domain.SearchCriteria

private val yearOptions = listOf(
    PublicationPeriod() to R.string.search_year_any,
    PublicationPeriod(to = 1899) to R.string.search_year_before_1900,
    PublicationPeriod(1900, 1949) to R.string.search_year_1900,
    PublicationPeriod(1950, 1999) to R.string.search_year_1950,
    PublicationPeriod(from = 2000) to R.string.search_year_2000,
)

@Composable
internal fun SearchFilters(
    criteria: SearchCriteria,
    enabled: Boolean,
    onChanged: (SearchCriteria) -> Unit,
) {
    var periodOpen by rememberSaveable { mutableStateOf(false) }
    var customOpen by rememberSaveable { mutableStateOf(false) }
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        GenreFilter(criteria.category, enabled) { onChanged(criteria.copy(category = it)) }
        Box(Modifier.fillMaxWidth()) {
            val preset = yearOptions.firstOrNull { it.first == criteria.period }
            val label = if (preset != null) stringResource(preset.second)
                else stringResource(R.string.search_year_range, criteria.period.from ?: 1, criteria.period.to ?: 9999)
            GenreYearField(
                title = stringResource(R.string.search_publication_year),
                value = label,
                enabled = enabled,
                onClick = { periodOpen = true },
            )
            DropdownMenu(expanded = periodOpen, onDismissRequest = { periodOpen = false }) {
                yearOptions.forEach { (period, name) ->
                    DropdownMenuItem(text = { Text(stringResource(name)) }, onClick = {
                        periodOpen = false
                        onChanged(criteria.copy(period = period))
                    })
                }
                DropdownMenuItem(text = { Text(stringResource(R.string.search_year_custom)) }, onClick = {
                    periodOpen = false
                    customOpen = true
                })
            }
        }
    }

    if (customOpen) {
        CustomYearDialog(
            period = criteria.period,
            onDismiss = { customOpen = false },
            onApply = {
                customOpen = false
                onChanged(criteria.copy(period = it))
            },
        )
    }
}

@Composable
internal fun GenreYearField(title: String, value: String, enabled: Boolean = true, onClick: () -> Unit) {
    val green = Color(0xFF365D4A)
    OutlinedButton(
        onClick = onClick,
        enabled = enabled,
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.small,
        border = BorderStroke(1.dp, green.copy(alpha = if (enabled) 1f else 0.4f)),
        colors = ButtonDefaults.outlinedButtonColors(
            containerColor = Color.White,
            contentColor = green,
            disabledContainerColor = Color.White,
            disabledContentColor = green.copy(alpha = 0.55f),
        ),
        contentPadding = PaddingValues(horizontal = 13.dp, vertical = 7.dp),
    ) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.labelSmall)
                Text(value, style = MaterialTheme.typography.bodyMedium)
            }
            Text("▾", style = MaterialTheme.typography.titleLarge)
        }
    }
}

@Composable
private fun CustomYearDialog(
    period: PublicationPeriod,
    onDismiss: () -> Unit,
    onApply: (PublicationPeriod) -> Unit,
) {
    var startText by rememberSaveable { mutableStateOf(period.from?.toString().orEmpty()) }
    var endText by rememberSaveable { mutableStateOf(period.to?.toString().orEmpty()) }
    val start = startText.toIntOrNull()?.takeIf { it in 1..9999 }
    val end = endText.toIntOrNull()?.takeIf { it in 1..9999 }
    val valid = start != null && end != null && start <= end
    val invalid = startText.isNotEmpty() && endText.isNotEmpty() && !valid
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.search_year_custom)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    startText, { startText = it.filter { char -> char in '0'..'9' }.take(4) },
                    label = { Text(stringResource(R.string.search_year_from)) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    isError = invalid,
                    singleLine = true,
                )
                OutlinedTextField(
                    endText, { endText = it.filter { char -> char in '0'..'9' }.take(4) },
                    label = { Text(stringResource(R.string.search_year_to)) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    isError = invalid,
                    singleLine = true,
                )
                if (invalid) Text(stringResource(R.string.search_year_invalid))
            }
        },
        confirmButton = {
            TextButton(onClick = { onApply(PublicationPeriod(start, end)) }, enabled = valid) {
                Text(stringResource(R.string.search_year_apply))
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) } },
    )
}

@Composable
internal fun GenreFilter(
    selected: CatalogGenre?,
    enabled: Boolean = true,
    onSelected: (CatalogGenre?) -> Unit,
) {
    var expanded by rememberSaveable { mutableStateOf(false) }
    Box(Modifier.fillMaxWidth()) {
        GenreYearField(
            title = stringResource(R.string.search_genre),
            value = stringResource(selected?.label ?: R.string.search_genre_any),
            enabled = enabled,
            onClick = { expanded = true },
        )
        DropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false },
            modifier = Modifier.heightIn(max = 304.dp),
        ) {
            (listOf(null) + CatalogGenre.entries).forEach { genre ->
                DropdownMenuItem(
                    text = { Text(stringResource(genre?.label ?: R.string.search_genre_any)) },
                    onClick = {
                        expanded = false
                        onSelected(genre)
                    },
                )
            }
        }
    }
}
