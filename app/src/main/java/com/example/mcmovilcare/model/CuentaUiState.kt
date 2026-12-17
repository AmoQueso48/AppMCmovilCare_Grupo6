package com.example.mcmovilcare.model

data class RecuperarUiState(
    val visible: Boolean = false,
    val correo: String = "",
    val correoSolicitado: String? = null,
    val codigo: String = "",
    val nuevaClave: String = "",
    val repetirClave: String = "",
    val errorCorreo: String? = null,
    val errorCodigo: String? = null,
    val errorClave: String? = null,
    val errorRepetir: String? = null,
    val cargando: Boolean = false,
    val error: String? = null,
    val exito: String? = null,
    val terminado: Boolean = false
)

data class EditarPerfilUiState(
    val visible: Boolean = false,
    val nombre: String = "",
    val telefono: String = "",
    val errorNombre: String? = null,
    val errorTelefono: String? = null,
    val cargando: Boolean = false,
    val error: String? = null,
    val exito: String? = null
)
