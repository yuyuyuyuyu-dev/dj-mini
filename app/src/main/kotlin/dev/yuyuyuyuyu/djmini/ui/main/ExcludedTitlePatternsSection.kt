package dev.yuyuyuyuyu.djmini.ui.main

import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.isImeVisible
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.clearText
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextFieldLabelPosition
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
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
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import dev.yuyuyuyuyu.djmini.R
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.dropWhile
import kotlinx.coroutines.flow.first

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

private val NewPatternTextStyle =
    TextStyle(
        fontSize = 15.sp,
        lineHeight = 22.sp,
        textDirection = TextDirection.Content,
    )

@Composable
private fun NewExcludedTitlePatternForm(onAddPattern: (String) -> Unit) {
    val newPattern = rememberTextFieldState()
    val wholeForm = remember { BringIntoViewRequester() }
    var fieldFocused by remember { mutableStateOf(false) }
    val keyboardInsets = WindowInsets.ime
    val density = LocalDensity.current
    LaunchedEffect(fieldFocused) {
        if (fieldFocused) {
            snapshotFlow { keyboardInsets.getBottom(density) }.collectLatest { wholeForm.bringIntoView() }
        }
    }
    ClearFocusWhenKeyboardOrAppCloses(fieldFocused = fieldFocused)
    val addNewPattern = {
        val text = newPattern.text.toString()
        if (text.isNotBlank()) {
            onAddPattern(text)
            newPattern.clearText()
        }
    }
    Row(
        modifier =
            Modifier
                .padding(top = 8.dp)
                .bringIntoViewRequester(wholeForm),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.Bottom,
    ) {
        OutlinedTextField(
            state = newPattern,
            modifier =
                Modifier
                    .weight(1f)
                    .onFocusChanged { fieldFocused = it.isFocused },
            textStyle = NewPatternTextStyle,
            labelPosition = TextFieldLabelPosition.Above(),
            label = { Text(stringResource(R.string.excluded_title_pattern_label)) },
            placeholder = {
                Text(
                    text = stringResource(R.string.excluded_title_pattern_placeholder),
                    style = NewPatternTextStyle,
                )
            },
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
            onKeyboardAction = { addNewPattern() },
            lineLimits = TextFieldLineLimits.SingleLine,
            shape = RoundedCornerShape(12.dp),
            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp),
        )
        AddPatternButton(
            onClick = addNewPattern,
            enabled = newPattern.text.isNotBlank(),
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ClearFocusWhenKeyboardOrAppCloses(fieldFocused: Boolean) {
    val focusManager = LocalFocusManager.current
    val keyboardVisible by rememberUpdatedState(WindowInsets.isImeVisible)
    LaunchedEffect(fieldFocused) {
        if (fieldFocused) {
            snapshotFlow { keyboardVisible }.dropWhile { visible -> !visible }.first { visible -> !visible }
            focusManager.clearFocus()
        }
    }
    LifecycleEventEffect(Lifecycle.Event.ON_STOP) {
        focusManager.clearFocus()
    }
}

@Composable
private fun AddPatternButton(
    onClick: () -> Unit,
    enabled: Boolean,
) {
    Button(
        onClick = onClick,
        modifier = Modifier.heightIn(min = 48.dp),
        enabled = enabled,
    ) {
        Text(
            text = stringResource(R.string.excluded_title_pattern_add),
            style = ButtonLabelStyle,
        )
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
