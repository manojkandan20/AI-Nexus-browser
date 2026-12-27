package com.manoj.nexus.ui

import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.animation.core.tween
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.manoj.nexus.designsystem.AiActivity
import com.manoj.nexus.designsystem.Nexus
import com.manoj.nexus.designsystem.NexusBackdrop
import com.manoj.nexus.designsystem.NexusTheme
import com.manoj.nexus.designsystem.ThemeChoice
import com.manoj.nexus.ui.screens.AgentScreen
import com.manoj.nexus.ui.screens.BookmarksScreen
import com.manoj.nexus.ui.screens.ClipboardScreen
import com.manoj.nexus.ui.screens.GraphScreen
import com.manoj.nexus.ui.screens.LearnScreen
import com.manoj.nexus.ui.screens.OnboardingDialog
import com.manoj.nexus.ui.screens.ReaderScreen
import com.manoj.nexus.ui.screens.ResearchResultsScreen
import com.manoj.nexus.ui.screens.SettingsScreen
import com.manoj.nexus.ui.screens.ShoppingScreen
import com.manoj.nexus.ui.screens.SimulatorScreen
import com.manoj.nexus.ui.screens.TabsScreen
import com.manoj.nexus.ui.screens.TimeTravelScreen
import com.manoj.nexus.ui.screens.TwinScreen
import com.manoj.nexus.ui.screens.WorkspaceDetailScreen
import com.manoj.nexus.ui.screens.WorkspacesScreen

@Composable
fun NexusApp(state: AppState) {
    val s = state.settings
    val dark = when (s.theme) {
        ThemeChoice.System -> isSystemInDarkTheme()
        ThemeChoice.Light -> false
        ThemeChoice.Dark -> true
    }
    val context = LocalContext.current
    val dynamic = if (s.dynamicColor && Build.VERSION.SDK_INT >= 31) {
        if (dark) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
    } else null
    val reduced = s.reduceMotionOverride || state.systemReducedMotion()
    val screen = state.screen
    // "AI is working" drives the theme shift: a request in flight, the ant researching, or an AI screen open.
    val aiActive = AiActivity.running > 0 || state.ant is AntState.Foraging || state.showAssistant ||
        screen is Screen.Agent || screen is Screen.Search || screen is Screen.Investigator || screen is Screen.Reader || screen == Screen.Learn || screen == Screen.Research

    NexusTheme(dark = dark, highContrast = s.highContrast, reducedMotion = reduced, mode = s.mode, dynamicScheme = dynamic, glass = s.glassTheme, aiActive = aiActive) {
        LaunchedEffect(s.dyslexiaReading, s.highContrast, s.simplifiedUi, dark) { state.browser.applyReadingStyle(dark) }
        BackHandler(enabled = true) {
            if (!state.back()) (context as? android.app.Activity)?.moveTaskToBack(true)
        }
        Surface(Modifier.fillMaxSize(), color = androidx.compose.ui.graphics.Color.Transparent, contentColor = MaterialTheme.colorScheme.onSurface) {
            Box(Modifier.fillMaxSize()) {
                NexusBackdrop()
                val motion = Nexus.motion
                AnimatedContent(
                    targetState = state.screen,
                    transitionSpec = { fadeIn(tween(motion.duration(200))) togetherWith fadeOut(tween(motion.duration(150))) },
                    label = "screen",
                ) { screen ->
                    when (screen) {
                        Screen.Browser -> BrowserScreen(state)
                        Screen.Tabs -> TabsScreen(state)
                        Screen.TimeTravel -> TimeTravelScreen(state)
                        Screen.Bookmarks -> BookmarksScreen(state)
                        Screen.Twin -> TwinScreen(state)
                        Screen.Graph -> GraphScreen(state)
                        is Screen.Agent -> AgentScreen(state, screen.goal)
                        Screen.Workspaces -> WorkspacesScreen(state)
                        is Screen.WorkspaceDetail -> WorkspaceDetailScreen(state, screen.id)
                        Screen.Simulator -> SimulatorScreen(state)
                        Screen.Shopping -> ShoppingScreen(state)
                        Screen.Settings -> SettingsScreen(state)
                        is Screen.Reader -> ReaderScreen(state, screen.view)
                        Screen.Learn -> LearnScreen(state)
                        Screen.Clipboard -> ClipboardScreen(state)
                        Screen.Research -> ResearchResultsScreen(state)
                        is Screen.Search -> com.manoj.nexus.ui.screens.SearchScreen(state, screen.query)
                        Screen.Modules -> com.manoj.nexus.ui.screens.ModulesScreen(state)
                        Screen.Goals -> com.manoj.nexus.ui.screens.GoalsScreen(state)
                        is Screen.GoalDetail -> com.manoj.nexus.ui.screens.GoalDetailScreen(state, screen.id)
                        is Screen.DecisionLab -> com.manoj.nexus.ui.screens.DecisionLabScreen(state, screen.tab)
                        is Screen.Investigator -> com.manoj.nexus.ui.screens.InvestigatorScreen(state, screen.question)
                        Screen.Journeys -> com.manoj.nexus.ui.screens.JourneysScreen(state)
                        is Screen.Replay -> com.manoj.nexus.ui.screens.ReplayScreen(state, screen.sessionId)
                        Screen.Radar -> com.manoj.nexus.ui.screens.RadarScreen(state)
                        Screen.Watches -> com.manoj.nexus.ui.screens.WatchesScreen(state)
                        Screen.FormGuide -> com.manoj.nexus.ui.screens.FormGuideScreen(state)
                        Screen.Skills -> com.manoj.nexus.ui.screens.SkillsScreen(state)
                        is Screen.SkillDetail -> com.manoj.nexus.ui.screens.SkillDetailScreen(state, screen.id)
                        Screen.Canvases -> com.manoj.nexus.ui.screens.CanvasesScreen(state)
                        is Screen.CanvasDetail -> com.manoj.nexus.ui.screens.CanvasDetailScreen(state, screen.id)
                        Screen.Rooms -> com.manoj.nexus.ui.screens.RoomsScreen(state)
                        is Screen.RoomDetail -> com.manoj.nexus.ui.screens.RoomDetailScreen(state, screen.id)
                        Screen.Focus -> com.manoj.nexus.ui.screens.FocusScreen(state)
                        Screen.Paths -> com.manoj.nexus.ui.screens.PathsScreen(state)
                        is Screen.PathDetail -> com.manoj.nexus.ui.screens.PathDetailScreen(state, screen.id)
                        Screen.Access -> com.manoj.nexus.ui.screens.AccessScreen(state)
                        is Screen.Handoff -> com.manoj.nexus.ui.screens.HandoffScreen(state, screen.incoming)
                    }
                }
                // The ant runs around the screen while Nexus researches (above everything, passes touches through).
                if (s.mascotEnabled) RoamingAnt(state.ant, onOpenResults = { state.open(Screen.Research) }, still = s.reduceMotionOverride)
                // Invisible polite live region: short status lines for TalkBack ("Bookmark added", "3 duplicate tabs closed").
                Text(
                    state.announcement,
                    modifier = Modifier
                        .size(1.dp)
                        .semantics { liveRegion = LiveRegionMode.Polite },
                    color = androidx.compose.ui.graphics.Color.Transparent,
                )
            }
        }
        if (!s.onboarded) OnboardingDialog(state)
    }
}
