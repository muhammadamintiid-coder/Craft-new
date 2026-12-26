package com.muhammadamin.craft

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Analytics
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.GridView
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.TableChart
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.ui.graphics.Color
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.muhammadamin.craft.ui.screens.DashboardScreen
import com.muhammadamin.craft.ui.screens.DepartmentDataScreen
import com.muhammadamin.craft.ui.screens.LayoutDesignerScreen
import com.muhammadamin.craft.ui.screens.MatrixEditorScreen
import com.muhammadamin.craft.ui.screens.NewProjectScreen
import com.muhammadamin.craft.ui.screens.OptimizationSetupScreen
import com.muhammadamin.craft.ui.screens.ProjectManagerScreen
import com.muhammadamin.craft.ui.screens.ReportCenterScreen
import com.muhammadamin.craft.ui.screens.ResultsAnalysisScreen
import com.muhammadamin.craft.ui.screens.SettingsProfileScreen
import com.muhammadamin.craft.ui.screens.SetupScreen
import com.muhammadamin.craft.ui.screens.SimulationEngineScreen
import com.muhammadamin.craft.ui.screens.SplashScreen
import com.muhammadamin.craft.ui.i18n.tr
import com.muhammadamin.craft.ui.i18n.AppLanguageState
import com.muhammadamin.craft.ui.i18n.t
import com.muhammadamin.craft.ui.theme.CraftTheme
import com.muhammadamin.craft.viewmodel.AppScreen
import com.muhammadamin.craft.viewmodel.CraftViewModel

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            val vm: CraftViewModel = viewModel()
            val state by vm.uiState.collectAsState()

            CraftTheme(darkTheme = false) {
                CraftAppRoot(vm = vm)
            }
        }
    }
}

@Composable
fun CraftAppRoot(vm: CraftViewModel) {
    val state by vm.uiState.collectAsState()
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(state.toastMessage) {
        state.toastMessage?.let {
            snackbarHostState.showSnackbar(t(it))
            vm.clearToast()
        }
    }

    val language = state.preferences.language
    AppLanguageState.current = language
    val showBottomBar = state.currentScreen !in setOf(AppScreen.SPLASH, AppScreen.SETUP)

    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHostState) },
        bottomBar = {
            if (showBottomBar) {
                NavigationBar(containerColor = Color.White) {
                    NavigationBarItem(
                        colors = NavigationBarItemDefaults.colors(indicatorColor = Color.Transparent),
                        selected = state.currentScreen == AppScreen.DASHBOARD,
                        onClick = { vm.navigate(AppScreen.DASHBOARD) },
                        icon = { Icon(Icons.Outlined.Home, contentDescription = tr(language, "Beranda", "Home", "Laman Utama")) },
                        label = { Text(tr(language, "Beranda", "Home", "Laman Utama"), fontSize = 10.sp, maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center) }
                    )
                    NavigationBarItem(
                        colors = NavigationBarItemDefaults.colors(indicatorColor = Color.Transparent),
                        selected = state.currentScreen in setOf(
                            AppScreen.DEPARTMENT_DATA,
                            AppScreen.FLOW_MATRIX,
                            AppScreen.COST_MATRIX
                        ),
                        onClick = { vm.navigate(AppScreen.DEPARTMENT_DATA) },
                        icon = { Icon(Icons.Outlined.TableChart, contentDescription = tr(language, "Data", "Data", "Data")) },
                        label = { Text(tr(language, "Data", "Data", "Data"), fontSize = 10.sp, maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center) }
                    )
                    NavigationBarItem(
                        colors = NavigationBarItemDefaults.colors(indicatorColor = Color.Transparent),
                        selected = state.currentScreen == AppScreen.LAYOUT_DESIGNER,
                        onClick = { vm.navigate(AppScreen.LAYOUT_DESIGNER) },
                        icon = { Icon(Icons.Outlined.GridView, contentDescription = tr(language, "Layout", "Layout", "Susun Atur")) },
                        label = { Text(tr(language, "Layout", "Layout", "Susun Atur"), fontSize = 10.sp, maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center) }
                    )
                    NavigationBarItem(
                        colors = NavigationBarItemDefaults.colors(indicatorColor = Color.Transparent),
                        selected = state.currentScreen in setOf(
                            AppScreen.OPTIMIZATION_SETUP,
                            AppScreen.SIMULATION_ENGINE,
                            AppScreen.RESULTS_ANALYSIS
                        ),
                        onClick = { vm.navigate(AppScreen.OPTIMIZATION_SETUP) },
                        icon = { Icon(Icons.Outlined.Analytics, contentDescription = tr(language, "Optimasi", "Optimise", "Pengoptimuman")) },
                        label = { Text(tr(language, "Optimasi", "Optimise", "Pengoptimuman"), fontSize = 10.sp, maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center) }
                    )
                    NavigationBarItem(
                        colors = NavigationBarItemDefaults.colors(indicatorColor = Color.Transparent),
                        selected = state.currentScreen == AppScreen.REPORT_CENTER,
                        onClick = { vm.navigate(AppScreen.REPORT_CENTER) },
                        icon = { Icon(Icons.Outlined.Description, contentDescription = tr(language, "Laporan", "Report", "Laporan")) },
                        label = { Text(tr(language, "Laporan", "Report", "Laporan"), fontSize = 10.sp, maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center) }
                    )
                }
            }
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            when (state.currentScreen) {
                AppScreen.SPLASH -> SplashScreen(
                    progress = state.splashProgress,
                    status = state.splashStatus,
                    language = language
                )
                AppScreen.SETUP -> SetupScreen(
                    onSave = { name, inst, nim -> vm.saveProfile(name, inst, nim, isInitialSetup = true) }
                )
                AppScreen.DASHBOARD -> DashboardScreen(vm = vm)
                AppScreen.PROJECT_MANAGER -> ProjectManagerScreen(vm = vm)
                AppScreen.NEW_PROJECT -> NewProjectScreen(vm = vm)
                AppScreen.DEPARTMENT_DATA -> DepartmentDataScreen(vm = vm)
                AppScreen.FLOW_MATRIX -> MatrixEditorScreen(vm = vm, isFlow = true)
                AppScreen.COST_MATRIX -> MatrixEditorScreen(vm = vm, isFlow = false)
                AppScreen.LAYOUT_DESIGNER -> LayoutDesignerScreen(vm = vm)
                AppScreen.OPTIMIZATION_SETUP -> OptimizationSetupScreen(vm = vm)
                AppScreen.SIMULATION_ENGINE -> SimulationEngineScreen(vm = vm)
                AppScreen.RESULTS_ANALYSIS -> ResultsAnalysisScreen(vm = vm)
                AppScreen.REPORT_CENTER -> ReportCenterScreen(vm = vm)
                AppScreen.SETTINGS_PROFILE -> SettingsProfileScreen(vm = vm)
            }
        }
    }
}
