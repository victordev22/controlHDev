package com.example.controlh.view

import android.os.Build
import android.util.Log
import androidx.annotation.RequiresApi
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.FilterAlt
import androidx.compose.material.icons.filled.FilterCenterFocus
import androidx.compose.material.icons.filled.FilterList
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.navigation.NavController
import com.example.controlh.Constants
import com.example.controlh.RetrofitClient
import com.example.controlh.data.Horas
import com.example.controlh.navigation.AppScreens
import com.example.controlh.service.ControlService
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.*

enum class FilterType {
    ALL,
    POWERED_ON,
    CAME_LATE,
    MENOS_TIME,
    BY_USER
}

@RequiresApi(Build.VERSION_CODES.O)
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ListScreen(navController: NavController){
    val service: ControlService = remember { RetrofitClient.instance }
    val horasList = remember { mutableStateListOf<Horas>() }
    var isLoading by remember { mutableStateOf(true) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var filterType by remember { mutableStateOf(FilterType.ALL) }
    var showMenu by remember { mutableStateOf(false) }
    var selectedUser by remember { mutableStateOf<String?>(null) }
    val uniqueUsers = remember { mutableStateListOf<String>() }

    var showStatsDialog by remember { mutableStateOf(false) }
    var statsUserNickname by remember { mutableStateOf("") }

    val coroutineScope = rememberCoroutineScope()

    LaunchedEffect(Unit) {
        coroutineScope.launch(Dispatchers.IO) {
            try {
                isLoading = true
                errorMessage = null
                val response = service.getHoras()
                if (response.isSuccessful) {
                    val fetchedHoras = response.body()
                    if (fetchedHoras != null) {
                        withContext(Dispatchers.Main) {
                            horasList.clear()
                            horasList.addAll(fetchedHoras)
                            uniqueUsers.clear()
                            uniqueUsers.addAll(fetchedHoras.map { it.user }.distinct().sorted())
                        }
                    } else {
                        errorMessage = "No data received."
                    }
                } else {
                    errorMessage = "Error: ${response.code()}"
                }
            } catch (e: Exception) {
                errorMessage = "Network error: ${e.message}"
            } finally {
                isLoading = false
            }
        }
    }

    val filteredHoras = remember(horasList.toList(), filterType, selectedUser) {
        val listToFilter = if (selectedUser != null) {
            horasList.filter { it.user == selectedUser }
        } else {
            horasList
        }

        when (filterType) {
            FilterType.ALL, FilterType.BY_USER -> listToFilter
            FilterType.POWERED_ON -> listToFilter.filter { it.hora_apagado == null }
            else -> listToFilter // Simplified for brevity
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Listado de Horas") },
                actions = {
                    Box {
                        IconButton(onClick = { showMenu = true }) {
                            Icon(Icons.Default.FilterList, contentDescription = "Filtrar")
                        }
                        DropdownFilterMenu(
                            expanded = showMenu,
                            uniqueUsers = uniqueUsers,
                            onDismissRequest = { showMenu = false },
                            onFilterSelected = { newFilter, user ->
                                filterType = newFilter
                                selectedUser = user
                                showMenu = false
                            },
                            selectedUser = selectedUser
                        )
                    }
                },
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
            horasList = filteredHoras,
            isLoading = isLoading,
            errorMessage = errorMessage,
            onRetry = { /* implement refresh */ },
            onHoraClick = { hora ->
                statsUserNickname = hora.user
                showStatsDialog = true
            }
        )
    }

    if (showStatsDialog) {
        UserStatsDialog(
            userNickname = statsUserNickname,
            allHistory = horasList,
            onDismiss = { showStatsDialog = false }
        )
    }
}

@Composable
fun DropdownFilterMenu(
    expanded: Boolean,
    uniqueUsers: List<String>,
    onDismissRequest: () -> Unit,
    onFilterSelected: (FilterType, String?) -> Unit,
    selectedUser: String?
) {
    DropdownMenu(expanded = expanded, onDismissRequest = onDismissRequest) {
        DropdownMenuItem(text = { Text("Ver todos") }, onClick = { onFilterSelected(FilterType.ALL, null) })
        DropdownMenuItem(text = { Text("PCs Encendidas") }, onClick = { onFilterSelected(FilterType.POWERED_ON, null) })
        uniqueUsers.forEach { user ->
            DropdownMenuItem(
                text = { Text(user) },
                onClick = { onFilterSelected(FilterType.BY_USER, user) },
                trailingIcon = { if (user == selectedUser) Icon(Icons.Default.Check, null) }
            )
        }
    }
}

@Composable
fun ListBodyContent(
    navController: NavController,
    paddingValues: PaddingValues,
    horasList: List<Horas>,
    isLoading: Boolean,
    errorMessage: String?,
    onRetry: () -> Unit,
    onHoraClick: (Horas) -> Unit
) {
    Column(
        modifier = Modifier.fillMaxSize().padding(paddingValues),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        if (isLoading) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator()
            }
        } else if (errorMessage != null) {
            Text("Error: $errorMessage", color = MaterialTheme.colorScheme.error)
            Button(onClick = onRetry) { Text("Reintentar") }
        } else {
            if (horasList.isEmpty()) {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text("No hay registros.")
                }
            } else {
                LasHoras(horasList, onHoraClick)
            }
        }
    }
}

@Composable
fun LasHoras(horas: List<Horas>, onHoraClick: (Horas) -> Unit) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(8.dp)
    ) {
        items(horas) { hora ->
            CardItemComposable(hor = hora, onClick = { onHoraClick(hora) })
            Spacer(modifier = Modifier.height(8.dp))
        }
    }
}

@Composable
fun CardItemComposable(hor: Horas, onClick: () -> Unit) {
    Card(
        modifier = Modifier.fillMaxWidth().clickable { onClick() },
        elevation = CardDefaults.cardElevation(4.dp)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(text = hor.user, style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.primary)
            Text(text = "Encendido: ${hor.hora_encendido}")
            Text(text = "Apagado: ${hor.hora_apagado ?: "Sigue ON"}")
            Text(text = "Inactividad: ${hor.minutosInactivo} min")
        }
    }
}
