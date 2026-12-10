package com.example.misrecordatorios.data.remote

import com.example.misrecordatorios.data.local.RecordatorioEntity
import com.google.firebase.firestore.DocumentSnapshot

fun RecordatorioEntity.toFirestoreMap(): Map<String, Any?> {

    val dto = toDto()

    // Reutilizar las validaciones existentes.
    dto.toEntity()

    return mapOf(
        "uuid" to dto.uuid,
        "titulo" to dto.titulo,
        "descripcion" to dto.descripcion,
        "categoria" to dto.categoria,
        "prioridad" to dto.prioridad,
        "estado" to dto.estado,
        "ubicacion" to dto.ubicacion,
        "fechaAviso" to dto.fechaAviso,
        "fechaCreacion" to dto.fechaCreacion,
        "fechaModificacion" to dto.fechaModificacion,
        "revision" to dto.revision,
        "eliminado" to dto.eliminado
    )
}

fun DocumentSnapshot.toRecordatorioEntity(
    idLocal: Int = 0
): RecordatorioEntity {

    require(exists()) {
        "El documento Firestore no existe."
    }

    val uuidDocumento = getString("uuid")

    require(uuidDocumento == id) {
        "El UUID no coincide con el ID del documento."
    }

    val dto = RecordatorioDto(
        uuid = uuidDocumento,
        titulo = getString("titulo"),
        descripcion = getString("descripcion"),
        categoria = getString("categoria"),
        prioridad = getString("prioridad"),
        estado = getString("estado"),
        ubicacion = getString("ubicacion"),
        fechaAviso = getString("fechaAviso"),
        fechaCreacion = getLong("fechaCreacion"),
        fechaModificacion = getLong("fechaModificacion"),
        revision = getLong("revision"),
        eliminado = getBoolean("eliminado")
    )

    return dto.toEntity(
        idLocal = idLocal
    )
}