// SPDX-License-Identifier: GPL-3.0-or-later

package be.scri.ui.screens

import android.annotation.SuppressLint
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.dimensionResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import be.scri.R
import be.scri.ui.common.ScribeBaseScreen

/**
 * The about screen to display third-party legal information for software used in the application.
 */
@SuppressLint("ComposeModifierReused")
@Composable
fun ThirdPartyScreen(
    onBackNavigation: () -> Unit,
    modifier: Modifier = Modifier,
) {
    ScribeBaseScreen(
        pageTitle = stringResource(R.string.i18n_app_about_legal_third_party),
        onBackNavigation = { onBackNavigation() },
        lastPage = stringResource(R.string.i18n_app_about_title),
        modifier = modifier,
    ) {
        ThirdPartyScreenContent(
            title = stringResource(R.string.i18n_app_about_legal_third_party_caption),
            modifier =
                Modifier.padding(
                    horizontal = 16.dp,
                ),
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Text(
                    text = stringResource(id = R.string.i18n_app_about_legal_third_party_text_1),
                    style = MaterialTheme.typography.bodyMedium,
                )
                Spacer(modifier = Modifier.height(12.dp))
                Text(
                    text = stringResource(id = R.string.i18n_app_about_legal_third_party_text_2),
                    style = MaterialTheme.typography.bodyMedium,
                )
                Spacer(modifier = Modifier.height(12.dp))
                Text(
                    text = stringResource(id = R.string.i18n_app_about_legal_third_party_text_3),
                    style = MaterialTheme.typography.bodyMedium,
                )
                Spacer(modifier = Modifier.height(12.dp))
                Text(
                    text = stringResource(id = R.string.i18n_app_about_legal_third_party_entry_simple_keyboard),
                    style = MaterialTheme.typography.bodyMedium,
                )
                Spacer(modifier = Modifier.height(12.dp))
                Text(
                    text = stringResource(id = R.string.i18n_app_about_legal_third_party_entry_roboto),
                    style = MaterialTheme.typography.bodyMedium,
                )
            }
        }
    }
}

/**
 * A composable UI layout that displays a scrollable screen with a title and a card-wrapped content block.
 *
 * @param title The title text displayed at the top of the screen.
 * @param modifier [Modifier] used to adjust layout behavior or styling from the caller.
 * @param content A composable lambda that defines the screen's main content, rendered inside a [Card].
 */
@Composable
fun ThirdPartyScreenContent(
    title: String,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    Column(
        modifier =
            modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState()),
    ) {
        Text(
            text = title,
            modifier = Modifier.padding(top = 16.dp, bottom = 4.dp),
            style = MaterialTheme.typography.headlineMedium,
            color = MaterialTheme.colorScheme.onSurface,
        )
        Card(
            shape = RoundedCornerShape(dimensionResource(id = R.dimen.rounded_corner_radius_standard)),
            colors =
                CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surface,
                ),
        ) {
            content()
        }

        Spacer(
            modifier = Modifier.height(10.dp),
        )
    }
}
