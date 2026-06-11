package com.example.shiftly.ui.screens

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import com.example.shiftly.ui.theme.LightBlue
import com.example.shiftly.viewmodel.ShiftViewModel
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    viewModel: ShiftViewModel,
    onNavigateBack: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val packageInfo = remember {
        try {
            context.packageManager.getPackageInfo(context.packageName, 0)
        } catch (e: Exception) {
            null
        }
    }
    val versionName = "1.0.${packageInfo?.let { if (android.os.Build.VERSION.SDK_INT >= 28) it.longVersionCode else it.versionCode.toLong() } ?: 1}"

    val locationPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { permissions ->
        if (permissions[Manifest.permission.ACCESS_COARSE_LOCATION] == true ||
            permissions[Manifest.permission.ACCESS_FINE_LOCATION] == true) {
            viewModel.setShabbatMode(1) // Auto
        } else {
            viewModel.setShabbatMode(0) // Off
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Settings", color = LightBlue) },
                navigationIcon = {
                    IconButton(onClick = onNavigateBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = LightBlue)
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = Color.Black)
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black)
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(16.dp)
        ) {
            SettingsCategory(title = "Shift Settings") {
                SettingItem(label = "Currency") {
                    val currencies = listOf("$", "₪")
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        currencies.forEach { symbol ->
                            FilterChip(
                                selected = viewModel.currencySymbol.value == symbol,
                                onClick = { viewModel.setCurrency(symbol) },
                                label = { Text(if (symbol == "$") "Dollar ($)" else "Shekel (₪)") },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = LightBlue,
                                    selectedLabelColor = Color.Black,
                                    labelColor = LightBlue
                                ),
                                border = FilterChipDefaults.filterChipBorder(
                                    borderColor = LightBlue.copy(alpha = 0.5f),
                                    selectedBorderColor = LightBlue,
                                    enabled = true,
                                    selected = viewModel.currencySymbol.value == symbol
                                )
                            )
                        }
                    }
                }

                SettingItem(label = "Hourly Rate (${viewModel.currencySymbol.value})") {
                    var text by remember { mutableStateOf(viewModel.hourlyRate.value.toString()) }
                    SettingsTextField(
                        value = text,
                        onValueChange = {
                            text = it
                            it.toDoubleOrNull()?.let { rate -> viewModel.setHourlyRate(rate) }
                        }
                    )
                }

                SettingItem(label = "Weekend Bonus (%)") {
                    var text by remember { mutableStateOf(viewModel.weekendBonus.value.toString()) }
                    SettingsTextField(
                        value = text,
                        onValueChange = {
                            text = it
                            it.toDoubleOrNull()?.let { bonus -> viewModel.setWeekendBonus(bonus) }
                        }
                    )
                }

                SettingItem(label = "Extra Hours Bonus (%)") {
                    var text by remember { mutableStateOf(viewModel.extraHoursBonus.value.toString()) }
                    SettingsTextField(
                        value = text,
                        onValueChange = {
                            text = it
                            it.toDoubleOrNull()?.let { bonus -> viewModel.setExtraHoursBonus(bonus) }
                        }
                    )
                }
            }

            SettingsCategory(title = "Shabbat Bonus Settings") {
                SettingItem(label = "Bonus Mode") {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            val modes = listOf("Off", "Auto", "Manual")
                            modes.forEachIndexed { index, name ->
                                FilterChip(
                                    selected = viewModel.shabbatMode.value == index,
                                    onClick = {
                                        if (index == 1) { // Auto
                                            val hasPermission = ContextCompat.checkSelfPermission(
                                                context, Manifest.permission.ACCESS_COARSE_LOCATION
                                            ) == PackageManager.PERMISSION_GRANTED
                                            if (hasPermission) {
                                                viewModel.setShabbatMode(1)
                                            } else {
                                                locationPermissionLauncher.launch(
                                                    arrayOf(
                                                        Manifest.permission.ACCESS_COARSE_LOCATION,
                                                        Manifest.permission.ACCESS_FINE_LOCATION
                                                    )
                                                )
                                            }
                                        } else {
                                            viewModel.setShabbatMode(index)
                                        }
                                    },
                                    label = { Text(name) },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = LightBlue,
                                        selectedLabelColor = Color.Black,
                                        labelColor = LightBlue
                                    )
                                )
                            }
                            
                            if (viewModel.shabbatMode.value == 1) {
                                IconButton(
                                    onClick = { scope.launch { viewModel.fetchShabbatTimes() } },
                                    modifier = Modifier.size(32.dp)
                                ) {
                                    if (viewModel.isRefreshingLocation.value) {
                                        CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp, color = LightBlue)
                                    } else {
                                        Icon(Icons.Default.Refresh, contentDescription = "Refresh", tint = LightBlue, modifier = Modifier.size(20.dp))
                                    }
                                }
                            }
                        }

                        if (viewModel.shabbatMode.value != 0) {
                            val times = viewModel.shabbatTimes.value
                            if (times != null) {
                                Text(
                                    text = "Active Range: Friday ${times.first} to Saturday ${times.second}",
                                    color = Color.Yellow,
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                }

                if (viewModel.shabbatMode.value == 2) { // Manual
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(16.dp)
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            SettingItem(label = "Friday Start (HH:mm)") {
                                var text by remember { mutableStateOf(viewModel.manualShabbatStart.value) }
                                SettingsTextField(
                                    value = text,
                                    onValueChange = {
                                        text = it
                                        if (it.length == 5 && it.contains(":")) {
                                            viewModel.setManualShabbatStart(it)
                                        }
                                    },
                                    placeholder = "18:30"
                                )
                            }
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            SettingItem(label = "Saturday End (HH:mm)") {
                                var text by remember { mutableStateOf(viewModel.manualShabbatEnd.value) }
                                SettingsTextField(
                                    value = text,
                                    onValueChange = {
                                        text = it
                                        if (it.length == 5 && it.contains(":")) {
                                            viewModel.setManualShabbatEnd(it)
                                        }
                                    },
                                    placeholder = "19:45"
                                )
                            }
                        }
                    }
                } else if (viewModel.shabbatMode.value == 1) { // Auto
                    Text(
                        "Manual entry disabled. Times are fetched automatically based on location.",
                        color = LightBlue.copy(alpha = 0.5f),
                        fontSize = 12.sp,
                        modifier = Modifier.padding(top = 8.dp)
                    )
                }
            }

            SettingsCategory(title = "Sources") {
                SourceItem(
                    title = "Hebcal Jewish Calendar",
                    description = "Used for fetching Shabbat candle lighting and havdalah times based on your current location.",
                    url = "https://www.hebcal.com/"
                )
            }

            Spacer(modifier = Modifier.weight(1f))
            
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 24.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "v$versionName",
                    color = LightBlue.copy(alpha = 0.4f),
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Light
                )
            }
        }
    }
}

@Composable
fun SettingsCategory(title: String, content: @Composable ColumnScope.() -> Unit) {
    Column(modifier = Modifier.padding(bottom = 24.dp)) {
        Text(
            text = title,
            color = LightBlue,
            fontSize = 18.sp,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(bottom = 16.dp)
        )
        content()
    }
}

@Composable
fun SettingItem(label: String, content: @Composable () -> Unit) {
    Column(modifier = Modifier.padding(vertical = 8.dp)) {
        Text(text = label, color = LightBlue.copy(alpha = 0.7f), fontSize = 14.sp)
        Spacer(modifier = Modifier.height(4.dp))
        content()
    }
}

@Composable
fun SourceItem(title: String, description: String, url: String) {
    val context = LocalContext.current
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clickable {
                val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url))
                context.startActivity(intent)
            }
            .padding(vertical = 8.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(text = title, color = LightBlue, fontSize = 16.sp, fontWeight = FontWeight.Medium)
            Spacer(modifier = Modifier.width(4.dp))
            Icon(Icons.AutoMirrored.Filled.OpenInNew, contentDescription = null, tint = LightBlue, modifier = Modifier.size(14.dp))
        }
        Text(text = description, color = LightBlue.copy(alpha = 0.6f), fontSize = 12.sp)
        Text(
            text = url,
            color = LightBlue.copy(alpha = 0.4f),
            fontSize = 11.sp,
            textDecoration = TextDecoration.Underline
        )
    }
}

@Composable
fun SettingsTextField(value: String, onValueChange: (String) -> Unit, placeholder: String = "") {
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        modifier = Modifier.fillMaxWidth(),
        placeholder = { Text(placeholder, color = LightBlue.copy(alpha = 0.3f)) },
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Text),
        colors = OutlinedTextFieldDefaults.colors(
            focusedTextColor = LightBlue,
            unfocusedTextColor = LightBlue,
            focusedBorderColor = LightBlue,
            unfocusedBorderColor = LightBlue.copy(alpha = 0.5f),
            cursorColor = LightBlue
        ),
        singleLine = true
    )
}
