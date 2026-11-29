package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.FolderCopy
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.MenuBook
import androidx.compose.material.icons.filled.MovieCreation
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.LayoutDirection
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.media3.common.util.UnstableApi
import com.example.core.AppLanguage
import com.example.core.MidadContainer
import com.example.core.configureAppCheck
import com.example.designsystem.AnimatedSplashOverlay
import com.example.ui.screens.EditorScreen
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.LabDestination
import com.example.ui.screens.LabsHubScreen
import com.example.ui.screens.ProjectsAndSettingsScreen
import com.example.ui.screens.QuranStudioScreen
import com.example.ui.theme.MidadStudioTheme
import com.example.viewmodel.AiMusicViewModel
import com.example.viewmodel.AiStudioViewModel
import com.example.viewmodel.PhotoEditorViewModel
import com.example.viewmodel.QuranViewModel
import com.example.viewmodel.StudioViewModel
import kotlinx.coroutines.delay

enum class MidadMainTab(val labelAr: String, val labelEn: String, val testTag: String) {
    HOME("الرئيسية", "Home", "nav_home"),
    EDITOR("المحرر", "Editor", "nav_editor"),
    QURAN("القرآن", "Quran", "nav_quran"),
    LABS("المختبرات", "Labs", "nav_labs"),
    PROJECTS("المشاريع", "Projects", "nav_projects")
}

@UnstableApi
class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        configureAppCheck(this, intent)

        val container = MidadContainer(applicationContext)
        val studioVm = StudioViewModel(
            appContext = applicationContext,
            localRepo = container.localRepo,
            preferences = container.preferences,
            fontCatalog = container.fontCatalog,
            exportEngine = container.exportEngine
        )
        val quranVm = QuranViewModel(
            appContext = applicationContext,
            quranRepo = container.quranRepository,
            localRepo = container.localRepo,
            fontCatalog = container.fontCatalog,
            exportEngine = container.exportEngine,
            preferences = container.preferences
        )
        val aiVm = AiStudioViewModel(
            aiRepo = container.aiRepository,
            preferences = container.preferences
        )
        val musicVm = AiMusicViewModel(
            appContext = applicationContext,
            localRepo = container.localRepo,
            preferences = container.preferences,
            aiAnalyzer = container.aiMusicAnalyzer
        )
        val photoVm = PhotoEditorViewModel(
            appContext = applicationContext,
            aiRepo = container.aiRepository
        )

        setContent {
            MidadRootApp(
                container = container,
                studioVm = studioVm,
                quranVm = quranVm,
                aiVm = aiVm,
                musicVm = musicVm,
                photoVm = photoVm
            )
        }
    }
}

@UnstableApi
@Composable
fun MidadRootApp(
    container: MidadContainer,
    studioVm: StudioViewModel,
    quranVm: QuranViewModel,
    aiVm: AiStudioViewModel,
    musicVm: AiMusicViewModel,
    photoVm: PhotoEditorViewModel
) {
    val prefsState by studioVm.prefsState.collectAsStateWithLifecycle()
    val statusMsg by studioVm.statusMessage.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }

    var showSplash by remember { mutableStateOf(true) }
    var activeTab by remember { mutableStateOf(MidadMainTab.HOME) }
    var activeLab by remember { mutableStateOf<LabDestination?>(null) }
    var quranDailyOpen by remember { mutableStateOf(false) }
    var projectsSubTab by remember { mutableIntStateOf(0) }

    LaunchedEffect(Unit) {
        delay(1250L)
        showSplash = false
    }

    LaunchedEffect(statusMsg) {
        val msg = statusMsg ?: return@LaunchedEffect
        snackbarHostState.showSnackbar(msg)
        studioVm.clearStatusMessage()
    }

    val layoutDirection = when (prefsState.language) {
        AppLanguage.AR -> LayoutDirection.Rtl
        AppLanguage.EN -> LayoutDirection.Ltr
        AppLanguage.SYSTEM -> LocalLayoutDirection.current
    }
    val isArabic = layoutDirection == LayoutDirection.Rtl
    val screenWidthDp = LocalConfiguration.current.screenWidthDp
    val useNavigationRail = screenWidthDp >= 720

    CompositionLocalProvider(LocalLayoutDirection provides layoutDirection) {
        MidadStudioTheme(themeMode = prefsState.themeMode) {
            Box(modifier = Modifier.fillMaxSize()) {
                Scaffold(
                    contentWindowInsets = WindowInsets.safeDrawing,
                    snackbarHost = { SnackbarHost(snackbarHostState) },
                    bottomBar = {
                        if (!useNavigationRail) {
                            NavigationBar(
                                containerColor = MaterialTheme.colorScheme.surface
                            ) {
                                MidadMainTab.entries.forEach { tab ->
                                    NavigationBarItem(
                                        selected = activeTab == tab,
                                        onClick = {
                                            if (tab != MidadMainTab.LABS) activeLab = null
                                            activeTab = tab
                                        },
                                        icon = {
                                            Icon(
                                                imageVector = tabIcon(tab),
                                                contentDescription = if (isArabic) tab.labelAr else tab.labelEn
                                            )
                                        },
                                        label = { Text(if (isArabic) tab.labelAr else tab.labelEn) },
                                        modifier = Modifier.testTag(tab.testTag)
                                    )
                                }
                            }
                        }
                    }
                ) { innerPadding ->
                    Row(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(innerPadding)
                    ) {
                        if (useNavigationRail) {
                            NavigationRail(
                                modifier = Modifier.fillMaxHeight(),
                                containerColor = MaterialTheme.colorScheme.surface
                            ) {
                                MidadMainTab.entries.forEach { tab ->
                                    NavigationRailItem(
                                        selected = activeTab == tab,
                                        onClick = {
                                            if (tab != MidadMainTab.LABS) activeLab = null
                                            activeTab = tab
                                        },
                                        icon = {
                                            Icon(
                                                imageVector = tabIcon(tab),
                                                contentDescription = if (isArabic) tab.labelAr else tab.labelEn
                                            )
                                        },
                                        label = { Text(if (isArabic) tab.labelAr else tab.labelEn) },
                                        modifier = Modifier.testTag(tab.testTag)
                                    )
                                }
                            }
                        }

                        Box(modifier = Modifier.weight(1f).fillMaxSize()) {
                            when (activeTab) {
                                MidadMainTab.HOME -> HomeScreen(
                                    studioVm = studioVm,
                                    onOpenEditor = { activeTab = MidadMainTab.EDITOR },
                                    onOpenQuranStudio = { daily ->
                                        quranDailyOpen = daily
                                        activeTab = MidadMainTab.QURAN
                                    },
                                    onOpenLab = { lab ->
                                        activeLab = lab
                                        activeTab = MidadMainTab.LABS
                                    },
                                    onOpenProjectsAndSettings = { subIdx ->
                                        projectsSubTab = subIdx
                                        activeTab = MidadMainTab.PROJECTS
                                    }
                                )
                                MidadMainTab.EDITOR -> EditorScreen(
                                    studioVm = studioVm,
                                    onOpenAiMusicForVideo = {
                                        val proj = studioVm.currentProject.value
                                        val uris = proj.videoClips.map { android.net.Uri.parse(it.uriString) }
                                        musicVm.setContextMediaForAnalysis(uris, "مشروع: ${proj.title}")
                                        activeLab = LabDestination.AI_MUSIC_STUDIO
                                        activeTab = MidadMainTab.LABS
                                    }
                                )
                                MidadMainTab.QURAN -> QuranStudioScreen(
                                    quranVm = quranVm,
                                    fontCatalog = container.fontCatalog,
                                    openDailyChallengeDirectly = quranDailyOpen
                                )
                                MidadMainTab.LABS -> LabsHubScreen(
                                    activeLab = activeLab,
                                    onSelectLab = { activeLab = it },
                                    onNavigateToVideoEditor = { activeTab = MidadMainTab.EDITOR },
                                    studioVm = studioVm,
                                    aiVm = aiVm,
                                    musicVm = musicVm,
                                    photoVm = photoVm
                                )
                                MidadMainTab.PROJECTS -> ProjectsAndSettingsScreen(
                                    initialTab = projectsSubTab,
                                    studioVm = studioVm,
                                    cloudSyncRepo = container.cloudSyncRepository,
                                    onOpenEditor = { activeTab = MidadMainTab.EDITOR }
                                )
                            }
                        }
                    }
                }

                AnimatedVisibility(
                    visible = showSplash,
                    exit = fadeOut()
                ) {
                    AnimatedSplashOverlay()
                }
            }
        }
    }
}

private fun tabIcon(tab: MidadMainTab) = when (tab) {
    MidadMainTab.HOME -> Icons.Default.Home
    MidadMainTab.EDITOR -> Icons.Default.MovieCreation
    MidadMainTab.QURAN -> Icons.Default.MenuBook
    MidadMainTab.LABS -> Icons.Default.AutoAwesome
    MidadMainTab.PROJECTS -> Icons.Default.FolderCopy
}
