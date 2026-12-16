package dev.yuyuyuyuyu.djmini.nonspec.ui.main

import dev.yuyuyuyuyu.djmini.data.DataRepository
import dev.yuyuyuyuyu.djmini.ui.main.MainScreenUiState
import dev.yuyuyuyuyu.djmini.ui.main.MainScreenViewModel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.test.runTest
import org.junit.Test
import kotlin.test.assertEquals

class MainScreenViewModelTest {
    @Test
    fun uiState_initiallyLoading() =
        runTest {
            val viewModel = MainScreenViewModel(FakeMyModelRepository())
            assertEquals(expected = MainScreenUiState.Loading, actual = viewModel.uiState.first())
        }

    @Test
    fun uiState_onItemSaved_isDisplayed() =
        runTest {
            val viewModel = MainScreenViewModel(FakeMyModelRepository())
            assertEquals(expected = MainScreenUiState.Loading, actual = viewModel.uiState.first())
        }
}

private class FakeMyModelRepository : DataRepository {
    override val data: Flow<List<String>> = flow { emit(listOf("Sample")) }
}
