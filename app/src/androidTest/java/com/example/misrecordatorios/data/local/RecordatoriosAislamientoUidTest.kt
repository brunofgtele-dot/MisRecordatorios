package com.example.misrecordatorios.data.local

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Before
import org.junit.Test
import org.junit.Assert.*
import org.junit.runner.RunWith
import java.util.UUID

@RunWith(AndroidJUnit4::class)
class RecordatoriosAislamientoUidTest {

    private lateinit var databaseA: RecordatoriosDatabase
    private lateinit var databaseB: RecordatoriosDatabase

    private lateinit var daoA: RecordatorioDao
    private lateinit var daoB: RecordatorioDao

    @Before
    fun preparar() {

        val context =
            ApplicationProvider.getApplicationContext<Context>()

        val identificador = UUID.randomUUID().toString()

        databaseA = RecordatoriosDatabase.obtenerInstancia(
            context,
            "test_usuario_a_$identificador"
        )

        databaseB = RecordatoriosDatabase.obtenerInstancia(
            context,
            "test_usuario_b_$identificador"
        )

        daoA = databaseA.recordatorioDao()
        daoB = databaseB.recordatorioDao()
    }

    private fun crearEntidad(
        titulo: String
    ): RecordatorioEntity {

        return RecordatorioEntity(
            titulo = titulo,
            descripcion = "Prueba de aislamiento",
            categoria = "Personal",
            prioridad = "Alta"
        )
    }

    @Test
    fun basesDeDatosSonIndependientes() {

        assertNotSame(databaseA, databaseB)
    }

    @Test
    fun mismoUidReutilizaBaseDeDatos() {

        val context =
            ApplicationProvider.getApplicationContext<Context>()

        val uid = UUID.randomUUID().toString()

        val primera =
            RecordatoriosDatabase.obtenerInstancia(context, uid)

        val segunda =
            RecordatoriosDatabase.obtenerInstancia(context, uid)

        assertSame(primera, segunda)
    }

    @Test
    fun usuarioBNoVisualizaRegistrosDeA() = runBlocking {

        daoA.insertar(
            crearEntidad("Recordatorio privado A")
        )

        assertEquals(1, daoA.contarRecordatorios())
        assertEquals(0, daoB.contarRecordatorios())
    }

    @Test
    fun usuarioANoVisualizaRegistrosDeB() = runBlocking {

        daoB.insertar(
            crearEntidad("Recordatorio privado B")
        )

        assertEquals(0, daoA.contarRecordatorios())
        assertEquals(1, daoB.contarRecordatorios())
    }

    @Test
    fun listadosPermanecenAislados() = runBlocking {

        daoA.insertar(crearEntidad("Privado A"))
        daoB.insertar(crearEntidad("Privado B"))

        val registrosA = daoA.observarTodos().first()
        val registrosB = daoB.observarTodos().first()

        assertEquals(1, registrosA.size)
        assertEquals(1, registrosB.size)

        assertEquals("Privado A", registrosA.first().titulo)
        assertEquals("Privado B", registrosB.first().titulo)
    }

    @Test
    fun pendientesPermanecenAislados() = runBlocking {

        daoA.insertar(crearEntidad("Pendiente A"))

        assertEquals(
            1,
            daoA.obtenerPendientesSincronizacion().size
        )

        assertEquals(
            0,
            daoB.obtenerPendientesSincronizacion().size
        )
    }

    @Test
    fun eliminacionNoAfectaOtraCuenta() = runBlocking {

        val idA = daoA.insertar(
            crearEntidad("Eliminar A")
        ).toInt()

        daoB.insertar(
            crearEntidad("Conservar B")
        )

        daoA.eliminar(idA)

        assertEquals(0, daoA.contarRecordatorios())
        assertEquals(1, daoB.contarRecordatorios())
    }

    @Test
    fun uuidDeOtraCuentaNoEsAccesible() = runBlocking {

        val entidad = crearEntidad("Privado A")

        daoA.insertar(entidad)

        assertNotNull(
            daoA.obtenerPorUuid(entidad.uuid)
        )

        assertNull(
            daoB.obtenerPorUuid(entidad.uuid)
        )
    }

    @Test(expected = IllegalArgumentException::class)
    fun uidVacioEsRechazado() {

        val context =
            ApplicationProvider.getApplicationContext<Context>()

        RecordatoriosDatabase.obtenerInstancia(
            context,
            ""
        )
    }
}
