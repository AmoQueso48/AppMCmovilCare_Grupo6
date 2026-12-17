package com.example.mcmovilcare

import com.example.mcmovilcare.data.remote.*
import com.example.mcmovilcare.model.*
import com.example.mcmovilcare.repository.TallerRepository
import io.kotest.core.spec.style.StringSpec
import io.kotest.matchers.shouldBe
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.mockk
import kotlinx.coroutines.test.runTest
import java.io.IOException

class TallerRepositoryTest : StringSpec({
    val equipo = Equipo(1, "cliente@correo.cl", "Notebook", "Lenovo", "T14", "S1", "Cargador", 1900000000000L)
    val orden = OrdenDeTrabajo(10, 1, EstadoOrden.INGRESADO, "", 0, "", EstadoAutorizacion.NO_APLICA)
    val solicitud = SolicitudDeAtencion(20, "cliente@correo.cl", 1, "Reparación", "Normal", "Falla de pantalla")
    val cliente = ClienteDto("Cliente", "cliente@correo.cl")
    val usuario = UsuarioDto("Cliente", "cliente@correo.cl", "123456789", "cliente")

    "las consultas del taller devuelven las listas de la API" {
        val api = mockk<ApiService>()
        coEvery { api.equipos() } returns listOf(equipo)
        coEvery { api.ordenes() } returns listOf(orden)
        coEvery { api.solicitudes() } returns listOf(solicitud)
        coEvery { api.clientes() } returns listOf(cliente)
        coEvery { api.usuarios() } returns listOf(usuario)
        val repo = TallerRepository(api)
        runTest {
            repo.equipos() shouldBe listOf(equipo)
            repo.ordenes() shouldBe listOf(orden)
            repo.solicitudes() shouldBe listOf(solicitud)
            repo.clientes() shouldBe listOf(cliente)
            repo.usuarios() shouldBe listOf(usuario)
        }
    }
    "registrar un equipo envia el cuerpo completo y devuelve el registro creado" {
        val api = mockk<ApiService>()
        val body = EquipoBody(equipo.clienteCorreo, equipo.tipo, equipo.marca, equipo.modelo, equipo.serie, equipo.accesorios)
        coEvery { api.registrarEquipo(body) } returns equipo
        runTest {
            TallerRepository(api).registrarEquipo(body) shouldBe equipo
            coVerify(exactly = 1) { api.registrarEquipo(body) }
        }
    }
    "crear una orden envia el identificador del equipo" {
        val api = mockk<ApiService>()
        coEvery { api.crearOrden(CrearOrdenBody(1)) } returns orden
        runTest {
            TallerRepository(api).crearOrden(1) shouldBe orden
            coVerify(exactly = 1) { api.crearOrden(CrearOrdenBody(1)) }
        }
    }
    "los cambios de estado envian el nombre del enum" {
        val api = mockk<ApiService>()
        val nueva = orden.copy(estado = EstadoOrden.DIAGNOSTICO)
        val revisada = solicitud.copy(estado = EstadoSolicitud.EN_REVISION)
        coEvery { api.cambiarEstadoOrden(10, EstadoBody("DIAGNOSTICO")) } returns nueva
        coEvery { api.cambiarEstadoSolicitud(20, EstadoBody("EN_REVISION")) } returns revisada
        runTest {
            val repo = TallerRepository(api)
            repo.cambiarOrden(10, EstadoOrden.DIAGNOSTICO) shouldBe nueva
            repo.cambiarSolicitud(20, EstadoSolicitud.EN_REVISION) shouldBe revisada
        }
    }
    "cotizar envia diagnostico monto y detalle al servidor" {
        val api = mockk<ApiService>()
        val body = CotizacionBody("Pantalla dañada", 25000, "Reemplazo")
        val cotizada = orden.copy(estado = EstadoOrden.COTIZADO, diagnostico = body.diagnostico, cotizacionMonto = body.cotizacionMonto, cotizacionDetalle = body.cotizacionDetalle, autorizacion = EstadoAutorizacion.PENDIENTE)
        coEvery { api.cotizarOrden(10, body) } returns cotizada
        runTest { TallerRepository(api).cotizar(10, body) shouldBe cotizada }
    }
    "un fallo de red se propaga al ViewModel" {
        val api = mockk<ApiService>()
        coEvery { api.equipos() } throws IOException("sin red")
        runTest {
            val resultado = runCatching { TallerRepository(api).equipos() }
            resultado.isFailure shouldBe true
            resultado.exceptionOrNull()?.message shouldBe "sin red"
        }
    }
})
