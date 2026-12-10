package com.example.misrecordatorios.data.remote

import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.example.misrecordatorios.data.local.RecordatorioEntity
import com.google.firebase.FirebaseApp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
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
class FirestoreRemoteDataSourceIntegrationTest {

    private lateinit var app: FirebaseApp
    private lateinit var auth: FirebaseAuth
    private lateinit var firestore: FirebaseFirestore
    private lateinit var remoteDataSource: FirestoreRemoteDataSource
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
                    "FirestoreIntegration-${UUID.randomUUID()}"
                )

                auth = FirebaseAuth.getInstance(app)
                firestore = FirebaseFirestore.getInstance(app)

                val resultado =
                    auth.signInWithEmailAndPassword(
                        correo,
                        password
                    ).await()

                uid = requireNotNull(resultado.user).uid

                remoteDataSource = FirestoreRemoteDataSource(
                    uid = uid,
                    firestore = firestore,
                    auth = auth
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

            registrosDePrueba.clear()

            if (::auth.isInitialized) {
                auth.signOut()
            }

            if (::app.isInitialized) {
                app.delete()
            }
        }
    }

    private fun crearRecordatorio(
        titulo: String = "Prueba integracion Firestore",
        revision: Long = 1L,
        eliminado: Boolean = false
    ): RecordatorioEntity {

        val uuid = UUID.randomUUID().toString()
        val ahora = System.currentTimeMillis()

        registrosDePrueba.add(uuid)

        return RecordatorioEntity(
            id = 0,
            uuid = uuid,
            titulo = titulo,
            descripcion = "Registro temporal de prueba",
            categoria = "Estudios",
            prioridad = "Alta",
            estado = "Pendiente",
            ubicacion = null,
            fechaAviso = null,
            fechaCreacion = ahora,
            fechaModificacion = ahora,
            estadoSincronizacion = "PENDIENTE",
            revision = revision,
            eliminado = eliminado
        )
    }

    private fun <T> exigirExito(
        resultado: ResultadoRemoto<T>
    ): T {

        if (resultado !is ResultadoRemoto.Exito) {

            throw AssertionError(
                "Se esperaba resultado exitoso: $resultado"
            )
        }

        assertEquals(200, resultado.codigoHttp)

        return resultado.datos
    }

    private fun exigirErrorHttp(
        resultado: ResultadoRemoto<*>,
        codigoEsperado: Int
    ) {

        assertTrue(
            "Se esperaba error $codigoEsperado: $resultado",
            resultado is ResultadoRemoto.Error
        )

        assertEquals(
            codigoEsperado,
            resultado.obtenerCodigoHttp()
        )
    }

    // PR-01: CREACION REMOTA

    @Test
    fun crearRegistroRemoto() {
        runBlocking {

            val original = crearRecordatorio()

            val remoto = exigirExito(
                remoteDataSource.guardarRecordatorio(original)
            )

            assertEquals(original.uuid, remoto.uuid)
            assertEquals(original.toDto(), remoto.toDto())
            assertEquals(1L, remoto.revision)
            assertFalse(remoto.eliminado)

            assertEquals(
                "SINCRONIZADO",
                remoto.estadoSincronizacion
            )

            val recuperado = exigirExito(
                remoteDataSource.obtenerPorUuid(original.uuid)
            )

            assertEquals(
                original.toDto(),
                recuperado.toDto()
            )
        }
    }

    // PR-02: CONSULTA POR UUID

    @Test
    fun consultarRegistroPorUuid() {
        runBlocking {

            val original = crearRecordatorio()

            exigirExito(
                remoteDataSource.guardarRecordatorio(original)
            )

            val remoto = exigirExito(
                remoteDataSource.obtenerPorUuid(original.uuid)
            )

            assertEquals(original.toDto(), remoto.toDto())
        }
    }

    // PR-03: LISTADO REMOTO

    @Test
    fun consultarListadoRemoto() {
        runBlocking {

            val primero = crearRecordatorio("Listado A")
            val segundo = crearRecordatorio("Listado B")

            exigirExito(
                remoteDataSource.guardarRecordatorio(primero)
            )

            exigirExito(
                remoteDataSource.guardarRecordatorio(segundo)
            )

            val registros = exigirExito(
                remoteDataSource.obtenerRecordatorios()
            )

            assertEquals(
                1,
                registros.count { it.uuid == primero.uuid }
            )

            assertEquals(
                1,
                registros.count { it.uuid == segundo.uuid }
            )

            val uuids = registros.map { it.uuid }

            assertEquals(
                uuids.size,
                uuids.distinct().size
            )
        }
    }

    // PR-04: ACTUALIZACION REMOTA

    @Test
    fun actualizarRegistroRemoto() {
        runBlocking {

            val original = crearRecordatorio()

            exigirExito(
                remoteDataSource.guardarRecordatorio(original)
            )

            val actualizado = original.copy(
                titulo = "Registro actualizado",
                categoria = "Trabajo",
                prioridad = "Media",
                revision = 2L,
                fechaModificacion = System.currentTimeMillis()
            )

            exigirExito(
                remoteDataSource.guardarRecordatorio(actualizado)
            )

            val remoto = exigirExito(
                remoteDataSource.obtenerPorUuid(original.uuid)
            )

            assertEquals(actualizado.toDto(), remoto.toDto())
            assertEquals(2L, remoto.revision)
            assertEquals(original.uuid, remoto.uuid)

            assertEquals(
                original.fechaCreacion,
                remoto.fechaCreacion
            )
        }
    }

    // PR-05: PERSISTENCIA REMOTA

    @Test
    fun comprobarPersistenciaRemota() {
        runBlocking {

            val original = crearRecordatorio()

            exigirExito(
                remoteDataSource.guardarRecordatorio(original)
            )

            val nuevoDataSource = FirestoreRemoteDataSource(
                uid = uid,
                firestore = firestore,
                auth = auth
            )

            val recuperado = exigirExito(
                nuevoDataSource.obtenerPorUuid(original.uuid)
            )

            assertEquals(
                original.toDto(),
                recuperado.toDto()
            )
        }
    }

    // PR-06: IDEMPOTENCIA

    @Test
    fun guardarRegistroRepetidoSinDuplicados() {
        runBlocking {

            val original = crearRecordatorio()

            repeat(4) {

                val remoto = exigirExito(
                    remoteDataSource.guardarRecordatorio(original)
                )

                assertEquals(original.uuid, remoto.uuid)
                assertEquals(1L, remoto.revision)
            }

            val registros = exigirExito(
                remoteDataSource.obtenerRecordatorios()
            )

            assertEquals(
                1,
                registros.count { it.uuid == original.uuid }
            )
        }
    }

    // PR-07: REVISION OBSOLETA

    @Test
    fun rechazarRevisionObsoleta() {
        runBlocking {

            val original = crearRecordatorio()

            exigirExito(
                remoteDataSource.guardarRecordatorio(original)
            )

            val actualizado = original.copy(
                titulo = "Revision actualizada",
                revision = 2L,
                fechaModificacion = System.currentTimeMillis()
            )

            exigirExito(
                remoteDataSource.guardarRecordatorio(actualizado)
            )

            exigirErrorHttp(
                remoteDataSource.guardarRecordatorio(original),
                409
            )

            val remoto = exigirExito(
                remoteDataSource.obtenerPorUuid(original.uuid)
            )

            assertEquals(2L, remoto.revision)
            assertEquals(actualizado.titulo, remoto.titulo)
        }
    }

    // PR-08: CONFLICTO DE REVISION

    @Test
    fun rechazarConflictoDeRevision() {
        runBlocking {

            val original = crearRecordatorio()

            exigirExito(
                remoteDataSource.guardarRecordatorio(original)
            )

            val incompatible = original.copy(
                titulo = "Cambio incompatible"
            )

            exigirErrorHttp(
                remoteDataSource.guardarRecordatorio(incompatible),
                409
            )

            val remoto = exigirExito(
                remoteDataSource.obtenerPorUuid(original.uuid)
            )

            assertEquals(original.toDto(), remoto.toDto())
        }
    }

    // PR-09: ELIMINACION LOGICA

    @Test
    fun eliminarRegistroLogicamente() {
        runBlocking {

            val original = crearRecordatorio()

            exigirExito(
                remoteDataSource.guardarRecordatorio(original)
            )

            val eliminado = original.copy(
                eliminado = true,
                revision = 2L,
                fechaModificacion = System.currentTimeMillis()
            )

            exigirExito(
                remoteDataSource.eliminarRecordatorio(eliminado)
            )

            val remoto = exigirExito(
                remoteDataSource.obtenerPorUuid(original.uuid)
            )

            assertTrue(remoto.eliminado)
            assertEquals(2L, remoto.revision)
            assertEquals(original.uuid, remoto.uuid)
        }
    }

    // PR-10: PREVENIR REAPARICION

    @Test
    fun impedirReaparicionDeRegistroEliminado() {
        runBlocking {

            val original = crearRecordatorio()

            exigirExito(
                remoteDataSource.guardarRecordatorio(original)
            )

            val eliminado = original.copy(
                eliminado = true,
                revision = 2L,
                fechaModificacion = System.currentTimeMillis()
            )

            exigirExito(
                remoteDataSource.eliminarRecordatorio(eliminado)
            )

            val intento = original.copy(
                eliminado = false,
                revision = 3L,
                fechaModificacion = System.currentTimeMillis()
            )

            exigirErrorHttp(
                remoteDataSource.guardarRecordatorio(intento),
                409
            )

            val remoto = exigirExito(
                remoteDataSource.obtenerPorUuid(original.uuid)
            )

            assertTrue(remoto.eliminado)
            assertEquals(2L, remoto.revision)
        }
    }

    // PR-11: ELIMINACION SIN CREACION PREVIA

    @Test
    fun sincronizarEliminacionSinCreacionPrevia() {
        runBlocking {

            val eliminado = crearRecordatorio(
                titulo = "Eliminado antes de sincronizar",
                revision = 2L,
                eliminado = true
            )

            exigirExito(
                remoteDataSource.eliminarRecordatorio(eliminado)
            )

            val remoto = exigirExito(
                remoteDataSource.obtenerPorUuid(eliminado.uuid)
            )

            assertTrue(remoto.eliminado)
            assertEquals(2L, remoto.revision)
            assertEquals(eliminado.uuid, remoto.uuid)

            val registros = exigirExito(
                remoteDataSource.obtenerRecordatorios()
            )

            assertEquals(
                1,
                registros.count { it.uuid == eliminado.uuid }
            )
        }
    }
}