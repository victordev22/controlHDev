package com.example.controlh.data

data class UserFull(
    val id: Int,
    val nickname: String?,
    val email: String?,
    // Note: It's often safer to omit sensitive data like 'password' from the client-side model
    // unless you specifically need it, but I'll include it to match the exact JSON structure.
    val password: String?,
    val on_control: String?, // Likely a time string, e.g., "18:40:00"
    val of_control: String?, // Likely a time string, e.g., "18:40:00"
    val roles: List<Role>, // List of role objects
    val role: String? = null, // Role string from legacy database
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
