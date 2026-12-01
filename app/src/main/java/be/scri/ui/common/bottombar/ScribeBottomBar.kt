// SPDX-License-Identifier: GPL-3.0-or-later

package be.scri.ui.common.bottombar

import android.annotation.SuppressLint
import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.Interaction
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsBottomHeight
import androidx.compose.foundation.pager.PagerState
import androidx.compose.material.BottomNavigation
import androidx.compose.material.BottomNavigationItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import be.scri.R
import be.scri.ui.theme.scribeColorResource
import kotlinx.coroutines.flow.MutableSharedFlow

/**
 * The color of the unselected bottom bar items, `scribe_nav_unselected` for the given mode.
 */
@Composable
internal fun bottomBarUnselectedColor(isDarkTheme: Boolean): Color = scribeColorResource(R.color.scribe_nav_unselected, dark = isDarkTheme)

/**
 * The bottom bar that is displayed at the bottom of the screen for navigation purposes.
 *
 * @param isDarkTheme Whether the dark theme is active, for the color of the unselected items.
 */
@Composable
fun ScribeBottomBar(
    @SuppressLint("ComposeUnstableCollections") screens: List<BottomBarScreen>,
    onItemClick: (Int) -> Unit,
    pagerState: PagerState,
    isDarkTheme: Boolean,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier) {
        val greyColor = bottomBarUnselectedColor(isDarkTheme)
        BottomNavigation(
            backgroundColor = MaterialTheme.colorScheme.surface,
            elevation = 0.dp,
        ) {
            screens.forEachIndexed { index, item ->
                val isSelected = pagerState.currentPage == index

                val iconSize = if (isSelected) 26.dp else 24.dp
                val color =
                    if (isSelected) {
                        MaterialTheme.colorScheme.secondary
                    } else {
                        greyColor
                    }

                BottomNavigationItem(
                    selected = isSelected,
                    onClick = { onItemClick(index) },
                    icon = {
                        androidx.compose.material3.Icon(
                            painter =
                                painterResource(
                                    id = item.icon,
                                ),
                            tint = color,
                            contentDescription = stringResource(id = item.altTextRes),
                            modifier = Modifier.size(iconSize),
                        )
                    },
                    label = {
                        Text(
                            text = stringResource(id = item.labelRes),
                            style =
                                MaterialTheme.typography.labelSmall.copy(
                                    fontWeight = if (isSelected) FontWeight.ExtraBold else FontWeight.W600,
                                    color = color,
                                ),
                        )
                    },
                    alwaysShowLabel = true,
                    selectedContentColor = MaterialTheme.colorScheme.secondary,
                    unselectedContentColor = greyColor,
                    interactionSource =
                        remember {
                            object : MutableInteractionSource {
                                override val interactions =
                                    MutableSharedFlow<Interaction>(
                                        extraBufferCapacity = Int.MAX_VALUE,
                                    )

                                override suspend fun emit(interaction: Interaction) = Unit

                                override fun tryEmit(interaction: Interaction): Boolean = true
                            }
                        },
                )
            }
        }
        Spacer(
            modifier =
                Modifier
                    .windowInsetsBottomHeight(WindowInsets.navigationBars)
                    .fillMaxWidth()
                    .background(MaterialTheme.colorScheme.surface),
        )
    }
}
