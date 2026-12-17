package com.example.mcmovilcare

import android.app.Application
import androidx.lifecycle.SavedStateHandle
import com.example.mcmovilcare.model.*
import com.example.mcmovilcare.repository.EquipoRepository
import com.example.mcmovilcare.viewmodels.EquiposViewModel
import io.kotest.core.spec.style.StringSpec
import io.kotest.matchers.shouldBe
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import java.io.IOException

@OptIn(ExperimentalCoroutinesApi::class)
class EquiposAutorizacionTest : StringSpec({
    beforeTest { Dispatchers.setMain(UnconfinedTestDispatcher()) }
    afterTest { Dispatchers.resetMain() }
    val equipo = Equipo(1, "cliente@correo.cl", "Notebook", "Marca", "Modelo", "S1", "", 1000L)
    val orden = OrdenDeTrabajo(10, 1, EstadoOrden.COTIZADO, "Pantalla", 25000, "Reparación", EstadoAutorizacion.PENDIENTE)
    "rechazar cotizacion exige un motivo de al menos diez caracteres" {
        val repo = mockk<EquipoRepository> { every { ordenes } returns MutableStateFlow(listOf(orden)) }
        val vm = EquiposViewModel(mockk<Application>(relaxed = true), SavedStateHandle(), repo)
        vm.seleccionarOrden(orden)
        vm.ordenSeleccionadaId.value shouldBe 10
        vm.rechazarCotizacion(10)
        vm.autorizacion.value.errores.motivo shouldBe "Indica el motivo del rechazo"
        vm.onMotivoChange("Corto")
        vm.rechazarCotizacion(10)
        vm.autorizacion.value.errores.motivo shouldBe "El motivo debe tener al menos 10 caracteres"
        coVerify(exactly = 0) { repo.responderAutorizacion(any(), any(), any()) }
        vm.onMotivoChange("No puedo pagar este monto")
        vm.validarMotivo() shouldBe true
        vm.autorizacion.value.errores.motivo shouldBe null
    }
    "fallos de autorizacion muestran el error y no muestran exito" {
        val repo = mockk<EquipoRepository> { every { ordenes } returns MutableStateFlow(listOf(orden)) }
        coEvery { repo.responderAutorizacion(any(), any(), any()) } returns Result.failure(IOException("sin red"))
        val vm = EquiposViewModel(mockk<Application>(relaxed = true), SavedStateHandle(), repo)
        runTest {
            vm.aprobarCotizacion(10)
            vm.error.value shouldBe "No se pudo conectar con el servidor. ¿Está encendida la API?"
            vm.mensajeExito.value shouldBe false
            vm.onMotivoChange("No puedo pagar este monto")
            vm.rechazarCotizacion(10)
            coVerify { repo.responderAutorizacion(10, true, "") }
            coVerify { repo.responderAutorizacion(10, false, "No puedo pagar este monto") }
            vm.mensajeExito.value shouldBe false
        }
    }
    "cargar equipos informa errores y limpiar seleccion elimina los identificadores" {
        val repo = mockk<EquipoRepository> { every { ordenes } returns MutableStateFlow(listOf(orden)) }
        coEvery { repo.cargar() } returns Result.failure(IOException("sin red"))
        val vm = EquiposViewModel(mockk<Application>(relaxed = true), SavedStateHandle(), repo)
        runTest {
            vm.cargarEquipos(equipo.clienteCorreo)
            vm.error.value shouldBe "No se pudo conectar con el servidor. ¿Está encendida la API?"
            vm.cargando.value shouldBe false
            vm.seleccionarEquipo(equipo)
            vm.seleccionarOrden(orden)
            vm.limpiarSeleccion()
            vm.ordenSeleccionadaId.value shouldBe null
            vm.equipoSeleccionado.value shouldBe null
            vm.equipos.value shouldBe emptyList<Equipo>()
            vm.error.value shouldBe null
        }
    }
})
