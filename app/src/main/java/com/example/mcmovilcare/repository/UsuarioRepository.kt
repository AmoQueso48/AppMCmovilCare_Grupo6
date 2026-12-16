package com.example.mcmovilcare.repository

import com.example.mcmovilcare.data.PreferenciasDataStore
import com.example.mcmovilcare.data.remote.ApiService
import com.example.mcmovilcare.data.remote.LoginBody
import com.example.mcmovilcare.data.remote.RegistroBody
import com.example.mcmovilcare.data.remote.RetrofitInstance
import com.example.mcmovilcare.data.remote.SesionApi
import com.example.mcmovilcare.model.Usuario
import com.example.mcmovilcare.utils.ClaveSegura
import kotlinx.coroutines.flow.first

class UsuarioRepository(
    private val prefs: PreferenciasDataStore,
    private val api: ApiService = RetrofitInstance.api
) {
    suspend fun login(correo: String, clave: String): Result<Usuario> = runCatching {
        val correoLimpio = correo.trim()
        val guardado = usuarioPorCorreo(correoLimpio)


        if (guardado != null && guardado.clave.contains(":") && ClaveSegura.verificar(clave, guardado.clave)) {
            return@runCatching guardado
        }

        val respuesta = api.login(LoginBody(correoLimpio, clave))
        SesionApi.token = respuesta.token
        prefs.guardarToken(respuesta.token)
        val u = respuesta.usuario
        val usuario = Usuario(u.nombre, u.correo, u.telefono, clave = ClaveSegura.crear(clave))
        prefs.guardarUsuario(usuario)
        usuario
    }

    suspend fun registrar(usuario: Usuario): Result<Unit> = runCatching {
        api.registrar(RegistroBody(usuario.nombre, usuario.correo, usuario.telefono, usuario.clave))
        // Respaldamos los datos del usuario localmente con clave hasheada para permitir recuperación
        val usuarioConHash = usuario.copy(clave = ClaveSegura.crear(usuario.clave))
        prefs.guardarUsuario(usuarioConHash)
    }

    suspend fun recuperarClave(correo: String, telefono: String, nuevaClave: String): Result<Unit> = runCatching {
        val registrado = prefs.obtenerUsuarioRegistrado().first()
            ?: throw IllegalStateException("No hay ninguna cuenta registrada en este dispositivo")

        if (!registrado.correo.equals(correo.trim(), ignoreCase = true)) {
            throw IllegalArgumentException("El correo no coincide con la cuenta registrada")
        }

        val telIngresado = telefono.trim().removePrefix("+")
        val telRegistrado = registrado.telefono.trim().removePrefix("+")
        if (telIngresado != telRegistrado) {
            throw IllegalArgumentException("El teléfono de verificación no coincide")
        }

        val actualizado = registrado.copy(clave = ClaveSegura.crear(nuevaClave))
        prefs.guardarUsuario(actualizado)
    }

    suspend fun usuarioPorCorreo(correo: String): Usuario? =
        prefs.obtenerUsuarioRegistrado().first()
            ?.takeIf { it.correo.equals(correo, ignoreCase = true) }

    suspend fun restaurarSesion(): Usuario? {
        val correo = prefs.obtenerSesion().first() ?: return null
        SesionApi.token = prefs.obtenerToken().first()
        return usuarioPorCorreo(correo)
    }

    suspend fun guardarSesion(correo: String?) = prefs.guardarSesion(correo)

    suspend fun cerrarSesion() {
        prefs.guardarSesion(null)
        prefs.guardarToken(null)
        SesionApi.token = null
    }

    suspend fun actualizarPerfil(actual: Usuario, nuevoNombre: String, nuevoTelefono: String): Result<Usuario> = runCatching {
        val guardado = prefs.obtenerUsuarioRegistrado().first()
        val clavePreservada = guardado?.clave?.takeIf { it.isNotBlank() } ?: actual.clave
        val actualizado = actual.copy(
            nombre = nuevoNombre.trim(),
            telefono = nuevoTelefono.trim(),
            clave = clavePreservada
        )
        prefs.guardarUsuario(actualizado)
        actualizado
    }
}