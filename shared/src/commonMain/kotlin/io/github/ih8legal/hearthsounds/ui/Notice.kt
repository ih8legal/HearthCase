package io.github.ih8legal.hearthsounds.ui

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import io.github.ih8legal.hearthsounds.resources.Res
import io.github.ih8legal.hearthsounds.resources.help_fix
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

/** Says how to fix what computers wrote down. */
@Composable
internal fun HelpFix(modifier: Modifier) {
    Text(
        stringResource(Res.string.help_fix),
        modifier.fillMaxWidth(),
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}
