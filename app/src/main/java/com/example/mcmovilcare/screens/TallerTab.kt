package com.example.mcmovilcare.screens

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.mcmovilcare.model.*
import com.example.mcmovilcare.screens.components.CampoFormulario
import com.example.mcmovilcare.screens.components.MensajeError
import com.example.mcmovilcare.viewmodels.TallerViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TallerTab(rol: String, vm: TallerViewModel) {
    val estado by vm.estado.collectAsState()
    val equipo by vm.equipo.collectAsState()
    val cotizacion by vm.cotizacion.collectAsState()
    var seccion by remember { mutableStateOf(0) }
    val secciones = if (Permisos.consultarUsuarios(rol)) listOf("Equipos", "Órdenes", "Solicitudes", "Usuarios") else listOf("Equipos", "Órdenes", "Solicitudes")
    LaunchedEffect(rol) { vm.iniciar(rol) }
    Column(Modifier.fillMaxSize().padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("Gestión del taller · ${Permisos.etiqueta(rol)}", style = MaterialTheme.typography.titleLarge)
        ScrollableTabRow(selectedTabIndex = seccion.coerceIn(secciones.indices)) {
            secciones.forEachIndexed { i, nombre -> Tab(selected = seccion == i, onClick = { seccion = i }, text = { Text(nombre) }) }
        }
        OutlinedButton(onClick = vm::refrescar, enabled = !estado.cargando) { Text("Actualizar") }
        if (estado.cargando) LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
        estado.error?.let { MensajeError(it) }
        estado.exito?.let { Text(it, color = MaterialTheme.colorScheme.primary) }
        if (seccion == 0 && Permisos.registrarEquipo(rol)) {
            Button(onClick = vm::abrirEquipo, enabled = !estado.cargando) { Text("Registrar equipo") }
        }
        LazyColumn(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            when (seccion) {
                0 -> {
                    if (estado.equipos.isEmpty()) item { Text("No hay equipos disponibles") }
                    items(estado.equipos, key = { it.id }) { e ->
                        Card(Modifier.fillMaxWidth()) {
                            Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text("${e.marca} ${e.modelo}", style = MaterialTheme.typography.titleMedium)
                                Text("#${e.id} · ${e.tipo} · ${e.serie}")
                                Text("Cliente: ${e.clienteCorreo}")
                                TextButton(enabled = !estado.cargando, onClick = { vm.crearOrden(e.id) }) { Text("Crear orden") }
                            }
                        }
                    }
                }
                1 -> {
                    if (estado.ordenes.isEmpty()) item { Text("No hay órdenes disponibles") }
                    items(estado.ordenes, key = { it.id }) { o ->
                        Card(Modifier.fillMaxWidth()) {
                            Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text("Orden #${o.id} · equipo #${o.equipoId}", style = MaterialTheme.typography.titleMedium)
                                Text(o.estado.etiqueta)
                                Text("Diagnóstico: ${o.diagnostico}")
                                Text("Monto: ${o.cotizacionMonto} · ${o.autorizacion.etiqueta}")
                                if (Permisos.reparar(rol)) {
                                    Permisos.siguienteOrden(o.estado)?.let { siguiente ->
                                        TextButton(enabled = !estado.cargando, onClick = { vm.avanzarOrden(o) }) { Text(siguiente.etiqueta) }
                                    }
                                    if (Permisos.puedeCotizar(o)) TextButton(enabled = !estado.cargando, onClick = { vm.abrirCotizacion(o) }) { Text("Cotizar") }
                                }
                            }
                        }
                    }
                }
                2 -> {
                    if (estado.solicitudes.isEmpty()) item { Text("No hay solicitudes disponibles") }
                    items(estado.solicitudes, key = { it.id }) { s ->
                        Card(Modifier.fillMaxWidth()) {
                            Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text("${s.tipoServicio} · ${s.estado.etiqueta}", style = MaterialTheme.typography.titleMedium)
                                Text(s.clienteCorreo)
                                Text(s.descripcion)
                                Permisos.estadosSolicitud(rol, s.estado).forEach { nuevo ->
                                    TextButton(enabled = !estado.cargando, onClick = { vm.cambiarSolicitud(s, nuevo) }) { Text(nuevo.etiqueta) }
                                }
                            }
                        }
                    }
                }
                3 -> if (Permisos.consultarUsuarios(rol)) {
                    if (estado.usuarios.isEmpty()) item { Text("No hay usuarios disponibles") }
                    items(estado.usuarios, key = { it.correo }) { u ->
                        Card(Modifier.fillMaxWidth()) {
                            Column(Modifier.padding(12.dp)) {
                                Text(u.nombre, style = MaterialTheme.typography.titleMedium)
                                Text(u.correo)
                                Text(Permisos.etiqueta(u.rol))
                            }
                        }
                    }
                }
            }
        }
    }
    if (equipo.visible) AlertDialog(
        onDismissRequest = vm::cerrarEquipo,
        title = { Text("Registrar equipo") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text("Clientes registrados:")
                estado.clientes.forEach { c -> TextButton(enabled = !estado.cargando, onClick = { vm.cambiarEquipo("correo", c.correo) }) { Text(c.nombre) } }
                listOf(Triple("correo", "Correo del cliente", equipo.correo), Triple("tipo", "Tipo", equipo.tipo), Triple("marca", "Marca", equipo.marca), Triple("modelo", "Modelo", equipo.modelo), Triple("serie", "Serie", equipo.serie), Triple("accesorios", "Accesorios", equipo.accesorios)).forEach { (campo, etiqueta, valor) ->
                    CampoFormulario(valor, { vm.cambiarEquipo(campo, it) }, etiqueta, Icons.Default.Edit, equipo.errores[campo])
                }
                estado.error?.let { MensajeError(it) }
            }
        },
        confirmButton = { TextButton(enabled = !estado.cargando, onClick = vm::guardarEquipo) { Text("Guardar") } },
        dismissButton = { TextButton(enabled = !estado.cargando, onClick = vm::cerrarEquipo) { Text("Cancelar") } }
    )
    if (cotizacion.ordenId != null) AlertDialog(
        onDismissRequest = vm::cerrarCotizacion,
        title = { Text("Cotizar orden #${cotizacion.ordenId}") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                CampoFormulario(cotizacion.diagnostico, { vm.cambiarCotizacion("diagnostico", it) }, "Diagnóstico", Icons.Default.Edit, cotizacion.errores["diagnostico"])
                CampoFormulario(cotizacion.monto, { vm.cambiarCotizacion("monto", it) }, "Monto", Icons.Default.Edit, cotizacion.errores["monto"], tipoTeclado = KeyboardType.Number)
                CampoFormulario(cotizacion.detalle, { vm.cambiarCotizacion("detalle", it) }, "Detalle", Icons.Default.Edit, cotizacion.errores["detalle"])
                estado.error?.let { MensajeError(it) }
            }
        },
        confirmButton = { TextButton(enabled = !estado.cargando, onClick = vm::guardarCotizacion) { Text("Enviar cotización") } },
        dismissButton = { TextButton(enabled = !estado.cargando, onClick = vm::cerrarCotizacion) { Text("Cancelar") } }
    )
}
