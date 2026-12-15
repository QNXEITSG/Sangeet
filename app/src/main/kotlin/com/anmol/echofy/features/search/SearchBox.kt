package com.anmol.echofy.features.search

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.unit.dp
import com.anmol.echofy.shared.theme.SangeetTokens
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

sealed interface SearchBoxState {
    data object Idle : SearchBoxState
    data class Typing(val query: String) : SearchBoxState
    data class Loading(val query: String) : SearchBoxState
    data class Results(val query: String, val resultCount: Int) : SearchBoxState
    data class Empty(val query: String) : SearchBoxState
    data class Error(val query: String, val message: String) : SearchBoxState
}

/**
 * Persistent TopBar containing [SearchBox] and trailing actions.
 * Never unmounts across route changes; debounces input (275 ms) and cancels
 * any in-flight search job when new input arrives.
 *
 * // TODO(integrate): Connect to OnlineSearchViewModel / LocalSearchViewModel and recent searches persistence.
 */
@Composable
fun TopBar(
    query: String,
    onQueryChange: (String) -> Unit,
    onExecuteSearch: suspend (String) -> Result<Int>,
    recentSearches: List<String>,
    onSelectRecent: (String) -> Unit,
    modifier: Modifier = Modifier,
    trailingActions: @Composable () -> Unit = {},
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = SangeetTokens.Breakpoints.TopBarHeight)
            .padding(vertical = SangeetTokens.Spacing.Xs),
        horizontalArrangement = Arrangement.spacedBy(SangeetTokens.Spacing.Sm),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        SearchBox(
            query = query,
            onQueryChange = onQueryChange,
            onExecuteSearch = onExecuteSearch,
            recentSearches = recentSearches,
            onSelectRecent = onSelectRecent,
            modifier = Modifier.weight(1f),
        )
        trailingActions()
    }
}

@Composable
fun SearchBox(
    query: String,
    onQueryChange: (String) -> Unit,
    onExecuteSearch: suspend (String) -> Result<Int>,
    recentSearches: List<String>,
    onSelectRecent: (String) -> Unit,
    modifier: Modifier = Modifier,
    debounceMs: Long = 275L,
) {
    val scope = rememberCoroutineScope()
    val focusRequester = remember { FocusRequester() }
    var searchState by remember { mutableStateOf<SearchBoxState>(SearchBoxState.Idle) }
    var inFlightJob by remember { mutableStateOf<Job?>(null) }

    LaunchedEffect(query) {
        inFlightJob?.cancel()
        val trimmed = query.trim()
        if (trimmed.isEmpty()) {
            searchState = SearchBoxState.Idle
            return@LaunchedEffect
        }
        searchState = SearchBoxState.Typing(trimmed)
        delay(debounceMs)
        searchState = SearchBoxState.Loading(trimmed)
        inFlightJob = scope.launch {
            onExecuteSearch(trimmed)
                .onSuccess { count ->
                    searchState = if (count > 0) {
                        SearchBoxState.Results(trimmed, count)
                    } else {
                        SearchBoxState.Empty(trimmed)
                    }
                }
                .onFailure { err ->
                    searchState = SearchBoxState.Error(trimmed, err.message ?: "Search failed")
                }
        }
    }

    Column(
        modifier = modifier.onPreviewKeyEvent { event ->
            if (event.type == KeyEventType.KeyDown && event.key == Key.Slash) {
                focusRequester.requestFocus()
                true
            } else {
                false
            }
        },
        verticalArrangement = Arrangement.spacedBy(SangeetTokens.Spacing.Xxs),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(SangeetTokens.Radius.Pill))
                .background(SangeetTokens.Colors.SurfaceElevated)
                .padding(horizontal = SangeetTokens.Spacing.Md, vertical = SangeetTokens.Spacing.Sm),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(SangeetTokens.Spacing.Xs),
        ) {
            BasicTextField(
                value = query,
                onValueChange = onQueryChange,
                singleLine = true,
                textStyle = SangeetTokens.Typography.CardTitle,
                cursorBrush = SolidColor(SangeetTokens.Colors.AccentPrimary),
                modifier = Modifier
                    .weight(1f)
                    .focusRequester(focusRequester),
                decorationBox = { inner ->
                    if (query.isEmpty()) {
                        Text(
                            text = "Search songs, artists, albums (press /)",
                            style = SangeetTokens.Typography.CardSubtitle,
                        )
                    }
                    inner()
                },
            )
            when (val current = searchState) {
                is SearchBoxState.Loading -> {
                    CircularProgressIndicator(
                        strokeWidth = 2.dp,
                        color = SangeetTokens.Colors.AccentPrimary,
                        modifier = Modifier.heightIn(max = 18.dp),
                    )
                }
                is SearchBoxState.Error -> {
                    TextButton(onClick = { onQueryChange(current.query) }) {
                        Text("Retry", color = SangeetTokens.Colors.Error)
                    }
                }
                else -> Unit
            }
        }

        if (searchState is SearchBoxState.Idle && recentSearches.isNotEmpty()) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(SangeetTokens.Spacing.Xs),
                modifier = Modifier.fillMaxWidth(),
            ) {
                recentSearches.take(5).forEach { recent ->
                    Text(
                        text = recent,
                        style = SangeetTokens.Typography.Caption,
                        modifier = Modifier
                            .clip(RoundedCornerShape(SangeetTokens.Radius.Pill))
                            .background(SangeetTokens.Colors.SurfaceHighlight)
                            .clickable { onSelectRecent(recent) }
                            .padding(horizontal = SangeetTokens.Spacing.Sm, vertical = SangeetTokens.Spacing.Xxs),
                    )
                }
            }
        }
    }
}
