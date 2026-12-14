package com.example.mcmovilcare

import android.app.Application
import androidx.lifecycle.SavedStateHandle
import com.example.mcmovilcare.model.Equipo
import com.example.mcmovilcare.repository.EquipoRepository
import com.example.mcmovilcare.viewmodels.EquiposViewModel
import io.kotest.core.spec.style.StringSpec
import io.kotest.matchers.shouldBe
import io.mockk.coEvery
import io.mockk.every
import io.mockk.mockk
import io.mockk.coVerify
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain

@OptIn(ExperimentalCoroutinesApi::class)
class EquiposViewModelTest : StringSpec({

    val testDispatcher = UnconfinedTestDispatcher()

    beforeTest {
        Dispatchers.setMain(testDispatcher)
    }

    afterTest {
        Dispatchers.resetMain()
    }

    "debe conservar el equipo seleccionado tras la muerte del proceso usando SavedStateHandle" {
        runTest {
            val app = mockk<Application>(relaxed = true)
            val equipo1 = Equipo(1, "cliente@correo.cl", "Smartphone", "Samsung", "S24", "SN1", "Caja", 1900000000000L)
            val equipo2 = Equipo(2, "cliente@correo.cl", "Notebook", "Apple", "MacBook", "SN2", "Cargador", 1900000000000L)

            val mockRepo = mockk<EquipoRepository>(relaxed = true) {
                every { ordenes } returns MutableStateFlow(emptyList())
                coEvery { cargar() } returns Result.success(listOf(equipo1, equipo2))
            }

            // 1. Primera instancia del ViewModel antes de la muerte del proceso
            val savedStateHandle = SavedStateHandle()
            val viewModelAntes = EquiposViewModel(application = app, savedStateHandle = savedStateHandle, repo = mockRepo)
            viewModelAntes.cargarEquipos("cliente@correo.cl")
            viewModelAntes.seleccionarEquipo(equipo2)

            viewModelAntes.equipoSeleccionado.value shouldBe equipo2

            // 2. Simulación de muerte del proceso: se recrea el ViewModel con el estado guardado
            val estadoRestaurado = SavedStateHandle(
                mapOf(
                    "equipo_seleccionado_id" to
                            savedStateHandle.get<Int>("equipo_seleccionado_id")
                )
            )

            val repoRestaurado = mockk<EquipoRepository>(relaxed = true) {
                every { ordenes } returns MutableStateFlow(emptyList())

                coEvery { cargar() } returns
                        Result.success(listOf(equipo1, equipo2))
            }

            val viewModelDespues = EquiposViewModel(
                application = app,
                savedStateHandle = estadoRestaurado,
                repo = repoRestaurado
            )

            viewModelDespues.restaurarDatosSiHaceFalta("cliente@correo.cl")

            // 3. El equipo seleccionado sigue siendo equipo2 automáticamente
            viewModelDespues.equipoSeleccionado.value shouldBe equipo2

            coVerify(exactly = 1) {
                repoRestaurado.cargar()
            }
        }
    }
})