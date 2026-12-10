package com.example.misrecordatorios.data.remote

import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.google.firebase.FirebaseApp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.Source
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
class FirestoreSecurityIntegrationTest {

    private lateinit var app: FirebaseApp
    private lateinit var auth: FirebaseAuth
    private lateinit var firestore: FirebaseFirestore

    private lateinit var correoA: String
    private lateinit var passwordA: String
    private lateinit var correoB: String
    private lateinit var passwordB: String

    private lateinit var uidA: String
    private lateinit var uidB: String
    private lateinit var uuid: String

    @Before
    fun prepararPrueba() {
        runBlocking {
            withTimeout(60000L) {

                val argumentos =
                    InstrumentationRegistry.getArguments()

                correoA = requireNotNull(
                    argumentos.getString("correoA")
                )

                passwordA = requireNotNull(
                    argumentos.getString("passwordA")
                )

                correoB = requireNotNull(
                    argumentos.getString("correoB")
                )

                passwordB = requireNotNull(
                    argumentos.getString("passwordB")
                )

                val contexto =
                    InstrumentationRegistry
                        .getInstrumentation()
                        .targetContext

                app = FirebaseApp.initializeApp(
                    contexto,
                    FirebaseApp.getInstance().options,
                    "SecurityTest-${UUID.randomUUID()}"
                )

                auth = FirebaseAuth.getInstance(app)
                firestore = FirebaseFirestore.getInstance(app)

                uidB = iniciarSesion(correoB, passwordB)
                uidA = iniciarSesion(correoA, passwordA)

                assertNotEquals(uidA, uidB)

                uuid = UUID.randomUUID().toString()

                documento(uidA).set(datos()).await()
            }
        }
    }

    @After
    fun limpiarPrueba() {
        try {
            runBlocking {
                withTimeout(30000L) {
                    if (
                        ::auth.isInitialized &&
                        ::uidA.isInitialized &&
                        ::uuid.isInitialized
                    ) {
                        iniciarSesion(correoA, passwordA)
                        documento(uidA).delete().await()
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
        }
    }

    private suspend fun iniciarSesion(
        correo: String,
        password: String
    ): String {

        auth.signOut()

        val resultado =
            auth.signInWithEmailAndPassword(
                correo,
                password
            ).await()

        return requireNotNull(resultado.user).uid
    }

    private fun documento(uid: String) =
        firestore.collection("users")
            .document(uid)
            .collection("reminders")
            .document(uuid)

    private fun datos(): Map<String, Any?> {

        val ahora = System.currentTimeMillis()

        return mapOf(
            "uuid" to uuid,
            "titulo" to "Prueba automatizada seguridad",
            "descripcion" to "Registro temporal de prueba",
            "categoria" to "Estudios",
            "prioridad" to "Alta",
            "estado" to "Pendiente",
            "ubicacion" to null,
            "fechaAviso" to null,
            "fechaCreacion" to ahora,
            "fechaModificacion" to ahora,
            "revision" to 1L,
            "eliminado" to false
        )
    }

    private suspend fun exigirPermisoDenegado(
        operacion: suspend () -> Unit
    ) {

        try {
            operacion()

            fail("La operación debió ser rechazada")

        } catch (e: FirebaseFirestoreException) {

            assertEquals(
                FirebaseFirestoreException.Code.PERMISSION_DENIED,
                e.code
            )
        }
    }

    // PR-01: Lectura propia

    @Test
    fun permitirLecturaPropia() {
        runBlocking {
            withTimeout(30000L) {

                val resultado =
                    documento(uidA).get(Source.SERVER).await()

                assertTrue(resultado.exists())
                assertEquals(uuid, resultado.id)
            }
        }
    }

    // PR-02: Escritura propia

    @Test
    fun permitirEscrituraPropia() {
        runBlocking {
            withTimeout(30000L) {

                documento(uidA)
                    .update(
                        mapOf(
                            "titulo" to "Actualizado",
                            "revision" to 2L,
                            "fechaModificacion" to
                                    System.currentTimeMillis()
                        )
                    ).await()

                val resultado =
                    documento(uidA).get(Source.SERVER).await()

                assertEquals(
                    "Actualizado",
                    resultado.getString("titulo")
                )

                assertEquals(
                    2L,
                    resultado.getLong("revision")
                )
            }
        }
    }

    // PR-03: Lectura ajena

    @Test
    fun rechazarLecturaAjena() {
        runBlocking {
            withTimeout(30000L) {

                iniciarSesion(correoB, passwordB)

                exigirPermisoDenegado {
                    documento(uidA).get(Source.SERVER).await()
                }
            }
        }
    }

    // PR-04: Escritura ajena

    @Test
    fun rechazarEscrituraAjena() {
        runBlocking {
            withTimeout(30000L) {

                iniciarSesion(correoB, passwordB)

                exigirPermisoDenegado {
                    documento(uidA)
                        .update("titulo", "Acceso no autorizado")
                        .await()
                }
            }
        }
    }

    // PR-05: Eliminacion ajena

    @Test
    fun rechazarEliminacionAjena() {
        runBlocking {
            withTimeout(30000L) {

                iniciarSesion(correoB, passwordB)

                exigirPermisoDenegado {
                    documento(uidA).delete().await()
                }
            }
        }
    }

    // PR-06: Lectura sin autenticacion

    @Test
    fun rechazarLecturaSinAutenticacion() {
        runBlocking {
            withTimeout(30000L) {

                auth.signOut()

                exigirPermisoDenegado {
                    documento(uidA).get(Source.SERVER).await()
                }
            }
        }
    }

    // PR-07: Escritura sin autenticacion

    @Test
    fun rechazarEscrituraSinAutenticacion() {
        runBlocking {
            withTimeout(30000L) {

                auth.signOut()

                exigirPermisoDenegado {
                    documento(uidA)
                        .update("titulo", "Sin autenticacion")
                        .await()
                }
            }
        }
    }
}