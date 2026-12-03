package com.jaquisoft.jaquisms.features.auth

import androidx.annotation.StringRes
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import com.jaquisoft.jaquisms.R
import com.jaquisoft.jaquisms.core.auth.SocialProvider
import com.jaquisoft.jaquisms.core.designsystem.ScreenTitle
import com.jaquisoft.jaquisms.core.designsystem.Spacing
import com.jaquisoft.jaquisms.core.network.auth.AppErrorCode

@Composable
fun AuthScaffold(
    title: String,
    subtitle: String,
    step: String? = null,
    onBack: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .imePadding()
            .padding(Spacing.xl),
    ) {
        if (onBack != null) {
            TextButton(onClick = onBack) { Text(stringResource(R.string.common_back)) }
        } else {
            Spacer(Modifier.height(Spacing.xl))
        }
        Spacer(Modifier.height(Spacing.md))
        ScreenTitle(title = title, subtitle = subtitle)
        if (step != null) {
            Spacer(Modifier.height(Spacing.sm))
            Text(
                text = step,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Spacer(Modifier.height(Spacing.xl))
        content()
    }
}

@Composable
fun AuthTextField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    modifier: Modifier = Modifier,
    keyboardType: KeyboardType = KeyboardType.Text,
    isPassword: Boolean = false,
    @StringRes error: Int? = null,
    imeAction: ImeAction = ImeAction.Next,
    onDone: (() -> Unit)? = null,
) {
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        label = { Text(label) },
        singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = keyboardType, imeAction = imeAction),
        keyboardActions = androidx.compose.foundation.text.KeyboardActions(
            onDone = { onDone?.invoke() },
        ),
        visualTransformation = if (isPassword) {
            PasswordVisualTransformation()
        } else {
            VisualTransformation.None
        },
        isError = error != null,
        supportingText = if (error != null) {
            { Text(stringResource(error)) }
        } else {
            null
        },
        modifier = modifier.fillMaxWidth(),
    )
}

@Composable
fun FormError(code: AppErrorCode?) {
    if (code == null) return
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.errorContainer,
    ) {
        Text(
            text = code.message(),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onErrorContainer,
            modifier = Modifier.padding(Spacing.md),
        )
    }
}
/**
 * Official-branding provider buttons. Only providers enabled by the backend are
 * rendered; a provider never opens an embedded WebView.
 */
@Composable
fun SocialAuthButtons(
    providers: List<ProviderAvailability>,
    busy: SocialProvider?,
    onGoogle: () -> Unit,
    onGithub: () -> Unit,
) {
    val googleEnabled = providers.any { it.provider == SocialProvider.GOOGLE && it.enabled }
    val githubEnabled = providers.any { it.provider == SocialProvider.GITHUB && it.enabled }
    if (!googleEnabled && !githubEnabled) return

    Spacer(Modifier.height(Spacing.lg))
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Spacing.sm),
    ) {
        HorizontalDivider(Modifier.weight(1f))
        Text(
            text = stringResource(R.string.auth_social_divider),
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        HorizontalDivider(Modifier.weight(1f))
    }
    Spacer(Modifier.height(Spacing.md))

    if (googleEnabled) {
        SocialButton(
            painter = painterResource(R.drawable.ic_google),
            tint = null,
            label = stringResource(R.string.auth_social_google),
            loading = busy == SocialProvider.GOOGLE,
            enabled = busy == null,
            onClick = onGoogle,
        )
        Spacer(Modifier.height(Spacing.sm))
    }
    if (githubEnabled) {
        SocialButton(
            painter = painterResource(R.drawable.ic_github),
            tint = LocalContentColor.current,
            label = stringResource(R.string.auth_social_github),
            loading = busy == SocialProvider.GITHUB,
            enabled = busy == null,
            onClick = onGithub,
        )
    }
}

@Composable
private fun SocialButton(
    painter: Painter,
    tint: androidx.compose.ui.graphics.Color?,
    label: String,
    loading: Boolean,
    enabled: Boolean,
    onClick: () -> Unit,
) {
    OutlinedButton(
        onClick = onClick,
        enabled = enabled,
        modifier = Modifier.fillMaxWidth(),
    ) {
        if (loading) {
            CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
        } else if (tint == null) {
            Image(painter = painter, contentDescription = null, modifier = Modifier.size(18.dp))
        } else {
            Icon(painter = painter, contentDescription = null, tint = tint, modifier = Modifier.size(18.dp))
        }
        Spacer(Modifier.size(Spacing.sm))
        Text(label)
    }
}
