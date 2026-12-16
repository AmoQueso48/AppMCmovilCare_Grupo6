package com.example.mcmovilcare

import com.example.mcmovilcare.data.equiposAJson
import com.example.mcmovilcare.data.jsonAEquipos
import com.example.mcmovilcare.data.jsonAOrdenes
import com.example.mcmovilcare.data.jsonASolicitudes
import com.example.mcmovilcare.data.ordenesAJson
import com.example.mcmovilcare.data.solicitudesAJson
import com.example.mcmovilcare.model.Equipo
import com.example.mcmovilcare.model.EstadoAutorizacion
import com.example.mcmovilcare.model.EstadoOrden
import com.example.mcmovilcare.model.EstadoSolicitud
import com.example.mcmovilcare.model.OrdenDeTrabajo
import com.example.mcmovilcare.model.SolicitudDeAtencion
import io.kotest.core.spec.style.StringSpec
import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.collections.shouldContainExactly
import io.kotest.matchers.shouldBe

class JsonMappersTest : StringSpec({

    "solicitudesAJson() y jsonASolicitudes() deben serializar y reconstruir correctamente una lista con y sin equipoId" {
        val original = listOf(
            SolicitudDeAtencion(
                id = 1,
                clienteCorreo = "matias@correo.cl",
                equipoId = 10,
                tipoServicio = "Cambio de pantalla",
                prioridad = "Alta",
                descripcion = "Pantalla trizada",
                estado = EstadoSolicitud.entries.first(),
                fechaCreacion = 1700000000000L
            ),
            SolicitudDeAtencion(
                id = 2,
                clienteCorreo = "ana@correo.cl",
                equipoId = null,
                tipoServicio = "Diagnóstico general",
                prioridad = "Media",
                descripcion = "No enciende",
                estado = EstadoSolicitud.entries.last(),
                fechaCreacion = 1700000500000L
            )
        )

        val json = solicitudesAJson(original)
        val reconstruida = jsonASolicitudes(json)

        reconstruida shouldContainExactly original
        reconstruida[0].equipoId shouldBe 10
        reconstruida[1].equipoId shouldBe null
    }

    "equiposAJson() y jsonAEquipos() deben serializar y reconstruir correctamente la lista de equipos" {
        val original = listOf(
            Equipo(
                id = 1,
                clienteCorreo = "matias@correo.cl",
                tipo = "Smartphone",
                marca = "Samsung",
                modelo = "Galaxy S24",
                serie = "SN123456",
                accesorios = "Cargador y caja",
                garantiaHasta = 1800000000000L
            )
        )

        val json = equiposAJson(original)
        val reconstruida = jsonAEquipos(json)

        reconstruida shouldContainExactly original
    }

    "ordenesAJson() y jsonAOrdenes() deben serializar y reconstruir órdenes con y sin comentarioAutorizacion" {
        val original = listOf(
            OrdenDeTrabajo(
                id = 100,
                equipoId = 1,
                estado = EstadoOrden.entries.first(),
                diagnostico = "Batería degradada",
                cotizacionMonto = 45000,
                cotizacionDetalle = "Cambio de batería original",
                autorizacion = EstadoAutorizacion.entries.first(),
                comentarioAutorizacion = "Aprobado por el cliente"
            ),
            OrdenDeTrabajo(
                id = 101,
                equipoId = 2,
                estado = EstadoOrden.entries.last(),
                diagnostico = "Puerto de carga sucio",
                cotizacionMonto = 15000,
                cotizacionDetalle = "Limpieza interna",
                autorizacion = EstadoAutorizacion.entries.last(),
                comentarioAutorizacion = null
            )
        )

        val json = ordenesAJson(original)
        val reconstruida = jsonAOrdenes(json)

        reconstruida shouldContainExactly original
        reconstruida[0].comentarioAutorizacion shouldBe "Aprobado por el cliente"
        reconstruida[1].comentarioAutorizacion shouldBe null
    }

    "los mappers JSON deben retornar lista vacía ante entrada null, en blanco o JSON malformado" {
        jsonASolicitudes(null).shouldBeEmpty()
        jsonASolicitudes("   ").shouldBeEmpty()
        jsonASolicitudes("{ json corrupto [").shouldBeEmpty()

        jsonAEquipos(null).shouldBeEmpty()
        jsonAEquipos("   ").shouldBeEmpty()
        jsonAEquipos("{ invalido }").shouldBeEmpty()

        jsonAOrdenes(null).shouldBeEmpty()
        jsonAOrdenes("   ").shouldBeEmpty()
        jsonAOrdenes("[{ sin cerrar").shouldBeEmpty()
    }
})