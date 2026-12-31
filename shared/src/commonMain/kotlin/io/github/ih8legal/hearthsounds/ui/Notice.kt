package io.github.ih8legal.hearthsounds.ui

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import io.github.ih8legal.hearthsounds.resources.Res
import io.github.ih8legal.hearthsounds.resources.heard_note
import io.github.ih8legal.hearthsounds.resources.notice
import io.github.ih8legal.hearthsounds.resources.notice_web
import org.jetbrains.compose.resources.stringResource

@Composable
fun Notice(modifier: Modifier, web: Boolean = false) {
    Text(
        stringResource(if (web) Res.string.notice_web else Res.string.notice),
        modifier.fillMaxWidth(),
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        textAlign = TextAlign.Center,
    )
}

/** What the star behind some words means. */
@Composable
internal fun HeardNote(modifier: Modifier) {
    Text(
        stringResource(Res.string.heard_note),
        modifier.fillMaxWidth(),
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}
