package com.jaquisoft.jaquisms.features.auth

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.jaquisoft.jaquisms.features.onboarding.OnboardingScreen

object AuthRoutes {
    const val ONBOARDING = "auth/onboarding"
    const val LOGIN = "auth/login"
    const val REGISTER = "auth/register"
    const val RECOVERY = "auth/recovery"
}

@Composable
fun AuthNavHost(
    onboardingCompleted: Boolean,
    onOnboardingCompleted: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val navController = rememberNavController()
    NavHost(
        navController = navController,
        startDestination = if (onboardingCompleted) AuthRoutes.LOGIN else AuthRoutes.ONBOARDING,
        modifier = modifier,
    ) {
        composable(AuthRoutes.ONBOARDING) {
            OnboardingScreen(
                onContinue = {
                    onOnboardingCompleted()
                    navController.navigate(AuthRoutes.LOGIN) {
                        popUpTo(AuthRoutes.ONBOARDING) { inclusive = true }
                    }
                },
            )
        }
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