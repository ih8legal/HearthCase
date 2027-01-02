package io.github.ih8legal.hearthsounds.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import io.github.ih8legal.hearthsounds.data.Card
import io.github.ih8legal.hearthsounds.data.CardIndex
import io.github.ih8legal.hearthsounds.data.Stat
import io.github.ih8legal.hearthsounds.platform.LocalHearthsounds
import io.github.ih8legal.hearthsounds.resources.Res
import io.github.ih8legal.hearthsounds.resources.belongs_to
import io.github.ih8legal.hearthsounds.resources.weapons_of
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource

/** The weapons of a boss, or the boss who has a weapon. Each opens its own page, and flies there from here. */
@Composable
internal fun Belonging(
    index: CardIndex,
    card: Card,
    others: List<Card>,
    details: Boolean,
    onCard: (Card, Rect?) -> Unit,
) {
    Heading(if (card.type == "HERO") pluralStringResource(Res.plurals.weapons_of, others.size) else stringResource(Res.string.belongs_to))
    Column(Modifier.padding(horizontal = 16.dp).testTag("belonging"), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        for (other in others) {
            CardRow(other, LocalHearthsounds.current.artUrl(index, other.id), Stat.ATTACK, details) { onCard(other, it) }
        }
    }
}
