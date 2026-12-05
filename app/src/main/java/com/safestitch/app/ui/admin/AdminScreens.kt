package com.safestitch.app.ui.admin

import androidx.annotation.DrawableRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.testTagsAsResourceId
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.safestitch.app.AppContainer
import com.safestitch.app.BuildConfig
import com.safestitch.app.R
import com.safestitch.app.data.db.SafeStitchDatabase
import com.safestitch.app.data.db.UserEntity
import com.safestitch.app.domain.UserRole
import com.safestitch.app.ui.auth.PasswordField
import com.safestitch.app.ui.auth.UsernameField
import com.safestitch.app.ui.components.BackButton
import com.safestitch.app.ui.components.formatDateTime
import com.safestitch.app.ui.theme.LocalStatusColors
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AdminScreen(
    onBack: () -> Unit,
    onUsers: () -> Unit,
    onLocations: () -> Unit,
    onEquipment: () -> Unit,
) {
    Scaffold(topBar = { TopAppBar(title = { Text("Admin tools") }, navigationIcon = { BackButton(onBack) }) }) { padding ->
        Column(
            Modifier.padding(padding).fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            AdminEntry(
                "Users",
                "Add admins, inspectors, security officers and garment employees; change roles, reset passwords, deactivate.",
                R.drawable.ic_person,
                "admin-users",
                onUsers,
            )
            AdminEntry("Locations", "Factory › building › floor › area.", R.drawable.ic_location, "admin-locations", onLocations)
            AdminEntry("Equipment", "Add and edit equipment and its QR or barcode code.", R.drawable.ic_qr_scan, "admin-equipment", onEquipment)
        }
    }
}

@Composable
private fun AdminEntry(title: String, subtitle: String, @DrawableRes icon: Int, tag: String, onClick: () -> Unit) {
    Card(onClick = onClick, modifier = Modifier.fillMaxWidth().testTag(tag)) {
        Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(painterResource(icon), contentDescription = null, tint = MaterialTheme.colorScheme.primary)
            Spacer(Modifier.width(16.dp))
            Column(Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleMedium)
                Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Icon(painterResource(R.drawable.ic_chevron_right), contentDescription = null)
        }
    }
}

// ---------------------------------------------------------------------------------------------
//  Users
// ---------------------------------------------------------------------------------------------

@OptIn(ExperimentalMaterial3Api::class, ExperimentalComposeUiApi::class)
@Composable
fun UsersScreen(container: AppContainer, admin: UserEntity, onBack: () -> Unit) {
    val users by remember { container.auth.observeUsers() }.collectAsStateWithLifecycle(emptyList())
    val snackbar = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    var adding by remember { mutableStateOf(false) }
    var resetting by remember { mutableStateOf<UserEntity?>(null) }
    var changingRole by remember { mutableStateOf<UserEntity?>(null) }

    changingRole?.let { target ->
        var role by remember(target.id) { mutableStateOf(target.role) }
        var busy by remember { mutableStateOf(false) }
        AlertDialog(
            modifier = Modifier.semantics { testTagsAsResourceId = true },
            onDismissRequest = { if (!busy) changingRole = null },
            title = { Text("Role for ${target.displayName}") },
            text = { Column(Modifier.verticalScroll(rememberScrollState())) { RoleChoices(selected = role, onSelect = { role = it }) } },
            confirmButton = {
                TextButton(
                    enabled = !busy,
                    onClick = {
                        busy = true
                        scope.launch {
                            val error = container.auth.setRole(admin, target.id, role)
                            busy = false
                            changingRole = null
                            snackbar.showSnackbar(error ?: "${target.displayName} is now ${role.label.lowercase()}.")
                        }
                    },
                    modifier = Modifier.testTag("role-save"),
                ) { Text("Save") }
            },
            dismissButton = { TextButton(onClick = { changingRole = null }, enabled = !busy) { Text("Cancel") } },
        )
    }

    Scaffold(
        topBar = { TopAppBar(title = { Text("Users") }, navigationIcon = { BackButton(onBack) }) },
        floatingActionButton = {
            FloatingActionButton(onClick = { adding = true }, modifier = Modifier.testTag("add-user")) {
                Icon(painterResource(R.drawable.ic_add), contentDescription = "Add user")
            }
        },
        snackbarHost = { SnackbarHost(snackbar) },
    ) { padding ->
        LazyColumn(
            Modifier.fillMaxSize().testTag("users-list"),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = padding.calculateTopPadding() + 8.dp, bottom = 96.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            items(users, key = { it.id }) { user ->
                Card(Modifier.fillMaxWidth().testTag("user-${user.username}")) {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(user.displayName + if (user.id == admin.id) " (you)" else "", style = MaterialTheme.typography.titleMedium)
                        Text(
                            "@${user.username} · ${user.role.label} · ${if (user.active) "Active" else "Deactivated"}",
                            style = MaterialTheme.typography.bodySmall,
                            color = if (user.active) MaterialTheme.colorScheme.onSurfaceVariant else LocalStatusColors.current.fail,
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            TextButton(onClick = { resetting = user }) { Text("Reset password") }
                            if (user.id != admin.id) {
                                TextButton(onClick = { changingRole = user }, modifier = Modifier.testTag("change-role-${user.username}")) { Text("Change role") }
                            }
                            if (user.id != admin.id) {
                                TextButton(onClick = {
                                    scope.launch {
                                        val error = container.auth.setActive(admin, user.id, !user.active)
                                        snackbar.showSnackbar(error ?: if (user.active) "${user.displayName} deactivated." else "${user.displayName} activated.")
                                    }
                                }) { Text(if (user.active) "Deactivate" else "Activate") }
                            }
                        }
                    }
                }
            }
        }
    }

    if (adding) {
        var name by rememberSaveable { mutableStateOf("") }
        var username by rememberSaveable { mutableStateOf("") }
        var role by rememberSaveable { mutableStateOf(UserRole.INSPECTOR) }
        var password by rememberSaveable { mutableStateOf("") }
        var confirm by rememberSaveable { mutableStateOf("") }
        var error by remember { mutableStateOf<String?>(null) }
        var busy by remember { mutableStateOf(false) }
        AlertDialog(
            modifier = Modifier.semantics { testTagsAsResourceId = true },
            onDismissRequest = { if (!busy) adding = false },
            title = { Text("Add user") },
            text = {
                Column(Modifier.verticalScroll(rememberScrollState()).imePadding(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = name,
                        onValueChange = { name = it.take(60) },
                        label = { Text("Name") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words, imeAction = ImeAction.Next),
                        modifier = Modifier.fillMaxWidth().testTag("user-name"),
                    )
                    UsernameField(username, { username = it }, "user-username")
                    RoleChoices(selected = role, onSelect = { role = it })
                    PasswordField(password, { password = it }, "Password (8+ characters)", "user-password", ImeAction.Next)
                    PasswordField(confirm, { confirm = it }, "Repeat password", "user-confirm", ImeAction.Done)
                    error?.let { Text(it, color = MaterialTheme.colorScheme.error, modifier = Modifier.testTag("user-error")) }
                }
            },
            confirmButton = {
                TextButton(
                    enabled = !busy,
                    onClick = {
                        if (password != confirm) {
                            error = "The two passwords do not match."
                            return@TextButton
                        }
                        busy = true
                        scope.launch {
                            error = container.auth.createUser(admin, name, username, role, password)
                            busy = false
                            if (error == null) {
                                adding = false
                                snackbar.showSnackbar("Added ${name.trim()} as ${role.label.lowercase()}.")
                            }
                        }
                    },
                    modifier = Modifier.testTag("user-save"),
                ) { Text("Add") }
            },
            dismissButton = { TextButton(onClick = { adding = false }, enabled = !busy) { Text("Cancel") } },
        )
    }

    resetting?.let { target ->
        var password by rememberSaveable { mutableStateOf("") }
        var error by remember { mutableStateOf<String?>(null) }
        AlertDialog(
            modifier = Modifier.semantics { testTagsAsResourceId = true },
            onDismissRequest = { resetting = null },
            title = { Text("New password for ${target.displayName}") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    PasswordField(password, { password = it }, "New password (8+ characters)", "reset-password", ImeAction.Done)
                    Text("Tell the person their new password in person; they can change it under Settings.", style = MaterialTheme.typography.bodySmall)
                    error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    scope.launch {
                        error = container.auth.resetPassword(admin, target.id, password)
                        if (error == null) {
                            resetting = null
                            snackbar.showSnackbar("Password reset for ${target.displayName}.")
                        }
                    }
                }) { Text("Save") }
            },
            dismissButton = { TextButton(onClick = { resetting = null }) { Text("Cancel") } },
        )
    }
}

/** The four roles, each with what it may do, as radio buttons (adding a user and changing a role). */
@Composable
private fun RoleChoices(selected: UserRole, onSelect: (UserRole) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        UserRole.entries.forEach { option ->
            Row(
                Modifier
                    .fillMaxWidth()
                    .selectable(selected == option, onClick = { onSelect(option) }, role = Role.RadioButton)
                    .testTag("user-role-${option.name}")
                    .padding(vertical = 4.dp),
                verticalAlignment = Alignment.Top,
            ) {
                RadioButton(selected = selected == option, onClick = null)
                Column(Modifier.padding(start = 8.dp)) {
                    Text(option.label, style = MaterialTheme.typography.bodyLarge)
                    Text(option.summary, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
    }
}
