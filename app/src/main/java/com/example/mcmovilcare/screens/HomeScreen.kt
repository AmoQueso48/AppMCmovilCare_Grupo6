package com.example.mcmovilcare.screens

import androidx.compose.animation.Crossfade
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.Person
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.mcmovilcare.model.Permisos
import com.example.mcmovilcare.viewmodels.TallerViewModel
import com.example.mcmovilcare.viewmodels.EquiposViewModel
import com.example.mcmovilcare.viewmodels.MainViewModel
import com.example.mcmovilcare.viewmodels.PerfilViewModel
import com.example.mcmovilcare.viewmodels.SolicitudViewModel
import com.example.mcmovilcare.viewmodels.UsuarioViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(
    mainViewModel: MainViewModel,
    usuarioViewModel: UsuarioViewModel,
    equiposViewModel: EquiposViewModel,
    solicitudViewModel: SolicitudViewModel,
    perfilViewModel: PerfilViewModel
) {
    val usuario by usuarioViewModel.usuarioActual.collectAsState()
    val u = usuario ?: return
    val trabajador = Permisos.esTrabajador(u.rol)
    if (u.rol != "cliente" && !trabajador) {
        PerfilTab(mainViewModel, usuarioViewModel, perfilViewModel)
        return
    }
    var pestana by rememberSaveable(u.correo, u.rol) { mutableStateOf(0) }
    if (trabajador) {
        val taller: TallerViewModel = viewModel(key = "taller-${u.correo}-${u.rol}")
        val actual = pestana.coerceIn(0, 1)
        Scaffold(
            topBar = { TopAppBar(title = { Text(Permisos.etiqueta(u.rol)) }) },
            bottomBar = {
                NavigationBar {
                    listOf("Taller" to Icons.Default.Build, "Perfil" to Icons.Default.Person).forEachIndexed { i, (titulo, icono) ->
                        NavigationBarItem(selected = actual == i, onClick = { pestana = i }, icon = { Icon(icono, contentDescription = titulo) }, label = { Text(titulo) })
                    }
                }
            }
        ) { padding ->
            Box(Modifier.padding(padding)) {
                if (actual == 0) TallerTab(u.rol, taller)
                else PerfilTab(mainViewModel, usuarioViewModel, perfilViewModel)
            }
        }
        return
    }

    val destinos = listOf(
        "Equipos" to Icons.Default.Build,
        "Solicitudes" to Icons.Default.Email,
        "Perfil" to Icons.Default.Person
    )

    Scaffold(
        topBar = { TopAppBar(title = { Text(destinos[pestana.coerceIn(destinos.indices)].first) }) },
        bottomBar = {
            NavigationBar {
                destinos.forEachIndexed { indice, (titulo, icono) ->
                    NavigationBarItem(
                        selected = pestana == indice,
                        onClick = { pestana = indice },
                        icon = { Icon(icono, contentDescription = titulo) },
                        label = { Text(titulo) }
                    )
                }
            }
        }
    ) { padding ->
        Box(modifier = Modifier.padding(padding)) {
            Crossfade(targetState = pestana, label = "pestanas") { destino ->
                when (destino) {
                    0 -> EquiposTab(mainViewModel, usuarioViewModel, equiposViewModel)
                    1 -> SolicitudesTab(mainViewModel, usuarioViewModel, solicitudViewModel)
                    else -> PerfilTab(mainViewModel, usuarioViewModel, perfilViewModel)
                }
            }
        }
    }
}
