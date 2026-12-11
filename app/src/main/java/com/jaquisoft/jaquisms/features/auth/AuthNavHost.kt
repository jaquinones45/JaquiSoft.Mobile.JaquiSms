package com.jaquisoft.jaquisms.features.auth

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController

object AuthRoutes {
    const val LOGIN = "auth/login"
    const val REGISTER = "auth/register"
    const val RECOVERY = "auth/recovery"
}

@Composable
fun AuthNavHost(modifier: Modifier = Modifier) {
    val navController = rememberNavController()
    NavHost(
        navController = navController,
        startDestination = AuthRoutes.LOGIN,
        modifier = modifier,
    ) {
        composable(AuthRoutes.LOGIN) {
            LoginScreen(
                onOpenRegister = { navController.navigate(AuthRoutes.REGISTER) },
                onForgotPassword = { navController.navigate(AuthRoutes.RECOVERY) },
            )
        }
        composable(AuthRoutes.REGISTER) {
            RegisterScreen(onBackToLogin = { navController.popBackStack() })
        }
        composable(AuthRoutes.RECOVERY) {
            PasswordRecoveryScreen(onBackToLogin = { navController.popBackStack() })
        }
    }
}
