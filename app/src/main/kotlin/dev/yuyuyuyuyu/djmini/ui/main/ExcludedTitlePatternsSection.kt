package dev.yuyuyuyuyu.djmini.ui.main

import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import dev.yuyuyuyuyu.djmini.R

@Composable
internal fun ExcludedTitlePatternsSection(
    patterns: List<String>,
    onAddPattern: (String) -> Unit,
    onRemovePattern: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    SectionCard(modifier = modifier) {
        SectionTitle(text = stringResource(R.string.excluded_title_patterns_title))
        SectionDescription(text = stringResource(R.string.excluded_title_patterns_description))
        NewExcludedTitlePatternForm(onAddPattern = onAddPattern)
        if (patterns.isEmpty()) {
            Text(
                text = stringResource(R.string.excluded_title_patterns_empty),
                modifier = Modifier.padding(top = 4.dp),
                style = SectionBodyStyle,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        } else {
            FlowRow(
                modifier = Modifier.padding(top = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                patterns.forEach { pattern ->
                    ExcludedTitlePatternChip(
                        pattern = pattern,
                        onRemove = { onRemovePattern(pattern) },
                    )
                }
            }
        }
    }
}

@Composable
private fun NewExcludedTitlePatternForm(onAddPattern: (String) -> Unit) {
    var newPattern by rememberSaveable { mutableStateOf("") }
    val addNewPattern = {
        if (newPattern.isNotBlank()) {
            onAddPattern(newPattern)
            newPattern = ""
        }
    }
    Row(
        modifier = Modifier.padding(top = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        OutlinedTextField(
            value = newPattern,
            onValueChange = { newPattern = it },
            modifier = Modifier.weight(1f),
            textStyle = MaterialTheme.typography.bodyLarge.copy(textDirection = TextDirection.Content),
            label = { Text(stringResource(R.string.excluded_title_pattern_label)) },
            singleLine = true,
            shape = RoundedCornerShape(12.dp),
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
            keyboardActions = KeyboardActions(onDone = { addNewPattern() }),
        )
        Button(
            onClick = addNewPattern,
            modifier = Modifier.heightIn(min = 48.dp),
            enabled = newPattern.isNotBlank(),
        ) {
            Text(
                text = stringResource(R.string.excluded_title_pattern_add),
                style = ButtonLabelStyle,
            )
        }
    }
}

@Composable
private fun ExcludedTitlePatternChip(
    pattern: String,
    onRemove: () -> Unit,
) {
    val removeDescription = stringResource(R.string.excluded_title_pattern_remove_description, pattern)
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = MaterialTheme.colorScheme.secondaryContainer,
    ) {
        Row(
            modifier = Modifier.heightIn(min = 36.dp).padding(start = 14.dp, top = 2.dp, end = 2.dp, bottom = 2.dp),
            horizontalArrangement = Arrangement.spacedBy(2.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = pattern,
                modifier = Modifier.weight(weight = 1f, fill = false),
                style =
                    TextStyle(
                        fontSize = 14.sp,
                        lineHeight = 1.5.em,
                        fontWeight = FontWeight.Medium,
                        textDirection = TextDirection.Content,
                    ),
            )
            Box(
                modifier =
                    Modifier
                        .size(32.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = ripple(),
                            role = Role.Button,
                            onClick = onRemove,
                        )
                        .semantics { contentDescription = removeDescription },
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    painter = painterResource(R.drawable.ic_remove),
                    contentDescription = null,
                    modifier = Modifier.size(16.dp),
                )
            }
        }
    }
}
