package com.example.mcmovilcare.model

object Permisos {
    fun esTrabajador(rol: String) = rol in listOf("tecnico", "recepcionista", "admin")
    fun registrarEquipo(rol: String) = rol == "recepcionista" || rol == "admin"
    fun reparar(rol: String) = rol == "tecnico" || rol == "admin"
    fun consultarUsuarios(rol: String) = rol == "admin"
    fun etiqueta(rol: String) = when (rol) {
        "cliente" -> "Cliente"
        "tecnico" -> "Técnico"
        "recepcionista" -> "Recepcionista"
        "admin" -> "Administrador"
        else -> "Rol desconocido"
    }
    fun estadosSolicitud(rol: String, estado: EstadoSolicitud): List<EstadoSolicitud> = when (estado) {
        EstadoSolicitud.ENVIADA -> when (rol) {
            "cliente" -> listOf(EstadoSolicitud.CANCELADA)
            "tecnico", "recepcionista" -> listOf(EstadoSolicitud.EN_REVISION)
            "admin" -> listOf(EstadoSolicitud.EN_REVISION, EstadoSolicitud.CANCELADA)
            else -> emptyList()
        }
        EstadoSolicitud.EN_REVISION -> when (rol) {
            "tecnico" -> listOf(EstadoSolicitud.ATENDIDA)
            "admin" -> listOf(EstadoSolicitud.ATENDIDA, EstadoSolicitud.CANCELADA)
            else -> emptyList()
        }
        else -> emptyList()
    }
    fun siguienteOrden(estado: EstadoOrden): EstadoOrden? = when (estado) {
        EstadoOrden.INGRESADO -> EstadoOrden.DIAGNOSTICO
        EstadoOrden.AUTORIZADO -> EstadoOrden.EN_REPARACION
        EstadoOrden.EN_REPARACION -> EstadoOrden.LISTO
        EstadoOrden.LISTO -> EstadoOrden.ENTREGADO
        else -> null
    }
    fun puedeCotizar(orden: OrdenDeTrabajo) = orden.estado == EstadoOrden.DIAGNOSTICO ||
        (orden.estado == EstadoOrden.COTIZADO && orden.autorizacion == EstadoAutorizacion.RECHAZADA)
}
