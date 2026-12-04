package dev.yuyuyuyuyu.djmini.ui.main

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import dev.yuyuyuyuyu.djmini.R

@Composable
internal fun ExcludedTitlePatternsSection(
    patterns: List<String>,
    onAddPattern: (String) -> Unit,
    onRemovePattern: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    var newPattern by rememberSaveable { mutableStateOf("") }
    val addNewPattern = {
        if (newPattern.isNotBlank()) {
            onAddPattern(newPattern)
            newPattern = ""
        }
    }
    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(
            text = stringResource(R.string.excluded_title_patterns_title),
            style = MaterialTheme.typography.titleMedium,
        )
        Text(
            text = stringResource(R.string.excluded_title_patterns_description),
            style = MaterialTheme.typography.bodyMedium,
        )
        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            OutlinedTextField(
                value = newPattern,
                onValueChange = { newPattern = it },
                modifier = Modifier.weight(1f),
                label = { Text(stringResource(R.string.excluded_title_pattern_label)) },
                singleLine = true,
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                keyboardActions = KeyboardActions(onDone = { addNewPattern() }),
            )
            Button(
                onClick = addNewPattern,
                enabled = newPattern.isNotBlank(),
            ) {
                Text(stringResource(R.string.excluded_title_pattern_add))
            }
        }
        patterns.forEach { pattern ->
            val removeDescription = stringResource(R.string.excluded_title_pattern_remove_description, pattern)
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = pattern,
                    modifier = Modifier.weight(1f),
                )
                TextButton(
                    onClick = { onRemovePattern(pattern) },
                    modifier = Modifier.semantics { contentDescription = removeDescription },
                ) {
                    Text(stringResource(R.string.excluded_title_pattern_remove))
                }
            }
        }
    }
}
