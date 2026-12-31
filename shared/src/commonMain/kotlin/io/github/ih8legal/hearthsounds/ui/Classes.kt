package io.github.ih8legal.hearthsounds.ui

import io.github.ih8legal.hearthsounds.resources.*
import org.jetbrains.compose.resources.DrawableResource
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.absoluteOffset
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.PrimaryScrollableTabRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRowDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import io.github.ih8legal.hearthsounds.platform.LocalHearthsounds
import io.github.ih8legal.hearthsounds.data.ALL_CLASSES
import io.github.ih8legal.hearthsounds.data.CardIndex
import io.github.ih8legal.hearthsounds.data.Names

/** Where to find a face in a card's art. 0 is the left or top edge and 1 the right or bottom one. */
private class Face(
    val card: String,
    val x: Float,
    val y: Float,
    val zoom: Float = 2.2f,
)

/** Every class has the hero it started with, and the neutral cards have a murloc. */
private val faces =
    mapOf(
        "DEATHKNIGHT" to Face("HERO_11", 0.49f, 0.23f),
        "DEMONHUNTER" to Face("HERO_10", 0.48f, 0.34f),
        "DRUID" to Face("HERO_06", 0.54f, 0.32f),
        "HUNTER" to Face("HERO_05", 0.50f, 0.34f),
        "MAGE" to Face("HERO_08", 0.50f, 0.30f),
        "PALADIN" to Face("HERO_04", 0.52f, 0.26f),
        "PRIEST" to Face("HERO_09", 0.48f, 0.30f),
        "ROGUE" to Face("HERO_03", 0.50f, 0.35f),
        "SHAMAN" to Face("HERO_02", 0.57f, 0.29f),
        "WARLOCK" to Face("HERO_07", 0.49f, 0.31f),
        "WARRIOR" to Face("HERO_01", 0.49f, 0.31f),
        "NEUTRAL" to Face("EX1_506", 0.43f, 0.48f, zoom = 1.6f),
    )

/** The name of a page: a class, or a place with NPCs. */
@Composable
fun CardIndex.pageName(page: String): String = place(page)?.short ?: if (page == ALL_CLASSES && places.isNotEmpty()) stringResource(Res.string.all_npcs) else className(page)

@Composable
fun className(classId: String): String =
    if (classId == ALL_CLASSES) stringResource(Res.string.all_classes) else Names.of(Names.classes, classId)

/** A tab for each page of cards. The classes have their hero's face on it. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ClassTabs(
    index: CardIndex,
    pages: List<String>,
    chosen: Int,
    short: Boolean,
    onChoose: (Int) -> Unit,
) {
    Surface(color = extraColors.bar, contentColor = extraColors.onBar) {
        val tabScroll = rememberScrollState()
        PrimaryScrollableTabRow(
            selectedTabIndex = chosen,
            scrollState = tabScroll,
            modifier =
                Modifier
                    .wheelScrolls(tabScroll)
                    .fillMaxWidth()
                    .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal)),
            containerColor = extraColors.bar,
            contentColor = extraColors.onBar,
            edgePadding = 8.dp,
            indicator = {
                TabRowDefaults.PrimaryIndicator(
                    Modifier.tabIndicatorOffset(chosen, matchContentSize = true),
                    width = Dp.Unspecified,
                    color = extraColors.ring,
                )
            },
            divider = {},
            minTabWidth = 0.dp,
        ) {
            pages.forEachIndexed { i, classId ->
                Tab(
                    selected = i == chosen,
                    onClick = { onChoose(i) },
                    selectedContentColor = extraColors.onBar,
                    unselectedContentColor = extraColors.onBar.copy(alpha = 0.8f),
                ) {
                    val ring = if (i == chosen) extraColors.ring else Color.Transparent
                    if (short) {
                        Row(
                            Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Portrait(index, classId, 32.dp, ring)
                            TabName(index, classId)
                        }
                    } else {
                        Column(
                            Modifier.padding(horizontal = 8.dp, vertical = 8.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            Portrait(index, classId, 48.dp, ring)
                            TabName(index, classId)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun TabName(
    index: CardIndex,
    page: String,
) {
    Text(index.pageName(page), style = MaterialTheme.typography.labelMedium, maxLines = 1)
}

@Composable
private fun Portrait(
    index: CardIndex,
    classId: String,
    size: Dp,
    ring: Color? = null,
) {
    val face = faces[classId] ?: index.place(classId)?.let { Face(it.face, 0.5f, 0.36f, zoom = 1.7f) }
    Box(
        Modifier
            .size(size)
            .then(if (ring == null) Modifier else Modifier.border(2.dp, ring, CircleShape).padding(3.dp))
            .clip(CircleShape)
            .background(extraColors.onBar.copy(alpha = 0.16f)),
        contentAlignment = Alignment.Center,
    ) {
        if (face != null) {
            val art = size * face.zoom
            Art(
                LocalHearthsounds.current.artUrl(index, face.card),
                Modifier.absoluteOffset(art * (0.5f - face.x), art * (0.5f - face.y)).requiredSize(art),
                thumbnail = true,
                alignment = Alignment.Center,
            )
        } else if (classId == ALL_CLASSES) {
            Icon(painterResource(if (index.places.isEmpty()) Res.drawable.ic_cards else Res.drawable.ic_npcs), null, Modifier.size(size * 0.55f))
        } else {
            // A class that is newer than the app.
            Text(className(classId).take(1), style = MaterialTheme.typography.titleMedium)
        }
    }
}
