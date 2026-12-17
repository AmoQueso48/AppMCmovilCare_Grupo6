package com.example.mcmovilcare.viewmodels

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.mcmovilcare.data.PreferenciasDataStore
import com.example.mcmovilcare.data.remote.mensajeApi
import com.example.mcmovilcare.model.LoginErrores
import com.example.mcmovilcare.model.LoginUiState
import com.example.mcmovilcare.model.RegistroErrores
import com.example.mcmovilcare.model.RegistroUiState
import com.example.mcmovilcare.model.Usuario
import com.example.mcmovilcare.repository.UsuarioRepository
import com.example.mcmovilcare.model.RecuperarUiState
import com.example.mcmovilcare.model.EditarPerfilUiState
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

class UsuarioViewModel @JvmOverloads constructor(
    application: Application,
    private val repo: UsuarioRepository = UsuarioRepository(PreferenciasDataStore(application))
) : AndroidViewModel(application) {

    private val _usuarioActual = MutableStateFlow<Usuario?>(null)
    val usuarioActual: StateFlow<Usuario?> = _usuarioActual

    private val _cargando = MutableStateFlow(true)
    val cargando: StateFlow<Boolean> = _cargando

    init {
        viewModelScope.launch {
            delay(1000)
            try {
                repo.restaurarSesion()?.let { _usuarioActual.value = it }
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                _usuarioActual.value = null
            } finally {
                _cargando.value = false
            }
        }
    }

    fun cerrarSesion(onListo: () -> Unit) {
        viewModelScope.launch {
            repo.cerrarSesion()
            _usuarioActual.value = null
            onListo()
        }
    }

    private val _login = MutableStateFlow(LoginUiState())
    val login: StateFlow<LoginUiState> = _login

    fun onLoginCorreoChange(valor: String) {
        _login.update { it.copy(correo = valor, errorGeneral = null, errores = it.errores.copy(correo = null)) }
    }

    fun onLoginClaveChange(valor: String) {
        _login.update { it.copy(clave = valor, errorGeneral = null, errores = it.errores.copy(clave = null)) }
    }

    fun validarLogin(): Boolean {
        val e = _login.value
        val errores = LoginErrores(
            correo = when {
                e.correo.isBlank() -> "Campo obligatorio"
                !e.correo.contains("@") -> "Correo inválido"
                else -> null
            },
            clave = if (e.clave.isBlank()) "Ingresa tu clave" else null
        )
        val hayErrores = listOfNotNull(errores.correo, errores.clave).isNotEmpty()
        _login.update { it.copy(errores = errores) }
        return !hayErrores
    }

    fun iniciarSesion(onExito: () -> Unit) {
        if (_login.value.cargando) return
        if (!validarLogin()) return
        viewModelScope.launch {
            _login.update { it.copy(cargando = true, errorGeneral = null) }
            val e = _login.value
            val resultado = repo.login(e.correo, e.clave)
            val usuario = resultado.getOrNull()
            if (usuario == null) {
                _login.update {
                    it.copy(
                        cargando = false,
                        errorGeneral = resultado.exceptionOrNull()?.mensajeApi()
                    )
                }
            } else {
                repo.guardarSesion(usuario.correo)
                _usuarioActual.value = usuario
                _login.value = LoginUiState()
                onExito()
            }
        }
    }

    private val _registro = MutableStateFlow(RegistroUiState())
    val registro: StateFlow<RegistroUiState> = _registro

    private val _registroExitoso = MutableStateFlow(false)
    val registroExitoso: StateFlow<Boolean> = _registroExitoso

    fun onRegistroNombreChange(valor: String) {
        _registro.update { it.copy(nombre = valor, errores = it.errores.copy(nombre = null)) }
    }
    fun onRegistroCorreoChange(valor: String) {
        _registro.update { it.copy(correo = valor, errores = it.errores.copy(correo = null)) }
    }
    fun onRegistroTelefonoChange(valor: String) {
        _registro.update { it.copy(telefono = valor, errores = it.errores.copy(telefono = null)) }
    }
    fun onRegistroClaveChange(valor: String) {
        _registro.update { it.copy(clave = valor, errores = it.errores.copy(clave = null)) }
    }
    fun onRegistroRepetirClaveChange(valor: String) {
        _registro.update { it.copy(repetirClave = valor, errores = it.errores.copy(repetirClave = null)) }
    }
    fun onRegistroTerminosChange(valor: Boolean) {
        _registro.update { it.copy(aceptaTerminos = valor, errores = it.errores.copy(terminos = null)) }
    }

    fun validarRegistro(): Boolean {
        val e = _registro.value
        val digitos = e.telefono.trim().removePrefix("+")
        val errores = RegistroErrores(
            nombre = when {
                e.nombre.isBlank() -> "Campo obligatorio"
                e.nombre.trim().length < 3 -> "Ingresa al menos 3 caracteres"
                e.nombre.any { it.isDigit() } -> "El nombre no puede contener números"
                else -> null
            },
            correo = when {
                e.correo.isBlank() -> "Campo obligatorio"
                !e.correo.contains("@") || !e.correo.contains(".") -> "Correo invalido"
                else -> null
            },
            telefono = when {
                e.telefono.isBlank() -> "Campo obligatorio"
                !digitos.all { it.isDigit() } -> "Solo puede contener números"
                digitos.length !in 9..11 -> "Debe tener entre 9 y 11 dígitos"
                else -> null
            },
            clave = when {
                e.clave.isBlank() -> "Campo obligatorio"
                e.clave.length < 6 -> "Debe tener al menos 6 caracteres"
                e.clave.none { it.isDigit() } -> "Debe incluir al menos un número"
                else -> null
            },
            repetirClave = when {
                e.repetirClave.isBlank() -> "Repite tu clave"
                e.repetirClave != e.clave -> "Las claves no coinciden"
                else -> null
            },
            terminos = if (!e.aceptaTerminos) "Debes aceptar los términos" else null
        )
        val hayErrores = listOfNotNull(
            errores.nombre, errores.correo, errores.telefono,
            errores.clave, errores.repetirClave, errores.terminos
        ).isNotEmpty()
        _registro.update { it.copy(errores = errores) }
        return !hayErrores
    }

    fun registrarse(onExito: () -> Unit) {
        if (_registroExitoso.value) return
        if (!validarRegistro()) return
        viewModelScope.launch {
            val e = _registro.value
            val usuario = Usuario(e.nombre.trim(), e.correo.trim().lowercase(), e.telefono.trim(), e.clave)
            val resultado = repo.registrar(usuario)
            if (resultado.isSuccess) {
                _registroExitoso.value = true
                delay(1500)
                _registroExitoso.value = false
                _registro.value = RegistroUiState()
                onExito()
            } else {
                val mensaje = resultado.exceptionOrNull()?.mensajeApi() ?: "No se pudo registrar"
                _registro.update { it.copy(errores = it.errores.copy(correo = mensaje)) }
            }
        }
    }

    private val _recuperar = MutableStateFlow(RecuperarUiState())
    val recuperar: StateFlow<RecuperarUiState> = _recuperar

    fun abrirRecuperarClave() {
        _recuperar.value = RecuperarUiState(visible = true, correo = _login.value.correo)
    }
    fun cerrarRecuperarClave() {
        if (!_recuperar.value.cargando) _recuperar.value = RecuperarUiState()
    }
    fun onRecuperarCorreoChange(valor: String) {
        if (_recuperar.value.cargando) return
        _recuperar.update { it.copy(correo = valor, correoSolicitado = null, codigo = "", errorCorreo = null, errorCodigo = null, error = null, exito = null) }
    }
    fun onRecuperarCodigoChange(valor: String) {
        if (!_recuperar.value.cargando) _recuperar.update { it.copy(codigo = valor, errorCodigo = null, error = null) }
    }
    fun onRecuperarNuevaClaveChange(valor: String) {
        if (!_recuperar.value.cargando) _recuperar.update { it.copy(nuevaClave = valor, errorClave = null, errorRepetir = null) }
    }
    fun onRecuperarRepetirClaveChange(valor: String) {
        if (!_recuperar.value.cargando) _recuperar.update { it.copy(repetirClave = valor, errorRepetir = null) }
    }
    private fun correoValido(correo: String) =
        Regex("^[^\\s@]+@[^\\s@]+\\.[^\\s@]+$").matches(correo.trim()) && correo.trim().length <= 254

    fun solicitarCodigo() {
        val e = _recuperar.value
        if (e.cargando || e.terminado) return
        if (!correoValido(e.correo)) {
            _recuperar.update { it.copy(errorCorreo = "Correo inválido") }
            return
        }
        _recuperar.update { it.copy(cargando = true, error = null, exito = null) }
        viewModelScope.launch {
            val r = repo.solicitarRecuperacion(e.correo)
            _recuperar.update {
                it.copy(cargando = false,
                    correoSolicitado = if (r.isSuccess) e.correo.trim().lowercase() else it.correoSolicitado,
                    exito = r.getOrNull(), error = r.exceptionOrNull()?.mensajeApi())
            }
        }
    }

    fun restablecerClave() {
        val e = _recuperar.value
        if (e.cargando || e.terminado) return
        val correo = if (!correoValido(e.correo)) "Correo inválido"
            else if (e.correoSolicitado != e.correo.trim().lowercase()) "Solicita primero un código" else null
        val codigo = if (!Regex("[0-9]{6}").matches(e.codigo.trim())) "Ingresa los 6 dígitos" else null
        val clave = when {
            e.nuevaClave.length < 6 -> "Debe tener al menos 6 caracteres"
            e.nuevaClave.none { it in '0'..'9' } -> "Debe incluir un número"
            else -> null
        }
        val repetir = if (e.repetirClave.isBlank() || e.repetirClave != e.nuevaClave) "Las claves no coinciden" else null
        _recuperar.update { it.copy(errorCorreo = correo, errorCodigo = codigo, errorClave = clave, errorRepetir = repetir) }
        if (listOfNotNull(correo, codigo, clave, repetir).isNotEmpty()) return
        _recuperar.update { it.copy(cargando = true, error = null, exito = null) }
        viewModelScope.launch {
            val r = repo.recuperarClave(e.correo, e.codigo, e.nuevaClave)
            if (r.isSuccess) {
                _login.value = LoginUiState(correo = e.correo.trim())
                _recuperar.value = RecuperarUiState(visible = true, terminado = true, exito = r.getOrNull())
            } else {
                _recuperar.update { it.copy(cargando = false, error = r.exceptionOrNull()?.mensajeApi()) }
            }
        }
    }

    private val _editarPerfil = MutableStateFlow(EditarPerfilUiState())
    val editarPerfil: StateFlow<EditarPerfilUiState> = _editarPerfil

    fun abrirEditarPerfil() {
        val u = _usuarioActual.value ?: return
        _editarPerfil.value = EditarPerfilUiState(visible = true, nombre = u.nombre, telefono = u.telefono)
    }
    fun cerrarEditarPerfil() {
        if (!_editarPerfil.value.cargando) _editarPerfil.value = EditarPerfilUiState()
    }
    fun onEditarNombreChange(valor: String) {
        if (!_editarPerfil.value.cargando) _editarPerfil.update { it.copy(nombre = valor, errorNombre = null, exito = null, error = null) }
    }
    fun onEditarTelefonoChange(valor: String) {
        if (!_editarPerfil.value.cargando) _editarPerfil.update { it.copy(telefono = valor, errorTelefono = null, exito = null, error = null) }
    }
    fun guardarCambiosPerfil() {
        val e = _editarPerfil.value
        if (e.cargando || _usuarioActual.value == null) return
        val nombre = when {
            e.nombre.trim().length < 3 -> "Ingresa al menos 3 caracteres"
            e.nombre.any { it.isDigit() } -> "El nombre no puede contener números"
            else -> null
        }
        val telefono = if (!Regex("[+]?[0-9]{9,11}").matches(e.telefono.trim())) "Debe tener entre 9 y 11 dígitos" else null
        _editarPerfil.update { it.copy(errorNombre = nombre, errorTelefono = telefono, error = null, exito = null) }
        if (nombre != null || telefono != null) return
        _editarPerfil.update { it.copy(cargando = true) }
        viewModelScope.launch {
            val r = repo.actualizarPerfil(e.nombre, e.telefono)
            val u = r.getOrNull()
            if (u != null) _usuarioActual.value = u
            _editarPerfil.update { it.copy(cargando = false, error = r.exceptionOrNull()?.mensajeApi(), exito = if (u != null) "Perfil actualizado correctamente" else null) }
        }
    }
}
