package dev.yuyuyuyuyu.djmini.ui.main

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.size
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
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
    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(
            text = stringResource(R.string.support_title),
            style = MaterialTheme.typography.titleMedium,
        )
        Text(
            text = stringResource(R.string.support_description),
            style = MaterialTheme.typography.bodyMedium,
        )
        when (val offers = support.offers) {
            TipOffers.Loading -> {
                CircularProgressIndicator(modifier = Modifier.size(24.dp))
            }

            TipOffers.Unavailable -> {
                Text(
                    text = stringResource(R.string.support_unavailable),
                    style = MaterialTheme.typography.bodyMedium,
                )
            }

            is TipOffers.Available -> {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    offers.offers.forEach { offer ->
                        FilledTonalButton(onClick = { onTip(offer.tip) }) {
                            Text(stringResource(R.string.support_tip, offer.formattedPrice))
                        }
                    }
                }
            }
        }
        when (support.lastResult) {
            TipResult.Pending -> {
                Text(stringResource(R.string.support_pending))
            }

            TipResult.Completed -> {
                Text(
                    text = stringResource(R.string.support_thanks),
                    color = MaterialTheme.colorScheme.primary,
                )
            }

            null -> {}
        }
    }
}
