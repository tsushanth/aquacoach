package com.factory.aquacoach

import android.app.Application
import androidx.lifecycle.ViewModelStore
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.ComposeNavigator
import androidx.navigation.compose.composable
import androidx.navigation.createGraph
import androidx.navigation.navArgument
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

@RunWith(AndroidJUnit4::class)
@Config(application = Application::class)
class BottomTabNavigationTest {

    private val tabRoutes = listOf("home", "history", "settings")

    private fun navController(startDestination: String): NavHostController {
        val context = ApplicationProvider.getApplicationContext<Application>()
        return NavHostController(context).apply {
            navigatorProvider.addNavigator(ComposeNavigator())
            setViewModelStore(ViewModelStore())
            graph = createGraph(startDestination = startDestination) {
                tabRoutes.forEach { route -> composable(route) {} }
                composable(
                    route = "paywall/{trigger}",
                    arguments = listOf(navArgument("trigger") { type = NavType.StringType })
                ) {}
            }
        }
    }

    private fun NavHostController.tapEveryTab() {
        (tabRoutes + tabRoutes.reversed()).forEach { route ->
            navigateToBottomTab(route)
            assertEquals(route, currentDestination?.route)
        }
    }

    @Test
    fun `every tab opens after the onboarding paywall start destination`() {
        val nav = navController(startDestination = "paywall/onboarding")
        // Same as closing the onboarding paywall in MainActivity.
        nav.navigate("home") { popUpTo("paywall/{trigger}") { inclusive = true } }

        nav.tapEveryTab()
    }

    @Test
    fun `every tab opens when the app starts on home`() {
        navController(startDestination = "home").tapEveryTab()
    }
}
