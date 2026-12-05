package com.safestitch.navigator

import android.content.Intent
import android.graphics.Bitmap
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.testTagsAsResourceId
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel

/*
 * Campus Navigator, 50% milestone.
 *  - Normal users need no account: choose an institution's building and floor, view the approved floor plan and
 *    its safety markers, scan an equipment QR label, and report a problem from Campus safety.
 *  - Institution Administrators and Platform Admins sign in under Campus safety (the campus service web desk).
 * Walking routes, emergency guidance, live location and on-phone map editing are on the roadmap (ROADMAP.md).
 */
class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            MaterialTheme(colorScheme = lightColorScheme(
                primary = forest, onPrimary = Color.White, secondary = Color(0xff53655d),
                primaryContainer = Color(0xffd5ecdf), background = Color(0xfff7f9f5),
                surface = Color(0xfff7f9f5), outline = Color(0xff7a8b82),
            )) { NavigatorApp() }
        }
    }
}

@OptIn(ExperimentalComposeUiApi::class)
@Composable
private fun NavigatorApp(model: NavigatorModel = viewModel()) {
    val context = LocalContext.current
    val desk = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        val base = result.data?.getStringExtra("origin")
        val revision = result.data?.getStringExtra("revision")
        if (result.resultCode == android.app.Activity.RESULT_OK && base != null && revision != null) {
            model.download(base, revision)
        }
    }
    fun openDesk(base: String? = null, asset: String? = null, page: String? = null, scan: Boolean = false) {
        desk.launch(Intent(context, CampusDeskActivity::class.java).putExtra("origin", base).putExtra("asset", asset)
            .putExtra("page", page).putExtra("scan", scan))
    }
    Scaffold(modifier = Modifier.semantics { testTagsAsResourceId = true }) { padding ->
        Column(Modifier.padding(padding).fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text("Campus Navigator", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
            if (model.busy) LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(onClick = { openDesk(page = "/plans") }, enabled = !model.busy, modifier = Modifier.weight(1f).testTag("get-floors")) {
                    Text("Get campus floors")
                }
                OutlinedButton(onClick = { openDesk(scan = true) }, enabled = !model.busy, modifier = Modifier.weight(1f).testTag("scan-qr")) {
                    Text("Scan equipment QR")
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(onClick = { openDesk(page = "/report") }, enabled = !model.busy, modifier = Modifier.weight(1f).testTag("report")) {
                    Text("Report a problem")
                }
                OutlinedButton(onClick = { openDesk() }, enabled = !model.busy, modifier = Modifier.weight(1f).testTag("campus-safety")) {
                    Text("Campus safety & staff sign-in")
                }
            }
            val atlas = model.atlas
            val bitmap = model.bitmap
            if (atlas != null && bitmap != null) {
                val buildings = atlas.buildings
                val building = atlas.active.buildingLabel
                val floorsHere = atlas.floorsIn(building)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Choice("Building", building, buildings, { i ->
                        val first = atlas.floorsIn(buildings[i]).firstOrNull()
                        if (!model.busy && first != null && buildings[i] != building) model.select(first.id)
                    }, Modifier.weight(1f).testTag("building-choice"))
                    Choice("Floor", atlas.active.floorLabel, floorsHere.map { it.floorLabel }, { i ->
                        if (!model.busy) model.select(floorsHere[i].id)
                    }, Modifier.weight(1f).testTag("floor-choice"))
                }
                key(atlas.selected) { FloorView(atlas.active, bitmap) { asset -> openDesk(atlas.active.serviceOrigin, asset) } }
            } else if (!model.busy) {
                Text("The floor plans could not be loaded.")
                OutlinedButton(onClick = model::reload) { Text("Retry") }
            }
        }
    }
    model.message?.let { message ->
        AlertDialog(onDismissRequest = { model.message = null }, title = { Text("Campus Navigator") }, text = { Text(message) },
            confirmButton = { TextButton(onClick = { model.message = null }) { Text("Close") } })
    }
}

@Composable
private fun FloorView(floor: FloorPlan, image: Bitmap, openAsset: (String) -> Unit) {
    var selected by rememberSaveable { mutableStateOf<Int?>(null) }
    Text(if (floor.official) "Approved floor · saved on this phone for offline viewing"
         else "Built-in sample floor. Tap “Get campus floors” to download your institution's approved floors.",
        style = MaterialTheme.typography.bodySmall, modifier = Modifier.testTag("floor-source"))
    FloorCanvas(floor, image, selected) { pin -> selected = pin?.id }
    val markers = floor.safetyMarkers
    if (markers.isNotEmpty()) {
        Choice("Safety markers", markers.find { it.id == selected }?.let { it.name + " · " + it.kind.label } ?: "Choose a marker",
            markers.map { it.name + " · " + it.kind.label }, { selected = markers[it].id }, Modifier.testTag("marker-choice"))
    } else Text("No safety markers have been placed on this floor yet.")
    floor.places.find { it.id == selected }?.let { pin ->
        Card(Modifier.fillMaxWidth().testTag("marker-detail")) {
            Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(pin.name, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                Text(pin.kind.label)
                pin.assetId?.let { asset -> TextButton(onClick = { openAsset(asset) }) { Text("Open equipment record") } }
            }
        }
    }
    Text("E = fire exit · A = assembly point · S = shelter · Q = safety equipment. Pinch to zoom.",
        style = MaterialTheme.typography.bodySmall)
}
