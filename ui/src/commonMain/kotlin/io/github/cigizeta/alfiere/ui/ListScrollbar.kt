package io.github.cigizeta.alfiere.ui

import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier

/** A vertical scrollbar for [state]: drawn on the desktop; Android shows its own while swiping. */
@Composable
internal expect fun ListScrollbar(state: LazyListState, modifier: Modifier)
