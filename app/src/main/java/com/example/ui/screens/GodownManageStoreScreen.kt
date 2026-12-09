package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.GodownEntity
import com.example.viewmodel.BuildXUiState
import com.example.viewmodel.BuildXViewModel

private val GdBg = Color(0xFFF1F5F9)
private val GdNavy = Color(0xFF123A63)
private val GdSlate = Color(0xFF0F172A)
private val GdBorder = Color(0xFFC9D6E5)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GodownManageStoreScreen(
    uiState: BuildXUiState,
    viewModel: BuildXViewModel,
    onBack: () -> Unit
) {
    BackHandler { onBack() }

    LaunchedEffect(uiState.activeHostFirmId, uiState.activeCompany.id) {
        viewModel.ensureDefaultGodownAndSeed()
    }

    var showAddEditDialog by remember { mutableStateOf(false) }
    var editingGodown by remember { mutableStateOf<GodownEntity?>(null) }

    val activeCount = remember(uiState.godowns) { uiState.godowns.count { it.isActive } }
    val canManageGodowns = remember(uiState.activeHostFirmId, uiState.activeCompany.id) {
        viewModel.hasPermission("godowns.manage")
    }

    Scaffold(
        containerColor = GdBg,
        topBar = {
            Surface(color = Color.White, shadowElevation = 2.dp) {
                Row(
                    modifier = Modifier
                        .statusBarsPadding()
                        .fillMaxWidth()
                        .padding(horizontal = 10.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                        IconButton(onClick = onBack, modifier = Modifier.size(34.dp)) {
                            Icon(Icons.AutoMirrored.Rounded.ArrowBack, "Back", tint = GdSlate)
                        }
                        Column {
                            Text("Manage Store & Godowns", fontSize = 15.sp, fontWeight = FontWeight.Bold, color = GdSlate)
                            Text(
                                "$activeCount Active / ${uiState.godowns.size} Total Godowns",
                                fontSize = 10.sp,
                                color = Color(0xFF64748B)
                            )
                        }
                    }
                }
            }
        },
        floatingActionButton = {
            if (canManageGodowns) {
                ExtendedFloatingActionButton(
                    onClick = {
                        editingGodown = null
                        showAddEditDialog = true
                    },
                    containerColor = GdNavy,
                    contentColor = Color.White,
                    icon = { Icon(Icons.Rounded.Add, "Add Godown") },
                    text = { Text("Add Godown", fontSize = 12.sp, fontWeight = FontWeight.SemiBold) }
                )
            }
        }
    ) { padding ->
        if (uiState.godowns.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding)
                    .padding(24.dp),
                contentAlignment = Alignment.Center
            ) {
                Surface(shape = RoundedCornerShape(12.dp), color = Color.White, border = BorderStroke(1.dp, GdBorder)) {
                    Text(
                        "No Godowns configured yet. Tap Add Godown to create one.",
                        fontSize = 12.sp,
                        color = Color(0xFF64748B),
                        modifier = Modifier.padding(20.dp)
                    )
                }
            }
        } else {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding)
                    .padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items(uiState.godowns, key = { it.id }) { g ->
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = Color.White,
                        border = BorderStroke(1.dp, GdBorder),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Row(
                                Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Text(g.name, fontWeight = FontWeight.Bold, fontSize = 14.sp, color = GdSlate)
                                    Surface(color = Color(0xFFF1F5F9), shape = RoundedCornerShape(4.dp)) {
                                        Text(g.code, fontSize = 10.sp, modifier = Modifier.padding(horizontal = 5.dp, vertical = 2.dp))
                                    }
                                    if (g.isDefault) {
                                        Surface(color = Color(0xFFDBEAFE), shape = RoundedCornerShape(4.dp)) {
                                            Text("PRIMARY", fontSize = 9.sp, color = GdNavy, fontWeight = FontWeight.Bold, modifier = Modifier.padding(horizontal = 5.dp, vertical = 2.dp))
                                        }
                                    }
                                }
                                Surface(
                                    color = if (g.isActive) Color(0xFFECFDF5) else Color(0xFFFFF1F2),
                                    shape = RoundedCornerShape(10.dp),
                                    border = BorderStroke(1.dp, if (g.isActive) Color(0xFFA7F3D0) else Color(0xFFFECDD3))
                                ) {
                                    Text(
                                        text = if (g.isActive) "ACTIVE" else "INACTIVE",
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = if (g.isActive) Color(0xFF047857) else Color(0xFFBE123C),
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                    )
                                }
                            }

                            Text("Type: ${g.type}", fontSize = 11.sp, color = Color(0xFF475569), fontWeight = FontWeight.Medium)
                            Text("Address: ${g.address.ifBlank { "—" }}", fontSize = 11.sp, color = Color(0xFF64748B))
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                Text("Manager: ${g.contactPerson.ifBlank { "—" }}", fontSize = 11.sp, color = Color(0xFF475569), modifier = Modifier.weight(1f))
                                Text("Phone: ${g.mobile.ifBlank { "—" }}", fontSize = 11.sp, color = Color(0xFF475569), modifier = Modifier.weight(1f))
                            }

                            if (canManageGodowns) {
                                HorizontalDivider(color = GdBorder, modifier = Modifier.padding(top = 2.dp))
                                Row(
                                    Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    OutlinedButton(
                                        onClick = {
                                            editingGodown = g
                                            showAddEditDialog = true
                                        },
                                        modifier = Modifier.weight(1f),
                                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp)
                                    ) {
                                        Icon(Icons.Rounded.Edit, null, modifier = Modifier.size(15.dp))
                                        Spacer(Modifier.width(4.dp))
                                        Text("Edit", fontSize = 12.sp)
                                    }
                                    if (!g.isDefault) {
                                        OutlinedButton(
                                            onClick = { viewModel.toggleGodownActive(g.id, !g.isActive) },
                                            modifier = Modifier.weight(1f),
                                            border = BorderStroke(1.dp, if (g.isActive) Color(0xFFF59E0B) else Color(0xFF10B981)),
                                            colors = ButtonDefaults.outlinedButtonColors(
                                                contentColor = if (g.isActive) Color(0xFFB45309) else Color(0xFF047857)
                                            ),
                                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp)
                                        ) {
                                            Icon(Icons.Rounded.PowerSettingsNew, null, modifier = Modifier.size(15.dp))
                                            Spacer(Modifier.width(4.dp))
                                            Text(if (g.isActive) "Deactivate" else "Activate", fontSize = 12.sp)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showAddEditDialog) {
        GodownEditDialog(
            initial = editingGodown,
            onDismiss = { showAddEditDialog = false },
            onSave = { entity ->
                viewModel.saveGodownMaster(entity) {
                    if (it.isSuccess) showAddEditDialog = false
                }
            }
        )
    }
}

@Composable
private fun GodownEditDialog(
    initial: GodownEntity?,
    onDismiss: () -> Unit,
    onSave: (GodownEntity) -> Unit
) {
    var name by remember { mutableStateOf(initial?.name.orEmpty()) }
    var code by remember { mutableStateOf(initial?.code.orEmpty()) }
    var type by remember { mutableStateOf(initial?.type ?: "MAIN") }
    var address by remember { mutableStateOf(initial?.address.orEmpty()) }
    var manager by remember { mutableStateOf(initial?.contactPerson.orEmpty()) }
    var phone by remember { mutableStateOf(initial?.mobile.orEmpty()) }
    var isPrimary by remember { mutableStateOf(initial?.isDefault ?: false) }
    var isActive by remember { mutableStateOf(initial?.isActive ?: true) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (initial == null) "Add New Godown" else "Edit Godown", fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(name, { name = it }, label = { Text("Godown Name *") }, singleLine = true)
                OutlinedTextField(code, { code = it }, label = { Text("Godown Code (auto if blank)") }, singleLine = true)
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    listOf("MAIN", "SECONDARY_HUB", "RETAIL_FLOOR", "BRANCH").forEach { t ->
                        FilterChip(selected = type == t, onClick = { type = t }, label = { Text(t, fontSize = 9.sp) })
                    }
                }
                OutlinedTextField(address, { address = it }, label = { Text("Address") }, singleLine = true)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    OutlinedTextField(manager, { manager = it }, label = { Text("Manager") }, modifier = Modifier.weight(1f), singleLine = true)
                    OutlinedTextField(phone, { phone = it }, label = { Text("Phone") }, modifier = Modifier.weight(1f), singleLine = true)
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(checked = isPrimary, onCheckedChange = { isPrimary = it })
                    Text("Primary Default Godown", fontSize = 12.sp)
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(checked = isActive, onCheckedChange = { isActive = it })
                    Text("Active Status", fontSize = 12.sp)
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onSave(
                        (initial ?: GodownEntity(id = "", firmId = "", name = name.trim(), code = code.trim())).copy(
                            name = name.trim(),
                            code = code.trim().uppercase(),
                            type = type,
                            address = address.trim(),
                            contactPerson = manager.trim(),
                            mobile = phone.trim(),
                            isDefault = isPrimary,
                            isActive = isActive
                        )
                    )
                },
                colors = ButtonDefaults.buttonColors(containerColor = GdNavy)
            ) { Text("Save Godown") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}
