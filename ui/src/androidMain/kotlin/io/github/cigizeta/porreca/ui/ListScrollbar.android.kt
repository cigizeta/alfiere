package io.github.cigizeta.porreca.ui

import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier

@Composable
internal actual fun ListScrollbar(state: LazyListState, modifier: Modifier) {
    // Android lists are scrolled by swiping; no permanent scrollbar, as in other Android apps.
}
