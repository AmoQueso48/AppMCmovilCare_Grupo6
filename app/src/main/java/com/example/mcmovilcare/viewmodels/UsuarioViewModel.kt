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
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class RecuperarClaveUiState(
    val visible: Boolean = false,
    val correo: String = "",
    val telefono: String = "",
    val nuevaClave: String = "",
    val repetirClave: String = "",
    val error: String? = null,
    val exito: String? = null,
    val cargando: Boolean = false
)

data class EditarPerfilUiState(
    val visible: Boolean = false,
    val nombre: String = "",
    val telefono: String = "",
    val error: String? = null,
    val exito: String? = null,
    val cargando: Boolean = false
)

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
            repo.restaurarSesion()?.let { _usuarioActual.value = it }
            _cargando.value = false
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

    // --- Recuperación de contraseña ---
    private val _recuperar = MutableStateFlow(RecuperarClaveUiState())
    val recuperar: StateFlow<RecuperarClaveUiState> = _recuperar

    fun abrirRecuperarClave() {
        _recuperar.value = RecuperarClaveUiState(
            visible = true,
            correo = _login.value.correo
        )
    }

    fun cerrarRecuperarClave() {
        _recuperar.value = RecuperarClaveUiState(visible = false)
    }

    fun onRecuperarCorreoChange(valor: String) {
        _recuperar.update { it.copy(correo = valor, error = null, exito = null) }
    }

    fun onRecuperarTelefonoChange(valor: String) {
        _recuperar.update { it.copy(telefono = valor, error = null, exito = null) }
    }

    fun onRecuperarNuevaClaveChange(valor: String) {
        _recuperar.update { it.copy(nuevaClave = valor, error = null, exito = null) }
    }

    fun onRecuperarRepetirClaveChange(valor: String) {
        _recuperar.update { it.copy(repetirClave = valor, error = null, exito = null) }
    }

    fun restablecerClave() {
        val r = _recuperar.value
        val errorValidacion = when {
            r.correo.isBlank() || !r.correo.contains("@") -> "Ingresa un correo válido"
            r.telefono.isBlank() -> "Ingresa el teléfono registrado"
            r.nuevaClave.length < 6 -> "La nueva clave debe tener al menos 6 caracteres"
            r.nuevaClave.none { it.isDigit() } -> "La nueva clave debe incluir al menos un número"
            r.nuevaClave != r.repetirClave -> "Las claves no coinciden"
            else -> null
        }
        if (errorValidacion != null) {
            _recuperar.update { it.copy(error = errorValidacion) }
            return
        }

        viewModelScope.launch {
            _recuperar.update { it.copy(cargando = true, error = null) }
            repo.recuperarClave(r.correo, r.telefono, r.nuevaClave)
                .onSuccess {
                    _login.update { it.copy(correo = r.correo.trim(), clave = "", errorGeneral = null) }
                    _recuperar.update {
                        it.copy(
                            cargando = false,
                            exito = "¡Contraseña actualizada! Ya puedes iniciar sesión."
                        )
                    }
                    delay(1400)
                    cerrarRecuperarClave()
                }
                .onFailure { err ->
                    _recuperar.update {
                        it.copy(
                            cargando = false,
                            error = err.message ?: "No se pudo restablecer la clave"
                        )
                    }
                }
        }
    }


    private val _editarPerfil = MutableStateFlow(EditarPerfilUiState())
    val editarPerfil: StateFlow<EditarPerfilUiState> = _editarPerfil

    fun abrirEditarPerfil() {
        val actual = _usuarioActual.value ?: return
        _editarPerfil.value = EditarPerfilUiState(
            visible = true,
            nombre = actual.nombre,
            telefono = actual.telefono
        )
    }

    fun cerrarEditarPerfil() {
        _editarPerfil.value = EditarPerfilUiState(visible = false)
    }

    fun onEditarNombreChange(valor: String) {
        _editarPerfil.update { it.copy(nombre = valor, error = null, exito = null) }
    }

    fun onEditarTelefonoChange(valor: String) {
        _editarPerfil.update { it.copy(telefono = valor, error = null, exito = null) }
    }

    fun guardarCambiosPerfil() {
        val actual = _usuarioActual.value ?: return
        val e = _editarPerfil.value
        val digitos = e.telefono.trim().removePrefix("+")

        val errorValidacion = when {
            e.nombre.isBlank() -> "El nombre es obligatorio"
            e.nombre.trim().length < 3 -> "Ingresa al menos 3 caracteres"
            e.nombre.any { it.isDigit() } -> "El nombre no puede contener números"
            e.telefono.isBlank() -> "El teléfono es obligatorio"
            !digitos.all { it.isDigit() } -> "El teléfono solo puede contener números"
            digitos.length !in 9..11 -> "El teléfono debe tener entre 9 y 11 dígitos"
            else -> null
        }

        if (errorValidacion != null) {
            _editarPerfil.update { it.copy(error = errorValidacion) }
            return
        }

        viewModelScope.launch {
            _editarPerfil.update { it.copy(cargando = true, error = null) }
            repo.actualizarPerfil(actual, e.nombre, e.telefono)
                .onSuccess { actualizado ->
                    _usuarioActual.value = actualizado
                    _editarPerfil.update {
                        it.copy(cargando = false, exito = "¡Perfil actualizado!")
                    }
                    delay(1000)
                    cerrarEditarPerfil()
                }
                .onFailure { err ->
                    _editarPerfil.update {
                        it.copy(cargando = false, error = err.message ?: "No se pudo actualizar")
                    }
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
}