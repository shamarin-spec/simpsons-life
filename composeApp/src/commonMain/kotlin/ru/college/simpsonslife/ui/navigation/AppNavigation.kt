package ru.college.simpsonslife.ui.navigation

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import androidx.savedstate.read
import kotlinx.coroutines.flow.Flow
import ru.college.simpsonslife.audio.Music
import ru.college.simpsonslife.ui.admin.AdminScreen
import ru.college.simpsonslife.ui.components.ScreenMusic
import ru.college.simpsonslife.ui.auth.LoginScreen
import ru.college.simpsonslife.ui.bank.BankScreen
import ru.college.simpsonslife.ui.casino.CasinoScreen
import ru.college.simpsonslife.ui.character.CharacterScreen
import ru.college.simpsonslife.ui.family.FamilyScreen
import ru.college.simpsonslife.ui.plant.PlantScreen
import ru.college.simpsonslife.ui.start.StartScreen

// Экраны приложения и их маршруты
sealed class Screen(val route: String) {
    object Start : Screen("start")
    object Login : Screen("login")
    object Family : Screen("family")
    object Admin : Screen("admin")
    object Casino : Screen("casino")
    object Bank : Screen("bank")
    object Character : Screen("character/{$ARG_CHARACTER_ID}") {
        fun createRoute(characterId: Long) = "character/$characterId"
    }
    object Plant : Screen("plant/{$ARG_CHARACTER_ID}") {
        fun createRoute(characterId: Long) = "plant/$characterId"
    }
}

const val ARG_CHARACTER_ID = "characterId"

// С какого экрана начинать: есть сохранённый токен — сначала проверим его на сервере
fun startRoute(hasToken: Boolean): String = if (hasToken) Screen.Start.route else Screen.Login.route

// Навигационный граф. После входа/выхода стек очищается, чтобы «Назад» не возвращал на предыдущий аккаунт.
// sessionExpired — сервер отклонил токен (выход на другом устройстве, смена пароля): возвращаемся ко входу.
@Composable
fun AppNavigation(
    startDestination: String,
    sessionExpired: Flow<Unit>,
    navController: NavHostController = rememberNavController()
) {
    val toLogin: () -> Unit = {
        navController.navigate(Screen.Login.route) {
            popUpTo(navController.graph.id) { inclusive = true }
        }
    }
    val toHome: (Boolean) -> Unit = { isAdmin ->
        navController.navigate(if (isAdmin) Screen.Admin.route else Screen.Family.route) {
            popUpTo(navController.graph.id) { inclusive = true }
        }
    }

    LaunchedEffect(Unit) {
        sessionExpired.collect {
            if (navController.currentDestination?.route != Screen.Login.route) toLogin()
        }
    }

    NavHost(navController = navController, startDestination = startDestination) {
        composable(Screen.Start.route) {
            ScreenMusic(Music.MAIN)
            StartScreen(onLoggedIn = toHome, onLoggedOut = toLogin)
        }

        composable(Screen.Login.route) {
            ScreenMusic(Music.MAIN)
            LoginScreen(onLoginSuccess = toHome)
        }

        composable(Screen.Admin.route) {
            ScreenMusic(Music.MAIN)
            AdminScreen(onLogout = toLogin)
        }

        composable(Screen.Family.route) {
            ScreenMusic(Music.MAIN)
            FamilyScreen(
                onOpenCharacter = { id -> navController.navigate(Screen.Character.createRoute(id)) },
                onOpenCasino = { navController.navigate(Screen.Casino.route) },
                onOpenBank = { navController.navigate(Screen.Bank.route) },
                onOpenPlant = { id -> navController.navigate(Screen.Plant.createRoute(id)) },
                onLogout = toLogin
            )
        }

        composable(Screen.Casino.route) {
            ScreenMusic(Music.CASINO)
            CasinoScreen(onBack = { navController.popBackStack() })
        }

        composable(Screen.Bank.route) {
            ScreenMusic(Music.MAIN)
            BankScreen(onBack = { navController.popBackStack() })
        }

        composable(
            route = Screen.Character.route,
            arguments = listOf(navArgument(ARG_CHARACTER_ID) { type = NavType.LongType })
        ) { backStackEntry ->
            val characterId = backStackEntry.arguments?.read { getLong(ARG_CHARACTER_ID) } ?: 0L
            ScreenMusic(Music.MAIN)
            CharacterScreen(
                characterId = characterId,
                onBack = { navController.popBackStack() },
                onOpenPlant = { navController.navigate(Screen.Plant.createRoute(characterId)) }
            )
        }

        composable(
            route = Screen.Plant.route,
            arguments = listOf(navArgument(ARG_CHARACTER_ID) { type = NavType.LongType })
        ) { backStackEntry ->
            val characterId = backStackEntry.arguments?.read { getLong(ARG_CHARACTER_ID) } ?: 0L
            ScreenMusic(Music.PLANT)
            PlantScreen(characterId = characterId, onBack = { navController.popBackStack() })
        }
    }
}
