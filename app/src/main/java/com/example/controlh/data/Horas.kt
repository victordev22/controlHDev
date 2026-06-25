package com.example.controlh.data

import java.util.Date


data class Horas(
    val id: Int,
    val user: String,
    val hora_encendido: Date?,
    val hora_apagado: Date?,
    val minutosInactivo: Int?,
    val listaApps: String?
)