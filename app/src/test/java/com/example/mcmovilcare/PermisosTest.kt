package com.example.mcmovilcare

import com.example.mcmovilcare.model.*
import io.kotest.core.spec.style.StringSpec
import io.kotest.matchers.shouldBe

class PermisosTest : StringSpec({
    "solo recepción y administración registran equipos" {
        Permisos.registrarEquipo("cliente") shouldBe false
        Permisos.registrarEquipo("tecnico") shouldBe false
        Permisos.registrarEquipo("recepcionista") shouldBe true
        Permisos.registrarEquipo("admin") shouldBe true
    }
    "solo técnico y administrador pueden reparar" {
        Permisos.reparar("cliente") shouldBe false
        Permisos.reparar("recepcionista") shouldBe false
        Permisos.reparar("tecnico") shouldBe true
        Permisos.reparar("admin") shouldBe true
    }
    "el listado de usuarios es exclusivo del administrador" {
        listOf("cliente", "tecnico", "recepcionista", "admin", "otro").filter { Permisos.consultarUsuarios(it) } shouldBe listOf("admin")
    }
    "recepción no puede atender una solicitud que ya está en revisión" {
        Permisos.estadosSolicitud("recepcionista", EstadoSolicitud.ENVIADA) shouldBe listOf(EstadoSolicitud.EN_REVISION)
        Permisos.estadosSolicitud("recepcionista", EstadoSolicitud.EN_REVISION) shouldBe emptyList<EstadoSolicitud>()
        Permisos.estadosSolicitud("tecnico", EstadoSolicitud.EN_REVISION) shouldBe listOf(EstadoSolicitud.ATENDIDA)
    }
    "una orden ingresada puede pasar a diagnóstico pero no saltar a reparación" {
        Permisos.siguienteOrden(EstadoOrden.INGRESADO) shouldBe EstadoOrden.DIAGNOSTICO
        Permisos.siguienteOrden(EstadoOrden.COTIZADO) shouldBe null
        Permisos.siguienteOrden(EstadoOrden.AUTORIZADO) shouldBe EstadoOrden.EN_REPARACION
        Permisos.siguienteOrden(EstadoOrden.ENTREGADO) shouldBe null
    }
})
