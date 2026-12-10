package com.example.misrecordatorios.data.remote

import com.example.misrecordatorios.data.local.RecordatorioEntity
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.Source
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withTimeout
import java.util.UUID

class FirestoreRemoteDataSource(
    private val uid: String,
    private val firestore: FirebaseFirestore =
        FirebaseFirestore.getInstance(),
    private val auth: FirebaseAuth =
        FirebaseAuth.getInstance()
) : RecordatoriosRemoteContract {

    init {
        require(uid.isNotBlank()) {
            "El UID no puede estar vacio."
        }
    }

    private val coleccion = firestore
        .collection("users")
        .document(uid)
        .collection("reminders")

    private fun validarSesion() {

        if (auth.currentUser?.uid != uid) {
            throw SecurityException(
                "La sesion no corresponde al usuario."
            )
        }
    }

    private fun validarUuid(uuid: String) {

        require(
            UUID.fromString(uuid).toString() == uuid
        ) {
            "UUID invalido."
        }
    }

    override suspend fun obtenerRecordatorios():
            ResultadoRemoto<List<RecordatorioEntity>> {

        return ejecutarOperacion {

            coleccion.get(Source.SERVER)
                .await()
                .documents
                .map { documento ->
                    documento.toRecordatorioEntity()
                }
        }
    }

    override suspend fun obtenerPorUuid(
        uuid: String
    ): ResultadoRemoto<RecordatorioEntity> {

        return ejecutarOperacion {

            validarUuid(uuid)

            val documento = coleccion
                .document(uuid)
                .get(Source.SERVER)
                .await()

            if (!documento.exists()) {
                throw NoSuchElementException(
                    "Recordatorio no encontrado."
                )
            }

            documento.toRecordatorioEntity()
        }
    }

    override suspend fun guardarRecordatorio(
        recordatorio: RecordatorioEntity
    ): ResultadoRemoto<RecordatorioEntity> {

        return ejecutarOperacion {

            validarUuid(recordatorio.uuid)

            val datos = recordatorio.toFirestoreMap()

            val referencia = coleccion.document(
                recordatorio.uuid
            )

            val confirmado = recordatorio.copy(
                estadoSincronizacion = "SINCRONIZADO"
            )

            val resultado: RecordatorioEntity =
                firestore.runTransaction<RecordatorioEntity> { transaccion ->

                    validarSesion()

                    val documento =
                        transaccion.get(referencia)

                    if (documento.exists()) {

                        val remoto =
                            documento.toRecordatorioEntity()

                        if (
                            remoto.toDto() ==
                            recordatorio.toDto()
                        ) {
                            return@runTransaction confirmado
                        }

                        if (
                            remoto.revision >=
                            recordatorio.revision
                        ) {
                            throw ConflictoRevisionException()
                        }

                        if (
                            remoto.eliminado &&
                            !recordatorio.eliminado
                        ) {
                            throw ConflictoRevisionException()
                        }

                        require(
                            remoto.fechaCreacion ==
                                    recordatorio.fechaCreacion
                        ) {
                            "Fecha de creacion inconsistente."
                        }
                    }

                    transaccion.set(
                        referencia,
                        datos
                    )

                    confirmado

                }.await()

            resultado
        }
    }

    override suspend fun eliminarRecordatorio(
        recordatorio: RecordatorioEntity
    ): ResultadoRemoto<RecordatorioEntity> {

        if (!recordatorio.eliminado) {

            return ResultadoRemoto.Error.DatosInvalidos(
                mensaje =
                    "El recordatorio debe estar eliminado localmente."
            )
        }

        return guardarRecordatorio(recordatorio)
    }

    private suspend fun <T> ejecutarOperacion(
        operacion: suspend () -> T
    ): ResultadoRemoto<T> {

        return try {

            validarSesion()

            val resultado = withTimeout(15000L) {
                operacion()
            }

            validarSesion()

            ResultadoRemoto.Exito(
                datos = resultado,
                codigoHttp = 200
            )

        } catch (e: TimeoutCancellationException) {

            ResultadoRemoto.Error.Timeout()

        } catch (e: CancellationException) {

            throw e

        } catch (e: SecurityException) {

            ResultadoRemoto.Error.ErrorCliente(
                codigoHttp = 403,
                mensaje = "Acceso no autorizado."
            )

        } catch (e: ConflictoRevisionException) {

            ResultadoRemoto.Error.ErrorCliente(
                codigoHttp = 409,
                mensaje = "Conflicto de revision remota."
            )

        } catch (e: NoSuchElementException) {

            ResultadoRemoto.Error.ErrorCliente(
                codigoHttp = 404,
                mensaje = "Recordatorio no encontrado."
            )

        } catch (e: FirebaseFirestoreException) {

            clasificarError(e)

        } catch (e: IllegalArgumentException) {

            ResultadoRemoto.Error.DatosInvalidos(
                mensaje = e.message
                    ?: "Datos invalidos."
            )

        } catch (e: Exception) {

            ResultadoRemoto.Error.ErrorDesconocido()
        }
    }

    private fun clasificarError(
        error: FirebaseFirestoreException
    ): ResultadoRemoto.Error {

        return when (error.code) {

            FirebaseFirestoreException.Code.UNAUTHENTICATED ->

                ResultadoRemoto.Error.ErrorCliente(
                    codigoHttp = 401,
                    mensaje = "Sesion no autenticada."
                )

            FirebaseFirestoreException.Code.PERMISSION_DENIED ->

                ResultadoRemoto.Error.ErrorCliente(
                    codigoHttp = 403,
                    mensaje = "Acceso denegado por Firestore."
                )

            FirebaseFirestoreException.Code.NOT_FOUND ->

                ResultadoRemoto.Error.ErrorCliente(
                    codigoHttp = 404,
                    mensaje = "Documento no encontrado."
                )

            FirebaseFirestoreException.Code.INVALID_ARGUMENT ->

                ResultadoRemoto.Error.DatosInvalidos()

            FirebaseFirestoreException.Code.DEADLINE_EXCEEDED ->

                ResultadoRemoto.Error.Timeout()

            FirebaseFirestoreException.Code.UNAVAILABLE ->

                ResultadoRemoto.Error.ErrorConexion()

            FirebaseFirestoreException.Code.RESOURCE_EXHAUSTED ->

                ResultadoRemoto.Error.ErrorCliente(
                    codigoHttp = 429,
                    mensaje = "Limite de solicitudes alcanzado."
                )

            FirebaseFirestoreException.Code.ABORTED ->

                ResultadoRemoto.Error.ErrorServidor(
                    codigoHttp = 503,
                    mensaje = "Transaccion interrumpida."
                )

            FirebaseFirestoreException.Code.INTERNAL,
            FirebaseFirestoreException.Code.UNKNOWN,
            FirebaseFirestoreException.Code.DATA_LOSS ->

                ResultadoRemoto.Error.ErrorServidor(
                    codigoHttp = 500
                )

            else ->

                ResultadoRemoto.Error.ErrorDesconocido()
        }
    }

    private class ConflictoRevisionException :
        RuntimeException()
}