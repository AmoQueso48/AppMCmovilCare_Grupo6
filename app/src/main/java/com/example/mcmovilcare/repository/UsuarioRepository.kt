package com.example.mcmovilcare.repository

import com.example.mcmovilcare.data.PreferenciasDataStore
import com.example.mcmovilcare.data.remote.ApiService
import com.example.mcmovilcare.data.remote.LoginBody
import com.example.mcmovilcare.data.remote.RegistroBody
import com.example.mcmovilcare.data.remote.RetrofitInstance
import com.example.mcmovilcare.data.remote.SesionApi
import com.example.mcmovilcare.model.Usuario
import kotlinx.coroutines.flow.first
import com.example.mcmovilcare.data.remote.PerfilBody
import com.example.mcmovilcare.data.remote.RecuperarBody
import com.example.mcmovilcare.data.remote.RestablecerBody
import kotlinx.coroutines.CancellationException

class UsuarioRepository(
    private val prefs: PreferenciasDataStore,
    private val api: ApiService = RetrofitInstance.api
) {
    suspend fun login(correo: String, clave: String): Result<Usuario> = runCatching {
        val respuesta = api.login(LoginBody(correo.trim(), clave))
        SesionApi.token = respuesta.token
        prefs.guardarToken(respuesta.token)
        val u = respuesta.usuario
        val usuario = Usuario(u.nombre, u.correo, u.telefono, clave = "", rol = u.rol)
        prefs.guardarUsuario(usuario)
        usuario
    }

    suspend fun registrar(usuario: Usuario): Result<Unit> = runCatching {
        api.registrar(RegistroBody(usuario.nombre, usuario.correo, usuario.telefono, usuario.clave))
        Unit
    }

    suspend fun usuarioPorCorreo(correo: String): Usuario? =
        prefs.obtenerUsuarioRegistrado().first()
            ?.takeIf { it.correo.equals(correo, ignoreCase = true) }

    suspend fun restaurarSesion(): Usuario? {
        SesionApi.token = null
        val correo = prefs.obtenerSesion().first() ?: return null
        val token = prefs.obtenerToken().first()?.takeIf { it.isNotBlank() } ?: return null
        SesionApi.token = token
        return try {
            val u = api.obtenerPerfil()
            if (!u.correo.equals(correo, ignoreCase = true)) {
                prefs.guardarSesion(null)
                prefs.guardarToken(null)
                SesionApi.token = null
                null
            } else {
                val usuario = Usuario(u.nombre, u.correo, u.telefono, "", u.rol)
                prefs.guardarUsuario(usuario)
                usuario
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            SesionApi.token = null
            prefs.guardarSesion(null)
            prefs.guardarToken(null)
            null
        }
    }

    suspend fun guardarSesion(correo: String?) = prefs.guardarSesion(correo)

    suspend fun cerrarSesion() {

        try {
            if (SesionApi.token != null) {
                api.cerrarSesion()
            }
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
        }

        prefs.guardarSesion(null)
        prefs.guardarToken(null)
        SesionApi.token = null
    }

    suspend fun actualizarPerfil(nuevoNombre: String, nuevoTelefono: String): Result<Usuario> = runCatching {
        val respuesta = api.actualizarPerfil(
            PerfilBody(
                nombre = nuevoNombre.trim(),
                telefono = nuevoTelefono.trim()
            )
        )

        val actualizado = Usuario(
            nombre = respuesta.nombre,
            correo = respuesta.correo,
            telefono = respuesta.telefono,
            clave = "",
            rol = respuesta.rol)

        prefs.guardarUsuario(actualizado)
        actualizado
    }

    suspend fun solicitarRecuperacion(correo: String): Result<String> = runCatching {
        val respuesta = api.solicitarRecuperacion(
            RecuperarBody(correo.trim().lowercase())
        )
        respuesta.mensaje
    }

    suspend fun recuperarClave(correo: String, codigo: String, nuevaClave: String): Result<String> = runCatching {
        val respuesta = api.restablecerClave(
            RestablecerBody(
                correo = correo.trim().lowercase(),
                codigo = codigo.trim(),
                nuevaClave = nuevaClave
            )
        )

        respuesta.mensaje
    }
}