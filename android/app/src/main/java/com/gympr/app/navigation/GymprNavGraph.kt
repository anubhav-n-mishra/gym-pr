package com.gympr.app.navigation

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.gympr.app.data.GymprRepository
import com.gympr.app.data.TokenStore
import com.gympr.app.network.RetrofitClient
import com.gympr.app.ui.GymprViewModelFactory
import com.gympr.app.ui.screens.diet.DietScreen
import com.gympr.app.ui.screens.diet.DietViewModel
import com.gympr.app.ui.screens.gyms.GymDetailScreen
import com.gympr.app.ui.screens.gyms.GymDetailViewModel
import com.gympr.app.ui.screens.gyms.GymsScreen
import com.gympr.app.ui.screens.gyms.GymsViewModel
import com.gympr.app.ui.screens.home.HomeScreen
import com.gympr.app.ui.screens.home.HomeViewModel
import com.gympr.app.ui.screens.login.LoginScreen
import com.gympr.app.ui.screens.login.LoginViewModel
import com.gympr.app.ui.screens.progress.ProgressScreen
import com.gympr.app.ui.screens.progress.ProgressViewModel
import com.gympr.app.ui.screens.recordpr.RecordPrScreen
import com.gympr.app.ui.screens.recordpr.RecordPrViewModel
import com.gympr.app.ui.screens.register.RegisterScreen
import com.gympr.app.ui.screens.register.RegisterViewModel
import com.gympr.app.ui.screens.settings.SettingsScreen
import com.gympr.app.ui.screens.train.TrainScreen
import com.gympr.app.ui.screens.train.TrainViewModel
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.launch
import retrofit2.HttpException

@Composable
fun GymprNavGraph() {
    val navController: NavHostController = rememberNavController()
    val repository = remember { GymprRepository(RetrofitClient.api) }

    val context = LocalContext.current
    val tokenStore = remember { TokenStore(context) }
    val coroutineScope = rememberCoroutineScope()

    var authToken by remember { mutableStateOf<String?>(null) }
    var userName by remember { mutableStateOf("") }
    var userRole by remember { mutableStateOf("MEMBER") }

    // Whether we've finished checking DataStore for a saved token yet. Until
    // this flips true, we don't know if the user should start at Login or
    // Home -- rendering NavHost before that check completes would briefly
    // flash the Login screen even for an already-logged-in user.
    var startupCheckDone by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        authToken = tokenStore.tokenFlow.firstOrNull()
        startupCheckDone = true
    }

    if (!startupCheckDone) {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            CircularProgressIndicator()
        }
        return
    }

    fun handleAuthSuccess(token: String, name: String) {
        authToken = token
        userName = name
        coroutineScope.launch { tokenStore.saveToken(token) }
        navController.navigate(Routes.HOME) {
            popUpTo(0) { inclusive = true } // clear Login/Register from back stack entirely
        }
    }

    fun handleLogout() {
        authToken = null
        userName = ""
        userRole = "MEMBER"
        coroutineScope.launch { tokenStore.clearToken() }
        navController.navigate(Routes.LOGIN) {
            popUpTo(0) { inclusive = true }
        }
    }

    // Whenever we hold a token (fresh login, or restored after an app restart),
    // ask the server who it belongs to. This restores the name/role that aren't
    // stored on the phone, and logs out cleanly if the token has expired.
    LaunchedEffect(authToken) {
        val token = authToken ?: return@LaunchedEffect
        repository.getMe(token)
            .onSuccess { user ->
                userName = user.name
                userRole = user.role
            }
            .onFailure { error ->
                if (error is HttpException && error.code() == 401) handleLogout()
            }
    }

    // Tabs switch without piling up on the back stack; everything else is a normal push.
    val navigateTo: (String) -> Unit = { route ->
        if (route in Routes.TAB_ROUTES) {
            navController.navigate(route) {
                popUpTo(Routes.HOME) { saveState = true }
                launchSingleTop = true
                restoreState = true
            }
        } else {
            navController.navigate(route)
        }
    }

    NavHost(
        navController = navController,
        startDestination = if (authToken != null) Routes.HOME else Routes.LOGIN
    ) {

        composable(Routes.LOGIN) {
            val viewModel: LoginViewModel = viewModel(factory = GymprViewModelFactory(repository))
            LoginScreen(
                viewModel = viewModel,
                onLoginSuccess = { token, name -> handleAuthSuccess(token, name) },
                onNavigateToRegister = { navController.navigate(Routes.REGISTER) }
            )
        }

        composable(Routes.REGISTER) {
            val viewModel: RegisterViewModel = viewModel(factory = GymprViewModelFactory(repository))
            RegisterScreen(
                viewModel = viewModel,
                onRegisterSuccess = { token, name -> handleAuthSuccess(token, name) },
                onBackToLogin = { navController.popBackStack() }
            )
        }

        composable(Routes.HOME) {
            val token = authToken ?: return@composable
            val viewModel: HomeViewModel = viewModel(factory = GymprViewModelFactory(repository, token))
            HomeScreen(viewModel = viewModel, currentUserName = userName, onNavigate = navigateTo)
        }

        composable(Routes.PROGRESS) {
            val token = authToken ?: return@composable
            val viewModel: ProgressViewModel = viewModel(factory = GymprViewModelFactory(repository, token))
            ProgressScreen(viewModel = viewModel, onNavigate = navigateTo)
        }

        composable(Routes.GYMS) {
            val token = authToken ?: return@composable
            val viewModel: GymsViewModel = viewModel(factory = GymprViewModelFactory(repository, token))
            GymsScreen(
                viewModel = viewModel,
                onOpenGym = { gymId -> navController.navigate(Routes.gymDetail(gymId)) },
                onNavigate = navigateTo
            )
        }

        composable(
            route = Routes.GYM_DETAIL,
            arguments = listOf(navArgument("gymId") { type = NavType.StringType })
        ) { backStackEntry ->
            val token = authToken ?: return@composable
            val gymId = backStackEntry.arguments?.getString("gymId") ?: return@composable
            val viewModel: GymDetailViewModel =
                viewModel(factory = GymprViewModelFactory(repository, token, gymId = gymId))
            GymDetailScreen(viewModel = viewModel, onBack = { navController.popBackStack() })
        }

        composable(Routes.TRAIN) {
            val viewModel: TrainViewModel =
                viewModel(factory = GymprViewModelFactory(repository, context = context))
            TrainScreen(viewModel = viewModel, onNavigate = navigateTo)
        }

        composable(Routes.RECORD_PR) {
            val token = authToken ?: return@composable
            val viewModel: RecordPrViewModel = viewModel(factory = GymprViewModelFactory(repository, token))
            RecordPrScreen(
                viewModel = viewModel,
                onSaved = { navController.popBackStack() },
                onBack = { navController.popBackStack() },
                onFindGym = { navigateTo(Routes.GYMS) }
            )
        }

        composable(Routes.DIET) {
            val viewModel: DietViewModel =
                viewModel(factory = GymprViewModelFactory(repository, context = context))
            DietScreen(viewModel = viewModel, onNavigate = navigateTo)
        }

        composable(Routes.SETTINGS) {
            SettingsScreen(
                onLogout = { handleLogout() },
                onNavigate = navigateTo,
                userName = userName,
                userRole = userRole
            )
        }
    }
}
