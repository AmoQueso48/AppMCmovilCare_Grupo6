package com.example.mcmovilcare.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.mcmovilcare.model.Equipo
import com.example.mcmovilcare.model.EstadoAutorizacion
import com.example.mcmovilcare.model.EstadoOrden
import com.example.mcmovilcare.model.EstadoSolicitud
import com.example.mcmovilcare.model.OrdenDeTrabajo
import com.example.mcmovilcare.model.SolicitudDeAtencion
import com.example.mcmovilcare.model.Usuario
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map

val Context.dataStore by preferencesDataStore(name = "preferencias_Mcmovil")

class PreferenciasDataStore(
    private val context: Context,
    private val store: DataStore<Preferences> = context.dataStore
) {
    private val NOMBRE = stringPreferencesKey("usuario_nombre")
    private val CORREO = stringPreferencesKey("usuario_correo")
    private val TELEFONO = stringPreferencesKey("usuario_telefono")
    private val CLAVE = stringPreferencesKey("usuario_clave")
    private val SESION = stringPreferencesKey("sesion_correo")
    private val ROL = stringPreferencesKey("usuario_rol")

    private val TOKEN = stringPreferencesKey("sesion_token")

    private val SOLICITUDES = stringPreferencesKey("solicitudes_json")

    private val EQUIPOS = stringPreferencesKey("equipos_json")

    private val ORDENES = stringPreferencesKey("ordenes_json")
    private fun claveFoto(correo: String) =
        stringPreferencesKey("foto_" + correo.trim().lowercase())

    suspend fun guardarUsuario(usuario: Usuario) {
        store.edit { p ->
            p[NOMBRE] = usuario.nombre
            p[CORREO] = usuario.correo
            p[TELEFONO] = usuario.telefono
            p[CLAVE] = usuario.clave
            p[ROL] = usuario.rol
        }
    }

    fun obtenerUsuarioRegistrado(): Flow<Usuario?> =
        store.data.map { p ->
            val correo = p[CORREO] ?: return@map null
            Usuario(p[NOMBRE] ?: "", correo, p[TELEFONO] ?: "", p[CLAVE] ?: "", p[ROL] ?: "cliente")
        }

    suspend fun guardarToken(token: String?) {
        store.edit { p ->
            if (token == null) p.remove(TOKEN) else p[TOKEN] = token
        }
    }

    fun obtenerToken(): Flow<String?> = store.data.map { it[TOKEN] }

    suspend fun guardarSesion(correo: String?) {
        store.edit { p ->
            if (correo == null) p.remove(SESION) else p[SESION] = correo
        }
    }

    fun obtenerSesion(): Flow<String?> = store.data.map { it[SESION] }

    suspend fun guardarFoto(correo: String, uri: String?) {
        val clave = claveFoto(correo)
        store.edit { p ->
            if (uri == null) p.remove(clave) else p[clave] = uri
        }
    }

    fun observarEquipos(): Flow<List<Equipo>> =
        store.data.map { jsonAEquipos(it[EQUIPOS]) }.distinctUntilChanged()

    fun observarOrdenes(): Flow<List<OrdenDeTrabajo>> =
        store.data.map { jsonAOrdenes(it[ORDENES]) }.distinctUntilChanged()

    fun obtenerFoto(correo: String): Flow<String?> {
        val clave = claveFoto(correo)
        return store.data.map { it[clave] }
    }

    fun observarSolicitudes(): Flow<List<SolicitudDeAtencion>> =
        store.data.map { jsonASolicitudes(it[SOLICITUDES]) }.distinctUntilChanged()

    suspend fun guardarSolicitudes(lista: List<SolicitudDeAtencion>) {
        store.edit { p -> p[SOLICITUDES] = solicitudesAJson(lista) }
    }

    suspend fun guardarOrdenes(lista: List<OrdenDeTrabajo>) {
        store.edit { p -> p[ORDENES] = ordenesAJson(lista) }
    }

    suspend fun sembrarSiVacio(equipos: List<Equipo>, ordenes: List<OrdenDeTrabajo>) {
        store.edit { p ->
            if (p[EQUIPOS] == null) {
                p[EQUIPOS] = equiposAJson(equipos)
                p[ORDENES] = ordenesAJson(ordenes)
            }
        }
    }
}