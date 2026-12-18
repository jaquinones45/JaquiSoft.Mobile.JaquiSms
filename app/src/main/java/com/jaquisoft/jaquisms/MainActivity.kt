package com.jaquisoft.jaquisms

import android.content.Intent
import android.os.Bundle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.appcompat.app.AppCompatDelegate
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.core.os.LocaleListCompat
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.jaquisoft.jaquisms.core.auth.AuthState
import com.jaquisoft.jaquisms.core.designsystem.AppLanguage
import com.jaquisoft.jaquisms.core.designsystem.JaquiSmsTheme
import com.jaquisoft.jaquisms.core.designsystem.ThemeMode
import com.jaquisoft.jaquisms.data.mapper.AppSettings
import com.jaquisoft.jaquisms.features.accounts.AccountSelectionScreen
import com.jaquisoft.jaquisms.features.auth.AuthNavHost
import com.jaquisoft.jaquisms.features.auth.CompleteRegistrationScreen
import com.jaquisoft.jaquisms.features.auth.EmailVerificationScreen
import com.jaquisoft.jaquisms.features.auth.SessionExpiredScreen
import com.jaquisoft.jaquisms.features.auth.SocialAuthController
import com.jaquisoft.jaquisms.features.connect.ConnectDeepLinkHandler
import com.jaquisoft.jaquisms.features.onboarding.SetupWizardScreen
import com.jaquisoft.jaquisms.features.splash.SplashScreen
import com.jaquisoft.jaquisms.features.update.UpdateDialog
import com.jaquisoft.jaquisms.navigation.JaquiBottomBar
import com.jaquisoft.jaquisms.navigation.JaquiSmsNavHost
import com.jaquisoft.jaquisms.navigation.Routes
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject

@AndroidEntryPoint
class MainActivity : AppCompatActivity() {

    @Inject
    lateinit var socialAuth: SocialAuthController

    @Inject
    lateinit var connectDeepLinks: ConnectDeepLinkHandler

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        socialAuth.handleIncomingLink(intent?.dataString)
        connectDeepLinks.handleIncoming(intent?.dataString)
        setContent {
            val mainViewModel: MainViewModel = hiltViewModel()
            val settings by mainViewModel.settings.collectAsStateWithLifecycle()
            val authState by mainViewModel.authState.collectAsStateWithLifecycle()
            val themeMode = settings?.themeMode ?: ThemeMode.SYSTEM

            ApplyLanguage(settings?.language ?: AppLanguage.SYSTEM)
            DiagnosticSocketLifecycle(
                onStart = mainViewModel::connectDiagnostics,
                onStop = mainViewModel::disconnectDiagnostics,
            )

            JaquiSmsTheme(themeMode = themeMode) {
                val updateState by mainViewModel.updateState.collectAsStateWithLifecycle()
                val language = LocalConfiguration.current.locales[0].language

                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background,
                ) {
                    when (val state = authState) {
                        AuthState.Initializing -> SplashScreen()

                        AuthState.Unauthenticated -> AuthNavHost()

                        is AuthState.EmailVerificationRequired -> EmailVerificationScreen(
                            initialEmail = state.email,
                            onBackToLogin = mainViewModel::cancelEmailVerification,
                        )

                        is AuthState.SocialRegistrationRequired -> CompleteRegistrationScreen()

                        is AuthState.AccountSelectionRequired -> AccountSelectionScreen(
                            user = state.user,
                            accounts = state.accounts,
                            onSignOut = mainViewModel::logout,
                        )

                        is AuthState.Authenticated -> if (settings?.onboardingCompleted == false) {
                            SetupWizardScreen(onDone = mainViewModel::completeOnboarding)
                        } else {
                            key(state.activeAccount.id) { AuthenticatedApp(settings = settings) }
                        }

                        AuthState.SessionExpired -> SessionExpiredScreen(
                            onContinue = mainViewModel::acknowledgeSessionExpiry,
                        )
                    }
                }

                UpdateDialog(
                    state = updateState,
                    language = language,
                    onDownload = mainViewModel::startUpdateDownload,
                    onInstall = mainViewModel::installUpdate,
                    onRetry = mainViewModel::retryUpdate,
                    onDismiss = mainViewModel::dismissUpdate,
                )
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        socialAuth.handleIncomingLink(intent.dataString)
        connectDeepLinks.handleIncoming(intent.dataString)
    }
}

@Composable
private fun AuthenticatedApp(settings: AppSettings?) {
    val mainViewModel: MainViewModel = hiltViewModel()
    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route
    val pendingConnectToken by mainViewModel.pendingConnectToken.collectAsStateWithLifecycle()

    LaunchedEffect(pendingConnectToken) {
        if (pendingConnectToken == null) return@LaunchedEffect
        val route = navController.currentBackStackEntry?.destination?.route
        if (route == Routes.CONNECT_AUTHORIZE) {
            navController.navigate(Routes.CONNECT_AUTHORIZE) {
                popUpTo(Routes.CONNECT_AUTHORIZE) { inclusive = true }
                launchSingleTop = true
            }
        } else {
            navController.navigate(Routes.CONNECT_AUTHORIZE) {
                launchSingleTop = true
            }
        }
    }

    Scaffold(
        bottomBar = {
            if (currentRoute in Routes.bottomBarRoutes) {
                JaquiBottomBar(currentRoute) { route ->
                    navController.navigate(route) {
                        popUpTo(Routes.HOME) { saveState = true }
                        launchSingleTop = true
                        restoreState = true
                    }
                }
            }
        },
    ) { padding ->
        JaquiSmsNavHost(
            navController = navController,
            modifier = Modifier.padding(padding),
            settings = settings,
            onLogout = mainViewModel::logout,
        )
    }
}

@Composable
private fun ApplyLanguage(language: AppLanguage) {
    LaunchedEffect(language) {
        val locales = when (language) {
            AppLanguage.SYSTEM -> LocaleListCompat.getEmptyLocaleList()
            AppLanguage.SPANISH -> LocaleListCompat.forLanguageTags("es")
            AppLanguage.ENGLISH -> LocaleListCompat.forLanguageTags("en")
        }
        if (AppCompatDelegate.getApplicationLocales() != locales) {
            AppCompatDelegate.setApplicationLocales(locales)
        }
    }
}

@Composable
private fun DiagnosticSocketLifecycle(onStart: () -> Unit, onStop: () -> Unit) {
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_START -> onStart()
                Lifecycle.Event.ON_STOP -> onStop()
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            onStop()
        }
    }
}
