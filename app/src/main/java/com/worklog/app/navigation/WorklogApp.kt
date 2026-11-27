package com.worklog.app.navigation

import android.net.Uri
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.foundation.layout.WindowInsets
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.worklog.app.data.repository.WorklogRepository
import com.worklog.app.feature.capture.CaptureScreen
import com.worklog.app.feature.capture.CaptureViewModel
import com.worklog.app.feature.home.HomeScreen
import com.worklog.app.feature.home.HomeViewModel
import com.worklog.app.feature.journal.EntryDetailScreen
import com.worklog.app.feature.journal.EntryDetailViewModel
import com.worklog.app.feature.journal.JournalScreen
import com.worklog.app.feature.journal.JournalViewModel
import com.worklog.app.feature.projects.ProjectsScreen
import com.worklog.app.feature.projects.ProjectsViewModel
import com.worklog.app.feature.settings.SettingsScreen
import com.worklog.app.ui.modelFactory
import kotlinx.coroutines.launch

private data class Destination(val route: String, val label: String, val icon: ImageVector)

@Composable
fun WorklogApp(repository: WorklogRepository) {
    val nav = rememberNavController()
    val current by nav.currentBackStackEntryAsState()
    val route = current?.destination?.route.orEmpty()
    val root = route == "home" || route.startsWith("journal") || route == "projects" || route == "settings"
    val snacks = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val homeModel: HomeViewModel = viewModel(factory = modelFactory { HomeViewModel(repository) })
    val projects by homeModel.projects.collectAsStateWithLifecycle()
    val destinations = listOf(
        Destination("home", "Home", Icons.Default.Home),
        Destination("journal", "Journal", Icons.AutoMirrored.Filled.List),
        Destination("projects", "Projects", Icons.Default.Build),
        Destination("settings", "Settings", Icons.Default.Settings),
    )
    val openJournal: (String?) -> Unit = { id ->
        nav.navigate(if (id == null) "journal" else "journal?projectId=${Uri.encode(id)}")
    }
    val capture: () -> Unit = { nav.navigate("capture") { launchSingleTop = true } }
    val openEntry: (String) -> Unit = { nav.navigate("entry/${Uri.encode(it)}") }
    val notice: (String) -> Unit = { text -> scope.launch { snacks.showSnackbar(text) } }

    Scaffold(
        // Child capture/detail scaffolds own the status bar and keyboard insets.
        contentWindowInsets = if (root) androidx.compose.material3.ScaffoldDefaults.contentWindowInsets else WindowInsets(0, 0, 0, 0),
        snackbarHost = { SnackbarHost(snacks) },
        bottomBar = {
            if (root) NavigationBar {
                destinations.forEach { destination ->
                    NavigationBarItem(selected = route.substringBefore('?') == destination.route,
                        onClick = { nav.navigate(destination.route) {
                            popUpTo(nav.graph.findStartDestination().id) { saveState = true }
                            launchSingleTop = true
                            restoreState = true
                        } }, icon = { Icon(destination.icon, contentDescription = null) }, label = { Text(destination.label) })
                }
            }
        },
        floatingActionButton = {
            if (route == "home" || route.startsWith("journal")) ExtendedFloatingActionButton(
                text = { Text("Quick capture") }, icon = { Icon(Icons.Default.Add, contentDescription = null) }, onClick = capture)
        },
    ) { padding ->
        Box(Modifier.padding(padding)) {
            NavHost(navController = nav, startDestination = "home") {
                composable("home") {
                    HomeScreen(homeModel, capture, openEntry, { openJournal(null) }, { nav.navigate("projects") }, { openJournal(it) })
                }
                composable("journal?projectId={projectId}", arguments = listOf(navArgument("projectId") {
                    type = NavType.StringType; nullable = true; defaultValue = null
                })) {
                    val model: JournalViewModel = viewModel(factory = modelFactory { JournalViewModel(it, repository) })
                    JournalScreen(model, projects.value.orEmpty(), openEntry, capture)
                }
                composable("projects") {
                    val model: ProjectsViewModel = viewModel(factory = modelFactory { ProjectsViewModel(it, repository) })
                    LaunchedEffect(model.message) { model.message?.let { notice(it); model.consumeMessage() } }
                    ProjectsScreen(model, projects, homeModel::retry) { openJournal(it) }
                }
                composable("settings") { SettingsScreen() }
                composable("capture?entryId={entryId}", arguments = listOf(navArgument("entryId") {
                    type = NavType.StringType; nullable = true; defaultValue = null
                })) {
                    val model: CaptureViewModel = viewModel(factory = modelFactory { CaptureViewModel(it, repository) })
                    CaptureScreen(model, { nav.popBackStack() }) {
                        nav.popBackStack()
                        notice(if (model.entryId == null) "Entry saved on this device" else "Entry updated")
                    }
                }
                composable("entry/{entryId}", arguments = listOf(navArgument("entryId") { type = NavType.StringType })) { stack ->
                    val id = requireNotNull(stack.arguments?.getString("entryId"))
                    val model: EntryDetailViewModel = viewModel(factory = modelFactory { EntryDetailViewModel(id, repository) })
                    EntryDetailScreen(model, { nav.popBackStack() }, { nav.navigate("capture?entryId=${Uri.encode(it)}") }) {
                        nav.popBackStack()
                        notice("Entry deleted")
                    }
                }
            }
        }
    }
}

