package dev.yuyuyuyuyu.djmini.ui.main

import androidx.activity.compose.LocalActivity
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.ScaffoldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import dev.yuyuyuyuyu.djmini.DjMiniApplication
import dev.yuyuyuyuyu.djmini.R
import dev.yuyuyuyuyu.djmini.music.ExcludedTitlePatterns
import dev.yuyuyuyuyu.djmini.settings.WallpaperColorsSetting
import dev.yuyuyuyuyu.djmini.support.Tip
import dev.yuyuyuyuyu.djmini.support.TipOffer
import dev.yuyuyuyuyu.djmini.ui.theme.DjMiniTheme
import dev.yuyuyuyuyu.djmini.ui.theme.WordmarkFontFamily

@Composable
fun MainScreen(
    modifier: Modifier = Modifier,
    excludedTitlePatternsViewModel: ExcludedTitlePatternsViewModel =
        viewModel { ExcludedTitlePatternsViewModel(ExcludedTitlePatterns(checkNotNull(this[APPLICATION_KEY]))) },
    wallpaperColorsViewModel: WallpaperColorsViewModel =
        viewModel { WallpaperColorsViewModel(WallpaperColorsSetting(checkNotNull(this[APPLICATION_KEY]))) },
    supportViewModel: SupportViewModel =
        viewModel { SupportViewModel(tipShop = (checkNotNull(this[APPLICATION_KEY]) as DjMiniApplication).newTipShop()) },
) {
    val geminiAvailability = rememberGeminiAvailability()
    val musicAccess = rememberMusicAccess()
    val excludedTitlePatterns by excludedTitlePatternsViewModel.patterns.collectAsStateWithLifecycle()
    val useWallpaperColors by wallpaperColorsViewModel.enabled.collectAsStateWithLifecycle()
    val support by supportViewModel.uiState.collectAsStateWithLifecycle()
    val activity = LocalActivity.current
    MainScreen(
        geminiAvailability = geminiAvailability,
        musicAccess = musicAccess.state,
        onRequestMusicAccess = musicAccess.request,
        excludedTitlePatterns = excludedTitlePatterns,
        onAddExcludedTitlePattern = excludedTitlePatternsViewModel::add,
        onRemoveExcludedTitlePattern = excludedTitlePatternsViewModel::remove,
        useWallpaperColors = useWallpaperColors,
        onUseWallpaperColorsChange = wallpaperColorsViewModel::set,
        support = support,
        onTip = { tip -> activity?.let { supportViewModel.tip(activity = it, tip = tip) } },
        modifier = modifier,
    )
}

@Composable
internal fun MainScreen(
    geminiAvailability: GeminiAvailability,
    musicAccess: MusicAccess,
    onRequestMusicAccess: () -> Unit,
    excludedTitlePatterns: List<String>,
    onAddExcludedTitlePattern: (String) -> Unit,
    onRemoveExcludedTitlePattern: (String) -> Unit,
    useWallpaperColors: Boolean,
    onUseWallpaperColorsChange: (Boolean) -> Unit,
    support: SupportUiState,
    onTip: (Tip) -> Unit,
    modifier: Modifier = Modifier,
) {
    Scaffold(
        modifier = modifier,
        contentWindowInsets = ScaffoldDefaults.contentWindowInsets.union(WindowInsets.ime),
    ) { innerPadding ->
        when (geminiAvailability) {
            GeminiAvailability.Unavailable -> {
                GeminiUnavailableContent(contentPadding = innerPadding)
            }

            GeminiAvailability.Checking -> {
                ScrollingContent(contentPadding = innerPadding) {
                    GeminiCheckingCard()
                }
            }

            GeminiAvailability.Available -> {
                ScrollingContent(contentPadding = innerPadding) {
                    when (musicAccess) {
                        MusicAccess.NotGranted -> {
                            SetupCard(onRequestMusicAccess = onRequestMusicAccess)
                        }

                        MusicAccess.Granted -> {
                            ReadyCard()
                            RequestsSection()
                        }
                    }
                    ExcludedTitlePatternsSection(
                        patterns = excludedTitlePatterns,
                        onAddPattern = onAddExcludedTitlePattern,
                        onRemovePattern = onRemoveExcludedTitlePattern,
                    )
                    WallpaperColorsSection(
                        useWallpaperColors = useWallpaperColors,
                        onUseWallpaperColorsChange = onUseWallpaperColorsChange,
                    )
                    SupportSection(
                        support = support,
                        onTip = onTip,
                    )
                }
            }
        }
    }
}

@Composable
private fun ScrollingContent(
    contentPadding: PaddingValues,
    content: @Composable () -> Unit,
) {
    Column(
        modifier =
            Modifier
                .fillMaxSize()
                .padding(contentPadding)
                .verticalScroll(rememberScrollState()),
    ) {
        AppHeader()
        Column(
            modifier = Modifier.padding(start = 16.dp, top = 8.dp, end = 16.dp, bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            content()
        }
    }
}

@Composable
private fun AppHeader() {
    Row(
        modifier = Modifier.padding(start = 20.dp, top = 20.dp, end = 20.dp, bottom = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Image(
            painter = painterResource(R.drawable.dj_mini_logo),
            contentDescription = null,
            modifier = Modifier.size(40.dp).clip(CircleShape),
        )
        Text(
            text = stringResource(R.string.app_name),
            modifier = Modifier.semantics { heading() },
            fontFamily = WordmarkFontFamily,
            fontWeight = FontWeight.SemiBold,
            fontSize = 26.sp,
            letterSpacing = (-0.01).em,
        )
    }
}

@Composable
private fun GeminiUnavailableContent(contentPadding: PaddingValues) {
    BoxWithConstraints(
        modifier =
            Modifier
                .fillMaxSize()
                .padding(contentPadding),
    ) {
        val screenHeight = maxHeight
        Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
            AppHeader()
            GeminiUnavailableMessage(modifier = Modifier.fillMaxWidth().heightIn(min = screenHeight - HEADER_HEIGHT))
        }
    }
}

@Composable
private fun GeminiUnavailableMessage(modifier: Modifier = Modifier) {
    Column(
        modifier = modifier.padding(start = 32.dp, top = 32.dp, end = 32.dp, bottom = 120.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp, Alignment.CenterVertically),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        IconBadge(
            iconRes = R.drawable.ic_error,
            iconSize = 32.dp,
            badgeSize = 72.dp,
            containerColor = MaterialTheme.colorScheme.errorContainer,
            contentColor = MaterialTheme.colorScheme.onErrorContainer,
        )
        Text(
            text = stringResource(R.string.gemini_availability_unavailable_title),
            modifier = Modifier.padding(top = 8.dp).semantics { heading() },
            style = HeroTitleStyle,
            textAlign = TextAlign.Center,
        )
        Text(
            text = stringResource(R.string.gemini_availability_unavailable),
            style = HeroBodyStyle,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
    }
}

private val HEADER_HEIGHT = 72.dp

@Preview(showBackground = true, showSystemUi = true)
@Composable
private fun ReadyPreview() {
    DjMiniTheme(useWallpaperColors = false) {
        MainScreen(
            geminiAvailability = GeminiAvailability.Available,
            musicAccess = MusicAccess.Granted,
            onRequestMusicAccess = {},
            excludedTitlePatterns = listOf("TV Size", "オフボーカル", "نسخة قصيرة"),
            onAddExcludedTitlePattern = {},
            onRemoveExcludedTitlePattern = {},
            useWallpaperColors = false,
            onUseWallpaperColorsChange = {},
            support =
                SupportUiState(
                    offers =
                        TipOffers.Available(
                            listOf(
                                TipOffer(tip = Tip.Small, formattedPrice = "$1.00"),
                                TipOffer(tip = Tip.Medium, formattedPrice = "$3.00"),
                                TipOffer(tip = Tip.Large, formattedPrice = "$5.00"),
                            ),
                        ),
                    lastResult = null,
                ),
            onTip = {},
        )
    }
}
