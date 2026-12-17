package com.example.mcmovilcare.viewmodels

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.mcmovilcare.data.remote.*
import com.example.mcmovilcare.model.*
import com.example.mcmovilcare.repository.TallerRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

class TallerViewModel @JvmOverloads constructor(private val repo: TallerRepository = TallerRepository()) : ViewModel() {
    private val _estado = MutableStateFlow(TallerUiState())
    val estado: StateFlow<TallerUiState> = _estado
    private val _equipo = MutableStateFlow(EquipoForm())
    val equipo: StateFlow<EquipoForm> = _equipo
    private val _cotizacion = MutableStateFlow(CotizacionForm())
    val cotizacion: StateFlow<CotizacionForm> = _cotizacion
    private var rol = ""

    fun iniciar(nuevoRol: String) {
        rol = nuevoRol
        refrescar()
    }
    private suspend fun cargar() {
        val equipos = repo.equipos()
        val ordenes = repo.ordenes()
        val solicitudes = repo.solicitudes()
        val clientes = if (Permisos.registrarEquipo(rol)) repo.clientes() else emptyList()
        val usuarios = if (Permisos.consultarUsuarios(rol)) repo.usuarios() else emptyList()
        _estado.update { it.copy(equipos = equipos, ordenes = ordenes, solicitudes = solicitudes, clientes = clientes, usuarios = usuarios) }
    }
    private fun ejecutar(mensaje: String? = null, accion: suspend () -> Unit) {
        if (_estado.value.cargando || !Permisos.esTrabajador(rol)) return
        _estado.update { it.copy(cargando = true, error = null, exito = null) }
        viewModelScope.launch {
            try {
                accion()
                _estado.update { it.copy(exito = mensaje) }
                cargar()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _estado.update { it.copy(error = e.mensajeApi()) }
            } finally {
                _estado.update { it.copy(cargando = false) }
            }
        }
    }
    fun refrescar() = ejecutar { }
    fun abrirEquipo() { if (Permisos.registrarEquipo(rol)) _equipo.value = EquipoForm(visible = true) }
    fun cerrarEquipo() { if (!_estado.value.cargando) _equipo.value = EquipoForm() }
    fun cambiarEquipo(campo: String, valor: String) {
        if (_estado.value.cargando) return
        _equipo.update { e ->
            val nuevo = when (campo) {
                "correo" -> e.copy(correo = valor)
                "tipo" -> e.copy(tipo = valor)
                "marca" -> e.copy(marca = valor)
                "modelo" -> e.copy(modelo = valor)
                "serie" -> e.copy(serie = valor)
                "accesorios" -> e.copy(accesorios = valor)
                else -> e
            }
            nuevo.copy(errores = nuevo.errores - campo)
        }
    }
    fun guardarEquipo() {
        if (!Permisos.registrarEquipo(rol)) return
        val e = _equipo.value
        val correo = e.correo.trim().lowercase()
        val errores = mutableMapOf<String, String>()
        if (_estado.value.clientes.none { it.correo == correo }) errores["correo"] = "Selecciona un correo de cliente válido"
        mapOf("tipo" to e.tipo, "marca" to e.marca, "modelo" to e.modelo, "serie" to e.serie).forEach { (campo, valor) ->
            if (valor.isBlank()) errores[campo] = "Campo obligatorio"
        }
        _equipo.update { it.copy(errores = errores) }
        if (errores.isNotEmpty()) return
        ejecutar("Equipo registrado") {
            repo.registrarEquipo(EquipoBody(correo, e.tipo.trim(), e.marca.trim(), e.modelo.trim(), e.serie.trim(), e.accesorios.trim()))
            _equipo.value = EquipoForm()
        }
    }
    fun crearOrden(id: Int) = ejecutar("Orden creada") { repo.crearOrden(id) }
    fun avanzarOrden(o: OrdenDeTrabajo) {
        if (!Permisos.reparar(rol)) return
        val siguiente = Permisos.siguienteOrden(o.estado) ?: return
        ejecutar("Estado actualizado") { repo.cambiarOrden(o.id, siguiente) }
    }
    fun abrirCotizacion(o: OrdenDeTrabajo) {
        if (Permisos.reparar(rol) && Permisos.puedeCotizar(o)) _cotizacion.value = CotizacionForm(o.id, o.diagnostico, o.cotizacionMonto.takeIf { it > 0 }?.toString().orEmpty(), o.cotizacionDetalle)
    }
    fun cerrarCotizacion() { if (!_estado.value.cargando) _cotizacion.value = CotizacionForm() }
    fun cambiarCotizacion(campo: String, valor: String) {
        if (_estado.value.cargando) return
        _cotizacion.update { c ->
            val nuevo = when (campo) {
                "diagnostico" -> c.copy(diagnostico = valor)
                "monto" -> c.copy(monto = valor)
                "detalle" -> c.copy(detalle = valor)
                else -> c
            }
            nuevo.copy(errores = nuevo.errores - campo)
        }
    }
    fun guardarCotizacion() {
        if (!Permisos.reparar(rol)) return
        val c = _cotizacion.value
        val id = c.ordenId ?: return
        val errores = mutableMapOf<String, String>()
        val monto = c.monto.trim().toIntOrNull()
        if (c.diagnostico.isBlank()) errores["diagnostico"] = "Campo obligatorio"
        if (monto == null || monto <= 0) errores["monto"] = "Ingresa un entero mayor a cero"
        if (c.detalle.isBlank()) errores["detalle"] = "Campo obligatorio"
        _cotizacion.update { it.copy(errores = errores) }
        if (errores.isNotEmpty() || monto == null) return
        ejecutar("Cotización enviada") {
            repo.cotizar(id, CotizacionBody(c.diagnostico.trim(), monto, c.detalle.trim()))
            _cotizacion.value = CotizacionForm()
        }
    }
    fun cambiarSolicitud(s: SolicitudDeAtencion, nuevo: EstadoSolicitud) {
        if (nuevo !in Permisos.estadosSolicitud(rol, s.estado)) return
        ejecutar("Solicitud actualizada") { repo.cambiarSolicitud(s.id, nuevo) }
    }
}
