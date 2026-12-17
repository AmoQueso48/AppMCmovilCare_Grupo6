package com.example.mcmovilcare.screens

import android.Manifest
import android.net.Uri
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Phone
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.mcmovilcare.navigation.Screen
import com.example.mcmovilcare.screens.components.CampoFormulario
import com.example.mcmovilcare.screens.components.ImagenInteligente
import com.example.mcmovilcare.utils.crearUriFoto
import com.example.mcmovilcare.utils.tienePermisoNotificaciones
import com.example.mcmovilcare.viewmodels.MainViewModel
import com.example.mcmovilcare.viewmodels.PerfilViewModel
import com.example.mcmovilcare.viewmodels.UsuarioViewModel

@Composable
fun PerfilTab(
    mainViewModel: MainViewModel,
    usuarioViewModel: UsuarioViewModel,
    perfilViewModel: PerfilViewModel
) {
    val context = LocalContext.current
    val usuario by usuarioViewModel.usuarioActual.collectAsState()
    val imagen by perfilViewModel.imagen.collectAsState()
    val editarPerfil by usuarioViewModel.editarPerfil.collectAsState()

    var uriTemporal by remember { mutableStateOf<Uri?>(null) }
    var mensaje by remember { mutableStateOf<String?>(null) }
    var notificacionesActivas by remember { mutableStateOf(tienePermisoNotificaciones(context)) }

    LaunchedEffect(usuario?.correo) {
        usuario?.correo?.let { perfilViewModel.cargarFoto(it) }
    }

    val galeria = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) perfilViewModel.actualizarDesdeGaleria(uri)
    }

    val camara = rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { exito ->
        val uri = uriTemporal
        if (exito && uri != null) perfilViewModel.actualizarDesdeCamara(uri)
    }

    val permisoNotificaciones = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { concedido ->
        notificacionesActivas = concedido
        mensaje = if (concedido) null else "Sin permiso no podremos avisarte de tus solicitudes y cotizaciones"
    }

    val permisoCamara = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { concedido ->
        if (concedido) {
            mensaje = null
            val uri = crearUriFoto(context)
            uriTemporal = uri
            camara.launch(uri)
        } else {
            mensaje = "Sin permiso de cámara no se puede tomar la foto"
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterVertically),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        ImagenInteligente(uri = imagen)

        Text(usuario?.nombre ?: "", style = MaterialTheme.typography.titleLarge)
        Text(usuario?.correo ?: "", style = MaterialTheme.typography.bodyMedium)
        Text("Rol: ${usuario?.rol.orEmpty()}")
        if (!usuario?.telefono.isNullOrBlank()) {
            Text(
                "Tel: ${usuario?.telefono}",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        OutlinedButton(
            modifier = Modifier.fillMaxWidth(),
            onClick = { usuarioViewModel.abrirEditarPerfil() }
        ) {
            Text("Editar datos del perfil")
        }

        Button(modifier = Modifier.fillMaxWidth(), onClick = { galeria.launch("image/*") }) {
            Text("Elegir de la galería")
        }
        Button(modifier = Modifier.fillMaxWidth(), onClick = { permisoCamara.launch(Manifest.permission.CAMERA) }) {
            Text("Tomar foto")
        }

        OutlinedButton(
            modifier = Modifier.fillMaxWidth(),
            enabled = !notificacionesActivas,
            onClick = {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    permisoNotificaciones.launch(Manifest.permission.POST_NOTIFICATIONS)
                } else {
                    notificacionesActivas = true
                }
            }
        ) { Text(if (notificacionesActivas) "Notificaciones activadas" else "Activar notificaciones") }

        mensaje?.let { Text(it, color = MaterialTheme.colorScheme.error) }

        OutlinedButton(
            modifier = Modifier.fillMaxWidth(),
            onClick = {
                perfilViewModel.limpiar()
                usuarioViewModel.cerrarSesion {
                    mainViewModel.navigateTo(Screen.Welcome, popUpTo = Screen.Home, inclusive = true)
                }
            }
        ) { Text("Cerrar sesión") }
    }

    if (editarPerfil.visible) {
        AlertDialog(
            onDismissRequest = { if (!editarPerfil.cargando) usuarioViewModel.cerrarEditarPerfil() },
            title = { Text("Editar perfil") },
            text = {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        "Correo asociado: ${usuario?.correo ?: ""}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    CampoFormulario(
                        valor = editarPerfil.nombre,
                        onCambio = usuarioViewModel::onEditarNombreChange,
                        etiqueta = "Nombre completo",
                        icono = Icons.Default.Person,
                        error = editarPerfil.errorNombre
                    )
                    CampoFormulario(
                        valor = editarPerfil.telefono,
                        onCambio = usuarioViewModel::onEditarTelefonoChange,
                        etiqueta = "Teléfono",
                        icono = Icons.Default.Phone,
                        error = editarPerfil.errorTelefono,
                        tipoTeclado = KeyboardType.Phone
                    )
                    editarPerfil.error?.let {
                        Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                    }
                    editarPerfil.exito?.let {
                        Text(it, color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.bodySmall)
                    }
                }
            },
            confirmButton = {
                TextButton(
                    enabled = !editarPerfil.cargando,
                    onClick = { usuarioViewModel.guardarCambiosPerfil() }
                ) {
                    Text(if (editarPerfil.cargando) "Guardando…" else "Guardar")
                }
            },
            dismissButton = {
                TextButton(
                    enabled = !editarPerfil.cargando,
                    onClick = { usuarioViewModel.cerrarEditarPerfil() }
                ) {
                    Text("Cancelar")
                }
            }
        )
    }
}