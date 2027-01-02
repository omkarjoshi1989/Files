package com.gmail.omkarjoshi1989.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Card
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.TextButton
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.text.style.TextAlign
import com.gmail.omkarjoshi1989.model.HomeOfficeWeekend
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.gmail.omkarjoshi1989.model.HybridEntry
import java.time.format.DateTimeFormatter
import com.gmail.omkarjoshi1989.model.HybridDay
import com.gmail.omkarjoshi1989.model.PlannedHybridMode
import com.gmail.omkarjoshi1989.util.HybridRepository
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.TextStyle
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HybridPlannerScreen(onBack: () -> Unit) {
    val scope = rememberCoroutineScope()
    val snackbar = remember { SnackbarHostState() }
    val months = remember { HybridRepository.threeMonths() }

    var entries by remember { mutableStateOf<List<HybridEntry>>(emptyList()) }
    var loading by remember { mutableStateOf(true) }
    var selectedTab by remember { mutableStateOf(1) } // current month
    var reloadKey by remember { mutableStateOf(0) }
    var showSummary by remember { mutableStateOf(false) }

    LaunchedEffect(reloadKey) {
        loading = true
        val error = try {
            entries = HybridRepository.loadThreeMonths()
            null
        } catch (e: Exception) {
            e.message ?: "Failed to load Hybrid planner"
        }
        loading = false
        error?.let { snackbar.showSnackbar(it) }
    }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbar) },
        topBar = {
            TopAppBar(
                title = { Text("Hybrid Planner") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                },
                actions = {
                    IconButton(onClick = { reloadKey++ }) {
                        Icon(Icons.Filled.Refresh, contentDescription = "Refresh")
                    }
                }
            )
        }
    ) { padding ->
        Column(Modifier.padding(padding).fillMaxSize()) {
            TabRow(selectedTabIndex = selectedTab) {
                months.forEachIndexed { i, ym ->
                    Tab(
                        selected = selectedTab == i,
                        onClick = { selectedTab = i },
                        text = { Text(monthLabel(ym)) }
                    )
                }
            }
            if (loading && entries.isEmpty()) {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator()
                }
            } else {
                val ym = months[selectedTab]
                val monthEntries = entries.filter { YearMonth.from(it.date) == ym }
                val today = LocalDate.now()
                // Only days explicitly planned as OFFICE count toward the office total.
                val office = monthEntries.count { it.mode == PlannedHybridMode.OFFICE }
                val home = monthEntries.count { it.how == HomeOfficeWeekend.H }
                val none = monthEntries.count { it.how == HomeOfficeWeekend.X }
                val nsa = monthEntries.count { it.nsa }
                if (showSummary) {
                    MonthSummaryDialog(ym, monthEntries, today, onDismiss = { showSummary = false })
                }
                Row(
                    Modifier
                        .fillMaxWidth()
                        .clickable(onClickLabel = "Show month summary") { showSummary = true }
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    SummaryPill("O = $office", Modifier.weight(1f))
                    SummaryPill("H = $home", Modifier.weight(1f))
                    SummaryPill("X = $none", Modifier.weight(1f))
                    SummaryPill("N = $nsa", Modifier.weight(1f))
                }
                LazyColumn(Modifier.fillMaxSize(), contentPadding = androidx.compose.foundation.layout.PaddingValues(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(monthEntries, key = { it.date.toString() }) { entry ->
                        HybridRow(
                            entry = entry,
                            isToday = entry.date == today,
                            onModeSelected = { mode ->
                                if (mode != entry.mode) scope.launch {
                                    try {
                                        val updated = HybridRepository.updateMode(entry, mode, monthEntries)
                                        entries = entries.filter { YearMonth.from(it.date) != ym } + updated
                                        entries = entries.sortedBy { it.date }
                                    } catch (e: Exception) {
                                        snackbar.showSnackbar(e.message ?: "Update failed")
                                    }
                                }
                            },
                            onNsaChange = { newValue ->
                                scope.launch {
                                    try {
                                        HybridRepository.updateNsa(entry, newValue)
                                        entries = entries.map {

                                            if (it.date == entry.date) it.copy(nsa = newValue) else it
                                        }
                                    } catch (e: Exception) {
                                        snackbar.showSnackbar(e.message ?: "Update failed")
                                    }
                                }
                            }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SummaryPill(text: String, modifier: Modifier = Modifier) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(50),
        color = MaterialTheme.colorScheme.secondaryContainer
    ) {
        Text(
            text,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
            textAlign = TextAlign.Center,
            style = MaterialTheme.typography.labelLarge,
            maxLines = 1
        )
    }
}

@Composable
private fun MonthSummaryDialog(
    ym: YearMonth,
    monthEntries: List<HybridEntry>,
    today: LocalDate,
    onDismiss: () -> Unit
) {
    val office = monthEntries.filter { it.mode == PlannedHybridMode.OFFICE }
    val leaves = monthEntries.filter { it.mode == PlannedHybridMode.LEAVE }
    val holidays = monthEntries.filter { it.mode == PlannedHybridMode.HOLIDAY }
    val home = monthEntries.filter { it.mode == PlannedHybridMode.HOME }
    val notSelected = monthEntries.filter { it.how == HomeOfficeWeekend.X }
    // NSA is only expected for days already worked, from office or home
    val nsaMissing = (office + home).filter { !it.nsa && !it.date.isAfter(today) }
    val weekendEntries = monthEntries.filter { it.mode == PlannedHybridMode.WEEKEND }
    val weekends = weekendEntries.size
    val total = office.size + leaves.size + holidays.size + home.size + weekends + notSelected.size

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("${monthLabel(ym)} summary") },
        text = {
            Column(
                Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                SummarySection("Weekends", weekendEntries)
                SummarySection("Office", office)
                SummarySection("Leaves", leaves)
                SummarySection("Holidays", holidays)
                SummarySection("Work from home", home)
                SummarySection("Not selected (X)", notSelected)
                SummarySection(
                    label = "NSA missing",
                    days = nsaMissing,
                    labelColor = MaterialTheme.colorScheme.error,
                    valueColor = MaterialTheme.colorScheme.error.copy(alpha = 0.8f)
                )
                HorizontalDivider()
                Text(
                    "${office.size} office days\n" +
                        "${leaves.size} leaves\n" +
                        "${holidays.size} holidays\n" +
                        "${home.size} WFH\n" +
                        "$weekends weekends\n" +
                        "${notSelected.size} none selected\n" +
                        "$total out of ${ym.lengthOfMonth()} days",
                    style = MaterialTheme.typography.titleSmall
                )
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Close") } }
    )
}

@Composable
private fun SummarySection(
    label: String,
    days: List<HybridEntry>,
    labelColor: androidx.compose.ui.graphics.Color = MaterialTheme.colorScheme.onSurface,
    valueColor: androidx.compose.ui.graphics.Color = MaterialTheme.colorScheme.onSurfaceVariant
) {
    Column {
        Text(
            "$label (${days.size})",
            style = MaterialTheme.typography.titleSmall,
            color = labelColor
        )
        Text(
            if (days.isEmpty()) "None"
            else days.map { it.date }.sorted().joinToString(", ") { it.dayOfMonth.toString() },
            color = valueColor
        )
    }
}

@Composable
private fun HybridRow(
    entry: HybridEntry,
    isToday: Boolean,
    onModeSelected: (PlannedHybridMode) -> Unit,
    onNsaChange: (Boolean) -> Unit
) {
    var expanded by remember { mutableStateOf(false) }
    var confirmNsaOff by remember { mutableStateOf(false) }
    if (confirmNsaOff) {
        AlertDialog(
            onDismissRequest = { confirmNsaOff = false },
            title = { Text("Remove NSA?") },
            text = { Text("NSA is currently TRUE for ${entry.date.format(DATE_FORMAT)}. Do you want to set it to FALSE?") },
            confirmButton = {
                TextButton(onClick = { confirmNsaOff = false; onNsaChange(false) }) { Text("Yes") }
            },
            dismissButton = {
                TextButton(onClick = { confirmNsaOff = false }) { Text("Cancel") }
            }
        )
    }
    Card(Modifier.fillMaxWidth()) {
        Row(
            Modifier.fillMaxWidth().padding(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(Modifier.width(110.dp)) {
                Text(
                    entry.date.format(DATE_FORMAT),
                    fontWeight = if (isToday) FontWeight.Bold else FontWeight.Normal,
                    color = if (isToday) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
                )
                Text(entry.day.dbValue, style = MaterialTheme.typography.bodySmall)
            }
            Box(Modifier.weight(1f)) {
                Text(
                    text = entry.mode.dbValue,
                    modifier = Modifier.clickable { expanded = true },
                    style = MaterialTheme.typography.titleMedium
                )
                DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
                    allowedModes(entry.day).forEach { mode ->
                        DropdownMenuItem(
                            text = { Text(mode.dbValue) },
                            onClick = { expanded = false; onModeSelected(mode) }
                        )
                    }
                }
            }
            Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
                if (entry.day != HybridDay.Saturday && entry.day != HybridDay.Sunday) {
                    Text(
                        text = "NSA",
                        modifier = Modifier
                            .clickable { if (entry.nsa) confirmNsaOff = true else onNsaChange(true) }
                            .padding(8.dp),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = if (entry.nsa) FontWeight.Bold else FontWeight.Normal,
                        color = if (entry.nsa) MaterialTheme.colorScheme.primary
                        else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.4f)
                    )
                }
            }
            Column(horizontalAlignment = Alignment.End) {
                // e.g. H1 / O2 / O3 : H_O_W code + running count of the selected planned mode in the month
                val code = entry.mode.how?.dbValue
                Text(
                    if (code == null) ""
                    else if (entry.mode == PlannedHybridMode.NONE) code
                    else code + (entry.serial ?: ""),
                    style = MaterialTheme.typography.titleLarge
                )
                entry.status?.let { Text(it, style = MaterialTheme.typography.bodySmall) }
            }
        }
    }
}

private val DATE_FORMAT: DateTimeFormatter = DateTimeFormatter.ofPattern("dd-MM-yyyy")

/** Saturday/Sunday: weekend or comp-off only. Other days: everything except weekend. */
private fun allowedModes(day: HybridDay): List<PlannedHybridMode> =
    if (day == HybridDay.Saturday || day == HybridDay.Sunday)
        listOf(PlannedHybridMode.WEEKEND, PlannedHybridMode.COMP_OFF)
    else PlannedHybridMode.entries.filter { it != PlannedHybridMode.WEEKEND }

private fun monthLabel(ym: YearMonth): String =
    ym.month.getDisplayName(TextStyle.SHORT, Locale.getDefault()) + " " + ym.year

