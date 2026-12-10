package com.example.misrecordatorios.data.remote

import com.example.misrecordatorios.data.local.RecordatorioEntity

interface RecordatoriosRemoteContract {

    suspend fun obtenerRecordatorios():
            ResultadoRemoto<List<RecordatorioEntity>>

    suspend fun obtenerPorUuid(
        uuid: String
    ): ResultadoRemoto<RecordatorioEntity>

    suspend fun guardarRecordatorio(
        recordatorio: RecordatorioEntity
    ): ResultadoRemoto<RecordatorioEntity>

    suspend fun eliminarRecordatorio(
        recordatorio: RecordatorioEntity
    ): ResultadoRemoto<RecordatorioEntity>
}