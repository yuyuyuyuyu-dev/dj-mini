package dev.yuyuyuyuyu.djmini

import androidx.compose.runtime.Composable
import androidx.navigation3.runtime.entryProvider
import androidx.navigation3.runtime.rememberNavBackStack
import androidx.navigation3.ui.NavDisplay
import dev.yuyuyuyuyu.djmini.ui.licenses.OpenSourceLicensesScreen
import dev.yuyuyuyuyu.djmini.ui.main.MainScreen

@Composable
fun MainNavigation() {
    val backStack = rememberNavBackStack(Main)

    NavDisplay(
        backStack = backStack,
        onBack = { backStack.removeLastOrNull() },
        entryProvider =
            entryProvider {
                entry<Main> {
                    MainScreen(onOpenOpenSourceLicenses = { backStack.add(OpenSourceLicenses) })
                }
                entry<OpenSourceLicenses> {
                    OpenSourceLicensesScreen(onBack = { backStack.removeLastOrNull() })
                }
            },
    )
}
