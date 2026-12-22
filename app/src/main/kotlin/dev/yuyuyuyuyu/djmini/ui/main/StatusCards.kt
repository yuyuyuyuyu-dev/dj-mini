package dev.yuyuyuyuyu.djmini.ui.main

import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.yuyuyuyuyu.djmini.R

@Composable
internal fun GeminiCheckingCard() {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(28.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 24.dp, vertical = 32.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            CircularProgressIndicator(
                modifier = Modifier.size(48.dp),
                strokeWidth = 5.dp,
                trackColor = MaterialTheme.colorScheme.primaryContainer,
            )
            Text(
                text = stringResource(R.string.gemini_availability_checking_title),
                modifier = Modifier.semantics { heading() },
                fontSize = 20.sp,
                lineHeight = 26.sp,
                fontWeight = FontWeight.Medium,
                textAlign = TextAlign.Center,
            )
            Text(
                text = stringResource(R.string.gemini_availability_checking),
                style = HeroBodyStyle,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
        }
    }
}

@Composable
internal fun SetupCard(onRequestMusicAccess: () -> Unit) {
    HeroCard(
        containerColor = MaterialTheme.colorScheme.primaryContainer,
        contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
    ) {
        Badge(
            text = stringResource(R.string.setup_badge),
            containerColor = MaterialTheme.colorScheme.surface,
        )
        Text(
            text = stringResource(R.string.setup_title),
            modifier = Modifier.semantics { heading() },
            style = HeroTitleStyle,
        )
        Text(
            text = stringResource(R.string.setup_description),
            style = HeroBodyStyle,
        )
        Button(
            onClick = onRequestMusicAccess,
            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).padding(top = 4.dp),
        ) {
            Icon(
                painter = painterResource(R.drawable.ic_song),
                contentDescription = null,
                modifier = Modifier.size(18.dp),
            )
            Text(
                text = stringResource(R.string.music_access_request),
                modifier = Modifier.padding(start = 8.dp),
                style = ButtonLabelStyle,
            )
        }
    }
}

@Composable
internal fun ReadyCard() {
    val tint = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.14f)
    HeroCard(
        containerColor = MaterialTheme.colorScheme.primary,
        contentColor = MaterialTheme.colorScheme.onPrimary,
    ) {
        Badge(
            text = stringResource(R.string.ready_badge),
            containerColor = tint,
            leading = {
                Box(
                    modifier =
                        Modifier
                            .size(8.dp)
                            .background(color = MaterialTheme.colorScheme.tertiaryContainer, shape = CircleShape),
                )
            },
        )
        Text(
            text = stringResource(R.string.ready_title),
            modifier = Modifier.semantics { heading() },
            style = HeroTitleStyle,
        )
        Text(
            text = stringResource(R.string.music_access_granted),
            style = HeroBodyStyle,
            color = MaterialTheme.colorScheme.primaryContainer,
        )
        Surface(
            modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
            shape = RoundedCornerShape(16.dp),
            color = tint,
        ) {
            Text(
                text = stringResource(R.string.ready_example),
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
                style = HeroBodyStyle.copy(fontWeight = FontWeight.Medium),
            )
        }
    }
}

@Composable
internal fun RequestsSection() {
    SectionCard {
        SectionTitle(text = stringResource(R.string.requests_title))
        Column(
            modifier = Modifier.padding(top = 4.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            RequestRow(
                iconRes = R.drawable.ic_song,
                titleRes = R.string.request_song_title,
                descriptionRes = R.string.request_song_description,
            )
            RequestRow(
                iconRes = R.drawable.ic_album,
                titleRes = R.string.request_album_title,
                descriptionRes = R.string.request_album_description,
            )
            RequestRow(
                iconRes = R.drawable.ic_artist,
                titleRes = R.string.request_artist_title,
                descriptionRes = R.string.request_artist_description,
            )
            RequestRow(
                iconRes = R.drawable.ic_songwriter,
                titleRes = R.string.request_songwriter_title,
                descriptionRes = R.string.request_songwriter_description,
            )
        }
    }
}

@Composable
private fun RequestRow(
    @DrawableRes iconRes: Int,
    @StringRes titleRes: Int,
    @StringRes descriptionRes: Int,
) {
    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        IconBadge(
            iconRes = iconRes,
            iconSize = 20.dp,
            badgeSize = 40.dp,
            containerColor = MaterialTheme.colorScheme.primaryContainer,
            contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
        )
        Column {
            Text(
                text = stringResource(titleRes),
                fontSize = 15.sp,
                lineHeight = 20.sp,
                fontWeight = FontWeight.Medium,
            )
            Text(
                text = stringResource(descriptionRes),
                style = SectionBodyStyle,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}
