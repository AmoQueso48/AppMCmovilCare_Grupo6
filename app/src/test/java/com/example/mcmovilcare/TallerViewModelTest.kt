package com.example.mcmovilcare

import com.example.mcmovilcare.data.remote.*
import com.example.mcmovilcare.model.*
import com.example.mcmovilcare.repository.TallerRepository
import com.example.mcmovilcare.viewmodels.TallerViewModel
import io.kotest.core.spec.style.StringSpec
import io.kotest.matchers.shouldBe
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.mockk
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import kotlinx.coroutines.test.resetMain
import java.io.IOException

private class EscenarioTaller {
    val equipo = Equipo(1, "cliente@correo.cl", "Notebook", "Lenovo", "T14", "S1", "Cargador", 1900000000000L)
    val orden = OrdenDeTrabajo(10, 1, EstadoOrden.INGRESADO, "", 0, "", EstadoAutorizacion.NO_APLICA)
    val solicitud = SolicitudDeAtencion(20, equipo.clienteCorreo, 1, "Reparación", "Normal", "Falla de pantalla")
    val cliente = ClienteDto("Cliente", equipo.clienteCorreo)
    val usuario = UsuarioDto("Cliente", equipo.clienteCorreo, "123456789", "cliente")
    val repo = mockk<TallerRepository> {
        coEvery { equipos() } returns listOf(equipo)
        coEvery { ordenes() } returns listOf(orden)
        coEvery { solicitudes() } returns listOf(solicitud)
        coEvery { clientes() } returns listOf(cliente)
        coEvery { usuarios() } returns listOf(usuario)
    }
    val vm = TallerViewModel(repo)
}

@OptIn(ExperimentalCoroutinesApi::class)
private fun probarTaller(bloque: suspend TestScope.() -> Unit) = runTest {
    Dispatchers.setMain(StandardTestDispatcher(testScheduler))
    try { bloque() } finally { Dispatchers.resetMain() }
}

@OptIn(ExperimentalCoroutinesApi::class)
class TallerViewModelTest : StringSpec({
    "administracion carga equipos ordenes solicitudes clientes y usuarios" {
        probarTaller {
            val e = EscenarioTaller()
            e.vm.iniciar("admin")
            e.vm.estado.value.cargando shouldBe true
            advanceUntilIdle()
            e.vm.estado.value shouldBe TallerUiState(listOf(e.equipo), listOf(e.orden), listOf(e.solicitud), listOf(e.cliente), listOf(e.usuario))
        }
    }
    "tecnico no consulta clientes ni usuarios y no registra equipos" {
        probarTaller {
            val e = EscenarioTaller()
            e.vm.iniciar("tecnico")
            advanceUntilIdle()
            e.vm.abrirEquipo()
            e.vm.guardarEquipo()
            e.vm.equipo.value.visible shouldBe false
            e.vm.estado.value.clientes shouldBe emptyList<ClienteDto>()
            e.vm.estado.value.usuarios shouldBe emptyList<UsuarioDto>()
            coVerify(exactly = 0) { e.repo.clientes(); e.repo.usuarios(); e.repo.registrarEquipo(any()) }
        }
    }
    "cliente no puede refrescar el taller ni crear una orden" {
        probarTaller {
            val e = EscenarioTaller()
            e.vm.iniciar("cliente")
            e.vm.crearOrden(1)
            advanceUntilIdle()
            e.vm.estado.value shouldBe TallerUiState()
            coVerify(exactly = 0) { e.repo.equipos(); e.repo.crearOrden(any()) }
        }
    }
    "recepcion valida campos obligatorios y correo antes de registrar" {
        probarTaller {
            val e = EscenarioTaller()
            e.vm.iniciar("recepcionista")
            advanceUntilIdle()
            e.vm.abrirEquipo()
            e.vm.guardarEquipo()
            e.vm.equipo.value.errores.keys shouldBe setOf("correo", "tipo", "marca", "modelo", "serie")
            e.vm.cambiarEquipo("marca", "Lenovo")
            e.vm.equipo.value.errores.containsKey("marca") shouldBe false
            e.vm.cerrarEquipo()
            e.vm.equipo.value shouldBe EquipoForm()
            coVerify(exactly = 0) { e.repo.registrarEquipo(any()); e.repo.usuarios() }
        }
    }
    "registrar equipo normaliza campos limpia formulario y refresca listado" {
        probarTaller {
            val e = EscenarioTaller()
            val body = EquipoBody("cliente@correo.cl", "Notebook", "Lenovo", "T14", "S2", "Cargador")
            val nuevo = e.equipo.copy(id = 2, serie = "S2")
            coEvery { e.repo.registrarEquipo(body) } returns nuevo
            coEvery { e.repo.equipos() } returnsMany listOf(listOf(e.equipo), listOf(e.equipo, nuevo))
            e.vm.iniciar("recepcionista")
            advanceUntilIdle()
            e.vm.abrirEquipo()
            mapOf("correo" to " CLIENTE@CORREO.CL ", "tipo" to " Notebook ", "marca" to " Lenovo ", "modelo" to " T14 ", "serie" to " S2 ", "accesorios" to " Cargador ").forEach { (k,v) -> e.vm.cambiarEquipo(k,v) }
            e.vm.cambiarEquipo("desconocido", "ignorado")
            e.vm.guardarEquipo()
            advanceUntilIdle()
            e.vm.equipo.value shouldBe EquipoForm()
            e.vm.estado.value.equipos shouldBe listOf(e.equipo, nuevo)
            e.vm.estado.value.exito shouldBe "Equipo registrado"
            coVerify(exactly = 1) { e.repo.registrarEquipo(body) }
        }
    }
    "crear orden confirma exito y vuelve a consultar" {
        probarTaller {
            val e = EscenarioTaller()
            coEvery { e.repo.crearOrden(1) } returns e.orden
            e.vm.iniciar("recepcionista")
            advanceUntilIdle()
            e.vm.crearOrden(1)
            advanceUntilIdle()
            e.vm.estado.value.exito shouldBe "Orden creada"
            coVerify(exactly = 1) { e.repo.crearOrden(1) }
            coVerify(exactly = 2) { e.repo.ordenes() }
        }
    }
    "tecnico avanza una orden ingresada pero no una entregada" {
        probarTaller {
            val e = EscenarioTaller()
            coEvery { e.repo.cambiarOrden(10, EstadoOrden.DIAGNOSTICO) } returns e.orden.copy(estado = EstadoOrden.DIAGNOSTICO)
            e.vm.iniciar("tecnico")
            advanceUntilIdle()
            e.vm.avanzarOrden(e.orden.copy(estado = EstadoOrden.ENTREGADO))
            e.vm.avanzarOrden(e.orden)
            advanceUntilIdle()
            e.vm.estado.value.exito shouldBe "Estado actualizado"
            coVerify(exactly = 1) { e.repo.cambiarOrden(10, EstadoOrden.DIAGNOSTICO) }
        }
    }
    "recepcion no puede modificar una reparacion ni abrir cotizacion" {
        probarTaller {
            val e = EscenarioTaller()
            e.vm.iniciar("recepcionista")
            advanceUntilIdle()
            e.vm.avanzarOrden(e.orden)
            e.vm.abrirCotizacion(e.orden.copy(estado = EstadoOrden.DIAGNOSTICO))
            e.vm.guardarCotizacion()
            e.vm.cotizacion.value shouldBe CotizacionForm()
            coVerify(exactly = 0) { e.repo.cambiarOrden(any(), any()); e.repo.cotizar(any(), any()) }
        }
    }
    "cotizacion rechaza campos vacios y monto invalido" {
        probarTaller {
            val e = EscenarioTaller()
            e.vm.iniciar("tecnico")
            advanceUntilIdle()
            e.vm.guardarCotizacion()
            e.vm.abrirCotizacion(e.orden)
            e.vm.cotizacion.value.ordenId shouldBe null
            e.vm.abrirCotizacion(e.orden.copy(estado = EstadoOrden.DIAGNOSTICO))
            e.vm.guardarCotizacion()
            e.vm.cotizacion.value.errores.keys shouldBe setOf("diagnostico", "monto", "detalle")
            e.vm.cambiarCotizacion("monto", "-10")
            e.vm.guardarCotizacion()
            e.vm.cotizacion.value.errores["monto"] shouldBe "Ingresa un entero mayor a cero"
            e.vm.cerrarCotizacion()
            e.vm.cotizacion.value shouldBe CotizacionForm()
            coVerify(exactly = 0) { e.repo.cotizar(any(), any()) }
        }
    }
    "cotizacion valida envia datos normalizados y limpia el formulario" {
        probarTaller {
            val e = EscenarioTaller()
            val body = CotizacionBody("Pantalla dañada", 25000, "Reemplazo")
            coEvery { e.repo.cotizar(10, body) } returns e.orden.copy(estado = EstadoOrden.COTIZADO)
            e.vm.iniciar("tecnico")
            advanceUntilIdle()
            e.vm.abrirCotizacion(e.orden.copy(estado = EstadoOrden.DIAGNOSTICO))
            e.vm.cambiarCotizacion("diagnostico", " Pantalla dañada ")
            e.vm.cambiarCotizacion("monto", " 25000 ")
            e.vm.cambiarCotizacion("detalle", " Reemplazo ")
            e.vm.cambiarCotizacion("desconocido", "ignorado")
            e.vm.guardarCotizacion()
            advanceUntilIdle()
            e.vm.cotizacion.value shouldBe CotizacionForm()
            e.vm.estado.value.exito shouldBe "Cotización enviada"
            coVerify(exactly = 1) { e.repo.cotizar(10, body) }
        }
    }
    "cambiar solicitud respeta las transiciones permitidas" {
        probarTaller {
            val e = EscenarioTaller()
            val revisada = e.solicitud.copy(estado = EstadoSolicitud.EN_REVISION)
            coEvery { e.repo.cambiarSolicitud(20, EstadoSolicitud.EN_REVISION) } returns revisada
            e.vm.iniciar("recepcionista")
            advanceUntilIdle()
            e.vm.cambiarSolicitud(e.solicitud, EstadoSolicitud.ATENDIDA)
            e.vm.cambiarSolicitud(e.solicitud, EstadoSolicitud.EN_REVISION)
            advanceUntilIdle()
            e.vm.estado.value.exito shouldBe "Solicitud actualizada"
            coVerify(exactly = 0) { e.repo.cambiarSolicitud(20, EstadoSolicitud.ATENDIDA) }
            coVerify(exactly = 1) { e.repo.cambiarSolicitud(20, EstadoSolicitud.EN_REVISION) }
        }
    }
    "error de red deja de cargar y permite reintentar" {
        probarTaller {
            val e = EscenarioTaller()
            coEvery { e.repo.equipos() } throws IOException("sin red")
            e.vm.iniciar("admin")
            advanceUntilIdle()
            e.vm.estado.value.cargando shouldBe false
            e.vm.estado.value.error shouldBe "No se pudo conectar con el servidor. ¿Está encendida la API?"
            coEvery { e.repo.equipos() } returns listOf(e.equipo)
            e.vm.refrescar()
            advanceUntilIdle()
            e.vm.estado.value.error shouldBe null
            e.vm.estado.value.equipos shouldBe listOf(e.equipo)
        }
    }
    "mientras hay una consulta pendiente no se repite la operacion" {
        probarTaller {
            val e = EscenarioTaller()
            val pendiente = CompletableDeferred<List<Equipo>>()
            coEvery { e.repo.equipos() } coAnswers { pendiente.await() }
            e.vm.iniciar("admin")
            runCurrent()
            e.vm.refrescar()
            e.vm.crearOrden(1)
            pendiente.complete(listOf(e.equipo))
            advanceUntilIdle()
            e.vm.estado.value.cargando shouldBe false
            coVerify(exactly = 1) { e.repo.equipos() }
            coVerify(exactly = 0) { e.repo.crearOrden(any()) }
        }
    }
})
