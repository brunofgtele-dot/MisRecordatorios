package com.example.misrecordatorios.data.sync

import androidx.room.Room
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.example.misrecordatorios.data.local.RecordatorioDao
import com.example.misrecordatorios.data.local.RecordatorioEntity
import com.example.misrecordatorios.data.local.RecordatoriosDatabase
import com.example.misrecordatorios.data.remote.FirestoreRemoteDataSource
import com.example.misrecordatorios.data.remote.ResultadoRemoto
import com.example.misrecordatorios.data.remote.toDto
import com.google.firebase.FirebaseApp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withTimeout
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.Assert.*
import org.junit.runner.RunWith
import java.util.UUID

@RunWith(AndroidJUnit4::class)
class FirestoreSyncManagerIntegrationTest {

    private lateinit var app: FirebaseApp
    private lateinit var auth: FirebaseAuth
    private lateinit var firestore: FirebaseFirestore
    private lateinit var database: RecordatoriosDatabase
    private lateinit var dao: RecordatorioDao
    private lateinit var remoto: FirestoreRemoteDataSource
    private lateinit var syncManager: RecordatoriosSyncManager
    private lateinit var uid: String

    private val registrosDePrueba = mutableSetOf<String>()

    @Before
    fun prepararPrueba() {
        runBlocking {
            withTimeout(60000L) {

                val argumentos =
                    InstrumentationRegistry.getArguments()

                val correo = requireNotNull(
                    argumentos.getString("correoA")
                )

                val password = requireNotNull(
                    argumentos.getString("passwordA")
                )

                val contexto =
                    InstrumentationRegistry
                        .getInstrumentation()
                        .targetContext

                app = FirebaseApp.initializeApp(
                    contexto,
                    FirebaseApp.getInstance().options,
                    "SyncIntegration-${UUID.randomUUID()}"
                )

                auth = FirebaseAuth.getInstance(app)
                firestore = FirebaseFirestore.getInstance(app)

                val sesion =
                    auth.signInWithEmailAndPassword(
                        correo,
                        password
                    ).await()

                uid = requireNotNull(sesion.user).uid

                database = Room.inMemoryDatabaseBuilder(
                    contexto,
                    RecordatoriosDatabase::class.java
                ).build()

                dao = database.recordatorioDao()

                remoto = FirestoreRemoteDataSource(
                    uid = uid,
                    firestore = firestore,
                    auth = auth
                )

                syncManager = RecordatoriosSyncManager(
                    database = database,
                    remoteDataSource = remoto
                )

                registrosDePrueba.clear()
            }
        }
    }

    @After
    fun limpiarPrueba() {

        try {
            runBlocking {
                withTimeout(60000L) {

                    if (
                        ::firestore.isInitialized &&
                        ::uid.isInitialized
                    ) {

                        for (uuid in registrosDePrueba) {

                            firestore.collection("users")
                                .document(uid)
                                .collection("reminders")
                                .document(uuid)
                                .delete()
                                .await()
                        }
                    }
                }
            }
        } finally {

            try {

                if (::database.isInitialized) {
                    database.close()
                }

                if (::firestore.isInitialized) {
                    runBlocking {
                        withTimeout(15000L) {
                            firestore.terminate().await()
                        }
                    }
                }

            } finally {

                if (::auth.isInitialized) {
                    auth.signOut()
                }

                if (::app.isInitialized) {
                    app.delete()
                }

                registrosDePrueba.clear()
            }
        }
    }

    private fun crearRecordatorio(
        titulo: String = "Prueba Sync Firestore"
    ): RecordatorioEntity {

        val uuid = UUID.randomUUID().toString()
        val ahora = System.currentTimeMillis()

        registrosDePrueba.add(uuid)

        return RecordatorioEntity(
            id = 0,
            uuid = uuid,
            titulo = titulo,
            descripcion = "Prueba automatizada Room Firestore",
            categoria = "Estudios",
            prioridad = "Alta",
            estado = "Pendiente",
            ubicacion = null,
            fechaAviso = null,
            fechaCreacion = ahora,
            fechaModificacion = ahora,
            estadoSincronizacion = "PENDIENTE",
            revision = 1L,
            eliminado = false
        )
    }

    private fun <T> exigirExitoRemoto(
        resultado: ResultadoRemoto<T>
    ): T {

        if (resultado !is ResultadoRemoto.Exito) {
            throw AssertionError(
                "Operacion remota fallida: $resultado"
            )
        }

        assertEquals(200, resultado.codigoHttp)

        return resultado.datos
    }

    private suspend fun sincronizarCorrectamente():
            ResultadoSincronizacion {

        val resultado = syncManager.sincronizar()

        assertTrue(
            "Sincronizacion inesperada: $resultado",
            resultado is ResultadoSincronizacion.Exito ||
                    resultado is ResultadoSincronizacion.SinCambios
        )

        return resultado
    }

    private suspend fun obtenerLocal(
        uuid: String
    ): RecordatorioEntity {

        return requireNotNull(
            dao.obtenerPorUuid(uuid)
        ) {
            "Registro local no encontrado: $uuid"
        }
    }

    private suspend fun obtenerRemoto(
        uuid: String
    ): RecordatorioEntity {

        return exigirExitoRemoto(
            remoto.obtenerPorUuid(uuid)
        )
    }

    private suspend fun insertarLocal(
        registro: RecordatorioEntity
    ): RecordatorioEntity {

        dao.insertar(registro)

        return obtenerLocal(registro.uuid)
    }

    private suspend fun verificarSincronizado(
        uuid: String
    ) {

        val local = obtenerLocal(uuid)
        val registroRemoto = obtenerRemoto(uuid)

        assertEquals(
            "SINCRONIZADO",
            local.estadoSincronizacion
        )

        assertEquals(
            local.toDto(),
            registroRemoto.toDto()
        )

        assertFalse(
            dao.obtenerPendientesSincronizacion()
                .any { it.uuid == uuid }
        )
    }

    // PR-01: CREACION LOCAL

    @Test
    fun sincronizarCreacionLocal() {
        runBlocking {

            val original = crearRecordatorio()

            insertarLocal(original)

            assertEquals(
                "PENDIENTE",
                obtenerLocal(original.uuid)
                    .estadoSincronizacion
            )

            sincronizarCorrectamente()

            verificarSincronizado(original.uuid)

            assertEquals(
                1L,
                obtenerRemoto(original.uuid).revision
            )
        }
    }

    // PR-02: ACTUALIZACION LOCAL

    @Test
    fun sincronizarActualizacionLocal() {
        runBlocking {

            val original = crearRecordatorio()

            insertarLocal(original)

            sincronizarCorrectamente()

            val local = obtenerLocal(original.uuid)

            assertEquals(
                1,
                dao.actualizarDatos(
                    id = local.id,
                    titulo = "Actualizado desde Room",
                    descripcion = "Nueva descripcion",
                    categoria = "Trabajo",
                    prioridad = "Media"
                )
            )

            assertEquals(
                2L,
                obtenerLocal(original.uuid).revision
            )

            sincronizarCorrectamente()

            verificarSincronizado(original.uuid)

            val confirmado = obtenerRemoto(original.uuid)

            assertEquals(
                "Actualizado desde Room",
                confirmado.titulo
            )

            assertEquals(2L, confirmado.revision)

            assertEquals(
                original.fechaCreacion,
                confirmado.fechaCreacion
            )
        }
    }

    // PR-03: RECUPERACION REMOTA

    @Test
    fun recuperarRegistroRemotoEnRoom() {
        runBlocking {

            val original = crearRecordatorio()

            exigirExitoRemoto(
                remoto.guardarRecordatorio(original)
            )

            assertNull(
                dao.obtenerPorUuid(original.uuid)
            )

            sincronizarCorrectamente()

            verificarSincronizado(original.uuid)

            assertTrue(
                obtenerLocal(original.uuid).id > 0
            )
        }
    }

    // PR-04: ACTUALIZACION DESDE FIRESTORE

    @Test
    fun actualizarRoomDesdeFirestore() {
        runBlocking {

            val original = crearRecordatorio()

            exigirExitoRemoto(
                remoto.guardarRecordatorio(original)
            )

            sincronizarCorrectamente()

            val idLocal =
                obtenerLocal(original.uuid).id

            val actualizado = original.copy(
                titulo = "Actualizado desde Firestore",
                prioridad = "Baja",
                revision = 2L,
                fechaModificacion = System.currentTimeMillis()
            )

            exigirExitoRemoto(
                remoto.guardarRecordatorio(actualizado)
            )

            sincronizarCorrectamente()

            val local = obtenerLocal(original.uuid)

            assertEquals(idLocal, local.id)
            assertEquals(2L, local.revision)
            assertEquals(actualizado.titulo, local.titulo)

            verificarSincronizado(original.uuid)
        }
    }

    // PR-05: ELIMINACION LOGICA LOCAL

    @Test
    fun sincronizarEliminacionLocal() {
        runBlocking {

            val original = crearRecordatorio()

            insertarLocal(original)

            sincronizarCorrectamente()

            val local = obtenerLocal(original.uuid)

            assertEquals(
                1,
                dao.eliminar(local.id)
            )

            assertTrue(
                obtenerLocal(original.uuid).eliminado
            )

            sincronizarCorrectamente()

            verificarSincronizado(original.uuid)

            val confirmado =
                obtenerRemoto(original.uuid)

            assertTrue(confirmado.eliminado)
            assertEquals(2L, confirmado.revision)

            assertFalse(
                dao.observarTodos().first()
                    .any { it.uuid == original.uuid }
            )
        }
    }

    // PR-06: SINCRONIZACION SIN DUPLICADOS

    @Test
    fun sincronizarRepetidamenteSinDuplicados() {
        runBlocking {

            val original = crearRecordatorio()

            insertarLocal(original)

            sincronizarCorrectamente()

            val cantidadInicial =
                dao.contarRegistrosTotales()

            repeat(3) {

                sincronizarCorrectamente()

                assertEquals(
                    cantidadInicial,
                    dao.contarRegistrosTotales()
                )

                verificarSincronizado(original.uuid)
            }

            val registros = exigirExitoRemoto(
                remoto.obtenerRecordatorios()
            )

            assertEquals(
                1,
                registros.count {
                    it.uuid == original.uuid
                }
            )

            assertEquals(
                1,
                dao.observarTodos().first().count {
                    it.uuid == original.uuid
                }
            )
        }
    }

    // PR-07: PROTEGER CAMBIOS LOCALES NO CONFIRMADOS

    @Test
    fun protegerCambiosLocalesPendientes() {
        runBlocking {

            val original = crearRecordatorio()

            exigirExitoRemoto(
                remoto.guardarRecordatorio(original)
            )

            sincronizarCorrectamente()

            val local = obtenerLocal(original.uuid)

            val cambioLocal = local.copy(
                titulo = "Cambio local protegido",
                revision = 2L,
                fechaModificacion = System.currentTimeMillis(),
                estadoSincronizacion = "ERROR"
            )

            assertEquals(
                1,
                dao.actualizar(cambioLocal)
            )

            val cambioRemoto = original.copy(
                titulo = "Cambio remoto diferente",
                revision = 3L,
                fechaModificacion = System.currentTimeMillis()
            )

            exigirExitoRemoto(
                remoto.guardarRecordatorio(cambioRemoto)
            )

            val resultado = syncManager.sincronizar(
                reintentarErrores = false
            )

            assertTrue(
                "Error inesperado: $resultado",
                resultado !is ResultadoSincronizacion.Error
            )

            val conservado = obtenerLocal(original.uuid)

            assertEquals(cambioLocal.titulo, conservado.titulo)
            assertEquals(2L, conservado.revision)
            assertEquals("ERROR", conservado.estadoSincronizacion)

            assertEquals(
                3L,
                obtenerRemoto(original.uuid).revision
            )

            assertTrue(
                dao.obtenerPendientesSincronizacion()
                    .any { it.uuid == original.uuid }
            )
        }
    }

    // PR-08: CONFLICTO DE REVISION

    @Test
    fun manejarConflictoDeRevision() {
        runBlocking {

            val original = crearRecordatorio()

            insertarLocal(original)

            sincronizarCorrectamente()

            val local = obtenerLocal(original.uuid)

            assertEquals(
                1,
                dao.actualizarDatos(
                    id = local.id,
                    titulo = "Edicion local en conflicto",
                    descripcion = local.descripcion,
                    categoria = local.categoria,
                    prioridad = local.prioridad
                )
            )

            val cambioRemoto = original.copy(
                titulo = "Edicion remota en conflicto",
                revision = 2L,
                fechaModificacion = System.currentTimeMillis()
            )

            exigirExitoRemoto(
                remoto.guardarRecordatorio(cambioRemoto)
            )

            val resultado = syncManager.sincronizar()

            assertTrue(
                "Se esperaba sincronizacion parcial: $resultado",
                resultado is ResultadoSincronizacion.Parcial
            )

            val conservado = obtenerLocal(original.uuid)

            assertEquals(
                "ERROR",
                conservado.estadoSincronizacion
            )

            assertEquals(
                "Edicion local en conflicto",
                conservado.titulo
            )

            assertEquals(
                cambioRemoto.toDto(),
                obtenerRemoto(original.uuid).toDto()
            )

            assertEquals(2L, conservado.revision)
        }
    }

    // PR-09: RECUPERAR ELIMINACION REMOTA

    @Test
    fun recuperarEliminacionRemota() {
        runBlocking {

            val original = crearRecordatorio()

            exigirExitoRemoto(
                remoto.guardarRecordatorio(original)
            )

            sincronizarCorrectamente()

            val eliminado = original.copy(
                eliminado = true,
                revision = 2L,
                fechaModificacion = System.currentTimeMillis()
            )

            exigirExitoRemoto(
                remoto.eliminarRecordatorio(eliminado)
            )

            sincronizarCorrectamente()

            val local = obtenerLocal(original.uuid)

            assertTrue(local.eliminado)
            assertEquals(2L, local.revision)

            verificarSincronizado(original.uuid)

            assertFalse(
                dao.observarTodos().first()
                    .any { it.uuid == original.uuid }
            )

            sincronizarCorrectamente()

            assertTrue(
                obtenerLocal(original.uuid).eliminado
            )
        }
    }

    // PR-10: SINCRONIZACION SIN CAMBIOS

    @Test
    fun sincronizarSinCambios() {
        runBlocking {

            val original = crearRecordatorio()

            insertarLocal(original)

            sincronizarCorrectamente()

            val cantidadInicial =
                dao.contarRegistrosTotales()

            val resultado = syncManager.sincronizar()

            assertTrue(
                "Se esperaba SinCambios: $resultado",
                resultado is ResultadoSincronizacion.SinCambios
            )

            assertEquals(
                cantidadInicial,
                dao.contarRegistrosTotales()
            )

            assertTrue(
                dao.obtenerPendientesSincronizacion()
                    .isEmpty()
            )

            verificarSincronizado(original.uuid)
        }
    }
}