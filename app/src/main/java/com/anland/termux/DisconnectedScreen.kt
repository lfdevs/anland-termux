package com.anland.termux

import android.content.Context
import android.os.Build
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ExitToApp
import androidx.compose.material.icons.automirrored.filled.HelpOutline
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp

internal fun createDisconnectedScreen(
    context: Context,
    onSettings: Runnable,
    onHelp: Runnable,
    onExit: Runnable,
): ComposeView = ComposeView(context).apply {
    // Handle taps outside the buttons instead of passing them to the desktop.
    isClickable = true
    setContent {
        val colorScheme = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S)
            dynamicDarkColorScheme(context)
        else
            darkColorScheme()

        MaterialTheme(colorScheme = colorScheme) {
            Box(
                modifier = Modifier.fillMaxSize()
                    .background(Color.Black)
                    .windowInsetsPadding(WindowInsets.safeDrawing)
                    .padding(horizontal = 24.dp, vertical = 12.dp),
                contentAlignment = Alignment.Center,
            ) {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(20.dp),
                ) {
                    Image(
                        painter = painterResource(R.drawable.ic_anland_termux_logo),
                        contentDescription = null,
                        modifier = Modifier.size(width = 125.dp, height = 100.dp),
                    )
                    Text(
                        text = stringResource(R.string.disconnected_title),
                        color = Color.White,
                        style = MaterialTheme.typography.titleLarge,
                        textAlign = TextAlign.Center,
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        DisconnectedAction(Icons.Filled.Settings, R.string.settings_title, onSettings)
                        DisconnectedAction(Icons.AutoMirrored.Filled.HelpOutline, R.string.disconnected_help, onHelp)
                        DisconnectedAction(Icons.AutoMirrored.Filled.ExitToApp, R.string.user_response_exit, onExit)
                    }
                }
            }
        }
    }
}

@Composable
private fun DisconnectedAction(icon: ImageVector, label: Int, action: Runnable) {
    FilledTonalIconButton(onClick = action::run, modifier = Modifier.size(56.dp)) {
        Icon(icon, contentDescription = stringResource(label))
    }
}
