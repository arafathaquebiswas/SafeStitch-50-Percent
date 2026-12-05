package com.safestitch.app.ui.dashboard

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import com.safestitch.app.AppContainer
import com.safestitch.app.R
import com.safestitch.app.data.CatalogRepository
import com.safestitch.app.data.InspectionRepository
import com.safestitch.app.data.db.UserEntity
import com.safestitch.app.domain.DashboardCalculator
import com.safestitch.app.domain.DashboardInspection
import com.safestitch.app.domain.DashboardStats
import com.safestitch.app.ui.theme.LocalStatusColors
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn

/** Inspection figures for the Home screen, recomputed whenever an inspection or location changes. */
class DashboardViewModel(repository: InspectionRepository, catalog: CatalogRepository) : ViewModel() {
    val stats: StateFlow<DashboardStats?> = combine(
        repository.observeInspections(),
        catalog.observeAreaPaths(),
    ) { inspections, paths ->
        val byArea = paths.associateBy { it.areaId }
        DashboardCalculator.compute(
            inspections = inspections.map { details ->
                val summary = details.summary()
                DashboardInspection(
                    completedAt = details.inspection.completedAt,
                    outcome = summary.outcome,
                    scorePercent = summary.scorePercent,
                    locationGroup = details.checkpoint.areaId?.let(byArea::get)?.buildingLabel.orEmpty(),
                )
            },
            now = System.currentTimeMillis(),
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)
}

/**
 * Home screen. Everyone sees who is signed in, what their role allows and the hazard card. Roles that inspect
 * also get the scan and find-equipment buttons and the inspection figures.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DashboardScreen(
    container: AppContainer,
    user: UserEntity,
    onScan: () -> Unit,
    onFindEquipment: () -> Unit,
    onReportHazard: () -> Unit,
    onOpenHazards: () -> Unit,
    onAdmin: () -> Unit,
    onSettings: () -> Unit,
) {
    val vm = viewModel { DashboardViewModel(container.repository, container.catalog) }
    val stats by vm.stats.collectAsStateWithLifecycle()
    val hazards by remember { container.hazards.observeAll() }.collectAsStateWithLifecycle(emptyList())
    var menuOpen by remember { mutableStateOf(false) }

    Scaffold(
        contentWindowInsets = WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal),
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text("SafeStitch", fontWeight = FontWeight.SemiBold)
                        Text(
                            "${user.displayName} · ${user.role.label}",
                            style = MaterialTheme.typography.bodySmall,
                            modifier = Modifier.testTag("signed-in-as"),
                        )
                    }
                },
                actions = {
                    Box {
                        IconButton(onClick = { menuOpen = true }, modifier = Modifier.testTag("account-menu")) {
                            Icon(painterResource(R.drawable.ic_person), contentDescription = "Account")
                        }
                        DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                            if (user.isAdmin) {
                                DropdownMenuItem(
                                    text = { Text("Admin tools") },
                                    leadingIcon = { Icon(painterResource(R.drawable.ic_admin), null) },
                                    onClick = { menuOpen = false; onAdmin() },
                                    modifier = Modifier.testTag("menu-admin"),
                                )
                            }
                            DropdownMenuItem(
                                text = { Text("Settings") },
                                leadingIcon = { Icon(painterResource(R.drawable.ic_settings), null) },
                                onClick = { menuOpen = false; onSettings() },
                                modifier = Modifier.testTag("menu-settings"),
                            )
                            DropdownMenuItem(
                                text = { Text("Sign out") },
                                leadingIcon = { Icon(painterResource(R.drawable.ic_logout), null) },
                                onClick = { menuOpen = false; container.auth.signOut() },
                                modifier = Modifier.testTag("menu-signout"),
                            )
                        }
                    }
                },
            )
        },
    ) { padding ->
        val s = stats
        LazyColumn(
            modifier = Modifier.fillMaxSize().testTag("dashboard"),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = padding.calculateTopPadding() + 8.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item {
                Card(Modifier.fillMaxWidth().testTag("role-card")) {
                    Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text("Your role: ${user.role.label}", style = MaterialTheme.typography.titleSmall)
                        Text(user.role.summary, style = MaterialTheme.typography.bodySmall, modifier = Modifier.testTag("role-summary"))
                    }
                }
            }
            item {
                val visible = hazards.count { it.status.isOpen && (user.role.seesAllHazards || it.reporterUserId == user.id) }
                Card(
                    modifier = Modifier.fillMaxWidth().testTag("hazard-card"),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer),
                ) {
                    Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("See a danger?", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                        Text(
                            "Blocked exit, sparks, smoke, broken fire equipment… Report it with a photo.",
                            style = MaterialTheme.typography.bodySmall,
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(
                                onClick = onReportHazard,
                                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                                modifier = Modifier.weight(1f).testTag("dash-report-hazard"),
                            ) { Text("Report a hazard") }
                            OutlinedButton(onClick = onOpenHazards, modifier = Modifier.weight(1f).testTag("dash-open-hazards")) {
                                Text(if (visible > 0) "Reports ($visible open)" else "Hazard reports")
                            }
                        }
                    }
                }
            }
            if (user.role.canInspect) {
                item {
                    Card(Modifier.fillMaxWidth().testTag("inspect-card")) {
                        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text("Inspect equipment", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                            Text(
                                "Scan the QR code or barcode on the equipment label, or find it by code or location.",
                                style = MaterialTheme.typography.bodySmall,
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Button(onClick = onScan, modifier = Modifier.weight(1f).testTag("dash-scan")) {
                                    Icon(painterResource(R.drawable.ic_qr_scan), null)
                                    Text("  Scan")
                                }
                                OutlinedButton(onClick = onFindEquipment, modifier = Modifier.weight(1f).testTag("dash-find")) {
                                    Icon(painterResource(R.drawable.ic_search), null)
                                    Text("  Find")
                                }
                            }
                        }
                    }
                }
                if (s != null) {
                    item { SectionTitle("Inspections · last ${s.windowDays} days") }
                    item {
                        KpiRow(
                            Kpi("Completed", s.completed.toString(), "kpi-completed"),
                            Kpi("Pass rate", s.passRatePercent?.let { "$it%" } ?: "—", "kpi-pass-rate"),
                        )
                    }
                    item {
                        KpiRow(
                            Kpi("Failed", s.failed.toString(), "kpi-failed", if (s.failed > 0) LocalStatusColors.current.fail else null),
                            Kpi("Average score", s.averageScorePercent?.let { "$it%" } ?: "—", "kpi-avg-score"),
                        )
                    }
                    item {
                        KpiRow(
                            Kpi("Drafts in progress", s.drafts.toString(), "kpi-drafts"),
                            Kpi("Inspections (all time)", s.totalInspections.toString(), "kpi-total-inspections"),
                        )
                    }
                    if (s.byLocation.isNotEmpty()) {
                        item { SectionTitle("Pass rate by building") }
                        items(s.byLocation, key = { it.label }) { stat ->
                            Card(Modifier.fillMaxWidth()) {
                                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Row {
                                        Text(stat.label, style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f))
                                        Text("${stat.passRatePercent}%  (${stat.passed}/${stat.completed})", style = MaterialTheme.typography.bodyMedium)
                                    }
                                    LinearProgressIndicator(progress = { stat.passRatePercent / 100f }, modifier = Modifier.fillMaxWidth())
                                }
                            }
                        }
                    }
                }
            }
            item {
                Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer)) {
                    Column(Modifier.padding(16.dp).fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text("Works offline", style = MaterialTheme.typography.titleSmall)
                        Text("Everything is stored in the local database on this phone.", style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
        }
    }
}

private data class Kpi(val label: String, val value: String, val tag: String, val color: Color? = null)

@Composable
private fun SectionTitle(text: String) {
    Text(text, style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(top = 4.dp))
}

@Composable
private fun KpiRow(first: Kpi, second: Kpi) {
    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        KpiCard(first, Modifier.weight(1f))
        KpiCard(second, Modifier.weight(1f))
    }
}

@Composable
private fun KpiCard(kpi: Kpi, modifier: Modifier) {
    Card(modifier) {
        Column(Modifier.padding(14.dp)) {
            Text(
                kpi.value,
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold,
                color = kpi.color ?: MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.testTag(kpi.tag),
            )
            Text(kpi.label, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}
