package dev.yuyuyuyuyu.djmini.ui.main

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import dev.yuyuyuyuyu.djmini.R
import dev.yuyuyuyuyu.djmini.support.Tip
import dev.yuyuyuyuyu.djmini.support.TipResult

@Composable
internal fun SupportSection(
    support: SupportUiState,
    onTip: (Tip) -> Unit,
    modifier: Modifier = Modifier,
) {
    SectionCard(modifier = modifier) {
        SectionTitle(text = stringResource(R.string.support_title))
        SectionDescription(text = stringResource(R.string.support_description))
        when (val offers = support.offers) {
            TipOffers.Loading -> {
                CircularProgressIndicator(modifier = Modifier.padding(top = 8.dp).size(24.dp))
            }

            TipOffers.Unavailable -> {
                SectionDescription(text = stringResource(R.string.support_unavailable))
            }

            is TipOffers.Available -> {
                Row(
                    modifier = Modifier.padding(top = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    offers.offers.forEach { offer ->
                        FilledTonalButton(
                            onClick = { onTip(offer.tip) },
                            modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                            contentPadding = PaddingValues(horizontal = 8.dp),
                        ) {
                            Text(
                                text = stringResource(R.string.support_tip, offer.formattedPrice),
                                style = ButtonLabelStyle,
                                textAlign = TextAlign.Center,
                            )
                        }
                    }
                }
            }
        }
        when (support.lastResult) {
            TipResult.Pending -> {
                SectionDescription(text = stringResource(R.string.support_pending))
            }

            TipResult.Completed -> {
                Text(
                    text = stringResource(R.string.support_thanks),
                    style = SectionBodyStyle,
                    color = MaterialTheme.colorScheme.primary,
                )
            }

            null -> {}
        }
    }
}
