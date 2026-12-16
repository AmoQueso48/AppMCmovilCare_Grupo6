package com.example.mcmovilcare

import android.content.Context
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import com.example.mcmovilcare.data.PreferenciasDataStore
import com.example.mcmovilcare.model.Equipo
import com.example.mcmovilcare.model.EstadoAutorizacion
import com.example.mcmovilcare.model.EstadoOrden
import com.example.mcmovilcare.model.EstadoSolicitud
import com.example.mcmovilcare.model.OrdenDeTrabajo
import com.example.mcmovilcare.model.SolicitudDeAtencion
import com.example.mcmovilcare.model.Usuario
import io.kotest.core.spec.style.StringSpec
import io.kotest.matchers.collections.shouldContainExactly
import io.kotest.matchers.shouldBe
import io.mockk.mockk
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import java.io.File
import java.util.UUID

class PreferenciasDataStoreTest : StringSpec({

    fun crearDataStoreTemporal(): PreferenciasDataStore {
        val archivoTemp = File(
            System.getProperty("java.io.tmpdir"),
            "test_prefs_${UUID.randomUUID()}.preferences_pb"
        ).apply { deleteOnExit() }

        val fakeStore = PreferenceDataStoreFactory.create(
            produceFile = { archivoTemp }
        )
        return PreferenciasDataStore(
            context = mockk(relaxed = true),
            store = fakeStore
        )
    }

    "guardarUsuario() y obtenerUsuarioRegistrado() deben persistir y recuperar los datos del usuario" {
        runTest {
            val prefs = crearDataStoreTemporal()
            prefs.obtenerUsuarioRegistrado().first() shouldBe null

            val usuario = Usuario("Matías", "matias@correo.cl", "+56912345678", "hash123")
            prefs.guardarUsuario(usuario)

            prefs.obtenerUsuarioRegistrado().first() shouldBe usuario
        }
    }

    "guardarToken(), guardarSesion() y guardarFoto() deben guardar y eliminar cuando se pasa null" {
        runTest {
            val prefs = crearDataStoreTemporal()

            // Token
            prefs.guardarToken("jwt_token_123")
            prefs.obtenerToken().first() shouldBe "jwt_token_123"
            prefs.guardarToken(null)
            prefs.obtenerToken().first() shouldBe null

            // Sesión
            prefs.guardarSesion("matias@correo.cl")
            prefs.obtenerSesion().first() shouldBe "matias@correo.cl"
            prefs.guardarSesion(null)
            prefs.obtenerSesion().first() shouldBe null

            // Foto normalizando mayúsculas y espacios del correo
            prefs.guardarFoto("  MATIAS@Correo.CL ", "content://foto/1.jpg")
            prefs.obtenerFoto("matias@correo.cl").first() shouldBe "content://foto/1.jpg"
            prefs.guardarFoto("matias@correo.cl", null)
            prefs.obtenerFoto("matias@correo.cl").first() shouldBe null
        }
    }

    "guardarSolicitudes(), guardarOrdenes() y sembrarSiVacio() deben persistir listas sin sobrescribir datos existentes" {
        runTest {
            val prefs = crearDataStoreTemporal()

            val solicitud = SolicitudDeAtencion(
                id = 1,
                clienteCorreo = "matias@correo.cl",
                equipoId = 5,
                tipoServicio = "Mantención",
                prioridad = "Normal",
                descripcion = "Limpieza",
                estado = EstadoSolicitud.entries.first(),
                fechaCreacion = 1700000000000L
            )
            prefs.guardarSolicitudes(listOf(solicitud))
            prefs.observarSolicitudes().first() shouldContainExactly listOf(solicitud)

            val equipoInicial = Equipo(1, "matias@correo.cl", "Notebook", "Lenovo", "ThinkPad", "S1", "Cargador", 1900000000000L)
            val ordenInicial = OrdenDeTrabajo(10, 1, EstadoOrden.entries.first(), "OK", 20000, "Detalle", EstadoAutorizacion.entries.first(), null)

            // Primera siembra: debe guardar porque EQUIPOS es null
            prefs.sembrarSiVacio(listOf(equipoInicial), listOf(ordenInicial))
            prefs.observarEquipos().first() shouldContainExactly listOf(equipoInicial)
            prefs.observarOrdenes().first() shouldContainExactly listOf(ordenInicial)

            // Segunda siembra: NO debe sobrescribir porque ya existen datos
            val equipoNuevo = Equipo(2, "otro@correo.cl", "Celular", "Apple", "iPhone", "S2", "", 1900000000000L)
            prefs.sembrarSiVacio(listOf(equipoNuevo), emptyList())
            prefs.observarEquipos().first() shouldContainExactly listOf(equipoInicial)
        }
    }
    "las listas deben estar vacías al crear un DataStore nuevo" {
        runTest {
            val prefs = crearDataStoreTemporal()

            prefs.observarEquipos().first().isEmpty() shouldBe true
            prefs.observarOrdenes().first().isEmpty() shouldBe true
            prefs.observarSolicitudes().first().isEmpty() shouldBe true
        }
    }

    "guardarOrdenes() debe actualizar las órdenes almacenadas" {
        runTest {
            val prefs = crearDataStoreTemporal()

            val orden = OrdenDeTrabajo(
                10,
                1,
                EstadoOrden.entries.first(),
                "Diagnóstico inicial",
                20000,
                "Reparación",
                EstadoAutorizacion.entries.first(),
                null
            )

            prefs.guardarOrdenes(listOf(orden))

            prefs.observarOrdenes().first() shouldContainExactly
                    listOf(orden)

            val actualizada = orden.copy(
                diagnostico = "Diagnóstico actualizado"
            )

            prefs.guardarOrdenes(listOf(actualizada))

            prefs.observarOrdenes().first() shouldContainExactly
                    listOf(actualizada)

            prefs.guardarOrdenes(emptyList())

            prefs.observarOrdenes().first().isEmpty() shouldBe true
        }
    }
})