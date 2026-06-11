package com.example.shiftly.ui.screens

import androidx.compose.foundation.*
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Fingerprint
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.ripple.rememberRipple
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.shiftly.ui.theme.LightBlue
import com.example.shiftly.viewmodel.ShiftViewModel
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.util.*

@Composable
fun MainScreen(
    viewModel: ShiftViewModel,
    onNavigateToHistory: () -> Unit,
    onNavigateToSettings: () -> Unit
) {
    var currentTime by remember { mutableStateOf(LocalDateTime.now()) }
    val timerText by viewModel.elapsedTime
    val isShiftRunning = viewModel.currentShift.value != null
    val isShabbatActive by viewModel.isShabbatNow
    val haptic = LocalHapticFeedback.current

    LaunchedEffect(Unit) {
        while (true) {
            currentTime = LocalDateTime.now()
            kotlinx.coroutines.delay(1000)
        }
    }

    Scaffold(
        bottomBar = {
            BottomAppBar(
                containerColor = Color.Black,
                contentColor = LightBlue
            ) {
                IconButton(onClick = onNavigateToHistory) {
                    Icon(Icons.Default.History, contentDescription = "History")
                }
                Spacer(Modifier.weight(1f))
                IconButton(onClick = onNavigateToSettings) {
                    Icon(Icons.Default.Settings, contentDescription = "Settings")
                }
            }
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black)
                .padding(padding),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            if (isShabbatActive) {
                val times = viewModel.shabbatTimes.value
                val timeInfo = if (times != null) " (${times.first} - ${times.second})" else ""
                Row(
                    modifier = Modifier.padding(bottom = 24.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(10.dp)
                            .clip(CircleShape)
                            .background(Color.Yellow)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "Shabbat Mode Active (150%)$timeInfo",
                        color = Color.Yellow,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }

            Surface(
                modifier = Modifier
                    .size(300.dp)
                    .clip(CircleShape),
                color = Color.Transparent,
                border = BorderStroke(4.dp, LightBlue),
                shape = CircleShape,
                onClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                    viewModel.toggleShift()
                }
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center,
                    modifier = Modifier.fillMaxSize()
                ) {
                    Text(
                        text = currentTime.format(DateTimeFormatter.ofPattern("EEE, MMM d", Locale.getDefault())),
                        color = LightBlue,
                        fontSize = 18.sp
                    )
                    Text(
                        text = currentTime.format(DateTimeFormatter.ofPattern("HH:mm", Locale.getDefault())),
                        color = LightBlue,
                        fontSize = 48.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(modifier = Modifier.height(16.dp))
                    Icon(
                        imageVector = Icons.Default.Fingerprint,
                        contentDescription = "Start/Stop Shift",
                        tint = if (isShiftRunning) Color.Red else LightBlue,
                        modifier = Modifier.size(64.dp)
                    )
                    Spacer(modifier = Modifier.height(16.dp))
                    Text(
                        text = timerText,
                        color = LightBlue,
                        fontSize = 24.sp
                    )
                    Text(
                        text = if (isShiftRunning) "Shift Running" else "Tap to Start",
                        color = LightBlue.copy(alpha = 0.7f),
                        fontSize = 14.sp
                    )
                }
            }

            if (!isShiftRunning && viewModel.shiftHistory.isNotEmpty()) {
                Spacer(modifier = Modifier.height(32.dp))
                Button(
                    onClick = onNavigateToHistory,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = LightBlue,
                        contentColor = Color.Black
                    )
                ) {
                    Text("View Shift Collection")
                }
            }
        }
    }
}
