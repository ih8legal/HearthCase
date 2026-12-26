package io.github.ih8legal.hearthsounds.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import io.github.ih8legal.hearthsounds.data.Card
import io.github.ih8legal.hearthsounds.data.CardIndex
import io.github.ih8legal.hearthsounds.data.Names
import io.github.ih8legal.hearthsounds.platform.CardArtImage
import io.github.ih8legal.hearthsounds.platform.LocalHearthsounds
import io.github.ih8legal.hearthsounds.resources.Res
import io.github.ih8legal.hearthsounds.resources.ic_back
import io.github.ih8legal.hearthsounds.resources.about_this_card
import io.github.ih8legal.hearthsounds.resources.back
import io.github.ih8legal.hearthsounds.resources.no_sounds
import io.github.ih8legal.hearthsounds.resources.sounds
import io.github.ih8legal.hearthsounds.share.ShareRequest
import org.jetbrains.compose.resources.stringResource

private const val FEW_SOUNDS = 6

@Composable
fun CardPage(index: CardIndex, card: Card, onBack: () -> Unit) {
    var sharing by remember(card.id) { mutableStateOf<ShareRequest?>(null) }
    val platform = LocalHearthsounds.current
    val artUrl = platform.artUrl(index, card.id)
    Box(Modifier.fillMaxSize().testTag("card-page"), contentAlignment = Alignment.TopCenter) {
        LazyColumn(
            Modifier.widthIn(max = 640.dp).fillMaxSize(),
            contentPadding = PaddingValues(bottom = 24.dp),
        ) {
            item {
                CardArtImage(artUrl, Modifier.fillMaxWidth().aspectRatio(1.08f), ContentScale.Crop, thumbnail = false)
            }
            item {
                Text(
                    card.name,
                    Modifier.padding(start = 20.dp, end = 20.dp, top = 20.dp).semantics { heading() },
                    style = MaterialTheme.typography.headlineLarge,
                    fontWeight = FontWeight.Medium,
                )
            }
            val numbers = listOfNotNull(card.mana(), card.strength(), card.endurance())
            if (numbers.isNotEmpty()) {
                item {
                    androidx.compose.foundation.layout.Row(
                        Modifier.padding(horizontal = 20.dp, vertical = 12.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        numbers.forEach { NumberBadge(it) }
                    }
                }
            }
            card.plainText?.let { rules ->
                item {
                    Text(
                        cardText(rules),
                        Modifier.padding(horizontal = 20.dp, vertical = 8.dp),
                        style = MaterialTheme.typography.bodyLarge,
                    )
                }
            }
            if (card.sounds.isEmpty()) {
                item { Heading(stringResource(Res.string.sounds)) }
                item {
                    Text(
                        stringResource(Res.string.no_sounds),
                        Modifier.padding(horizontal = 20.dp),
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            for ((group, sounds) in card.sounds.groupBy { it.group }.entries.sortedBy { it.key }) {
                item { Heading(index.groups.getOrNull(group) ?: stringResource(Res.string.sounds)) }
                itemsIndexed(sounds) { i, sound ->
                    SoundRow(
                        key = card.keyOf(sound),
                        sound = sound,
                        index = index,
                        small = card.sounds.size > FEW_SOUNDS,
                        shape = RoundedCornerShape(
                            topStart = if (i == 0) 20.dp else 6.dp,
                            topEnd = if (i == 0) 20.dp else 6.dp,
                            bottomStart = if (i == sounds.lastIndex) 20.dp else 6.dp,
                            bottomEnd = if (i == sounds.lastIndex) 20.dp else 6.dp,
                        ),
                        onShare = {
                            sharing =
                                ShareRequest(card.name, sound.label, artUrl, it) {
                                    platform.soundRepository.load(sound, index).getOrThrow()
                                }
                        },
                    )
                }
            }
            item { Heading(stringResource(Res.string.about_this_card)) }
            item {
                Column(Modifier.padding(horizontal = 20.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOfNotNull(
                        card.type.let { "Type" to it },
                        card.rarity.let { "Rarity" to it },
                        index.set(card.set)?.name?.let { "Set" to it },
                        card.classes.takeIf { it.isNotEmpty() }?.joinToString { Names.of(Names.classes, it) }?.let { "Class" to it },
                        card.kinds.takeIf { it.isNotEmpty() }?.joinToString { Names.of(Names.kinds, it) }?.let { "Kind" to it },
                        card.runes?.takeIf(String::isNotBlank)?.let { "Runes" to it },
                        card.artist?.takeIf(String::isNotBlank)?.let { "Artist" to it },
                        card.flavor?.takeIf(String::isNotBlank)?.let { "Flavor" to it },
                    ).forEach { (label, value) -> Text("$label  $value", style = MaterialTheme.typography.bodyLarge) }
                }
            }
            item { Notice(Modifier.padding(start = 20.dp, end = 20.dp, top = 24.dp), web = true) }
        }
        RoundButton(Res.drawable.ic_back, stringResource(Res.string.back), onBack, Modifier.align(Alignment.TopStart).padding(8.dp))
    }
    sharing?.let { ShareSheet(it) { sharing = null } }
}

private fun Card.keyOf(sound: io.github.ih8legal.hearthsounds.data.CardSound) =
    "$id ${sound.group} ${sound.label} ${sound.files.joinToString()}"

@Composable
private fun Heading(text: String) {
    Text(
        text,
        Modifier.padding(start = 20.dp, end = 20.dp, top = 22.dp, bottom = 10.dp).semantics { heading() },
        style = MaterialTheme.typography.titleMedium,
        fontWeight = FontWeight.SemiBold,
        color = extraColors.heading,
    )
}
