package com.safestitch.app.ui.report

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Card
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import com.safestitch.app.AppContainer
import com.safestitch.app.data.InspectionRepository
import com.safestitch.app.data.db.InspectionWithDetails
import com.safestitch.app.domain.InspectionSummary
import com.safestitch.app.ui.components.BackButton
import com.safestitch.app.ui.components.StatusChip
import com.safestitch.app.ui.components.formatDateTime
import com.safestitch.app.ui.components.outcomeColor
import com.safestitch.app.ui.components.resultColor
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn

data class ReportUiState(val details: InspectionWithDetails, val summary: InspectionSummary)

class ReportViewModel(inspectionId: Long, repository: InspectionRepository) : ViewModel() {
    val state: StateFlow<ReportUiState?> = repository.observeInspection(inspectionId)
        .map { details -> details?.let { ReportUiState(it, it.summary()) } }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)
}

/** The result of a completed inspection: outcome, score and every checklist answer with its note. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ReportScreen(container: AppContainer, inspectionId: Long, onBack: () -> Unit) {
    val vm = viewModel { ReportViewModel(inspectionId, container.repository) }
    val state by vm.state.collectAsStateWithLifecycle()

    Scaffold(
        topBar = { TopAppBar(title = { Text("Inspection result") }, navigationIcon = { BackButton(onBack) }) },
    ) { padding ->
        val current = state
        if (current == null) {
            Box(Modifier.padding(padding).fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
            return@Scaffold
        }
        Column(
            modifier = Modifier.padding(padding).fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            SummaryCard(current)
            Text("Checklist", style = MaterialTheme.typography.titleMedium)
            val photosByItem = current.details.photos.groupBy { it.itemId }
            current.details.sortedItems.forEach { item ->
                Card(Modifier.fillMaxWidth().testTag("result-item-${item.position}")) {
                    Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                            StatusChip(item.result.shortLabel, resultColor(item.result))
                            if (item.critical) Text("Critical", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.error)
                        }
                        Text("${item.position + 1}. ${item.question}", style = MaterialTheme.typography.bodyMedium)
                        if (item.note.isNotBlank()) Text("Note: ${item.note}", style = MaterialTheme.typography.bodySmall)
                        val photos = photosByItem[item.id].orEmpty().size
                        if (photos > 0) Text("$photos photo(s)", style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
            val notes = current.details.inspection.generalNotes
            if (notes.isNotBlank()) {
                Text("General notes", style = MaterialTheme.typography.titleMedium)
                Text(notes, style = MaterialTheme.typography.bodyMedium)
            }
        }
    }
}

@Composable
private fun SummaryCard(state: ReportUiState) {
    val summary = state.summary
    val inspection = state.details.inspection
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(state.details.equipmentName, style = MaterialTheme.typography.titleLarge)
            Text("${state.details.equipmentCode}  ·  ${state.details.equipmentType.label}", style = MaterialTheme.typography.bodySmall)
            if (inspection.siteName.isNotBlank()) Text(inspection.siteName, style = MaterialTheme.typography.bodySmall)
            Text(
                "Result: ${summary.outcome.label}",
                color = outcomeColor(summary.outcome),
                fontWeight = FontWeight.Bold,
                style = MaterialTheme.typography.headlineSmall,
                modifier = Modifier.testTag("report-outcome"),
            )
            Text(
                "Score ${summary.scorePercent}% · ${summary.passed} passed · ${summary.failed} failed · ${summary.notApplicable} N/A" +
                    if (summary.criticalFailures > 0) " · ${summary.criticalFailures} critical failure(s)" else "",
                style = MaterialTheme.typography.bodyMedium,
            )
            Text("Inspector: ${inspection.inspectorName}", style = MaterialTheme.typography.bodyMedium)
            inspection.completedAt?.let { Text("Submitted ${formatDateTime(it)}", style = MaterialTheme.typography.bodySmall) }
        }
    }
}
