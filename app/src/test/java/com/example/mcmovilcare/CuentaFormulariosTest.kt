package com.example.mcmovilcare

import android.app.Application
import com.example.mcmovilcare.model.Usuario
import com.example.mcmovilcare.model.EditarPerfilUiState
import com.example.mcmovilcare.model.RecuperarUiState
import com.example.mcmovilcare.repository.UsuarioRepository
import com.example.mcmovilcare.viewmodels.UsuarioViewModel
import io.kotest.core.spec.style.StringSpec
import io.kotest.matchers.shouldBe
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.mockk
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import java.io.IOException

private class EscenarioFormularios {
    val usuario = Usuario("Nombre Original", "cliente@correo.cl", "123456789", "", "tecnico")
    val repo = mockk<UsuarioRepository>()
    init { coEvery { repo.restaurarSesion() } returns usuario }
    val vm = UsuarioViewModel(mockk<Application>(relaxed = true), repo)
    fun llenarRecuperacion() {
        vm.onRecuperarCodigoChange("123456")
        vm.onRecuperarNuevaClaveChange("Clave123")
        vm.onRecuperarRepetirClaveChange("Clave123")
    }
}

@OptIn(ExperimentalCoroutinesApi::class)
private fun probarCuenta(bloque: suspend TestScope.() -> Unit) = runTest {
    Dispatchers.setMain(StandardTestDispatcher(testScheduler))
    try { bloque() } finally { Dispatchers.resetMain() }
}

@OptIn(ExperimentalCoroutinesApi::class)
class CuentaFormulariosTest : StringSpec({
    "perfil precarga datos y rechaza nombre y telefono invalidos" {
        probarCuenta {
            val e = EscenarioFormularios()
            advanceUntilIdle()
            e.vm.abrirEditarPerfil()
            e.vm.editarPerfil.value.nombre shouldBe e.usuario.nombre
            e.vm.editarPerfil.value.telefono shouldBe e.usuario.telefono
            e.vm.onEditarNombreChange("A")
            e.vm.onEditarTelefonoChange("123")
            e.vm.guardarCambiosPerfil()
            e.vm.editarPerfil.value.errorNombre shouldBe "Ingresa al menos 3 caracteres"
            e.vm.editarPerfil.value.errorTelefono shouldBe "Debe tener entre 9 y 11 dígitos"
            e.vm.onEditarNombreChange("Nombre 2")
            e.vm.guardarCambiosPerfil()
            e.vm.editarPerfil.value.errorNombre shouldBe "El nombre no puede contener números"
            coVerify(exactly = 0) { e.repo.actualizarPerfil(any(), any()) }
            e.vm.cerrarEditarPerfil()
            e.vm.editarPerfil.value shouldBe EditarPerfilUiState()
        }
    }
    "editar perfil actualiza el usuario visible conservando su rol" {
        probarCuenta {
            val e = EscenarioFormularios()
            val actualizado = e.usuario.copy(nombre = "Nombre Nuevo", telefono = "+56912345678")
            coEvery { e.repo.actualizarPerfil(actualizado.nombre, actualizado.telefono) } returns Result.success(actualizado)
            advanceUntilIdle()
            e.vm.abrirEditarPerfil()
            e.vm.onEditarNombreChange(actualizado.nombre)
            e.vm.onEditarTelefonoChange(actualizado.telefono)
            e.vm.guardarCambiosPerfil()
            advanceUntilIdle()
            e.vm.usuarioActual.value shouldBe actualizado
            e.vm.editarPerfil.value.exito shouldBe "Perfil actualizado correctamente"
            e.vm.editarPerfil.value.cargando shouldBe false
        }
    }
    "si el servidor rechaza el perfil se conserva el usuario anterior" {
        probarCuenta {
            val e = EscenarioFormularios()
            coEvery { e.repo.actualizarPerfil(any(), any()) } returns Result.failure(IOException("sin red"))
            advanceUntilIdle()
            e.vm.abrirEditarPerfil()
            e.vm.onEditarNombreChange("Nombre Nuevo")
            e.vm.guardarCambiosPerfil()
            advanceUntilIdle()
            e.vm.usuarioActual.value shouldBe e.usuario
            e.vm.editarPerfil.value.error shouldBe "No se pudo conectar con el servidor. ¿Está encendida la API?"
            e.vm.editarPerfil.value.exito shouldBe null
        }
    }
    "recuperacion completa solicita codigo y restablece clave" {
        probarCuenta {
            val e = EscenarioFormularios()
            val correo = "cliente@correo.cl"
            coEvery { e.repo.solicitarRecuperacion(correo) } returns Result.success("Código solicitado")
            coEvery { e.repo.recuperarClave(correo, "123456", "Clave123") } returns Result.success("Contraseña actualizada")
            advanceUntilIdle()
            e.vm.abrirRecuperarClave()
            e.vm.onRecuperarCorreoChange(correo)
            e.vm.solicitarCodigo()
            advanceUntilIdle()
            e.vm.recuperar.value.correoSolicitado shouldBe correo
            e.llenarRecuperacion()
            e.vm.restablecerClave()
            advanceUntilIdle()
            e.vm.recuperar.value.terminado shouldBe true
            e.vm.recuperar.value.exito shouldBe "Contraseña actualizada"
            e.vm.login.value.correo shouldBe correo
            e.vm.cerrarRecuperarClave()
            e.vm.recuperar.value shouldBe RecuperarUiState()
        }
    }
    "recuperacion requiere codigo solicitado y contrasenas coincidentes" {
        probarCuenta {
            val e = EscenarioFormularios()
            advanceUntilIdle()
            e.vm.abrirRecuperarClave()
            e.vm.onRecuperarCorreoChange("cliente@correo.cl")
            e.llenarRecuperacion()
            e.vm.onRecuperarNuevaClaveChange("SinNumero")
            e.vm.restablecerClave()
            e.vm.recuperar.value.errorCorreo shouldBe "Solicita primero un código"
            e.vm.recuperar.value.errorClave shouldBe "Debe incluir un número"
            e.vm.recuperar.value.errorRepetir shouldBe "Las claves no coinciden"
            coVerify(exactly = 0) { e.repo.recuperarClave(any(), any(), any()) }
        }
    }
    "si cambia el correo se invalida la solicitud anterior" {
        probarCuenta {
            val e = EscenarioFormularios()
            coEvery { e.repo.solicitarRecuperacion(any()) } returns Result.success("Código solicitado")
            advanceUntilIdle()
            e.vm.abrirRecuperarClave()
            e.vm.onRecuperarCorreoChange("cliente@correo.cl")
            e.vm.solicitarCodigo()
            advanceUntilIdle()
            e.llenarRecuperacion()
            e.vm.onRecuperarCorreoChange("otro@correo.cl")
            e.vm.recuperar.value.codigo shouldBe ""
            e.vm.recuperar.value.correoSolicitado shouldBe null
            e.vm.restablecerClave()
            e.vm.recuperar.value.errorCorreo shouldBe "Solicita primero un código"
            coVerify(exactly = 0) { e.repo.recuperarClave(any(), any(), any()) }
        }
    }
    "fallos de recuperacion permiten reintentar sin marcar exito" {
        probarCuenta {
            val e = EscenarioFormularios()
            coEvery { e.repo.solicitarRecuperacion(any()) } returns Result.failure(IOException("sin red"))
            advanceUntilIdle()
            e.vm.abrirRecuperarClave()
            e.vm.onRecuperarCorreoChange("cliente@correo.cl")
            e.vm.solicitarCodigo()
            advanceUntilIdle()
            e.vm.recuperar.value.error shouldBe "No se pudo conectar con el servidor. ¿Está encendida la API?"
            e.vm.recuperar.value.cargando shouldBe false
            e.vm.recuperar.value.correoSolicitado shouldBe null
            coEvery { e.repo.solicitarRecuperacion(any()) } returns Result.success("Código solicitado")
            coEvery { e.repo.recuperarClave(any(), any(), any()) } returns Result.failure(IllegalArgumentException("Código inválido"))
            e.vm.solicitarCodigo()
            advanceUntilIdle()
            e.llenarRecuperacion()
            e.vm.restablecerClave()
            advanceUntilIdle()
            e.vm.recuperar.value.error shouldBe "Código inválido"
            e.vm.recuperar.value.terminado shouldBe false
            e.vm.recuperar.value.cargando shouldBe false
        }
    }
})
