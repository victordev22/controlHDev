package com.example.controlh.data

data class JwtResponse(
    val token: String,
    val email: String,
    val nickname: String,
    val roles: Set<String>,
    val of_control: String? = null
)
