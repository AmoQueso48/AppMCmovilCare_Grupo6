package com.example.mcmovilcare

import com.example.mcmovilcare.data.remote.*
import com.example.mcmovilcare.model.*
import com.example.mcmovilcare.repository.SolicitudRepository
import io.kotest.core.spec.style.StringSpec
import io.kotest.matchers.shouldBe
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.mockk
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import retrofit2.Response
import java.io.IOException

class SolicitudCrudTest : StringSpec({
    val original = SolicitudDeAtencion(1, "cliente@correo.cl", 10, "Reparación", "Normal", "Pantalla dañada", fechaCreacion = 100L)
    "crear solicitud agrega el resultado remoto al listado" {
        val api = mockk<ApiService>()
        val body = SolicitudBody(10, original.tipoServicio, original.prioridad, original.descripcion)
        coEvery { api.crearSolicitud(body) } returns original
        runTest {
            val repo = SolicitudRepository(api)
            repo.crear(original.copy(id = 0)).getOrNull() shouldBe original
            repo.solicitudesDe(original.clienteCorreo).first() shouldBe listOf(original)
            coVerify(exactly = 1) { api.crearSolicitud(body) }
        }
    }
    "crear sin equipo falla sin llamar la API" {
        val api = mockk<ApiService>()
        runTest {
            SolicitudRepository(api).crear(original.copy(equipoId = null)).isFailure shouldBe true
            coVerify(exactly = 0) { api.crearSolicitud(any()) }
        }
    }
    "cancelar y eliminar modifican solo la solicitud correspondiente" {
        val api = mockk<ApiService>()
        val otra = original.copy(id = 2, fechaCreacion = 200L)
        val cancelada = original.copy(estado = EstadoSolicitud.CANCELADA)
        coEvery { api.solicitudes() } returns listOf(original, otra)
        coEvery { api.cambiarEstadoSolicitud(1, EstadoBody("CANCELADA")) } returns cancelada
        coEvery { api.eliminarSolicitud(1) } returns Response.success<Unit>(204, null)
        runTest {
            val repo = SolicitudRepository(api)
            repo.refrescar().isSuccess shouldBe true
            repo.solicitudesDe("CLIENTE@CORREO.CL").first() shouldBe listOf(otra, original)
            repo.cancelar(1).isSuccess shouldBe true
            repo.solicitudesDe(original.clienteCorreo).first() shouldBe listOf(otra, cancelada)
            repo.eliminar(1).isSuccess shouldBe true
            repo.solicitudesDe(original.clienteCorreo).first() shouldBe listOf(otra)
        }
    }
    "fallo de eliminacion o refresco conserva los datos anteriores" {
        val api = mockk<ApiService>()
        coEvery { api.solicitudes() } returns listOf(original)
        coEvery { api.eliminarSolicitud(1) } throws IOException("sin red")
        runTest {
            val repo = SolicitudRepository(api)
            repo.refrescar().isSuccess shouldBe true
            repo.eliminar(1).isFailure shouldBe true
            coEvery { api.solicitudes() } throws IOException("sin red")
            repo.refrescar().isFailure shouldBe true
            repo.solicitudesDe(original.clienteCorreo).first() shouldBe listOf(original)
        }
    }
})
