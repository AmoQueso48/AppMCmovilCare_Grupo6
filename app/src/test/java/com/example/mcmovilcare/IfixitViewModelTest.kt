package com.example.mcmovilcare

import com.example.mcmovilcare.data.remote.IfixitGuia
import com.example.mcmovilcare.repository.IfixitRepository
import com.example.mcmovilcare.viewmodels.IfixitViewModel
import io.kotest.core.spec.style.StringSpec
import io.kotest.matchers.collections.shouldContainExactly
import io.kotest.matchers.shouldBe
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import retrofit2.HttpException
import java.io.IOException


@OptIn(ExperimentalCoroutinesApi::class)
class IfixitViewModelTest : StringSpec({

    val testDispatcher = UnconfinedTestDispatcher()

    beforeTest {
        Dispatchers.setMain(testDispatcher)
    }

    afterTest {
        Dispatchers.resetMain()
    }

    "buscar() no debe consultar el repositorio si la consulta está vacía o en blanco" {
        val mockRepo = mockk<IfixitRepository>(relaxed = true)
        val viewModel = IfixitViewModel(repo = mockRepo)

        viewModel.buscar("   ")

        viewModel.estado.value.cargando shouldBe false
        viewModel.estado.value.consultado shouldBe false
        coVerify(exactly = 0) { mockRepo.buscarGuias(any()) }
    }

    "buscar() debe actualizar estado con las guías y consultado=true cuando el repositorio responde con éxito" {
        val fakeGuia = mockk<IfixitGuia>(relaxed = true)
        val mockRepo = mockk<IfixitRepository> {
            coEvery { buscarGuias("iPhone 13 batería") } returns listOf(fakeGuia)
        }
        val viewModel = IfixitViewModel(repo = mockRepo)

        runTest {
            viewModel.buscar("iPhone 13 batería")

            viewModel.estado.value.consulta shouldBe "iPhone 13 batería"
            viewModel.estado.value.cargando shouldBe false
            viewModel.estado.value.consultado shouldBe true
            viewModel.estado.value.error shouldBe null
            viewModel.estado.value.guias shouldContainExactly listOf(fakeGuia)
        }
    }

    "buscar() debe mostrar mensaje específico ante error HTTP 429 y error genérico ante fallo de red" {
        val http429 = mockk<HttpException> {
            every { code() } returns 429
        }
        val mockRepo = mockk<IfixitRepository> {
            coEvery { buscarGuias("Samsung") } throws http429
            coEvery { buscarGuias("Xiaomi") } throws IOException("Sin conexión")
        }
        val viewModel = IfixitViewModel(repo = mockRepo)

        runTest {
            // Caso 429
            viewModel.buscar("Samsung")
            viewModel.estado.value.cargando shouldBe false
            viewModel.estado.value.error shouldBe "iFixit alcanzó su límite de consultas. Inténtalo más tarde."

            // Caso error genérico de red
            viewModel.buscar("Xiaomi")
            viewModel.estado.value.cargando shouldBe false
            viewModel.estado.value.error shouldBe "No se pudieron consultar las guías de iFixit. Revisa Internet e inténtalo de nuevo."
        }
    }
    "buscar() debe retornar una lista vacía si no existen guías" {
        val mockRepo = mockk<IfixitRepository> {
            coEvery {
                buscarGuias("Equipo desconocido")
            } returns emptyList()
        }

        val viewModel = IfixitViewModel(repo = mockRepo)

        runTest {
            viewModel.buscar("Equipo desconocido")

            viewModel.estado.value.guias.isEmpty() shouldBe true
            viewModel.estado.value.consultado shouldBe true
            viewModel.estado.value.cargando shouldBe false
            viewModel.estado.value.error shouldBe null
        }
    }

    "buscar() debe mostrar un error de autorización ante HTTP 401" {
        val http401 = mockk<HttpException> {
            every { code() } returns 401
        }

        val mockRepo = mockk<IfixitRepository> {
            coEvery { buscarGuias("Samsung") } throws http401
        }

        val viewModel = IfixitViewModel(repo = mockRepo)

        runTest {
            viewModel.buscar("Samsung")

            viewModel.estado.value.cargando shouldBe false
            viewModel.estado.value.consultado shouldBe false
            viewModel.estado.value.error shouldBe
                    "iFixit requiere autorización o una clave de API."
        }
    }

    "buscar() debe mostrar un error de autorización ante HTTP 403" {
        val http403 = mockk<HttpException> {
            every { code() } returns 403
        }

        val mockRepo = mockk<IfixitRepository> {
            coEvery { buscarGuias("Samsung") } throws http403
        }

        val viewModel = IfixitViewModel(repo = mockRepo)

        runTest {
            viewModel.buscar("Samsung")

            viewModel.estado.value.cargando shouldBe false
            viewModel.estado.value.error shouldBe
                    "iFixit requiere autorización o una clave de API."
        }
    }

    "buscar() debe limpiar el error anterior al realizar una consulta exitosa" {
        val fakeGuia = mockk<IfixitGuia>(relaxed = true)

        val mockRepo = mockk<IfixitRepository> {
            coEvery { buscarGuias("Samsung") } throws
                    IOException("Sin conexión")

            coEvery { buscarGuias("iPhone") } returns
                    listOf(fakeGuia)
        }

        val viewModel = IfixitViewModel(repo = mockRepo)

        runTest {
            viewModel.buscar("Samsung")

            viewModel.estado.value.error shouldBe
                    "No se pudieron consultar las guías de iFixit. Revisa Internet e inténtalo de nuevo."

            viewModel.buscar("iPhone")

            viewModel.estado.value.error shouldBe null
            viewModel.estado.value.consultado shouldBe true
            viewModel.estado.value.cargando shouldBe false
            viewModel.estado.value.guias shouldContainExactly
                    listOf(fakeGuia)
        }
    }
    "buscar() debe ignorar otra consulta mientras está cargando" {
        val respuesta = CompletableDeferred<List<IfixitGuia>>()

        val mockRepo = mockk<IfixitRepository> {
            coEvery { buscarGuias("Samsung") } coAnswers {
                respuesta.await()
            }
        }

        val viewModel = IfixitViewModel(repo = mockRepo)

        runTest {
            viewModel.buscar("Samsung")

            viewModel.estado.value.cargando shouldBe true

            viewModel.buscar("iPhone")

            coVerify(exactly = 0) {
                mockRepo.buscarGuias("iPhone")
            }

            respuesta.complete(emptyList())

            viewModel.estado.value.cargando shouldBe false
            viewModel.estado.value.consultado shouldBe true
        }
    }
})