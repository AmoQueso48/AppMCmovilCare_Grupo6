package com.example.mcmovilcare

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.foundation.layout.Box
import androidx.compose.ui.Alignment
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Modifier
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.example.mcmovilcare.navigation.NavigationEvent
import com.example.mcmovilcare.navigation.Screen
import com.example.mcmovilcare.screens.DetalleEquipoScreen
import com.example.mcmovilcare.screens.HomeScreen
import com.example.mcmovilcare.screens.LoginScreen
import com.example.mcmovilcare.screens.NuevaSolicitudScreen
import com.example.mcmovilcare.screens.OrdenScreen
import com.example.mcmovilcare.screens.RegistroScreen
import com.example.mcmovilcare.screens.WelcomeScreen
import com.example.mcmovilcare.viewmodels.EquiposViewModel
import com.example.mcmovilcare.viewmodels.MainViewModel
import com.example.mcmovilcare.viewmodels.PerfilViewModel
import com.example.mcmovilcare.viewmodels.SolicitudViewModel
import com.example.mcmovilcare.viewmodels.UsuarioViewModel
import kotlinx.coroutines.flow.collectLatest
import com.example.mcmovilcare.ui.theme.MCmovilCareTheme
import com.example.mcmovilcare.utils.crearCanalNotificaciones
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.navigation.compose.currentBackStackEntryAsState

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        crearCanalNotificaciones(this)
        setContent {
            MCmovilCareTheme {
                Surface(modifier = Modifier.fillMaxSize()) {
                    val mainViewModel: MainViewModel = viewModel()
                    val usuarioViewModel: UsuarioViewModel = viewModel()
                    val equiposViewModel: EquiposViewModel = viewModel()
                    val solicitudViewModel: SolicitudViewModel = viewModel()
                    val perfilViewModel: PerfilViewModel = viewModel()
                    val navController = rememberNavController()

                    val usuario by usuarioViewModel.usuarioActual.collectAsState()
                    val cargandoSesion by usuarioViewModel.cargando.collectAsState()

                    val entradaActual by navController.currentBackStackEntryAsState()
                    val rutaActual = entradaActual?.destination?.route

                    LaunchedEffect(usuario?.correo, usuario?.rol, cargandoSesion, rutaActual) {
                        if (!cargandoSesion) {
                            if (usuario == null) {
                                equiposViewModel.limpiarSeleccion()

                                if (rutaActual == Screen.Home.route ||
                                    rutaActual == Screen.NuevaSolicitud.route ||
                                    rutaActual == Screen.DetalleEquipo.route ||
                                    rutaActual == Screen.Orden.route) {
                                    mainViewModel.navigateTo(
                                        Screen.Welcome,
                                        popUpTo = Screen.Home,
                                        inclusive = true
                                    )
                                }
                            } else if (usuario?.rol != "cliente" && rutaActual in listOf(Screen.DetalleEquipo.route, Screen.Orden.route, Screen.NuevaSolicitud.route)) {
                                mainViewModel.navigateTo(Screen.Home, popUpTo = Screen.Home, inclusive = true)
                            } else if (rutaActual == Screen.DetalleEquipo.route ||
                                rutaActual == Screen.Orden.route) {
                                usuario?.correo?.let {
                                    equiposViewModel.restaurarDatosSiHaceFalta(it)
                                }
                            }
                        }
                    }

                    LaunchedEffect(Unit) {
                        mainViewModel.navigationEvents.collectLatest { event ->
                            when (event) {
                                is NavigationEvent.NavigateTo -> {
                                    navController.navigate(event.route.route) {
                                        event.popupToRoute?.let { popRoute ->
                                            popUpTo(popRoute.route) { inclusive = event.inclusive }
                                        }
                                        launchSingleTop = event.singleTop
                                        restoreState = true
                                    }
                                }
                                is NavigationEvent.PopBackStack -> navController.popBackStack()
                                is NavigationEvent.NavigateUp -> navController.navigateUp()
                            }
                        }
                    }

                    Scaffold(modifier = Modifier.fillMaxSize()) { innerPadding ->
                        Box(Modifier.fillMaxSize()) {
                        NavHost(
                            navController = navController,
                            startDestination = Screen.Welcome.route,
                            modifier = Modifier.padding(innerPadding),
                            enterTransition = {
                                slideInHorizontally(animationSpec = tween(350)) { ancho -> ancho / 3 } +
                                        fadeIn(animationSpec = tween(350))
                            },
                            exitTransition = {
                                slideOutHorizontally(animationSpec = tween(350)) { ancho -> -ancho / 3 } +
                                        fadeOut(animationSpec = tween(250))
                            },
                            popEnterTransition = {
                                slideInHorizontally(animationSpec = tween(350)) { ancho -> -ancho / 3 } +
                                        fadeIn(animationSpec = tween(350))
                            },
                            popExitTransition = {
                                slideOutHorizontally(animationSpec = tween(350)) { ancho -> ancho / 3 } +
                                        fadeOut(animationSpec = tween(250))
                            }
                        ) {
                            composable(Screen.Welcome.route) { WelcomeScreen(mainViewModel) }
                            composable(Screen.Login.route) { LoginScreen(mainViewModel, usuarioViewModel) }
                            composable(Screen.Registro.route) { RegistroScreen(mainViewModel, usuarioViewModel) }
                            composable(Screen.Home.route) {
                                if (usuario != null && !cargandoSesion) HomeScreen(mainViewModel, usuarioViewModel, equiposViewModel, solicitudViewModel, perfilViewModel)
                            }
                            composable(Screen.DetalleEquipo.route) { if (usuario?.rol == "cliente" && !cargandoSesion) DetalleEquipoScreen(mainViewModel, equiposViewModel) }
                            composable(Screen.Orden.route) { if (usuario?.rol == "cliente" && !cargandoSesion) OrdenScreen(mainViewModel, equiposViewModel) }
                            composable(Screen.NuevaSolicitud.route) {
                                if (usuario?.rol == "cliente" && !cargandoSesion) NuevaSolicitudScreen(mainViewModel, usuarioViewModel, equiposViewModel, solicitudViewModel)
                            }
                        }
                        if (cargandoSesion && rutaActual in listOf(Screen.Home.route, Screen.DetalleEquipo.route, Screen.Orden.route, Screen.NuevaSolicitud.route)) {
                            CircularProgressIndicator(modifier = Modifier.align(Alignment.Center))
                        }
                        }
                    }
                }
            }
        }
    }
}
