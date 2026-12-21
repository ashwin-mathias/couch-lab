package com.ashwin.sparkyphotoframe.ui

import android.widget.Toast
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.platform.LocalContext
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.ashwin.sparkyphotoframe.ui.screens.DiagnosticsScreen
import com.ashwin.sparkyphotoframe.ui.screens.HomeScreen
import com.ashwin.sparkyphotoframe.ui.screens.SetDetailScreen
import com.ashwin.sparkyphotoframe.ui.screens.SettingsScreen
import com.ashwin.sparkyphotoframe.ui.screens.SignInScreen
import com.ashwin.sparkyphotoframe.ui.screens.WelcomeScreen

/** The screens and how Back and the buttons move between them. Back always goes one step back. */
@Composable
fun FrameNav(vm: AppViewModel) {
    val nav = rememberNavController()
    val ctx = LocalContext.current
    val sets by vm.sets.collectAsState()
    val limit by vm.storageLimitGb.collectAsState()
    fun notYet(what: String) =
        Toast.makeText(ctx, "$what arrives in the next update", Toast.LENGTH_SHORT).show()

    NavHost(nav, startDestination = if (vm.signedIn) "home" else "welcome") {
        composable("welcome") { WelcomeScreen(onSignIn = { nav.navigate("signin") }) }
        composable("signin") {
            LaunchedEffect(vm.signedIn) {
                if (vm.signedIn) nav.navigate("home") { popUpTo(nav.graph.id) { inclusive = true } }
            }
            SignInScreen(
                state = vm.signIn,
                onStart = vm::startSignIn,
                onCancel = { vm.cancelSignIn(); nav.popBackStack() },
            )
        }
        composable("home") {
            HomeScreen(
                sets = sets,
                onNewSet = { notYet("Picking photos") },
                onOpenSet = { nav.navigate("set/$it") },
                onSettings = { nav.navigate("settings") },
            )
        }
        composable("set/{id}", arguments = listOf(navArgument("id") { type = NavType.LongType })) { entry ->
            val id = entry.arguments?.getLong("id") ?: 0L
            SetDetailScreen(
                set = sets.firstOrNull { it.id == id },
                onNotYet = ::notYet,
                onDelete = { vm.deleteSet(id) { nav.popBackStack() } },
            )
        }
        composable("settings") {
            SettingsScreen(
                bytesUsed = vm.bytesUsed,
                limitGb = limit,
                updateStatus = vm.updateStatus,
                onRefresh = vm::refreshStorage,
                onNextLimit = { vm.nextStorageLimit() },
                onCheckUpdate = { vm.checkForUpdate() },
                onDiagnostics = { nav.navigate("diagnostics") },
                onSignOut = { vm.signOut { nav.navigate("welcome") { popUpTo(nav.graph.id) { inclusive = true } } } },
            )
        }
        composable("diagnostics") { DiagnosticsScreen() }
    }
}
