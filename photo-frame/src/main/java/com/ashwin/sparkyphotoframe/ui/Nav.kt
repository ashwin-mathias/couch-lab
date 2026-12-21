package com.ashwin.sparkyphotoframe.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.ashwin.sparkyphotoframe.domain.Library
import com.ashwin.sparkyphotoframe.ui.screens.AboutScreen
import com.ashwin.sparkyphotoframe.ui.screens.CoverPickerScreen
import com.ashwin.sparkyphotoframe.ui.screens.DiagnosticsScreen
import com.ashwin.sparkyphotoframe.ui.screens.FreeSpaceScreen
import com.ashwin.sparkyphotoframe.ui.screens.HomeScreen
import com.ashwin.sparkyphotoframe.ui.screens.PickScreen
import com.ashwin.sparkyphotoframe.ui.screens.PlayerScreen
import com.ashwin.sparkyphotoframe.ui.screens.RenameScreen
import com.ashwin.sparkyphotoframe.ui.screens.SetDetailScreen
import com.ashwin.sparkyphotoframe.ui.screens.SettingsScreen
import com.ashwin.sparkyphotoframe.ui.screens.SignInScreen
import com.ashwin.sparkyphotoframe.ui.screens.WelcomeScreen

private const val SPACE = "space"

/** The screens and how Back and the buttons move between them. Back always goes one step back. */
@Composable
fun FrameNav(vm: AppViewModel) {
    val nav = rememberNavController()
    val sets by vm.sets.collectAsState()
    val limit by vm.storageLimitGb.collectAsState()
    val slideshow by vm.slideshow.collectAsState()

    // "Make room" is its own screen, opened whenever the app needs to ask what to delete.
    val asking = vm.space != null
    LaunchedEffect(asking) {
        val onSpace = nav.currentDestination?.route == SPACE
        if (asking && !onSpace) nav.navigate(SPACE)
        if (!asking && onSpace) nav.popBackStack()
    }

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
                onNewSet = { nav.navigate("pick?setId=-1") },
                onOpenSet = { nav.navigate("set/$it") },
                onSettings = { nav.navigate("settings") },
                onAbout = { nav.navigate("about") },
            )
        }
        composable(
            "pick?setId={setId}",
            arguments = listOf(navArgument("setId") { type = NavType.LongType; defaultValue = -1L }),
        ) { entry ->
            val target = entry.arguments?.getLong("setId")?.takeIf { it >= 0 }
            LaunchedEffect(Unit) { if (vm.pickIdle) vm.startPick(target) }
            val state = vm.pick
            LaunchedEffect(state) {
                if (state is PickState.Done) {
                    vm.resetPick()
                    nav.navigate("set/${state.setId}") { popUpTo("home") }
                }
            }
            PickScreen(
                state = state,
                adding = target != null,
                onRetry = { vm.startPick(target) },
                onCancel = { vm.cancelPick(); vm.resetPick(); nav.popBackStack() },
            )
        }
        composable("set/{id}", arguments = listOf(navArgument("id") { type = NavType.LongType })) { entry ->
            val id = entry.arguments?.getLong("id") ?: 0L
            SetDetailScreen(
                set = sets.firstOrNull { it.id == id },
                storageFull = vm.bytesUsed >= Library.limitBytes(limit),
                onPlay = { shuffle -> nav.navigate("play/$id?shuffle=$shuffle") },
                onAdd = { nav.navigate("pick?setId=$id") },
                onRename = { nav.navigate("rename/$id") },
                onChooseCover = { nav.navigate("cover/$id") },
                onMakeRoom = { vm.askToResume(id) },
                onTick = vm::refreshStorage,
                onDelete = { vm.deleteSet(id) { nav.popBackStack() } },
            )
        }
        composable(
            "play/{id}?shuffle={shuffle}",
            arguments = listOf(
                navArgument("id") { type = NavType.LongType },
                navArgument("shuffle") { type = NavType.BoolType; defaultValue = false },
            ),
        ) { entry ->
            val id = entry.arguments?.getLong("id") ?: 0L
            LaunchedEffect(id) { vm.markPlayed(id) }
            PlayerScreen(
                title = sets.firstOrNull { it.id == id }?.name.orEmpty(),
                shuffle = (entry.arguments?.getBoolean("shuffle") ?: false) || slideshow.alwaysShuffle,
                prefs = slideshow,
                load = { vm.photosIn(id) },
            )
        }
        composable("cover/{id}", arguments = listOf(navArgument("id") { type = NavType.LongType })) { entry ->
            val id = entry.arguments?.getLong("id") ?: 0L
            CoverPickerScreen(
                load = { vm.photosIn(id) },
                onPick = { photoId -> vm.setCover(id, photoId) { nav.popBackStack() } },
            )
        }
        composable("rename/{id}", arguments = listOf(navArgument("id") { type = NavType.LongType })) { entry ->
            val id = entry.arguments?.getLong("id") ?: 0L
            RenameScreen(
                current = sets.firstOrNull { it.id == id }?.name.orEmpty(),
                onSave = { name -> vm.rename(id, name) { nav.popBackStack() } },
                onCancel = { nav.popBackStack() },
            )
        }
        composable(SPACE) {
            val ask = vm.space
            if (ask != null) {
                FreeSpaceScreen(
                    ask = ask,
                    allSets = sets,
                    onDelete = { vm.freeSpace(it) },
                    onCancel = vm::cancelSpace,
                )
            }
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
                onClearAll = { vm.clearAll() },
                slideshow = slideshow,
                onSlideshow = { vm.setSlideshow(it) },
                sets = sets,
                onSignOut = { vm.signOut { nav.navigate("welcome") { popUpTo(nav.graph.id) { inclusive = true } } } },
            )
        }
        composable("diagnostics") { DiagnosticsScreen() }
        composable("about") { AboutScreen() }
    }
}
