package com.devsquid.convertercamera.ui

import androidx.activity.compose.LocalActivity
import androidx.compose.runtime.Composable
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.devsquid.convertercamera.ui.appframe.AppFrame
import com.devsquid.convertercamera.ui.selector.CurrencySelectorScreen
import com.devsquid.convertercamera.ui.settings.LicensesScreen
import kotlinx.serialization.Serializable


@Serializable
object CameraRoute

@Serializable
data class SelectorRoute(val mode: SelectorMode)

@Serializable
object LicensesRoute


@Composable
fun AppNavHost(
    navController: NavHostController = rememberNavController(),
) {
    val activity = LocalActivity.current
    NavHost(navController = navController, startDestination = CameraRoute) {
        composable<CameraRoute> {
            AppFrame(
                onNavigateToSelectorRoute = { mode ->
                    navController.navigate(SelectorRoute(mode))
                },
                onNavigateToLicenses = { navController.navigate(LicensesRoute) },
                onBack = { navController.popBackStack() },
                onClose = { activity?.finish() }
            )
        }
        composable<SelectorRoute> {
            CurrencySelectorScreen(
                onBack = { navController.popBackStack() }
            )
        }
        composable<LicensesRoute> {
            LicensesScreen(onBack = { navController.popBackStack() })
        }
    }
}