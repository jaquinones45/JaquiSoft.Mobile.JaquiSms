package com.jaquisoft.jaquisms.navigation

import androidx.annotation.StringRes
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Extension
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import com.jaquisoft.jaquisms.R

private data class BottomItem(
    val route: String,
    @StringRes val labelRes: Int,
    val icon: ImageVector,
)

private val bottomItems = listOf(
    BottomItem(Routes.HOME, R.string.nav_home, Icons.Filled.Home),
    BottomItem(Routes.HISTORY, R.string.nav_history, Icons.Filled.History),
    BottomItem(Routes.INTEGRATIONS, R.string.nav_integrations, Icons.Filled.Extension),
    BottomItem(Routes.SETTINGS, R.string.nav_settings, Icons.Filled.Settings),
)

@Composable
fun JaquiBottomBar(currentRoute: String?, onSelect: (String) -> Unit) {
    NavigationBar(containerColor = MaterialTheme.colorScheme.surface) {
        bottomItems.forEach { item ->
            NavigationBarItem(
                selected = currentRoute == item.route,
                onClick = { onSelect(item.route) },
                icon = { Icon(item.icon, contentDescription = null) },
                label = { Text(stringResource(item.labelRes)) },
            )
        }
    }
}