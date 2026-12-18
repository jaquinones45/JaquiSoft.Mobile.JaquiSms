package com.jaquisoft.jaquisms.navigation

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.navArgument
import com.jaquisoft.jaquisms.data.mapper.AppSettings
import com.jaquisoft.jaquisms.features.apilogs.ApiLogsScreen
import com.jaquisoft.jaquisms.features.accounts.AccountSettingsScreen
import com.jaquisoft.jaquisms.features.accounts.InvitationsScreen
import com.jaquisoft.jaquisms.features.accounts.MembersScreen
import com.jaquisoft.jaquisms.features.connection.ConnectionScreen
import com.jaquisoft.jaquisms.features.connect.ConnectAuthorizeScreen
import com.jaquisoft.jaquisms.features.connect.ConnectConnectionDetailScreen
import com.jaquisoft.jaquisms.features.connect.ConnectConnectionsScreen
import com.jaquisoft.jaquisms.features.connect.ConnectEntryScreen
import com.jaquisoft.jaquisms.features.connect.ConnectManualCodeScreen
import com.jaquisoft.jaquisms.features.connect.ConnectPendingScreen
import com.jaquisoft.jaquisms.features.connect.ConnectResultScreen
import com.jaquisoft.jaquisms.features.connect.ConnectScannerScreen
import com.jaquisoft.jaquisms.features.consent.ConsentScreen
import com.jaquisoft.jaquisms.features.devices.DeviceDetailScreen
import com.jaquisoft.jaquisms.features.devices.DeviceRegistrationScreen
import com.jaquisoft.jaquisms.features.devices.DevicesScreen
import com.jaquisoft.jaquisms.features.devtools.DeveloperToolsScreen
import com.jaquisoft.jaquisms.features.devtools.SandboxInfoScreen
import com.jaquisoft.jaquisms.features.diagnostics.DiagnosticsScreen
import com.jaquisoft.jaquisms.features.gateway.GatewayStatusScreen
import com.jaquisoft.jaquisms.features.history.HistoryScreen
import com.jaquisoft.jaquisms.features.history.MessageDetailScreen
import com.jaquisoft.jaquisms.features.home.HomeScreen
import com.jaquisoft.jaquisms.features.integrations.ApiExamplesScreen
import com.jaquisoft.jaquisms.features.integrations.ApiKeyCreatedScreen
import com.jaquisoft.jaquisms.features.integrations.ApiKeyDetailScreen
import com.jaquisoft.jaquisms.features.integrations.ApiKeyWizardScreen
import com.jaquisoft.jaquisms.features.integrations.DeveloperDocsScreen
import com.jaquisoft.jaquisms.features.integrations.IntegrationGuideScreen
import com.jaquisoft.jaquisms.features.integrations.IntegrationsScreen
import com.jaquisoft.jaquisms.features.profile.ProfileScreen
import com.jaquisoft.jaquisms.features.pending.PendingScreen
import com.jaquisoft.jaquisms.features.playground.PlaygroundScreen
import com.jaquisoft.jaquisms.features.remote.RemoteSmsDetailScreen
import com.jaquisoft.jaquisms.features.remote.RemoteSmsScreen
import com.jaquisoft.jaquisms.features.sessions.AuditScreen
import com.jaquisoft.jaquisms.features.sessions.SecuritySessionsScreen
import com.jaquisoft.jaquisms.features.security.AccessMethodsScreen
import com.jaquisoft.jaquisms.features.security.PasswordSetupScreen
import com.jaquisoft.jaquisms.features.settings.AdvancedSettingsScreen
import com.jaquisoft.jaquisms.features.settings.SettingsScreen
import com.jaquisoft.jaquisms.features.sms.SendSmsScreen
import com.jaquisoft.jaquisms.features.usage.UsageScreen
import com.jaquisoft.jaquisms.features.webhooks.WebhookDetailScreen
import com.jaquisoft.jaquisms.features.webhooks.WebhookSecretScreen
import com.jaquisoft.jaquisms.features.webhooks.WebhookWizardScreen
import com.jaquisoft.jaquisms.features.webhooks.WebhooksScreen

/** Authenticated graph. Only reachable while [com.jaquisoft.jaquisms.core.auth.AuthState.Authenticated]. */
@Composable
fun JaquiSmsNavHost(
    navController: NavHostController,
    modifier: Modifier,
    settings: AppSettings?,
    onLogout: () -> Unit,
) {
    NavHost(
        navController = navController,
        startDestination = Routes.HOME,
        modifier = modifier,
    ) {
        composable(Routes.HOME) {
            HomeScreen(
                onOpenConnection = { navController.navigate(Routes.CONNECTION) },
                onOpenSettings = { navController.navigate(Routes.SETTINGS) },
                onOpenHistory = { navController.navigate(Routes.HISTORY) },
                onOpenDevices = { navController.navigate(Routes.DEVICES) },
                onOpenGateway = { navController.navigate(Routes.GATEWAY_STATUS) },
                onOpenMessage = { messageId ->
                    navController.navigate(Routes.messageDetail(messageId))
                },
            )
        }
        composable(Routes.CONNECTION) {
            ConnectionScreen(
                onOpenDevices = { navController.navigate(Routes.DEVICES) },
                onRegisterDevice = { navController.navigate(Routes.DEVICE_REGISTRATION) },
                onCreateApiKey = { deviceId ->
                    navController.navigate(Routes.apiKeyWizard(deviceId))
                },
                onOpenApiKey = { apiKeyId ->
                    navController.navigate(Routes.apiKeyDetail(apiKeyId))
                },
                onOpenIntegrations = { navController.navigate(Routes.INTEGRATIONS) },
                onOpenGuide = { navController.navigate(Routes.INTEGRATION_GUIDE) },
                onOpenAdvanced = { navController.navigate(Routes.ADVANCED_SETTINGS) },
                onOpenDeveloperTools = { navController.navigate(Routes.DEVELOPER_TOOLS) },
                onOpenConnectEntry = { navController.navigate(Routes.CONNECT_ENTRY) },
                onOpenConnectConnections = { navController.navigate(Routes.CONNECT_CONNECTIONS) },
                onOpenConnectConnection = { connectionId ->
                    navController.navigate(Routes.connectConnectionDetail(connectionId))
                },
                onSecretReady = { navController.navigate(Routes.API_KEY_CREATED) },
            )
        }
        composable(Routes.CONNECT_ENTRY) {
            ConnectEntryScreen(
                onBack = { navController.popBackStack() },
                onScanQr = { navController.navigate(Routes.CONNECT_SCANNER) },
                onManualCode = { navController.navigate(Routes.CONNECT_MANUAL_CODE) },
                onLinkAccepted = {
                    navController.navigate(Routes.CONNECT_AUTHORIZE) {
                        popUpTo(Routes.CONNECT_ENTRY) { inclusive = true }
                    }
                },
                onOpenConnections = { navController.navigate(Routes.CONNECT_CONNECTIONS) },
            )
        }
        composable(Routes.CONNECT_MANUAL_CODE) {
            ConnectManualCodeScreen(
                onBack = { navController.popBackStack() },
                onResolved = {
                    navController.navigate(Routes.CONNECT_AUTHORIZE) {
                        popUpTo(Routes.CONNECT_ENTRY) { inclusive = true }
                    }
                },
            )
        }
        composable(Routes.CONNECT_SCANNER) {
            ConnectScannerScreen(
                onBack = { navController.popBackStack() },
                onTokenScanned = {
                    navController.navigate(Routes.CONNECT_AUTHORIZE) {
                        popUpTo(Routes.CONNECT_ENTRY) { inclusive = true }
                    }
                },
                onManualFallback = {
                    navController.navigate(Routes.CONNECT_MANUAL_CODE) {
                        popUpTo(Routes.CONNECT_ENTRY) { inclusive = true }
                    }
                },
            )
        }
        composable(Routes.CONNECT_AUTHORIZE) {
            ConnectAuthorizeScreen(
                onBack = { navController.popBackStack() },
                onAuthorized = { requestId ->
                    navController.navigate(Routes.connectPending(requestId)) {
                        popUpTo(Routes.CONNECT_ENTRY) { inclusive = true }
                    }
                },
                onRestart = {
                    navController.navigate(Routes.CONNECT_ENTRY) {
                        popUpTo(Routes.CONNECT_AUTHORIZE) { inclusive = true }
                        launchSingleTop = true
                    }
                },
                onRegisterDevice = { navController.navigate(Routes.DEVICE_REGISTRATION) },
                onManageDevices = { navController.navigate(Routes.DEVICES) },
            )
        }
        composable(
            route = Routes.CONNECT_PENDING,
            arguments = listOf(navArgument("requestId") { type = NavType.StringType }),
        ) {
            ConnectPendingScreen(
                onGoHome = {
                    navController.navigate(Routes.HOME) {
                        popUpTo(Routes.HOME) { inclusive = false }
                        launchSingleTop = true
                    }
                },
                onFinished = { requestId ->
                    navController.navigate(Routes.connectResult(requestId)) {
                        popUpTo(Routes.CONNECT_PENDING) { inclusive = true }
                    }
                },
            )
        }
        composable(
            route = Routes.CONNECT_RESULT,
            arguments = listOf(navArgument("requestId") { type = NavType.StringType }),
        ) {
            ConnectResultScreen(
                onGoHome = {
                    navController.navigate(Routes.HOME) {
                        popUpTo(Routes.HOME) { inclusive = false }
                        launchSingleTop = true
                    }
                },
                onRetry = {
                    navController.navigate(Routes.CONNECT_ENTRY) {
                        popUpTo(Routes.HOME) { inclusive = false }
                        launchSingleTop = true
                    }
                },
                onOpenConnection = { connectionId ->
                    navController.navigate(Routes.connectConnectionDetail(connectionId))
                },
            )
        }
        composable(Routes.CONNECT_CONNECTIONS) {
            ConnectConnectionsScreen(
                onBack = { navController.popBackStack() },
                onOpenConnection = { connectionId ->
                    navController.navigate(Routes.connectConnectionDetail(connectionId))
                },
                onLinkApplication = { navController.navigate(Routes.CONNECT_ENTRY) },
            )
        }
        composable(
            route = Routes.CONNECT_CONNECTION_DETAIL,
            arguments = listOf(navArgument("connectionId") { type = NavType.StringType }),
        ) {
            ConnectConnectionDetailScreen(
                onBack = { navController.popBackStack() },
            )
        }
        composable(Routes.HISTORY) {
            HistoryScreen(
                onOpenDetail = { messageId ->
                    navController.navigate(Routes.messageDetail(messageId))
                },
            )
        }
        composable(Routes.INTEGRATIONS) {
            IntegrationsScreen(
                onOpenDevices = { navController.navigate(Routes.DEVICES) },
                onRegisterDevice = { navController.navigate(Routes.DEVICE_REGISTRATION) },
                onCreateApiKey = { deviceId ->
                    navController.navigate(Routes.apiKeyWizard(deviceId))
                },
                onOpenApiKey = { apiKeyId ->
                    navController.navigate(Routes.apiKeyDetail(apiKeyId))
                },
                onOpenSecret = { navController.navigate(Routes.API_KEY_CREATED) },
                onOpenGuide = { navController.navigate(Routes.INTEGRATION_GUIDE) },
                onOpenWebhooks = { navController.navigate(Routes.WEBHOOKS) },
                onOpenDocs = { navController.navigate(Routes.DEVELOPER_DOCS) },
                onOpenExamples = { navController.navigate(Routes.API_EXAMPLES) },
            )
        }
        composable(Routes.SETTINGS) {
            SettingsScreen(
                onOpenProfile = { navController.navigate(Routes.PROFILE) },
                onOpenSecurity = { navController.navigate(Routes.SECURITY) },
                onOpenDevices = { navController.navigate(Routes.DEVICES) },
                onOpenGateway = { navController.navigate(Routes.GATEWAY_STATUS) },
                onOpenAdvanced = { navController.navigate(Routes.ADVANCED_SETTINGS) },
                onOpenGuide = { navController.navigate(Routes.INTEGRATION_GUIDE) },
                onLogout = onLogout,
            )
        }
        composable(Routes.ADVANCED_SETTINGS) {
            AdvancedSettingsScreen(
                onBack = { navController.popBackStack() },
                onOpenDiagnostics = { navController.navigate(Routes.DIAGNOSTICS) },
                onOpenAccountSettings = { navController.navigate(Routes.ACCOUNT_SETTINGS) },
                onOpenMembers = { navController.navigate(Routes.MEMBERS) },
                onOpenInvitations = { navController.navigate(Routes.INVITATIONS) },
                onOpenSecurity = { navController.navigate(Routes.SECURITY) },
                onOpenDevices = { navController.navigate(Routes.DEVICES) },
                onOpenGateway = { navController.navigate(Routes.GATEWAY_STATUS) },
                onOpenRemoteSms = { navController.navigate(Routes.REMOTE_SMS) },
                onOpenUsage = { navController.navigate(Routes.USAGE) },
                onOpenPending = { navController.navigate(Routes.PENDING) },
                onOpenConsent = { navController.navigate(Routes.CONSENT) },
                onOpenIntegrations = { navController.navigate(Routes.INTEGRATIONS) },
                onOpenSendSms = { navController.navigate(Routes.SEND_SMS) },
                onOpenWebhooks = { navController.navigate(Routes.WEBHOOKS) },
                onOpenDocs = { navController.navigate(Routes.DEVELOPER_DOCS) },
                onOpenDeveloperTools = { navController.navigate(Routes.DEVELOPER_TOOLS) },
            )
        }
        composable(Routes.SEND_SMS) {
            SendSmsScreen(
                onBack = { navController.popBackStack() },
                onOpenDetail = { messageId ->
                    navController.navigate(Routes.messageDetail(messageId))
                },
                onOpenSettings = { navController.navigate(Routes.SETTINGS) },
            )
        }
        composable(
            route = Routes.MESSAGE_DETAIL,
            arguments = listOf(navArgument("messageId") { type = NavType.StringType }),
        ) {
            MessageDetailScreen(onBack = { navController.popBackStack() })
        }
        composable(Routes.DIAGNOSTICS) {
            DiagnosticsScreen(onBack = { navController.popBackStack() })
        }
        composable(Routes.DEVELOPER_TOOLS) {
            DeveloperToolsScreen(
                onBack = { navController.popBackStack() },
                onOpenIntegrations = { navController.navigate(Routes.INTEGRATIONS) },
                onOpenWebhooks = { navController.navigate(Routes.WEBHOOKS) },
                onOpenDocs = { navController.navigate(Routes.DEVELOPER_DOCS) },
                onOpenExamples = { navController.navigate(Routes.API_EXAMPLES) },
                onOpenPlayground = { navController.navigate(Routes.PLAYGROUND) },
                onOpenApiLogs = { navController.navigate(Routes.API_LOGS) },
                onOpenDiagnostics = { navController.navigate(Routes.DIAGNOSTICS) },
                onOpenSandbox = { navController.navigate(Routes.SANDBOX_INFO) },
            )
        }
        composable(Routes.API_LOGS) {
            ApiLogsScreen(onBack = { navController.popBackStack() })
        }
        composable(Routes.PLAYGROUND) {
            PlaygroundScreen(onBack = { navController.popBackStack() })
        }
        composable(Routes.SANDBOX_INFO) {
            SandboxInfoScreen(
                onBack = { navController.popBackStack() },
                onOpenPlayground = { navController.navigate(Routes.PLAYGROUND) },
                onCreateTestKey = { navController.navigate(Routes.apiKeyWizard(null)) },
            )
        }
        composable(Routes.PROFILE) {
            ProfileScreen(onBack = { navController.popBackStack() })
        }
        composable(Routes.ACCOUNT_SETTINGS) {
            AccountSettingsScreen(onBack = { navController.popBackStack() })
        }
        composable(Routes.MEMBERS) {
            MembersScreen(onBack = { navController.popBackStack() })
        }
        composable(Routes.INVITATIONS) {
            InvitationsScreen(onBack = { navController.popBackStack() })
        }
        composable(Routes.SECURITY) {
            SecuritySessionsScreen(
                onBack = { navController.popBackStack() },
                onOpenAudit = { navController.navigate(Routes.AUDIT) },
                onOpenAccessMethods = { navController.navigate(Routes.ACCESS_METHODS) },
            )
        }
        composable(Routes.ACCESS_METHODS) {
            AccessMethodsScreen(
                onBack = { navController.popBackStack() },
                onOpenPasswordSetup = { navController.navigate(Routes.PASSWORD_SETUP) },
            )
        }
        composable(Routes.PASSWORD_SETUP) {
            PasswordSetupScreen(onBack = { navController.popBackStack() })
        }
        composable(Routes.AUDIT) {
            AuditScreen(onBack = { navController.popBackStack() })
        }
        composable(Routes.DEVICES) {
            DevicesScreen(
                onBack = { navController.popBackStack() },
                onRegister = { navController.navigate(Routes.DEVICE_REGISTRATION) },
                onOpenDetail = { deviceId ->
                    navController.navigate(Routes.deviceDetail(deviceId))
                },
            )
        }
        composable(Routes.DEVICE_REGISTRATION) {
            DeviceRegistrationScreen(
                onBack = { navController.popBackStack() },
                onCreateApiKey = { deviceId ->
                    navController.navigate(Routes.apiKeyWizard(deviceId))
                },
                onOpenDashboard = { navController.popBackStack(Routes.HOME, false) },
            )
        }
        composable(
            route = Routes.DEVICE_DETAIL,
            arguments = listOf(navArgument("deviceId") { type = NavType.StringType }),
        ) {
            DeviceDetailScreen(
                onBack = { navController.popBackStack() },
                onOpenApiKey = { apiKeyId ->
                    navController.navigate(Routes.apiKeyDetail(apiKeyId))
                },
                onDeleted = { navController.popBackStack() },
            )
        }
        composable(
            route = Routes.API_KEY_WIZARD,
            arguments = listOf(
                navArgument("deviceId") {
                    type = NavType.StringType
                    nullable = true
                    defaultValue = null
                },
            ),
        ) {
            ApiKeyWizardScreen(
                onBack = { navController.popBackStack() },
                onCreated = { navController.navigate(Routes.API_KEY_CREATED) },
            )
        }
        composable(Routes.API_KEY_CREATED) {
            ApiKeyCreatedScreen(
                onDone = {
                    navController.navigate(Routes.CONNECTION) {
                        popUpTo(Routes.HOME)
                        launchSingleTop = true
                    }
                },
            )
        }
        composable(
            route = Routes.API_KEY_DETAIL,
            arguments = listOf(navArgument("apiKeyId") { type = NavType.StringType }),
        ) {
            ApiKeyDetailScreen(
                onBack = { navController.popBackStack() },
                onOpenSecret = { navController.navigate(Routes.API_KEY_CREATED) },
            )
        }
        composable(Routes.INTEGRATION_GUIDE) {
            IntegrationGuideScreen(onBack = { navController.popBackStack() })
        }
        composable(Routes.DEVELOPER_DOCS) {
            DeveloperDocsScreen(onBack = { navController.popBackStack() })
        }
        composable(Routes.API_EXAMPLES) {
            ApiExamplesScreen(onBack = { navController.popBackStack() })
        }
        composable(Routes.WEBHOOKS) {
            WebhooksScreen(
                onBack = { navController.popBackStack() },
                onCreate = { navController.navigate(Routes.WEBHOOK_WIZARD) },
                onOpenWebhook = { webhookId ->
                    navController.navigate(Routes.webhookDetail(webhookId))
                },
            )
        }
        composable(Routes.WEBHOOK_WIZARD) {
            WebhookWizardScreen(
                onBack = { navController.popBackStack() },
                onCreated = { navController.navigate(Routes.WEBHOOK_SECRET) },
                onSaved = { navController.popBackStack() },
            )
        }
        composable(
            route = Routes.WEBHOOK_EDIT,
            arguments = listOf(navArgument("webhookId") { type = NavType.StringType }),
        ) {
            WebhookWizardScreen(
                onBack = { navController.popBackStack() },
                onCreated = { navController.popBackStack() },
                onSaved = { navController.popBackStack() },
            )
        }
        composable(Routes.WEBHOOK_SECRET) {
            WebhookSecretScreen(
                onDone = {
                    navController.navigate(Routes.WEBHOOKS) {
                        popUpTo(Routes.WEBHOOKS) { inclusive = true }
                        launchSingleTop = true
                    }
                },
            )
        }
        composable(
            route = Routes.WEBHOOK_DETAIL,
            arguments = listOf(navArgument("webhookId") { type = NavType.StringType }),
        ) {
            WebhookDetailScreen(
                onBack = { navController.popBackStack() },
                onEdit = {
                    val id = it.arguments?.getString("webhookId").orEmpty()
                    navController.navigate(Routes.webhookEdit(id))
                },
                onOpenSecret = { navController.navigate(Routes.WEBHOOK_SECRET) },
                onDeleted = {
                    navController.navigate(Routes.WEBHOOKS) {
                        popUpTo(Routes.WEBHOOKS) { inclusive = true }
                        launchSingleTop = true
                    }
                },
            )
        }
        composable(Routes.GATEWAY_STATUS) {
            GatewayStatusScreen(onBack = { navController.popBackStack() })
        }
        composable(Routes.USAGE) {
            UsageScreen(onBack = { navController.popBackStack() })
        }
        composable(Routes.PENDING) {
            PendingScreen(
                onBack = { navController.popBackStack() },
                onOpenMessage = { messageId ->
                    navController.navigate(Routes.messageDetail(messageId))
                },
            )
        }
        composable(Routes.CONSENT) {
            ConsentScreen(onBack = { navController.popBackStack() })
        }
        composable(Routes.REMOTE_SMS) {
            RemoteSmsScreen(
                onBack = { navController.popBackStack() },
                onOpenJob = { jobId -> navController.navigate(Routes.remoteSmsDetail(jobId)) },
            )
        }
        composable(
            route = Routes.REMOTE_SMS_DETAIL,
            arguments = listOf(navArgument("jobId") { type = NavType.StringType }),
        ) {
            RemoteSmsDetailScreen(onBack = { navController.popBackStack() })
        }
    }
}