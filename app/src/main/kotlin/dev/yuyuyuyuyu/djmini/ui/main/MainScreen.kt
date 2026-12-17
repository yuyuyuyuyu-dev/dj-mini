package dev.yuyuyuyuyu.djmini.ui.main

import androidx.activity.compose.LocalActivity
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.CenterAlignedTopAppBar
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import dev.yuyuyuyuyu.djmini.DjMiniApplication
import dev.yuyuyuyuyu.djmini.R
import dev.yuyuyuyuyu.djmini.data.DefaultDataRepository
import dev.yuyuyuyuyu.djmini.music.ExcludedTitlePatterns
import dev.yuyuyuyuyu.djmini.support.Tip
import dev.yuyuyuyuyu.djmini.support.TipOffer
import dev.yuyuyuyuyu.mycomposables.MyMaterialDynamicTheme

@Composable
fun MainScreen(
    modifier: Modifier = Modifier,
    viewModel: MainScreenViewModel = viewModel { MainScreenViewModel(DefaultDataRepository()) },
    excludedTitlePatternsViewModel: ExcludedTitlePatternsViewModel =
        viewModel { ExcludedTitlePatternsViewModel(ExcludedTitlePatterns(checkNotNull(this[APPLICATION_KEY]))) },
    supportViewModel: SupportViewModel =
        viewModel { SupportViewModel(tipShop = (checkNotNull(this[APPLICATION_KEY]) as DjMiniApplication).newTipShop()) },
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    when (val state = uiState) {
        MainScreenUiState.Loading -> {
            Box(
                modifier = modifier.fillMaxSize(),
                contentAlignment = Alignment.Center,
            ) {
                CircularProgressIndicator()
            }
        }

        is MainScreenUiState.Success -> {
            val geminiAvailability = rememberGeminiAvailability()
            val musicAccess = rememberMusicAccess()
            val excludedTitlePatterns by excludedTitlePatternsViewModel.patterns.collectAsStateWithLifecycle()
            val support by supportViewModel.uiState.collectAsStateWithLifecycle()
            val activity = LocalActivity.current
            MainScreen(
                data = state.data,
                geminiAvailability = geminiAvailability,
                musicAccess = musicAccess.state,
                onRequestMusicAccess = musicAccess.request,
                excludedTitlePatterns = excludedTitlePatterns,
                onAddExcludedTitlePattern = excludedTitlePatternsViewModel::add,
                onRemoveExcludedTitlePattern = excludedTitlePatternsViewModel::remove,
                support = support,
                onTip = { tip -> activity?.let { supportViewModel.tip(activity = it, tip = tip) } },
                modifier = modifier,
            )
        }

        is MainScreenUiState.Error -> {
            Text("Error loading data: ${state.throwable.message}")
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun MainScreen(
    data: List<String>,
    geminiAvailability: GeminiAvailability,
    musicAccess: MusicAccess,
    onRequestMusicAccess: () -> Unit,
    excludedTitlePatterns: List<String>,
    onAddExcludedTitlePattern: (String) -> Unit,
    onRemoveExcludedTitlePattern: (String) -> Unit,
    support: SupportUiState,
    onTip: (Tip) -> Unit,
    modifier: Modifier = Modifier,
) {
    Scaffold(
        modifier = modifier,
        topBar = {
            CenterAlignedTopAppBar(
                title = { Text(stringResource(R.string.app_name)) },
                colors =
                    TopAppBarDefaults.topAppBarColors(
                        containerColor = MaterialTheme.colorScheme.primaryContainer,
                        titleContentColor = MaterialTheme.colorScheme.primary,
                    ),
            )
        },
    ) { innerPadding ->

        Column(
            modifier =
                Modifier
                    .padding(innerPadding)
                    .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            data.forEach { Greeting(it) }
            when (geminiAvailability) {
                GeminiAvailability.Checking -> {
                    Row(
                        modifier = Modifier.padding(24.dp, 24.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        CircularProgressIndicator(modifier = Modifier.size(24.dp))
                        Text(stringResource(R.string.gemini_availability_checking))
                    }
                }

                GeminiAvailability.Available -> {
                    MusicAccessSection(musicAccess, onRequestMusicAccess)
                    ExcludedTitlePatternsSection(
                        patterns = excludedTitlePatterns,
                        onAddPattern = onAddExcludedTitlePattern,
                        onRemovePattern = onRemoveExcludedTitlePattern,
                        modifier = Modifier.padding(24.dp, 24.dp),
                    )
                }

                GeminiAvailability.Unavailable -> {
                    Text(
                        text = stringResource(R.string.gemini_availability_unavailable),
                        modifier = Modifier.padding(24.dp, 24.dp),
                        color = MaterialTheme.colorScheme.error,
                    )
                }
            }
            SupportSection(
                support = support,
                onTip = onTip,
                modifier = Modifier.padding(24.dp, 24.dp),
            )
        }
    }
}

@Composable
private fun MusicAccessSection(
    musicAccess: MusicAccess,
    onRequestMusicAccess: () -> Unit,
) {
    when (musicAccess) {
        MusicAccess.Granted -> {
            Text(
                text = stringResource(R.string.music_access_granted),
                modifier = Modifier.padding(24.dp, 24.dp),
            )
        }

        MusicAccess.NotGranted -> {
            Button(
                modifier = Modifier.padding(24.dp, 24.dp),
                onClick = onRequestMusicAccess,
            ) {
                Text(stringResource(R.string.music_access_request))
            }
        }
    }
}

@Composable
fun Greeting(
    name: String,
    modifier: Modifier = Modifier,
) {
    Text(
        text = "Hello $name!",
        modifier = modifier.padding(16.dp, 16.dp),
        style = MaterialTheme.typography.bodyLarge,
    )
}

@Preview(showBackground = true, showSystemUi = true)
@Composable
fun MainScreenPreview() {
    MyMaterialDynamicTheme {
        MainScreen(
            data = listOf("Android"),
            geminiAvailability = GeminiAvailability.Available,
            musicAccess = MusicAccess.NotGranted,
            onRequestMusicAccess = {},
            excludedTitlePatterns = listOf("TV Size"),
            onAddExcludedTitlePattern = {},
            onRemoveExcludedTitlePattern = {},
            support =
                SupportUiState(
                    offers =
                        TipOffers.Available(
                            listOf(
                                TipOffer(tip = Tip.Small, formattedPrice = "$0.99"),
                                TipOffer(tip = Tip.Medium, formattedPrice = "$2.99"),
                                TipOffer(tip = Tip.Large, formattedPrice = "$9.99"),
                            ),
                        ),
                    lastResult = null,
                ),
            onTip = {},
        )
    }
}
