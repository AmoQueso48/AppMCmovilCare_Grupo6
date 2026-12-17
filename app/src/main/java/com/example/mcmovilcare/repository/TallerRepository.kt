package com.example.mcmovilcare.repository

import com.example.mcmovilcare.data.remote.*
import com.example.mcmovilcare.model.*

class TallerRepository(private val api: ApiService = RetrofitInstance.api) {
    suspend fun equipos() = api.equipos()
    suspend fun ordenes() = api.ordenes()
    suspend fun solicitudes() = api.solicitudes()
    suspend fun clientes() = api.clientes()
    suspend fun usuarios() = api.usuarios()
    suspend fun registrarEquipo(body: EquipoBody) = api.registrarEquipo(body)
    suspend fun crearOrden(id: Int) = api.crearOrden(CrearOrdenBody(id))
    suspend fun cambiarOrden(id: Int, estado: EstadoOrden) = api.cambiarEstadoOrden(id, EstadoBody(estado.name))
    suspend fun cotizar(id: Int, body: CotizacionBody) = api.cotizarOrden(id, body)
    suspend fun cambiarSolicitud(id: Int, estado: EstadoSolicitud) = api.cambiarEstadoSolicitud(id, EstadoBody(estado.name))
}
