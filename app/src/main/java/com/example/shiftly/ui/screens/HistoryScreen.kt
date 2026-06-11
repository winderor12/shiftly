package com.example.shiftly.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.*
import androidx.compose.material3.TabRowDefaults.tabIndicatorOffset
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.shiftly.data.Shift
import com.example.shiftly.ui.theme.LightBlue
import com.example.shiftly.viewmodel.ShiftViewModel
import java.time.Instant
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HistoryScreen(
    viewModel: ShiftViewModel,
    onNavigateBack: () -> Unit
) {
    var selectedFilter by remember { mutableStateOf("Week") }
    val filters = listOf("Week", "Month", "Year")

    val shifts = viewModel.getFilteredShifts(selectedFilter)
    val totalHours = viewModel.getTotalHours(shifts)
    val totalEarnings = viewModel.getTotalEarnings(shifts)
    val currency = viewModel.currencySymbol.value
    
    val selectedIds = viewModel.selectedShiftIds
    var showDeleteConfirm by remember { mutableStateOf(false) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { 
                    if (selectedIds.isEmpty()) {
                        Text("Shift Collection", color = LightBlue)
                    } else {
                        Text("${selectedIds.size} Selected", color = LightBlue)
                    }
                },
                navigationIcon = {
                    IconButton(onClick = {
                        if (selectedIds.isEmpty()) {
                            onNavigateBack()
                        } else {
                            viewModel.clearSelection()
                        }
                    }) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = LightBlue)
                    }
                },
                actions = {
                    if (selectedIds.isNotEmpty()) {
                        IconButton(onClick = { showDeleteConfirm = true }) {
                            Icon(Icons.Default.Delete, contentDescription = "Delete", tint = Color.Red)
                        }
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = Color.Black)
            )
        },
        bottomBar = {
            Surface(
                color = Color.Black,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    HorizontalDivider(color = LightBlue, thickness = 1.dp)
                    Spacer(modifier = Modifier.height(8.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column {
                            Text("Total Hours", color = LightBlue.copy(alpha = 0.7f), fontSize = 14.sp)
                            Text(String.format(Locale.getDefault(), "%.2f h", totalHours), color = LightBlue, fontSize = 20.sp, fontWeight = FontWeight.Bold)
                        }
                        Column(horizontalAlignment = Alignment.End) {
                            Text("Total Salary", color = LightBlue.copy(alpha = 0.7f), fontSize = 14.sp)
                            Text(String.format(Locale.getDefault(), "%s%.2f", currency, totalEarnings), color = LightBlue, fontSize = 20.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }
    ) { padding ->
        if (showDeleteConfirm) {
            AlertDialog(
                onDismissRequest = { showDeleteConfirm = false },
                title = { Text("Delete Shifts") },
                text = { Text("Are you sure you want to delete ${selectedIds.size} selected shifts?") },
                confirmButton = {
                    TextButton(onClick = {
                        viewModel.deleteSelectedShifts()
                        showDeleteConfirm = false
                    }) {
                        Text("Delete", color = Color.Red)
                    }
                },
                dismissButton = {
                    TextButton(onClick = { showDeleteConfirm = false }) {
                        Text("Cancel", color = LightBlue)
                    }
                },
                containerColor = Color.DarkGray,
                titleContentColor = LightBlue,
                textContentColor = Color.White
            )
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black)
                .padding(padding)
        ) {
            TabRow(
                selectedTabIndex = filters.indexOf(selectedFilter),
                containerColor = Color.Black,
                contentColor = LightBlue,
                indicator = { tabPositions ->
                    TabRowDefaults.SecondaryIndicator(
                        Modifier.tabIndicatorOffset(tabPositions[filters.indexOf(selectedFilter)]),
                        color = LightBlue
                    )
                }
            ) {
                filters.forEach { filter ->
                    Tab(
                        selected = selectedFilter == filter,
                        onClick = { selectedFilter = filter },
                        text = { Text(filter) }
                    )
                }
            }

            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(16.dp)
            ) {
                items(shifts.reversed()) { shift ->
                    ShiftItem(
                        shift = shift, 
                        currency = currency,
                        isSelected = selectedIds.contains(shift.id),
                        onLongClick = { viewModel.toggleSelection(shift.id) },
                        onClick = {
                            if (selectedIds.isNotEmpty()) {
                                viewModel.toggleSelection(shift.id)
                            }
                        }
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun ShiftItem(
    shift: Shift, 
    currency: String, 
    isSelected: Boolean,
    onLongClick: () -> Unit,
    onClick: () -> Unit
) {
    val startDateTime = LocalDateTime.ofInstant(Instant.ofEpochMilli(shift.startTime), ZoneId.systemDefault())
    val endDateTime = shift.endTime?.let { LocalDateTime.ofInstant(Instant.ofEpochMilli(it), ZoneId.systemDefault()) }
    
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 8.dp)
            .combinedClickable(
                onLongClick = onLongClick,
                onClick = onClick
            ),
        colors = CardDefaults.cardColors(
            containerColor = if (isSelected) LightBlue.copy(alpha = 0.2f) else Color.DarkGray.copy(alpha = 0.2f)
        ),
        border = BorderStroke(
            width = if (isSelected) 2.dp else 1.dp, 
            color = if (isSelected) LightBlue else LightBlue.copy(alpha = 0.3f)
        )
    ) {
        Row(
            modifier = Modifier.padding(16.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = startDateTime.format(DateTimeFormatter.ofPattern("MMM d, yyyy", Locale.getDefault())),
                    color = LightBlue,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "${startDateTime.format(DateTimeFormatter.ofPattern("HH:mm"))} - ${endDateTime?.format(DateTimeFormatter.ofPattern("HH:mm")) ?: "..."}",
                    color = LightBlue.copy(alpha = 0.7f)
                )
                
                if (shift.isShabbatBonusApplied) {
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "Shabbat Bonus (150%)",
                        color = Color.Yellow,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold
                    )
                    shift.getBonusDescription()?.let { desc ->
                        Text(
                            text = desc,
                            color = Color.Yellow.copy(alpha = 0.7f),
                            fontSize = 10.sp,
                            lineHeight = 14.sp
                        )
                    }
                }
            }
            Column(horizontalAlignment = Alignment.End) {
                val locale = Locale.getDefault()
                Text(
                    text = String.format(locale, "%s%.2f", currency, shift.earnings),
                    color = LightBlue,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = String.format(locale, "%.1f hrs", shift.duration.toMinutes() / 60.0),
                    color = LightBlue.copy(alpha = 0.7f),
                    fontSize = 12.sp
                )
            }
        }
    }
}
