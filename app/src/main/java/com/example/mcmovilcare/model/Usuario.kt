package com.example.mcmovilcare.model

data class Usuario(
    val nombre: String,
    val correo: String,
    val telefono: String,
    val clave: String,
    val rol: String = "cliente"
)
