package com.example.controlh.view

import android.util.Log
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavController
import com.example.controlh.AuthViewModel
import com.example.controlh.RetrofitClient
import com.example.controlh.data.CreateIncidenciaRequest
import com.example.controlh.data.Incidencia
import com.example.controlh.data.PcRef
import com.example.controlh.data.UpdateIncidenciaRequest
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Locale

private val ESTADOS = listOf("ABIERTA", "EN_PROCESO", "CERRADA")
private val DATE_FMT = SimpleDateFormat("dd/MM/yyyy HH:mm", Locale.getDefault())

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun IncidenciaScreen(
    navController: NavController,
    authViewModel: AuthViewModel = viewModel()
) {
    val isAuthenticated by authViewModel.isAuthenticated.collectAsState()
    val incidencias = remember { mutableStateListOf<Incidencia>() }
    var isLoading by remember { mutableStateOf(true) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var searchQuery by remember { mutableStateOf("") }
    val coroutineScope = rememberCoroutineScope()

    var showFormDialog by remember { mutableStateOf(false) }
    var editTarget by remember { mutableStateOf<Incidencia?>(null) }

    var showDeleteDialog by remember { mutableStateOf(false) }
    var deleteTarget by remember { mutableStateOf<Incidencia?>(null) }

    fun loadData() {
        coroutineScope.launch(Dispatchers.IO) {
            try {
                withContext(Dispatchers.Main) { isLoading = true; errorMessage = null }
                val response = RetrofitClient.instanceIncidencias.getIncidencias()
                withContext(Dispatchers.Main) {
                    if (response.isSuccessful) {
                        incidencias.clear()
                        incidencias.addAll(response.body() ?: emptyList())
                    } else if (response.code() == 401) {
                        authViewModel.handleInvalidUserSession(navController)
                    } else {
                        errorMessage = "Error ${response.code()}"
                    }
                }
            } catch (e: Exception) {
                withContext(Dispatchers.Main) { errorMessage = "Error de red: ${e.message}" }
            } finally {
                withContext(Dispatchers.Main) { isLoading = false }
            }
        }
    }

    LaunchedEffect(isAuthenticated) {
        if (isAuthenticated) loadData()
    }

    // --- DELETE DIALOG ---
    if (showDeleteDialog && deleteTarget != null) {
        AlertDialog(
            onDismissRequest = { showDeleteDialog = false },
            title = { Text("¿Eliminar incidencia?") },
            text = { Text("¿Seguro que deseas eliminar la incidencia #${deleteTarget!!.id}? Esta acción no se puede deshacer.") },
            confirmButton = {
                TextButton(
                    onClick = {
                        val id = deleteTarget!!.id
                        coroutineScope.launch(Dispatchers.IO) {
                            try {
                                val res = RetrofitClient.instanceIncidencias.deleteIncidencia(id)
                                withContext(Dispatchers.Main) {
                                    if (res.isSuccessful) {
                                        showDeleteDialog = false
                                        loadData()
                                    } else {
                                        Log.e("Incidencias", "Delete error: ${res.code()}")
                                    }
                                }
                            } catch (e: Exception) {
                                Log.e("Incidencias", "Delete exception: ${e.message}")
                            }
                        }
                    },
                    colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error)
                ) { Text("Eliminar") }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteDialog = false }) { Text("Cancelar") }
            }
        )
    }

    // --- ADD / EDIT DIALOG ---
    if (showFormDialog) {
        IncidenciaFormDialog(
            incidencia = editTarget,
            onDismiss = { showFormDialog = false; editTarget = null },
            onConfirm = { pcId, gestor, descripcion, estado ->
                coroutineScope.launch(Dispatchers.IO) {
                    try {
                        val success = if (editTarget == null) {
                            val res = RetrofitClient.instanceIncidencias.createIncidencia(
                                CreateIncidenciaRequest(
                                    pc = PcRef(pcId),
                                    gestor_incidencia = gestor,
                                    incidencia = descripcion
                                )
                            )
                            res.isSuccessful
                        } else {
                            val res = RetrofitClient.instanceIncidencias.updateIncidencia(
                                editTarget!!.id,
                                UpdateIncidenciaRequest(
                                    gestor_incidencia = gestor,
                                    incidencia = descripcion,
                                    estado = estado
                                )
                            )
                            res.isSuccessful
                        }
                        withContext(Dispatchers.Main) {
                            if (success) {
                                showFormDialog = false
                                editTarget = null
                                loadData()
                            }
                        }
                    } catch (e: Exception) {
                        Log.e("Incidencias", "Save error: ${e.message}")
                    }
                }
            }
        )
    }

    val filtered = remember(incidencias.toList(), searchQuery) {
        if (searchQuery.isBlank()) incidencias.toList()
        else incidencias.filter {
            it.incidencia.contains(searchQuery, ignoreCase = true) ||
            it.gestor_incidencia.contains(searchQuery, ignoreCase = true) ||
            it.pc.nickname?.contains(searchQuery, ignoreCase = true) == true ||
            it.pc.id.toString().contains(searchQuery) ||
            it.estado?.contains(searchQuery, ignoreCase = true) == true
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Gestión de Incidencias") },
                navigationIcon = {
                    IconButton(onClick = { navController.popBackStack() }) {
                        Icon(Icons.Default.ArrowBack, contentDescription = "Atrás")
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.primaryContainer
                )
            )
        },
        floatingActionButton = {
            FloatingActionButton(onClick = { editTarget = null; showFormDialog = true }) {
                Icon(Icons.Default.Add, contentDescription = "Agregar incidencia")
            }
        }
    ) { paddingValues ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
                .padding(horizontal = 12.dp)
        ) {
            Spacer(modifier = Modifier.height(8.dp))
            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                label = { Text("Buscar incidencia...") },
                leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(modifier = Modifier.height(8.dp))

            when {
                isLoading -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator()
                }
                errorMessage != null -> Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxSize()) {
                    Text(errorMessage!!, color = MaterialTheme.colorScheme.error)
                    Spacer(modifier = Modifier.height(8.dp))
                    Button(onClick = { loadData() }) { Text("Reintentar") }
                }
                filtered.isEmpty() -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text("No hay incidencias", color = MaterialTheme.colorScheme.outline)
                }
                else -> LazyColumn(
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    contentPadding = PaddingValues(bottom = 80.dp)
                ) {
                    items(filtered, key = { it.id }) { inc ->
                        IncidenciaCard(
                            incidencia = inc,
                            onEdit = { editTarget = inc; showFormDialog = true },
                            onDelete = { deleteTarget = inc; showDeleteDialog = true }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun IncidenciaCard(
    incidencia: Incidencia,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    val estadoColor = when (incidencia.estado) {
        "CERRADA" -> MaterialTheme.colorScheme.tertiary
        "EN_PROCESO" -> MaterialTheme.colorScheme.secondary
        else -> MaterialTheme.colorScheme.error
    }

    Card(
        modifier = Modifier.fillMaxWidth(),
        elevation = CardDefaults.cardElevation(3.dp)
    ) {
        Row(
            modifier = Modifier.padding(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = "#${incidencia.id}",
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.outline
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    incidencia.estado?.let { estado ->
                        Surface(
                            color = estadoColor.copy(alpha = 0.15f),
                            shape = MaterialTheme.shapes.small
                        ) {
                            Text(
                                text = estado,
                                fontSize = 11.sp,
                                color = estadoColor,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                        }
                    }
                }
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "PC: ${incidencia.pc.nickname ?: "ID ${incidencia.pc.id}"}",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "Gestionado por: ${incidencia.gestor_incidencia}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.outline,
                    fontWeight = FontWeight.Medium
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = incidencia.incidencia,
                    style = MaterialTheme.typography.bodyMedium
                )
                incidencia.fecha?.let {
                    Text(
                        text = DATE_FMT.format(it),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.outline
                    )
                }
            }
            Column {
                IconButton(onClick = onEdit) {
                    Icon(Icons.Default.Edit, contentDescription = "Editar", tint = MaterialTheme.colorScheme.primary)
                }
                IconButton(onClick = onDelete) {
                    Icon(Icons.Default.Delete, contentDescription = "Eliminar", tint = MaterialTheme.colorScheme.error)
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun IncidenciaFormDialog(
    incidencia: Incidencia?,
    onDismiss: () -> Unit,
    onConfirm: (pcId: Int, gestor: String, descripcion: String, estado: String?) -> Unit
) {
    val isEditing = incidencia != null
    var pcId by remember { mutableStateOf(incidencia?.pc?.id?.toString() ?: "") }
    var gestor by remember { mutableStateOf(incidencia?.gestor_incidencia ?: "") }
    var descripcion by remember { mutableStateOf(incidencia?.incidencia ?: "") }
    var estado by remember { mutableStateOf(incidencia?.estado ?: ESTADOS[0]) }
    var estadoExpanded by remember { mutableStateOf(false) }
    var pcError by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (isEditing) "Editar Incidencia" else "Nueva Incidencia") },
        text = {
            Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                OutlinedTextField(
                    value = pcId,
                    onValueChange = { pcId = it; pcError = false },
                    label = { Text("ID de PC") },
                    isError = pcError,
                    supportingText = { if (pcError) Text("Ingresa un ID de PC válido") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                    enabled = !isEditing
                )
                Spacer(modifier = Modifier.height(8.dp))
                OutlinedTextField(
                    value = gestor,
                    onValueChange = { gestor = it },
                    label = { Text("Gestor") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(modifier = Modifier.height(8.dp))
                OutlinedTextField(
                    value = descripcion,
                    onValueChange = { descripcion = it },
                    label = { Text("Descripción") },
                    maxLines = 4,
                    modifier = Modifier.fillMaxWidth()
                )
                if (isEditing) {
                    Spacer(modifier = Modifier.height(8.dp))
                    Text("Estado", style = MaterialTheme.typography.labelMedium)
                    Spacer(modifier = Modifier.height(4.dp))
                    Box {
                        OutlinedButton(
                            onClick = { estadoExpanded = true },
                            modifier = Modifier.fillMaxWidth()
                        ) { Text(estado) }
                        DropdownMenu(
                            expanded = estadoExpanded,
                            onDismissRequest = { estadoExpanded = false }
                        ) {
                            ESTADOS.forEach { opt ->
                                DropdownMenuItem(
                                    text = { Text(opt) },
                                    onClick = { estado = opt; estadoExpanded = false }
                                )
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(onClick = {
                val id = pcId.toIntOrNull()
                if (id == null && !isEditing) { pcError = true; return@Button }
                onConfirm(
                    id ?: incidencia!!.pc.id,
                    gestor.trim(),
                    descripcion.trim(),
                    if (isEditing) estado else null
                )
            }) { Text("Guardar") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancelar") }
        }
    )
}