package com.example.mcmovilcare.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.mcmovilcare.navigation.Screen
import com.example.mcmovilcare.screens.components.BotonConLoader
import com.example.mcmovilcare.screens.components.CampoFormulario
import com.example.mcmovilcare.viewmodels.MainViewModel
import com.example.mcmovilcare.viewmodels.UsuarioViewModel

@Composable
fun LoginScreen(mainViewModel: MainViewModel, usuarioViewModel: UsuarioViewModel) {
    val estado by usuarioViewModel.login.collectAsState()
    val recuperar by usuarioViewModel.recuperar.collectAsState()
    val usuario by usuarioViewModel.usuarioActual.collectAsState()
    val cargando by usuarioViewModel.cargando.collectAsState()

    LaunchedEffect(cargando) {
        if (!cargando && usuario != null) {
            mainViewModel.navigateTo(Screen.Home, popUpTo = Screen.Welcome, inclusive = true)
        }
    }

    if (cargando) {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            CircularProgressIndicator()
        }
        return
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterVertically),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text("Iniciar sesión", style = MaterialTheme.typography.headlineMedium)

        CampoFormulario(
            valor = estado.correo,
            onCambio = usuarioViewModel::onLoginCorreoChange,
            etiqueta = "Correo electrónico",
            icono = Icons.Default.Email,
            error = estado.errores.correo,
            tipoTeclado = KeyboardType.Email
        )
        CampoFormulario(
            valor = estado.clave,
            onCambio = usuarioViewModel::onLoginClaveChange,
            etiqueta = "Clave",
            icono = Icons.Default.Lock,
            error = estado.errores.clave,
            esClave = true
        )

        AnimatedVisibility(visible = estado.errorGeneral != null) {
            Text(estado.errorGeneral ?: "", color = MaterialTheme.colorScheme.error)
        }

        BotonConLoader(
            modifier = Modifier.fillMaxWidth(),
            texto = "Ingresar",
            textoCargando = "Validando…",
            cargando = estado.cargando,
            onClick = {
                usuarioViewModel.iniciarSesion {
                    mainViewModel.navigateTo(Screen.Home, popUpTo = Screen.Welcome, inclusive = true)
                }
            }
        )

        TextButton(enabled = !estado.cargando, onClick = { usuarioViewModel.abrirRecuperarClave() }) {
            Text("¿Olvidaste tu contraseña?")
        }

        TextButton(onClick = { mainViewModel.navigateTo(Screen.Registro) }) {
            Text("Crear cuenta")
        }
    }

    if (recuperar.visible) {
        AlertDialog(
            onDismissRequest = { if (!recuperar.cargando) usuarioViewModel.cerrarRecuperarClave() },
            title = { Text("Recuperar contraseña") },
            text = {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (!recuperar.terminado) {
                    Text(
                        "Solicita un código para tu correo. En esta versión académica el operador del taller te entregará el código de prueba.",
                        style = MaterialTheme.typography.bodySmall
                    )
                    CampoFormulario(
                        valor = recuperar.correo,
                        onCambio = usuarioViewModel::onRecuperarCorreoChange,
                        etiqueta = "Correo registrado",
                        icono = Icons.Default.Email,
                        error = recuperar.errorCorreo,
                        tipoTeclado = KeyboardType.Email
                    )
                    TextButton(enabled = !recuperar.cargando, onClick = usuarioViewModel::solicitarCodigo) {
                        Text("Solicitar código")
                    }
                    CampoFormulario(
                        valor = recuperar.codigo,
                        onCambio = usuarioViewModel::onRecuperarCodigoChange,
                        etiqueta = "Código de 6 dígitos",
                        icono = Icons.Default.Edit,
                        error = recuperar.errorCodigo,
                        tipoTeclado = KeyboardType.Number
                    )
                    CampoFormulario(
                        valor = recuperar.nuevaClave,
                        onCambio = usuarioViewModel::onRecuperarNuevaClaveChange,
                        etiqueta = "Nueva clave",
                        icono = Icons.Default.Lock,
                        error = recuperar.errorClave,
                        esClave = true
                    )
                    CampoFormulario(
                        valor = recuperar.repetirClave,
                        onCambio = usuarioViewModel::onRecuperarRepetirClaveChange,
                        etiqueta = "Repetir nueva clave",
                        icono = Icons.Default.Lock,
                        error = recuperar.errorRepetir,
                        esClave = true
                    )
                    }
                    recuperar.error?.let {
                        Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                    }
                    recuperar.exito?.let {
                        Text(it, color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.bodySmall)
                    }
                }
            },
            confirmButton = {
                TextButton(
                    enabled = !recuperar.cargando,
                    onClick = { if (recuperar.terminado) usuarioViewModel.cerrarRecuperarClave() else usuarioViewModel.restablecerClave() }
                ) {
                    Text(if (recuperar.terminado) "Volver al inicio de sesión" else if (recuperar.cargando) "Guardando…" else "Restablecer")
                }
            },
            dismissButton = {
                TextButton(
                    enabled = !recuperar.cargando,
                    onClick = { usuarioViewModel.cerrarRecuperarClave() }
                ) {
                    Text("Cancelar")
                }
            }
        )
    }
}