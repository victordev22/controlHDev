package com.example.controlh.view

import android.annotation.SuppressLint
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.PowerSettingsNew
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.controlh.ControlViewModel
import com.example.controlh.ui.theme.ControlHTheme

@SuppressLint("SuspiciousIndentation")
@Composable
fun PowerOnOf(userId: String, userEmail: String = "", viewModel: ControlViewModel = viewModel()) {

    // Refresh on first composition and whenever userId changes.
    LaunchedEffect(userId) {
        viewModel.refreshPowerState(userId, userEmail)
    }

    // Re-verify state every time this screen comes back to foreground (e.g., after navigating
    // to DetailScreen and returning). Without this, a failed toggle leaves the button out of sync.
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner, userId) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                viewModel.refreshPowerState(userId, userEmail)
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val uiState by viewModel.uiState.collectAsState()

    val buttonColor by animateColorAsState(
        if (uiState.isPoweredOn) Color(0xFF43A047) else Color(0xFFE53935),
        label = "buttonColor"
    )

    Box(
        modifier = Modifier
            .size(120.dp)
            .shadow(
                elevation = 8.dp,
                shape = CircleShape,
                ambientColor = Color.Black.copy(alpha = 0.2f),
                spotColor = Color.Black.copy(alpha = 0.5f)
            ),
        contentAlignment = Alignment.Center
    ) {
        Button(
            onClick = { viewModel.togglePower() },
            modifier = Modifier.fillMaxSize(),
            shape = CircleShape,
            colors = ButtonDefaults.buttonColors(containerColor = buttonColor),
            enabled = !uiState.isConnecting
        ) {
            if (uiState.isConnecting) {
                CircularProgressIndicator(
                    color = MaterialTheme.colorScheme.onPrimary,
                    modifier = Modifier.size(36.dp),
                    strokeWidth = 3.dp
                )
            } else {
                Icon(
                    imageVector = Icons.Filled.PowerSettingsNew,
                    contentDescription = "Power",
                    tint = Color.White,
                    modifier = Modifier.size(48.dp)
                )
            }
        }
    }
    Spacer(modifier = Modifier.height(32.dp))
    Text(
        text = "Status: ${if (uiState.isPoweredOn) "On" else "Off"}",
        style = MaterialTheme.typography.titleLarge
    )
}

@Preview(showBackground = true)
@Composable
fun PowerOnOfPreview() {
    ControlHTheme {
        PowerOnOf(userId = "preview")
    }
}
