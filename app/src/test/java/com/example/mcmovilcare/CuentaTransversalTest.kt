package com.example.mcmovilcare

import android.app.Application
import com.example.mcmovilcare.data.PreferenciasDataStore
import com.example.mcmovilcare.data.remote.*
import com.example.mcmovilcare.model.Usuario
import com.example.mcmovilcare.repository.UsuarioRepository
import com.example.mcmovilcare.viewmodels.UsuarioViewModel
import io.kotest.core.spec.style.StringSpec
import io.kotest.matchers.shouldBe
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import java.io.IOException

@OptIn(ExperimentalCoroutinesApi::class)
class CuentaTransversalTest : StringSpec({
    beforeTest { Dispatchers.setMain(UnconfinedTestDispatcher()); SesionApi.token = null }
    afterTest { Dispatchers.resetMain(); SesionApi.token = null }

    "el perfil confirmado por el servidor conserva el rol y se guarda en DataStore" {
        val prefs = mockk<PreferenciasDataStore>(relaxed = true)
        val api = mockk<ApiService>()
        coEvery { api.actualizarPerfil(PerfilBody("Nuevo nombre", "+56912345678")) } returns UsuarioDto("Nuevo nombre", "tecnico@correo.cl", "+56912345678", "tecnico")
        val repo = UsuarioRepository(prefs, api)
        runTest {
            val usuario = Usuario("Nuevo nombre", "tecnico@correo.cl", "+56912345678", "", "tecnico")
            repo.actualizarPerfil(" Nuevo nombre ", " +56912345678 ").getOrNull() shouldBe usuario
            coVerify { prefs.guardarUsuario(usuario) }
        }
    }
    "si falla el perfil remoto no se actualiza DataStore" {
        val prefs = mockk<PreferenciasDataStore>(relaxed = true)
        val api = mockk<ApiService>()
        coEvery { api.actualizarPerfil(any()) } throws IOException("sin red")
        runTest {
            UsuarioRepository(prefs, api).actualizarPerfil("Nombre", "123456789").isFailure shouldBe true
            coVerify(exactly = 0) { prefs.guardarUsuario(any()) }
        }
    }
    "la recuperación envía el correo normalizado y la clave al servidor" {
        val prefs = mockk<PreferenciasDataStore>(relaxed = true)
        val api = mockk<ApiService>()
        coEvery { api.solicitarRecuperacion(RecuperarBody("cafe@correo.cl")) } returns MensajeRespuesta("Código solicitado")
        coEvery { api.restablecerClave(RestablecerBody("cafe@correo.cl", "123456", "clave123")) } returns MensajeRespuesta("Contraseña actualizada")
        val repo = UsuarioRepository(prefs, api)
        runTest {
            repo.solicitarRecuperacion(" CAFE@CORREO.CL ").getOrNull() shouldBe "Código solicitado"
            repo.recuperarClave(" CAFE@CORREO.CL ", " 123456 ", "clave123").getOrNull() shouldBe "Contraseña actualizada"
            coVerify(exactly = 0) { prefs.guardarUsuario(any()) }
        }
    }
    "si la sesión restaurada no se puede verificar no se concede acceso" {
        val prefs = mockk<PreferenciasDataStore>(relaxed = true) {
            every { obtenerSesion() } returns flowOf<String?>("cafe@correo.cl")
            every { obtenerToken() } returns flowOf<String?>("token-antiguo")
        }
        val api = mockk<ApiService>()
        coEvery { api.obtenerPerfil() } throws IOException("sin red")
        runTest {
            UsuarioRepository(prefs, api).restaurarSesion() shouldBe null
            SesionApi.token shouldBe null
            coVerify { prefs.guardarSesion(null) }
            coVerify { prefs.guardarToken(null) }
        }
    }
    "la recuperación marca los campos inválidos sin llamar al servidor" {
        val repo = mockk<UsuarioRepository>(relaxed = true)
        coEvery { repo.restaurarSesion() } returns null
        val vm = UsuarioViewModel(mockk<Application>(relaxed = true), repo)
        vm.abrirRecuperarClave()
        vm.onRecuperarCorreoChange("incorrecto")
        vm.solicitarCodigo()
        vm.restablecerClave()
        vm.recuperar.value.errorCorreo shouldBe "Correo inválido"
        vm.recuperar.value.errorCodigo shouldBe "Ingresa los 6 dígitos"
        vm.recuperar.value.errorClave shouldBe "Debe tener al menos 6 caracteres"
        coVerify(exactly = 0) { repo.solicitarRecuperacion(any()) }
        coVerify(exactly = 0) { repo.recuperarClave(any(), any(), any()) }
    }
})
