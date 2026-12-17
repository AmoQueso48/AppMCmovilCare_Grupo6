package com.example.mcmovilcare.model

import com.example.mcmovilcare.data.remote.ClienteDto
import com.example.mcmovilcare.data.remote.UsuarioDto

data class TallerUiState(
    val equipos: List<Equipo> = emptyList(),
    val ordenes: List<OrdenDeTrabajo> = emptyList(),
    val solicitudes: List<SolicitudDeAtencion> = emptyList(),
    val clientes: List<ClienteDto> = emptyList(),
    val usuarios: List<UsuarioDto> = emptyList(),
    val cargando: Boolean = false,
    val error: String? = null,
    val exito: String? = null
)

data class EquipoForm(
    val visible: Boolean = false,
    val correo: String = "",
    val tipo: String = "",
    val marca: String = "",
    val modelo: String = "",
    val serie: String = "",
    val accesorios: String = "",
    val errores: Map<String, String> = emptyMap()
)

data class CotizacionForm(
    val ordenId: Int? = null,
    val diagnostico: String = "",
    val monto: String = "",
    val detalle: String = "",
    val errores: Map<String, String> = emptyMap()
)
