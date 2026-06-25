package com.example.controlh.view

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.example.controlh.data.UserFull

@Composable
fun EditUserSettingsDialog(
    user: UserFull,
    onDismiss: () -> Unit,
    onConfirm: (UserFull) -> Unit
) {
    var version_windows by remember { mutableStateOf(user.version_windows ?: "") }
    var password_pc by remember { mutableStateOf(user.password_pc ?: "") }
    var password_nas1 by remember { mutableStateOf(user.password_nas1 ?: "") }
    var password_2 by remember { mutableStateOf(user.password_2 ?: "") }
    var memoria_ram by remember { mutableStateOf(user.memoria_ram ?: "") }
    var cpu by remember { mutableStateOf(user.cpu ?: "") }
    var tarjeta_grafica by remember { mutableStateOf(user.tarjeta_grafica ?: "") }
    var puerto_escritorio_remoto by remember { mutableStateOf(user.puerto_escritorio_remoto ?: "") }
    var direccion_ip by remember { mutableStateOf(user.direccion_ip ?: "") }
    var mac by remember { mutableStateOf(user.mac ?: "") }
    var procesador by remember { mutableStateOf(user.procesador ?: "") }
    var tipo_de_estacion by remember { mutableStateOf(user.tipo_de_estacion ?: "") }
    var nombre_user by remember { mutableStateOf(user.nombre_user ?: "") }
    var localizacion by remember { mutableStateOf(user.localizacion ?: "") }
    var estado by remember { mutableStateOf(user.estado ?: "") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(text = "Configuración de Hardware/PC") },
        text = {
            Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                OutlinedTextField(value = version_windows, onValueChange = { version_windows = it }, label = { Text("Versión Windows") }, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = password_pc, onValueChange = { password_pc = it }, label = { Text("Password PC") }, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = password_nas1, onValueChange = { password_nas1 = it }, label = { Text("Password NAS 1") }, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = password_2, onValueChange = { password_2 = it }, label = { Text("Password 2") }, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = memoria_ram, onValueChange = { memoria_ram = it }, label = { Text("Memoria RAM") }, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = cpu, onValueChange = { cpu = it }, label = { Text("CPU") }, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = tarjeta_grafica, onValueChange = { tarjeta_grafica = it }, label = { Text("Tarjeta Gráfica") }, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = puerto_escritorio_remoto, onValueChange = { puerto_escritorio_remoto = it }, label = { Text("Puerto RDP") }, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = direccion_ip, onValueChange = { direccion_ip = it }, label = { Text("Dirección IP") }, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = mac, onValueChange = { mac = it }, label = { Text("MAC") }, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = procesador, onValueChange = { procesador = it }, label = { Text("Procesador") }, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = tipo_de_estacion, onValueChange = { tipo_de_estacion = it }, label = { Text("Tipo Estación") }, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = nombre_user, onValueChange = { nombre_user = it }, label = { Text("Nombre Usuario Real") }, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = localizacion, onValueChange = { localizacion = it }, label = { Text("Localización") }, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = estado, onValueChange = { estado = it }, label = { Text("Estado") }, modifier = Modifier.fillMaxWidth())
                Spacer(modifier = Modifier.height(16.dp))
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    val updated = user.copy(
                        version_windows = version_windows,
                        password_pc = password_pc,
                        password_nas1 = password_nas1,
                        password_2 = password_2,
                        memoria_ram = memoria_ram,
                        cpu = cpu,
                        tarjeta_grafica = tarjeta_grafica,
                        puerto_escritorio_remoto = puerto_escritorio_remoto,
                        direccion_ip = direccion_ip,
                        mac = mac,
                        procesador = procesador,
                        tipo_de_estacion = tipo_de_estacion,
                        nombre_user = nombre_user,
                        localizacion = localizacion,
                        estado = estado
                    )
                    onConfirm(updated)
                }
            ) { Text("Guardar") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancelar") }
        }
    )
}
