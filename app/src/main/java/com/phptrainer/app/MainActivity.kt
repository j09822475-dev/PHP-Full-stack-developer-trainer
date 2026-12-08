package com.phptrainer.app

import android.os.Bundle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material.icons.filled.RecordVoiceOver
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Today
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.toRoute
import com.phptrainer.app.data.content.ContentLang
import com.phptrainer.app.ui.OverviewViewModel
import com.phptrainer.app.ui.english.EnglishScreen
import com.phptrainer.app.ui.english.EnglishViewModel
import com.phptrainer.app.ui.english.StudioScreen
import com.phptrainer.app.ui.english.StudioViewModel
import com.phptrainer.app.ui.home.HomeScreen
import com.phptrainer.app.ui.progress.ProgressScreen
import com.phptrainer.app.ui.session.SessionScreen
import com.phptrainer.app.ui.session.SessionViewModel
import com.phptrainer.app.ui.settings.SettingsScreen
import com.phptrainer.app.ui.stories.StoryScreen
import com.phptrainer.app.ui.stories.StoryViewModel
import com.phptrainer.app.ui.theme.TrainerTheme
import com.phptrainer.app.ui.topics.TopicsScreen
import kotlinx.coroutines.launch
import kotlinx.serialization.Serializable

@Serializable object HomeRoute
@Serializable object TopicsRoute
@Serializable object ProgressRoute
@Serializable object EnglishRoute
@Serializable data class StudioRoute(val questionId: String)
@Serializable data class StoryRoute(val id: Long = 0)
@Serializable object VacancyRoute
@Serializable object SettingsRoute
@Serializable data class SessionRoute(val topicId: String? = null, val mock: Boolean = false)

private data class Tab(val route: Any, val label: Int, val icon: ImageVector)

private val tabs = listOf(
    Tab(HomeRoute, R.string.nav_home, Icons.Filled.Today),
    Tab(TopicsRoute, R.string.nav_topics, Icons.AutoMirrored.Filled.MenuBook),
    Tab(EnglishRoute, R.string.nav_english, Icons.Filled.RecordVoiceOver),
    Tab(ProgressRoute, R.string.nav_progress, Icons.Filled.BarChart),
    Tab(SettingsRoute, R.string.nav_settings, Icons.Filled.Settings),
)

class MainActivity : AppCompatActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val container = (application as TrainerApp).container
        setContent {
            TrainerTheme { TrainerNavHost(container) }
        }
    }
}

@Composable
private fun TrainerNavHost(container: AppContainer) {
    val nav = rememberNavController()
    val overviewVm: OverviewViewModel = viewModel(factory = viewModelFactory { initializer { OverviewViewModel(container) } })
    val overview by overviewVm.state.collectAsStateWithLifecycle()
    val lang = overview.settings.contentLang
    val snackbar = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val backStack by nav.currentBackStackEntryAsState()
    val destination = backStack?.destination
    val inSession = listOf(SessionRoute::class, StudioRoute::class, StoryRoute::class, VacancyRoute::class).any { destination?.hasRoute(it) == true }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbar) },
        bottomBar = {
            if (!inSession) {
                NavigationBar {
                    tabs.forEach { tab ->
                        NavigationBarItem(
                            selected = destination?.hasRoute(tab.route::class) == true,
                            onClick = {
                                nav.navigate(tab.route) {
                                    popUpTo(nav.graph.findStartDestination().id) { saveState = true }
                                    launchSingleTop = true
                                    restoreState = true
                                }
                            },
                            icon = { Icon(tab.icon, null) },
                            label = { Text(stringResource(tab.label)) },
                        )
                    }
                }
            }
        },
    ) { padding ->
        NavHost(
            navController = nav,
            startDestination = HomeRoute,
            modifier = if (inSession) Modifier else Modifier.padding(padding),
        ) {
            composable<HomeRoute> {
                HomeScreen(
                    overview,
                    contentRu = lang == ContentLang.RU,
                    onStartDaily = { nav.navigate(SessionRoute()) },
                    onStartMock = { nav.navigate(SessionRoute(mock = true)) },
                    onVacancy = { nav.navigate(VacancyRoute) },
                )
            }
            composable<TopicsRoute> {
                TopicsScreen(overview, lang, onPractice = { nav.navigate(SessionRoute(it)) })
            }
            composable<ProgressRoute> {
                val mocks by container.database.mocks().observeAll().collectAsStateWithLifecycle(emptyList())
                ProgressScreen(overview, lang, mocks)
            }
            composable<EnglishRoute> {
                val vm: EnglishViewModel = viewModel(factory = viewModelFactory { initializer { EnglishViewModel(container) } })
                EnglishScreen(
                    vm,
                    lang,
                    onOpenStudio = { nav.navigate(StudioRoute(it)) },
                    onOpenStory = { nav.navigate(StoryRoute(it)) },
                )
            }
            composable<StudioRoute> { entry ->
                val route = entry.toRoute<StudioRoute>()
                val vm: StudioViewModel = viewModel(
                    factory = viewModelFactory { initializer { StudioViewModel(container, route.questionId) } },
                )
                StudioScreen(vm, lang, onClose = { nav.popBackStack() })
            }
            composable<VacancyRoute> {
                com.phptrainer.app.ui.vacancy.VacancyScreen(
                    overview,
                    lang,
                    container.settings,
                    onPractice = { nav.navigate(SessionRoute(it)) },
                    onClose = { nav.popBackStack() },
                )
            }
            composable<StoryRoute> { entry ->
                val route = entry.toRoute<StoryRoute>()
                val vm: StoryViewModel = viewModel(
                    factory = viewModelFactory { initializer { StoryViewModel(container, route.id) } },
                )
                StoryScreen(vm, lang, isNew = route.id == 0L, onClose = { nav.popBackStack() })
            }
            composable<SettingsRoute> {
                SettingsScreen(
                    overview = overview,
                    repository = container.settings,
                    onReset = { overviewVm.resetProgress {} },
                    onMessage = { msg -> scope.launch { snackbar.showSnackbar(msg) } },
                    backup = container.backup,
                )
            }
            composable<SessionRoute> { entry ->
                val route = entry.toRoute<SessionRoute>()
                val vm: SessionViewModel = viewModel(
                    factory = viewModelFactory { initializer { SessionViewModel(container, route.topicId, route.mock) } },
                )
                val title = if (route.mock) {
                    stringResource(R.string.mock_title)
                } else {
                    route.topicId
                        ?.let { id -> overview.topics.firstOrNull { it.topic.id == id }?.topic?.title?.get(lang) }
                        ?: stringResource(R.string.session_title_daily)
                }
                SessionScreen(vm, title, onClose = { nav.popBackStack() })
            }
        }
    }
}
