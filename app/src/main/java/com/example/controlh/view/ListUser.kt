package com.example.controlh.view

import android.util.Log
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavController
import com.example.controlh.AuthViewModel
import com.example.controlh.RetrofitClient
import com.example.controlh.data.UpdateUserRequest
import com.example.controlh.data.UserFull
import com.example.controlh.navigation.AppScreens
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import androidx.compose.material.icons.filled.Delete

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ListUser(
    navController: NavController,
    authViewModel: AuthViewModel = viewModel()
) {
    val isAuthenticated by authViewModel.isAuthenticated.collectAsState()
    val userList = remember { mutableStateListOf<UserFull>() }
    var isLoading by remember { mutableStateOf(true) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    val coroutineScope = rememberCoroutineScope()

    // ESTADOS PARA EL DIÁLOGO DE EDICIÓN
    var showEditDialog by remember { mutableStateOf(false) }
    var showSettingsDialog by remember { mutableStateOf(false) }
    var selectedUser by remember { mutableStateOf<UserFull?>(null) }

    // ESTADOS PARA EL DIÁLOGO DE ELIMINAR
    var showDeleteDialog by remember { mutableStateOf(false) }
    var userToDelete by remember { mutableStateOf<UserFull?>(null) }


    // Lógica para cargar/refrescar datos
    fun refreshData() {
        coroutineScope.launch(Dispatchers.IO) {
            try {
                isLoading = true
                errorMessage = null
                val response = RetrofitClient.instanceA.getAllUsers()
                if (response.isSuccessful) {
                    response.body()?.let { fetchedUsers ->
                        withContext(Dispatchers.Main) {
                            userList.clear()
                            userList.addAll(fetchedUsers)
                        }
                    }
                } else {
                    if (response.code() == 401) {
                        withContext(Dispatchers.Main) {
                            authViewModel.handleInvalidUserSession(navController)
                        }
                    } else {
                        errorMessage = "Error: ${response.code()}"
                    }
                }
            } catch (e: Exception) {
                errorMessage = "Error de red: ${e.message}"
            } finally {
                isLoading = false
            }
        }
    }
    
    val onDeleteConfirm: (String) -> Unit = { email ->
        coroutineScope.launch(Dispatchers.IO) {
            try {
                val response = RetrofitClient.instanceA.deleteUserByEmail(email)
                if (response.isSuccessful) {
                    withContext(Dispatchers.Main) {
                        showDeleteDialog = false
                        refreshData()
                    }
                }
            } catch (e: Exception) {
                Log.e("API", "Error al eliminar: ${e.message}")
            }
        }
    }

    // --- DIÁLOGO DE CONFIRMACIÓN DE ELIMINAR ---
    if (showDeleteDialog && userToDelete != null) {
        AlertDialog(
            onDismissRequest = { showDeleteDialog = false },
            title = { Text("¿Eliminar usuario?") },
            text = { Text("¿Estás seguro de que quieres eliminar a ${userToDelete?.nickname ?: "este usuario"}? Esta acción no se puede deshacer.") },
            confirmButton = {
                TextButton(
                    onClick = { onDeleteConfirm(userToDelete!!.email ?: "") },
                    colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error)
                ) { Text("Eliminar") }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteDialog = false }) { Text("Cancelar") }
            }
        )
    }

    // Función para abrir el diálogo
    val onEditClick: (UserFull) -> Unit = { user ->
        selectedUser = user
        showEditDialog = true
    }

    val onSettingsClick: (UserFull) -> Unit = { user ->
        selectedUser = user
        showSettingsDialog = true
    }



    LaunchedEffect(isAuthenticated) {
        if (isAuthenticated) refreshData()
    }



    // --- DIÁLOGO DE EDICIÓN ---
    if (showEditDialog && selectedUser != null) {
        EditUserDialog(
            user = selectedUser!!,
            onDismiss = { showEditDialog = false },
            onConfirm = { updatedUser, newRoleName ->
                coroutineScope.launch(Dispatchers.IO) {
                    try {
                        val email = updatedUser.email ?: return@launch

                        val resUser = RetrofitClient.instanceA.updateUserByEmail(
                            email,
                            UpdateUserRequest(
                                nickname = updatedUser.nickname,
                                on_control = updatedUser.on_control,
                                of_control = updatedUser.of_control
                            )
                        )

                        val roleString = if (newRoleName == 2) "ROLE_ADMIN" else "ROLE_USER"
                        val resRole = RetrofitClient.instanceA.assignRole(email, roleString)

                        if (resUser.isSuccessful && resRole.isSuccessful) {
                            withContext(Dispatchers.Main) {
                                showEditDialog = false
                                refreshData()
                            }
                        } else {
                            Log.e("API", "Fallo - User: ${resUser.code()}, Role: ${resRole.code()}")
                        }
                    } catch (e: Exception) {
                        Log.e("API", "Error fatal en actualización: ${e.message}")
                    }
                }
            }
        )
    }

    // --- DIÁLOGO DE CONFIGURACIÓN ADICIONAL ---
    if (showSettingsDialog && selectedUser != null) {
        EditUserSettingsDialog(
            user = selectedUser!!,
            onDismiss = { showSettingsDialog = false },
            onConfirm = { updatedUser ->
                coroutineScope.launch(Dispatchers.IO) {
                    try {
                        val email = updatedUser.email ?: return@launch
                        
                        fun String?.toNullIfEmpty() = if (this.isNullOrBlank()) null else this

                        val updateRequest = UpdateUserRequest(
                            nickname = updatedUser.nickname.toNullIfEmpty(),
                            email = updatedUser.email.toNullIfEmpty(),
                            on_control = updatedUser.on_control.toNullIfEmpty(),
                            of_control = updatedUser.of_control.toNullIfEmpty(),
                            version_windows = updatedUser.version_windows.toNullIfEmpty(),
                            password_pc = updatedUser.password_pc.toNullIfEmpty(),
                            password_nas1 = updatedUser.password_nas1.toNullIfEmpty(),
                            password_2 = updatedUser.password_2.toNullIfEmpty(),
                            memoria_ram = updatedUser.memoria_ram.toNullIfEmpty(),
                            cpu = updatedUser.cpu.toNullIfEmpty(),
                            tarjeta_grafica = updatedUser.tarjeta_grafica.toNullIfEmpty(),
                            puerto_escritorio_remoto = updatedUser.puerto_escritorio_remoto.toNullIfEmpty(),
                            direccion_ip = updatedUser.direccion_ip.toNullIfEmpty(),
                            mac = updatedUser.mac.toNullIfEmpty(),
                            procesador = updatedUser.procesador.toNullIfEmpty(),
                            tipo_de_estacion = updatedUser.tipo_de_estacion.toNullIfEmpty(),
                            nombre_user = updatedUser.nombre_user.toNullIfEmpty(),
                            localizacion = updatedUser.localizacion.toNullIfEmpty(),
                            estado = updatedUser.estado.toNullIfEmpty()
                        )

                        Log.d("API_DEBUG", "Enviando actualización para $email: $updateRequest")
                        val res = RetrofitClient.instanceA.updateUserByEmail(email, updateRequest)
                        
                        if (res.isSuccessful) {
                            Log.d("API_DEBUG", "¡ÉXITO! Respuesta: ${res.body()}")
                            withContext(Dispatchers.Main) {
                                showSettingsDialog = false
                                refreshData()
                            }
                        } else {
                            val errorStr = res.errorBody()?.string()
                            Log.e("API_DEBUG", "ERROR ${res.code()}: $errorStr")
                        }
                    } catch (e: Exception) {
                        Log.e("API_DEBUG", "EXCEPCIÓN: ${e.message}", e)
                    }
                }
            }
        )
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(text = "Gestión de Usuarios") },
                navigationIcon = {
                    IconButton(onClick = { navController.popBackStack() }) {
                        Icon(Icons.Default.ArrowBack, contentDescription = "Atrás")
                    }
                }
            )
        }
    ) { paddingValues ->
        ListBodyContent(
            navController = navController,
            paddingValues = paddingValues,
            userList = userList,
            isLoading = isLoading,
            errorMessage = errorMessage,
            onRetry = { refreshData() },
            onEditClick = onEditClick, // <--- Inyectamos el evento
            onSettingsClick = onSettingsClick,
            onDeleteClick = { user -> // <--- Nuevo parámetro
                userToDelete = user
                showDeleteDialog = true
            },
            onRefresh = { refreshData() }
        )
    }
}

@Composable
fun ListBodyContent(
    navController: NavController,
    paddingValues: PaddingValues,
    userList: List<UserFull>,
    isLoading: Boolean,
    errorMessage: String?,
    onRetry: () -> Unit,
    onEditClick: (UserFull) -> Unit,
    onSettingsClick: (UserFull) -> Unit,
    onDeleteClick: (UserFull) -> Unit,
    onRefresh: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(paddingValues),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        if (isLoading) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator()
            }
        } else if (errorMessage != null) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text("Error: $errorMessage", color = MaterialTheme.colorScheme.error)
                Button(onClick = onRetry) { Text("Reintentar") }
            }
        } else {
            LasHoras(userList, onEditClick, onSettingsClick, onDeleteClick)
        }

        Spacer(modifier = Modifier.height(16.dp))
        Button(onClick = { navController.navigate(AppScreens.Home.route) }) {
            Text("Volver al Inicio")
        }
    }
}

@Composable
fun LasHoras(
    user: List<UserFull>,
    onEditClick: (UserFull) -> Unit,
    onSettingsClick: (UserFull) -> Unit,
    onDeleteClick: (UserFull) -> Unit
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(8.dp)
    ) {
        // Añadimos <UserFull> explícitamente después de 'items'
        items(
            items = user,
            key = { it.id }
        ) { item ->
            MyComponent(use = item, onEditClick = onEditClick, onSettingsClick = onSettingsClick, onDeleteClick = onDeleteClick)
            Spacer(modifier = Modifier.height(10.dp))
        }
    }
}

@Composable
fun MyComponent(use: UserFull, onEditClick: (UserFull) -> Unit, onSettingsClick: (UserFull) -> Unit, onDeleteClick: (UserFull) -> Unit) {
    CardItemComposable(use = use, onEditClick = onEditClick, onSettingsClick = onSettingsClick, onDeleteClick = onDeleteClick)
}

@Composable
fun CardItemComposable(use: UserFull, onEditClick: (UserFull) -> Unit, onSettingsClick: (UserFull) -> Unit, onDeleteClick: (UserFull) -> Unit) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        elevation = CardDefaults.cardElevation(4.dp)
    ) {
        Row(
            modifier = Modifier.padding(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(text = use.nickname ?: "Sin nombre", style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.primary)
                Text(text = "Email: ${use.email ?: "Sin email"}", style = MaterialTheme.typography.bodyMedium)
                Text(
                    text = "Rol: ${if (use.roles.any { it.erole == "ROLE_ADMIN" } || use.role == "ROLE_ADMIN") "ADMIN" else "USER"}",
                    style = MaterialTheme.typography.bodySmall
                )
                Text(text = "ON: ${use.on_control ?: "--:--"} | OFF: ${use.of_control ?: "--:--"}", style = MaterialTheme.typography.bodySmall)
            }

            IconButton(onClick = { onEditClick(use) }) {
                Icon(Icons.Default.Edit, contentDescription = "Editar", tint = MaterialTheme.colorScheme.primary)
            }
            // BOTÓN DE AJUSTES (Añadido)
            IconButton(onClick = { onSettingsClick(use) }) {
                Icon(Icons.Default.Settings, contentDescription = "Configuración PC", tint = MaterialTheme.colorScheme.secondary)
            }
            // BOTÓN DE ELIMINAR (Añadido)
            IconButton(onClick = { onDeleteClick(use) }) {
                Icon(Icons.Default.Delete, contentDescription = "Eliminar", tint = MaterialTheme.colorScheme.error)
            }
        }
    }
}