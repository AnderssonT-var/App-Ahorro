package com.tovel.ahorro.ui.lock

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.fragment.app.FragmentActivity
import com.tovel.ahorro.R
import com.tovel.ahorro.security.BiometricAuth
import com.tovel.ahorro.ui.components.AppIcon
import com.tovel.ahorro.ui.theme.LocalAhorroColors

@Composable
fun LockScreen(onUnlocked: () -> Unit) {
    val context = LocalContext.current
    val colors = LocalAhorroColors.current
    var message by rememberSaveable { mutableStateOf<Int?>(null) }
    val title = stringResource(R.string.lock_prompt_title)
    val subtitle = stringResource(R.string.lock_prompt_subtitle)
    fun prompt() {
        val activity = context as? FragmentActivity ?: return
        if (!BiometricAuth.isAvailable(context)) {
            // Si el usuario quitó la huella y el PIN del teléfono, no se le deja fuera de sus datos.
            onUnlocked()
            return
        }
        BiometricAuth.authenticate(activity, title, subtitle, onSuccess = onUnlocked) { cancelled ->
            message = if (cancelled) R.string.lock_cancelled else R.string.lock_failed
        }
    }
    LaunchedEffect(Unit) { prompt() }
    BackHandler { (context as? FragmentActivity)?.moveTaskToBack(true) }
    Column(
        modifier = Modifier.fillMaxSize().background(colors.bg).padding(32.dp).testTag("lock_screen"),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        AppIcon(R.drawable.ic_lock, contentDescription = null, modifier = Modifier.size(56.dp), tint = colors.accent)
        Spacer(Modifier.height(16.dp))
        Text(
            stringResource(R.string.lock_title),
            style = MaterialTheme.typography.headlineSmall,
            color = colors.text,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(8.dp))
        Text(
            stringResource(message ?: R.string.lock_body),
            style = MaterialTheme.typography.bodyMedium,
            color = colors.muted,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(24.dp))
        Button(onClick = { prompt() }) { Text(stringResource(R.string.lock_unlock)) }
    }
}
