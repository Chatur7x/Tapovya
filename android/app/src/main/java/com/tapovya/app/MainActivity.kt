package com.tapovya.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Chat
import androidx.compose.material.icons.filled.FitnessCenter
import androidx.compose.material.icons.filled.Insights
import androidx.compose.material.icons.filled.LocalFireDepartment
import androidx.compose.material.icons.filled.Today
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.tapovya.app.core.theme.TapovyaTheme
import com.tapovya.app.core.data.prefs.SettingsStore
import com.tapovya.app.feature.coach.CoachScreen
import com.tapovya.app.feature.food.FoodHomeScreen
import com.tapovya.app.feature.food.ManualMealScreen
import com.tapovya.app.feature.food.MealDetailScreen
import com.tapovya.app.feature.food.MealCaptureScreen
import com.tapovya.app.feature.food.MealReviewScreen
import com.tapovya.app.feature.food.SuggestionsScreen
import com.tapovya.app.feature.onboarding.OnboardingScreen
import com.tapovya.app.feature.onboarding.WelcomeScreen
import com.tapovya.app.feature.products.ProductEntryScreen
import com.tapovya.app.feature.products.ProductHistoryScreen
import com.tapovya.app.feature.products.ProductResultScreen
import com.tapovya.app.feature.progress.ProgressScreen
import com.tapovya.app.feature.settings.SettingsScreen
import com.tapovya.app.feature.skinhair.CompareScreen
import com.tapovya.app.feature.skinhair.SkinHairCaptureScreen
import com.tapovya.app.feature.skinhair.SkinHairHomeScreen
import com.tapovya.app.feature.today.TodayScreen
import com.tapovya.app.feature.train.ActiveSessionScreen
import com.tapovya.app.feature.train.ExerciseLibraryScreen
import com.tapovya.app.feature.train.TrainHomeScreen
import com.tapovya.app.feature.train.SessionDetailScreen
import org.koin.compose.koinInject

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            TapovyaTheme {
                TapovyaRoot()
            }
        }
    }
}

object Routes {
    const val WELCOME = "welcome"
    const val ONBOARDING = "onboarding/{demoMode}"
    const val TODAY = "today"
    const val TRAIN = "train"
    const val TRAIN_ACTIVE = "train/active/{sessionId}"
    const val TRAIN_DETAIL = "train/detail/{sessionId}"
    const val TRAIN_LIBRARY = "train/library"
    const val FOOD = "food"
    const val FOOD_CAPTURE = "food/capture"
    const val FOOD_REVIEW = "food/review/{photoPath}"
    const val FOOD_MANUAL = "food/manual"
    const val FOOD_MANUAL_EDIT = "food/manual/{mealId}"
    const val FOOD_DETAIL = "food/meal/{mealId}"
    const val FOOD_SUGGESTIONS = "food/suggestions"
    const val PRODUCTS_ENTRY = "products/entry"
    const val PRODUCTS_HISTORY = "products/history"
    const val PRODUCTS_RESULT = "products/result/{scanId}"
    const val SKINHAIR = "skinhair"
    const val SKINHAIR_CAPTURE = "skinhair/capture/{type}"
    const val SKINHAIR_COMPARE = "skinhair/compare/{type}"
    const val PROGRESS = "progress"
    const val COACH = "coach"
    const val SETTINGS = "settings"

    fun trainActive(sessionId: String) = "train/active/$sessionId"
    fun trainDetail(sessionId: String) = "train/detail/$sessionId"
    fun foodReview(photoPath: String) = "food/review/${android.net.Uri.encode(photoPath)}"
    fun foodDetail(mealId: String) = "food/meal/$mealId"
    fun foodEdit(mealId: String) = "food/manual/$mealId"
    fun productResult(scanId: String) = "products/result/$scanId"
    fun skinhairCapture(type: String) = "skinhair/capture/$type"
    fun skinhairCompare(type: String) = "skinhair/compare/$type"
}

private data class Tab(val route: String, val label: String, val icon: ImageVector)

private val tabs = listOf(
    Tab(Routes.TODAY, "Today", Icons.Filled.Today),
    Tab(Routes.TRAIN, "Train", Icons.Filled.FitnessCenter),
    Tab(Routes.FOOD, "Food", Icons.Filled.LocalFireDepartment),
    Tab(Routes.PROGRESS, "Progress", Icons.Filled.Insights),
    Tab(Routes.COACH, "Coach", Icons.Filled.Chat),
)

@Composable
private fun TapovyaRoot() {
    val settings = koinInject<SettingsStore>()
    val onboardingDone by settings.onboardingDone.collectAsState(initial = null)
    if (onboardingDone == null) return
    val startDestination = remember { if (onboardingDone == true) Routes.TODAY else Routes.WELCOME }
    val navController = rememberNavController()
    val backStack by navController.currentBackStackEntryAsState()
    val currentRoute = backStack?.destination?.route

    // Entry flow: welcome -> onboarding -> main app (persisted flag).
    val showOnboarding = currentRoute == Routes.WELCOME || currentRoute == Routes.ONBOARDING

    Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        Scaffold(
            containerColor = MaterialTheme.colorScheme.background,
            bottomBar = {
                if (!showOnboarding && tabs.any { it.route == currentRoute }) {
                    NavigationBar(containerColor = MaterialTheme.colorScheme.surface, tonalElevation = 0.dp) {
                        tabs.forEach { tab ->
                            NavigationBarItem(
                                selected = currentRoute == tab.route,
                                onClick = {
                                    navController.navigate(tab.route) {
                                        popUpTo(navController.graph.findStartDestination().id) { saveState = true }
                                        launchSingleTop = true
                                        restoreState = true
                                    }
                                },
                                icon = { Icon(tab.icon, contentDescription = tab.label) },
                                label = { Text(tab.label) },
                                colors = NavigationBarItemDefaults.colors(
                                    selectedIconColor = MaterialTheme.colorScheme.primary,
                                    selectedTextColor = MaterialTheme.colorScheme.primary,
                                    indicatorColor = MaterialTheme.colorScheme.primaryContainer,
                                    unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                    unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                ),
                            )
                        }
                    }
                }
            },
        ) { padding ->
            NavHost(
                navController = navController,
                startDestination = startDestination,
                modifier = Modifier.padding(top = padding.calculateTopPadding(), bottom = padding.calculateBottomPadding()),
                enterTransition = { com.tapovya.app.core.theme.Motion.enterSlide() },
                exitTransition = { com.tapovya.app.core.theme.Motion.exitFade() },
                popEnterTransition = { com.tapovya.app.core.theme.Motion.popEnterSlide() },
                popExitTransition = { com.tapovya.app.core.theme.Motion.popExitSlide() },
            ) {
                composable(Routes.WELCOME) {
                    WelcomeScreen(
                        onStart = { navController.navigate("onboarding/false") { popUpTo(Routes.WELCOME) { inclusive = true } } },
                        onDemo = { navController.navigate("onboarding/true") { popUpTo(Routes.WELCOME) { inclusive = true } } },
                    )
                }
                composable(Routes.ONBOARDING) { entry ->
                    OnboardingScreen(demoMode = entry.arguments?.getString("demoMode") == "true", onDone = {
                        navController.navigate(Routes.TODAY) { popUpTo(Routes.ONBOARDING) { inclusive = true } }
                    })
                }
                composable(Routes.TODAY) {
                    TodayScreen(
                        onTrain = { navController.navigate(Routes.TRAIN) },
                        onFood = { navController.navigate(Routes.FOOD) },
                        onSkinHair = { navController.navigate(Routes.SKINHAIR) },
                        onProducts = { navController.navigate(Routes.PRODUCTS_ENTRY) },
                        onCoach = { navController.navigate(Routes.COACH) },
                        onSettings = { navController.navigate(Routes.SETTINGS) },
                    )
                }
                composable(Routes.TRAIN) {
                    TrainHomeScreen(
                        onStartSession = { id -> navController.navigate(Routes.trainActive(id)) },
                        onLibrary = { navController.navigate(Routes.TRAIN_LIBRARY) },
                        onOpenSession = { id -> navController.navigate(Routes.trainDetail(id)) },
                    )
                }
                composable(Routes.TRAIN_ACTIVE) { entry ->
                    ActiveSessionScreen(
                        sessionId = entry.arguments?.getString("sessionId").orEmpty(),
                        onFinished = { navController.popBackStack() },
                    )
                }
                composable(Routes.TRAIN_DETAIL) { entry ->
                    SessionDetailScreen(
                        sessionId = entry.arguments?.getString("sessionId").orEmpty(),
                        onBack = { navController.popBackStack() },
                    )
                }
                composable(Routes.TRAIN_LIBRARY) {
                    ExerciseLibraryScreen(onBack = { navController.popBackStack() })
                }
                composable(Routes.FOOD) {
                    FoodHomeScreen(
                        onCapture = { navController.navigate(Routes.FOOD_CAPTURE) },
                        onManual = { navController.navigate(Routes.FOOD_MANUAL) },
                        onSuggestions = { navController.navigate(Routes.FOOD_SUGGESTIONS) },
                        onScanProduct = { navController.navigate(Routes.PRODUCTS_ENTRY) },
                        onOpenMeal = { id -> navController.navigate(Routes.foodDetail(id)) },
                    )
                }
                composable(Routes.FOOD_CAPTURE) {
                    MealCaptureScreen(
                        onCaptured = { path -> navController.navigate(Routes.foodReview(path)) },
                        onManual = { navController.navigate(Routes.FOOD_MANUAL) { popUpTo(Routes.FOOD) } },
                        onBack = { navController.popBackStack() },
                    )
                }
                composable(Routes.FOOD_REVIEW) { entry ->
                    MealReviewScreen(
                        photoPath = entry.arguments?.getString("photoPath").orEmpty(),
                        onDone = { navController.popBackStack(Routes.FOOD, inclusive = false) },
                        onManual = { navController.navigate(Routes.FOOD_MANUAL) { popUpTo(Routes.FOOD) } },
                    )
                }
                composable(Routes.FOOD_MANUAL) {
                    ManualMealScreen(onDone = { navController.popBackStack() })
                }
                composable(Routes.FOOD_DETAIL) { entry ->
                    val id = entry.arguments?.getString("mealId").orEmpty()
                    MealDetailScreen(
                        mealId = id,
                        onBack = { navController.popBackStack() },
                        onEdit = { navController.navigate(Routes.foodEdit(id)) },
                    )
                }
                composable(Routes.FOOD_MANUAL_EDIT) { entry ->
                    ManualMealScreen(
                        mealId = entry.arguments?.getString("mealId"),
                        onDone = { navController.popBackStack(Routes.FOOD, inclusive = false) },
                    )
                }
                composable(Routes.FOOD_SUGGESTIONS) {
                    SuggestionsScreen(onBack = { navController.popBackStack() })
                }
                composable(Routes.PRODUCTS_ENTRY) {
                    ProductEntryScreen(
                        onResult = { scanId -> navController.navigate(Routes.productResult(scanId)) },
                        onBack = { navController.popBackStack() },
                        onHistory = { navController.navigate(Routes.PRODUCTS_HISTORY) },
                    )
                }
                composable(Routes.PRODUCTS_HISTORY) {
                    ProductHistoryScreen(
                        onBack = { navController.popBackStack() },
                        onOpen = { id -> navController.navigate(Routes.productResult(id)) },
                    )
                }
                composable(Routes.PRODUCTS_RESULT) { entry ->
                    ProductResultScreen(
                        scanId = entry.arguments?.getString("scanId").orEmpty(),
                        onBack = { navController.popBackStack() },
                    )
                }
                composable(Routes.SKINHAIR) {
                    SkinHairHomeScreen(
                        onCapture = { type -> navController.navigate(Routes.skinhairCapture(type)) },
                        onCompare = { type -> navController.navigate(Routes.skinhairCompare(type)) },
                        onSettings = { navController.navigate(Routes.SETTINGS) },
                    )
                }
                composable(Routes.SKINHAIR_CAPTURE) { entry ->
                    SkinHairCaptureScreen(
                        journalType = entry.arguments?.getString("type") ?: "skin",
                        onDone = { navController.popBackStack() },
                    )
                }
                composable(Routes.SKINHAIR_COMPARE) { entry ->
                    CompareScreen(
                        journalType = entry.arguments?.getString("type") ?: "skin",
                        onBack = { navController.popBackStack() },
                    )
                }
                composable(Routes.PROGRESS) {
                    ProgressScreen(
                        onSkinHair = { navController.navigate(Routes.SKINHAIR) },
                    )
                }
                composable(Routes.COACH) { CoachScreen() }
                composable(Routes.SETTINGS) { SettingsScreen() }
            }
        }
    }
}
