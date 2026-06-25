package com.example.controlh.data

import java.util.Date

data class Incidencia(
    val id: Int,
    val pc: PcRef,
    val gestor_incidencia: String,
    val incidencia: String,
    val fecha: Date? = null,
    val estado: String? = null
)

data class PcRef(
    val id: Int,
    val nickname: String? = null,
    val email: String? = null,
    val of_control: String? = null,
    val on_control: String? = null
)

data class CreateIncidenciaRequest(
    val pc: PcRef,
    val gestor_incidencia: String,
    val incidencia: String
)

data class UpdateIncidenciaRequest(
    val gestor_incidencia: String? = null,
    val incidencia: String? = null,
    val estado: String? = null
)