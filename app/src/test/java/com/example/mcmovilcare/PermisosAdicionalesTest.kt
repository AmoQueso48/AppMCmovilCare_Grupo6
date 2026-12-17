package com.example.mcmovilcare

import com.example.mcmovilcare.model.*
import io.kotest.core.spec.style.StringSpec
import io.kotest.matchers.shouldBe

class PermisosAdicionalesTest : StringSpec({
    "solo los tres roles internos acceden al taller" {
        listOf("cliente", "tecnico", "recepcionista", "admin", "otro").filter(Permisos::esTrabajador) shouldBe listOf("tecnico", "recepcionista", "admin")
        listOf("cliente", "tecnico", "recepcionista", "admin", "otro").map(Permisos::etiqueta) shouldBe listOf("Cliente", "Técnico", "Recepcionista", "Administrador", "Rol desconocido")
    }
    "las solicitudes tienen transiciones diferenciadas segun rol y estado" {
        Permisos.estadosSolicitud("cliente", EstadoSolicitud.ENVIADA) shouldBe listOf(EstadoSolicitud.CANCELADA)
        Permisos.estadosSolicitud("admin", EstadoSolicitud.ENVIADA) shouldBe listOf(EstadoSolicitud.EN_REVISION, EstadoSolicitud.CANCELADA)
        Permisos.estadosSolicitud("admin", EstadoSolicitud.EN_REVISION) shouldBe listOf(EstadoSolicitud.ATENDIDA, EstadoSolicitud.CANCELADA)
        Permisos.estadosSolicitud("otro", EstadoSolicitud.ENVIADA) shouldBe emptyList<EstadoSolicitud>()
        Permisos.estadosSolicitud("cliente", EstadoSolicitud.EN_REVISION) shouldBe emptyList<EstadoSolicitud>()
        Permisos.estadosSolicitud("admin", EstadoSolicitud.ATENDIDA) shouldBe emptyList<EstadoSolicitud>()
        Permisos.estadosSolicitud("admin", EstadoSolicitud.CANCELADA) shouldBe emptyList<EstadoSolicitud>()
    }
    "las ordenes avanzan solamente cuando corresponde" {
        Permisos.siguienteOrden(EstadoOrden.DIAGNOSTICO) shouldBe null
        Permisos.siguienteOrden(EstadoOrden.EN_REPARACION) shouldBe EstadoOrden.LISTO
        Permisos.siguienteOrden(EstadoOrden.LISTO) shouldBe EstadoOrden.ENTREGADO
    }
    "solo se cotizan diagnosticos y cotizaciones rechazadas" {
        val orden = OrdenDeTrabajo(1, 1, EstadoOrden.DIAGNOSTICO, "", 0, "", EstadoAutorizacion.NO_APLICA)
        Permisos.puedeCotizar(orden) shouldBe true
        Permisos.puedeCotizar(orden.copy(estado = EstadoOrden.COTIZADO, autorizacion = EstadoAutorizacion.RECHAZADA)) shouldBe true
        Permisos.puedeCotizar(orden.copy(estado = EstadoOrden.COTIZADO, autorizacion = EstadoAutorizacion.PENDIENTE)) shouldBe false
        Permisos.puedeCotizar(orden.copy(estado = EstadoOrden.INGRESADO)) shouldBe false
    }
    "la garantia incluye la fecha exacta de vencimiento" {
        val equipo = Equipo(1, "cliente@correo.cl", "Notebook", "Marca", "Modelo", "S1", "", 1000L)
        equipo.garantiaVigente(999L) shouldBe true
        equipo.garantiaVigente(1000L) shouldBe true
        equipo.garantiaVigente(1001L) shouldBe false
    }
})
