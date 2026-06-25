package com.example.controlh.data

data class UserMe(
    val token: String?,
    val email: String?,
    val nickname: String?,
    val roles: List<String>?,
    val of_control: String? = null // Incluido por si acaso, aunque no aparezca en el JSON capturado
)
