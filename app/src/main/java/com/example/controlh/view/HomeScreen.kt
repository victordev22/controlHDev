package com.example.controlh.view

// This is where you would place your business logic for the Home screen
// I've included a placeholder class so the code is runnable
import android.content.Context
import android.util.Log
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.BugReport
import androidx.compose.material.icons.filled.ExitToApp
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.List
import androidx.compose.material.icons.filled.Person
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.material3.*
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavController
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import com.example.controlh.AuthViewModel
import com.example.controlh.ControlViewModel
import com.example.controlh.HomeViewModel
import com.example.controlh.HorasUiState
import com.example.controlh.MyApp
import com.example.controlh.NotificationWorker
import com.example.controlh.data.Horas
import com.example.controlh.navigation.AppScreens
import java.util.Calendar
import java.util.Date
import java.util.concurrent.TimeUnit

var UserPC: String = ""
var encendido: Int = 0

data class UserUsageSummary(val user: String, val totalMillis: Long)



/**
 * Convierte milisegundos a formato HH:MM:SS.
 */
fun formatMillisToTime(millis: Long): String {
    if (millis < 0) return "00:00:00"
    val seconds = TimeUnit.MILLISECONDS.toSeconds(millis) % 60
    val minutes = TimeUnit.MILLISECONDS.toMinutes(millis) % 60
    val hours = TimeUnit.MILLISECONDS.toHours(millis)
    return String.format("%02d:%02d:%02d", hours, minutes, seconds)
}

/**
 * Convierte una cadena HH:MM:SS a minutos totales.
 */
fun timeStringToMinutes(timeString: String): Int {
    val parts = timeString.split(':')
    return if (parts.size == 3) {
        val hours = parts[0].toIntOrNull() ?: 0
        val minutes = parts[1].toIntOrNull() ?: 0
        (hours * 60) + minutes
    } else {
        0
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(
    navController: NavController,
    homeViewModel: HomeViewModel = viewModel(),
    authViewModel: AuthViewModel = viewModel(),
    controlViewModel: ControlViewModel = viewModel()
) {
    // Estados de autenticación y usuario
    val isAuthenticated by authViewModel.isAuthenticated.collectAsState()
    val currentUser by authViewModel.currentUser.collectAsState()
    val isLoading by authViewModel.isLoading.collectAsState()

   // Estados del ViewModel (Horas Data)
    val horasUiState by homeViewModel.horasUiState.collectAsState()
    val horasData = if (horasUiState is HorasUiState.Success) (horasUiState as HorasUiState.Success).horas else emptyList()
    val horasLoading = horasUiState is HorasUiState.Loading
    val horasError = if (horasUiState is HorasUiState.Error) (horasUiState as HorasUiState.Error).message else null

    val userHoursToday by homeViewModel.currentUserHours.collectAsState()
    val weeklyUsageSummary by homeViewModel.weeklyUsageSummary.collectAsState()
    val monthlyTotalMillis by homeViewModel.monthlyTotalMillis.collectAsState()

    // When HomeViewModel resolves today's session, sync power state to ControlViewModel.
    // This is more reliable than ControlViewModel matching by userId alone, because
    // HomeViewModel already has the correctly-matched Horas record for the current user.
    // Only sync when we have a confirmed match (userHoursToday != null); otherwise let
    // refreshPowerState handle it (covers sessions started on a previous day).
    LaunchedEffect(userHoursToday, horasUiState) {
        if (horasUiState is HorasUiState.Success && userHoursToday != null) {
            controlViewModel.syncPowerState(userHoursToday!!.hora_apagado == null)
        }
    }

    // --- LÓGICA DE SESIÓN/AUTENTICACIÓN Y CARGA ---
    LaunchedEffect(currentUser, isAuthenticated, isLoading) {
        if (!isAuthenticated) {
            navController.navigate(AppScreens.Auth.route) { popUpTo(AppScreens.Home.route) { inclusive = true } }
            return@LaunchedEffect
        }
        
        if (currentUser != null) {
            Log.d("HomeScreen", "Usuario cargado: ${currentUser?.email} con roles: ${currentUser?.roles?.map { it.erole }}")
            val currentUserId = currentUser!!.nickname
            homeViewModel.fetchHoras(currentUserId)
        } else if (!isLoading) {
             authViewModel.handleInvalidUserSession(navController)
        }
    }
    // --- FIN LÓGICA DE SESIÓN/AUTENTICACIÓN Y CARGA ---

    val usuarioActual = currentUser?.nickname
    val datosus: String = usuarioActual ?: "Cargando..."

    if (currentUser == null || (horasLoading && horasData.isEmpty())) {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            CircularProgressIndicator()
            Text(if (isLoading) "Cargando perfil..." else "Cargando horas...", modifier = Modifier.padding(top = 80.dp))
        }
        return
    }

    val currentUserId = currentUser!!.nickname
    // Asignación de PC basada en las últimas 2 letras del nickname (Mock)
    UserPC = currentUserId.takeLast(2).uppercase()

    // --- CÁLCULO DEL TIEMPO DE USO DIARIO ---
    val usageTimeDisplay = remember(userHoursToday) {
        val start = userHoursToday?.hora_encendido?.time
        if (start != null) {
            val end = userHoursToday?.hora_apagado?.time ?: Date().time
            val durationMillis = (end - start).coerceAtLeast(0)
            formatMillisToTime(durationMillis)
        } else {
            "00:00:00"
        }
    }
    // Tiempo diario en minutos para la barra
    val elapsedDailyMinutes = remember(usageTimeDisplay) {
        timeStringToMinutes(usageTimeDisplay)
    }
    // --- FIN CÁLCULO DE TIEMPO DE USO DIARIO ---

    val totalWeeklyMillis = remember(weeklyUsageSummary) { weeklyUsageSummary.values.sum() }
    val totalWeeklyMinutes = remember(totalWeeklyMillis) { (totalWeeklyMillis / (1000 * 60)).toInt() }
    val totalMonthlyMinutes = remember(monthlyTotalMillis) { (monthlyTotalMillis / (1000 * 60)).toInt() }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(text = datosus) },

                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surface,
                    titleContentColor = MaterialTheme.colorScheme.primary
                )
            )
        },
        bottomBar = {
            BottomNavigationBar(navController = navController, authViewModel = authViewModel)
        }
    ) { paddingValues ->
        val userRole = currentUser?.role ?: ""
        val rolesList = currentUser?.roles?.map { it.erole } ?: emptyList()
        val isAdmin = userRole == "ROLE_ADMIN" || rolesList.contains("ROLE_ADMIN")

        val userEmail = currentUser?.email ?: ""

        if(horasError != null) {
            Box(modifier = Modifier.fillMaxSize().padding(paddingValues), contentAlignment = Alignment.Center) {
                Text("Error de carga: $horasError", color = MaterialTheme.colorScheme.error)
            }
        } else if(isAdmin){
            AdminBodyContent(
                navController = navController,
                paddingValues = paddingValues,
                userId = currentUserId,
                userEmail = userEmail,
                homeViewModel = homeViewModel,
                horasData = horasData
            )
        }else{
            val userHoras = horasData.filter { it.user == currentUserId }
            HomeBodyContent(
                navController = navController,
                paddingValues = paddingValues,
                userId = currentUserId,
                userEmail = userEmail,
                homeViewModel = homeViewModel,
                usageTimeDisplay = usageTimeDisplay,
                userHoras = userHoras
            )
        }
    }
}


@Composable
fun AdminBodyContent(
    navController: NavController,
    paddingValues: PaddingValues,
    userId: String,
    userEmail: String = "",
    homeViewModel: HomeViewModel,
    horasData: List<Horas>
) {
    val cal = Calendar.getInstance()
    val thisYear = cal.get(Calendar.YEAR)
    val thisWeek = cal.get(Calendar.WEEK_OF_YEAR)
    val thisMonth = cal.get(Calendar.MONTH)

    val weeklyLeast = remember(horasData) {
        horasData
            .filter { it.hora_encendido != null }
            .groupBy { it.user }
            .map { (user, sessions) ->
                val total = sessions.sumOf { h ->
                    val hCal = Calendar.getInstance().apply { time = h.hora_encendido!! }
                    if (hCal.get(Calendar.YEAR) == thisYear && hCal.get(Calendar.WEEK_OF_YEAR) == thisWeek) {
                        val end = h.hora_apagado?.time ?: Date().time
                        (end - h.hora_encendido!!.time).coerceAtLeast(0L)
                    } else 0L
                }
                UserUsageSummary(user, total)
            }
            .filter { it.totalMillis > 0 }
            .sortedBy { it.totalMillis }
            .take(3)
    }

    val monthlyLeast = remember(horasData) {
        horasData
            .filter { it.hora_encendido != null }
            .groupBy { it.user }
            .map { (user, sessions) ->
                val total = sessions.sumOf { h ->
                    val hCal = Calendar.getInstance().apply { time = h.hora_encendido!! }
                    if (hCal.get(Calendar.YEAR) == thisYear && hCal.get(Calendar.MONTH) == thisMonth) {
                        val end = h.hora_apagado?.time ?: Date().time
                        (end - h.hora_encendido!!.time).coerceAtLeast(0L)
                    } else 0L
                }
                UserUsageSummary(user, total)
            }
            .filter { it.totalMillis > 0 }
            .sortedBy { it.totalMillis }
            .take(3)
    }

    val weeklyMax = weeklyLeast.maxOfOrNull { it.totalMillis } ?: 1L
    val monthlyMax = monthlyLeast.maxOfOrNull { it.totalMillis } ?: 1L

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(paddingValues)
            .verticalScroll(rememberScrollState())
            .padding(16.dp)
    ) {
        Text(
            text = "Panel de Administrador",
            fontSize = 24.sp,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.align(Alignment.CenterHorizontally)
        )
        Spacer(modifier = Modifier.height(20.dp))

        Text("Menos horas esta semana", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
        Spacer(modifier = Modifier.height(8.dp))
        if (weeklyLeast.isEmpty()) {
            Text("Sin datos esta semana.", color = MaterialTheme.colorScheme.onSurfaceVariant)
        } else {
            weeklyLeast.forEach { summary ->
                UserUsageCard(summary = summary, maxMillis = weeklyMax)
                Spacer(modifier = Modifier.height(8.dp))
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

        Text("Menos horas este mes", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
        Spacer(modifier = Modifier.height(8.dp))
        if (monthlyLeast.isEmpty()) {
            Text("Sin datos este mes.", color = MaterialTheme.colorScheme.onSurfaceVariant)
        } else {
            monthlyLeast.forEach { summary ->
                UserUsageCard(summary = summary, maxMillis = monthlyMax)
                Spacer(modifier = Modifier.height(8.dp))
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Button(onClick = { navController.navigate(route = AppScreens.List.route) }) {
                Text("Ver Listado de Horas")
            }
            Spacer(modifier = Modifier.height(8.dp))
            Button(onClick = { navController.navigate(route = AppScreens.Incidencias.route) }) {
                Icon(Icons.Default.BugReport, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("Gestionar Incidencias")
            }
            Spacer(modifier = Modifier.height(16.dp))
            PowerOnOf(userId = userId, userEmail = userEmail)
        }
    }
}

@Composable
fun HomeBodyContent(
    navController: NavController,
    paddingValues: PaddingValues,
    userId: String,
    userEmail: String = "",
    homeViewModel: HomeViewModel,
    usageTimeDisplay: String,
    userHoras: List<Horas>
){
    Column(modifier = Modifier.fillMaxSize().padding(paddingValues)) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(top = 16.dp, start = 16.dp, end = 16.dp, bottom = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(text = "Control de PC Personal", fontSize = 24.sp, fontWeight = FontWeight.Bold)
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = "Tu PC asignada es PC$UserPC | Hoy: $usageTimeDisplay",
                fontSize = 16.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        if (userHoras.isEmpty()) {
            Box(
                modifier = Modifier.weight(1f).fillMaxWidth(),
                contentAlignment = Alignment.Center
            ) {
                Text("No hay registros de sesiones.", color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        } else {
            LazyColumn(
                modifier = Modifier.weight(1f).fillMaxWidth(),
                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp)
            ) {
                items(userHoras) { hora ->
                    CardItemComposable(hor = hora, onClick = {})
                    Spacer(modifier = Modifier.height(8.dp))
                }
            }
        }

        Column(
            modifier = Modifier.fillMaxWidth().padding(16.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            PowerOnOf(userId = userId, userEmail = userEmail)
        }
    }
}

@Composable
fun UserUsageCard(summary: UserUsageSummary, maxMillis: Long) {
    val hours = TimeUnit.MILLISECONDS.toHours(summary.totalMillis)
    val minutes = TimeUnit.MILLISECONDS.toMinutes(summary.totalMillis) % 60
    val progress = if (maxMillis > 0) (summary.totalMillis.toFloat() / maxMillis).coerceIn(0f, 1f) else 0f
    Card(
        modifier = Modifier.fillMaxWidth(),
        elevation = CardDefaults.cardElevation(4.dp)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(text = summary.user, style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.primary)
            Text(text = "${hours}h ${minutes}m", style = MaterialTheme.typography.bodyMedium)
            Spacer(modifier = Modifier.height(8.dp))
            LinearProgressIndicator(
                progress = { progress },
                modifier = Modifier.fillMaxWidth(),
                color = MaterialTheme.colorScheme.primary,
                trackColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.1f)
            )
        }
    }
}

@Composable
fun HoursSummaryRow(totalWeeklyMinutes: Int, totalMonthlyMinutes: Int) {
    fun formatMinutes(minutes: Int): String {
        val h = minutes / 60
        val m = minutes % 60
        return "${h}h ${m}m"
    }
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceEvenly
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text("Esta semana", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(formatMinutes(totalWeeklyMinutes), fontSize = 16.sp, fontWeight = FontWeight.Bold)
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text("Este mes", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(formatMinutes(totalMonthlyMinutes), fontSize = 16.sp, fontWeight = FontWeight.Bold)
        }
    }
}

@Composable
fun BottomNavigationBar(navController: NavController, authViewModel: AuthViewModel) {
    // 1. Detectar la ruta actual para iluminar el botón correcto
    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = navBackStackEntry?.destination?.route


    val currentUser by authViewModel.currentUser.collectAsState()

    // --- LOG DE DEBUG PARA ROLES ---
    LaunchedEffect(currentUser) {
        currentUser?.let { user ->
            Log.d("ADMIN_DEBUG", "-------------------------------")
            Log.d("ADMIN_DEBUG", "User: ${user.nickname} (${user.email})")
            Log.d("ADMIN_DEBUG", "Field 'role': ${user.role}")
            Log.d("ADMIN_DEBUG", "List 'roles': ${user.roles.map { it.erole }}")
            val check1 = user.role == "ROLE_ADMIN"
            val check2 = user.roles.any { it.erole == "ROLE_ADMIN" }
            Log.d("ADMIN_DEBUG", "check1 (field == ROLE_ADMIN): $check1")
            Log.d("ADMIN_DEBUG", "check2 (roles.any ROLE_ADMIN): $check2")
            Log.d("ADMIN_DEBUG", "Final isAdmin: ${check1 || check2}")
            Log.d("ADMIN_DEBUG", "-------------------------------")
        } ?: Log.d("ADMIN_DEBUG", "CurrentUser is NULL")
    }

//    LaunchedEffect(userData, userData) {
//        Log.d("DEBUG_ADMIN", "--- Comprobando Roles ---")
//        Log.d("DEBUG_ADMIN", "Nickname: ${userData?.nickname}")
//        Log.d("DEBUG_ADMIN", "Roles en currentUser: ${userData}")
//        Log.d("DEBUG_ADMIN", "Roles en userData: ${userData?.roles?.map { it.erole }}")
//    }

    NavigationBar(
        containerColor = MaterialTheme.colorScheme.surfaceContainer
    ) {
        val userRole = currentUser?.role ?: ""
        val rolesList = currentUser?.roles?.map { it.erole } ?: emptyList()
        val isReallyAdmin = userRole == "ROLE_ADMIN" || rolesList.contains("ROLE_ADMIN")

        Log.d("NavbarDebug", "Rol detectado: $userRole | Lista: $rolesList | EsAdmin: $isReallyAdmin")

        // --- BOTÓN HOME ---
        NavigationBarItem(
            selected = currentRoute == AppScreens.Home.route,
            onClick = {
                navController.navigate(AppScreens.Home.route) {
                    popUpTo(navController.graph.startDestinationId) { saveState = true }
                    launchSingleTop = true
                    restoreState = true
                }
            },
            icon = { Icon(Icons.Default.Home, contentDescription = "Home") },
            label = { Text("Home") }
        )

        // --- BOTÓN USERS (Listado de Horas General) ---
        NavigationBarItem(
            selected = currentRoute == AppScreens.List.route,
            onClick = {
                navController.navigate(AppScreens.List.route) {
                    launchSingleTop = true
                    restoreState = true
                }
            },
            icon = { Icon(Icons.Default.List, contentDescription = "Horas") },
            label = { Text("Horas") }
        )

        // --- BOTÓN LISTADO (SOLO ADMIN - Listado de Usuarios) ---
        if (isReallyAdmin) {
            NavigationBarItem(
                selected = currentRoute == AppScreens.ListU.route,
                onClick = {
                    navController.navigate(AppScreens.ListU.route) {
                        launchSingleTop = true
                        restoreState = true
                    }
                },
                icon = { Icon(Icons.Default.Person, contentDescription = "Administración") },
                label = { Text("Usuarios") }
            )
            NavigationBarItem(
                selected = currentRoute == AppScreens.Incidencias.route,
                onClick = {
                    navController.navigate(AppScreens.Incidencias.route) {
                        launchSingleTop = true
                        restoreState = true
                    }
                },
                icon = { Icon(Icons.Default.BugReport, contentDescription = "Incidencias") },
                label = { Text("Incidencias") }
            )
        }

        // --- BOTÓN LOGOUT ---
        NavigationBarItem(
            selected = false,
            onClick = { authViewModel.logout(navController) },
            icon = { Icon(Icons.Default.ExitToApp, contentDescription = "Logout") },
            label = { Text("Salir") }
        )
    }
}

@Composable
fun TestNotificationButton(context: Context) {
    Button(
        onClick = {
            val testRequest = OneTimeWorkRequestBuilder<NotificationWorker>()
                .addTag("TestWorker") // Etiqueta diferente a "DailyCheck"
                .build()

            WorkManager.getInstance(context).enqueue(testRequest)

            Log.d("TestUI", "Worker de prueba encolado...")
        },
        modifier = Modifier.padding(16.dp)
    ) {
        Text("Probar Notificación Ahora")
    }
}

@Preview(showBackground = true)
@Composable
fun HomeDefaultPreview(){
    HomeScreen(navController = rememberNavController())
}