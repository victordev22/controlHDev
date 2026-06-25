package com.example.controlh.data

data class UpdateUserRequest(
    val nickname: String? = null,
    val email: String? = null,
    val on_control: String? = null,
    val of_control: String? = null,
    val version_windows: String? = null,
    val password_pc: String? = null,
    val password_nas1: String? = null,
    val password_2: String? = null,
    val memoria_ram: String? = null,
    val cpu: String? = null,
    val tarjeta_grafica: String? = null,
    val puerto_escritorio_remoto: String? = null,
    val direccion_ip: String? = null,
    val mac: String? = null,
    val procesador: String? = null,
    val tipo_de_estacion: String? = null,
    val nombre_user: String? = null,
    val localizacion: String? = null,
    val estado: String? = null
)