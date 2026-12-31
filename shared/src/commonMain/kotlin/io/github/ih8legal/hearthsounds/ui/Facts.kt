package io.github.ih8legal.hearthsounds.ui

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import io.github.ih8legal.hearthsounds.data.Card
import io.github.ih8legal.hearthsounds.data.CardIndex
import io.github.ih8legal.hearthsounds.data.Names
import io.github.ih8legal.hearthsounds.resources.Res
import io.github.ih8legal.hearthsounds.resources.card_artist
import io.github.ih8legal.hearthsounds.resources.card_class
import io.github.ih8legal.hearthsounds.resources.card_minion_type
import io.github.ih8legal.hearthsounds.resources.card_place
import io.github.ih8legal.hearthsounds.resources.card_rarity
import io.github.ih8legal.hearthsounds.resources.card_runes
import io.github.ih8legal.hearthsounds.resources.card_school
import io.github.ih8legal.hearthsounds.resources.card_set
import io.github.ih8legal.hearthsounds.resources.card_type
import io.github.ih8legal.hearthsounds.resources.type_and_mana
import org.jetbrains.compose.resources.stringResource

/** Class, type, rarity and the rest. The same rows in the app and on the website. */
@Composable
fun Facts(
    index: CardIndex,
    card: Card,
    details: Boolean,
) {
    val type = Names.of(Names.types, card.type)
    val kinds = card.kinds.joinToString { Names.of(Names.kinds, it) }
    val facts =
        listOf(
            Res.string.card_place to card.place?.let(index::place)?.name,
            Res.string.card_class to card.classes.joinToString { Names.of(Names.classes, it) },
            // With all the details, the mana is already below the card's name.
            Res.string.card_type to
                card.cost.let { if (it == null || details) type else stringResource(Res.string.type_and_mana, type, it) },
            (if (card.type == "SPELL") Res.string.card_school else Res.string.card_minion_type) to kinds.takeIf { details },
            Res.string.card_runes to card.runes.takeIf { details },
            Res.string.card_rarity to card.rarity.takeIf(String::isNotBlank)?.let { Names.of(Names.rarities, it) },
            Res.string.card_set to index.set(card.set)?.name,
            Res.string.card_artist to card.artist,
        )
    Column(Modifier.padding(horizontal = 20.dp)) {
        for ((name, value) in facts) {
            if (value.isNullOrBlank()) continue
            Row(Modifier.heightIn(min = 38.dp).semantics(mergeDescendants = true) {}) {
                Text(
                    stringResource(name),
                    Modifier.widthIn(min = if (details) 112.dp else 92.dp),
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(value, style = MaterialTheme.typography.bodyLarge)
            }
        }
    }
}
