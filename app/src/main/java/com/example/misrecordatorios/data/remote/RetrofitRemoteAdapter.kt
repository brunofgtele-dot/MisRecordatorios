package com.example.misrecordatorios.data.remote

import com.example.misrecordatorios.data.local.RecordatorioEntity

class RetrofitRemoteAdapter(
    private val remoteDataSource: RecordatoriosRemoteDataSource =
        RecordatoriosRemoteDataSource()
) : RecordatoriosRemoteContract {

    override suspend fun obtenerRecordatorios():
            ResultadoRemoto<List<RecordatorioEntity>> {

        return remoteDataSource.obtenerRecordatorios()
    }

    override suspend fun obtenerPorUuid(
        uuid: String
    ): ResultadoRemoto<RecordatorioEntity> {

        return remoteDataSource.obtenerPorUuid(
            uuid = uuid
        )
    }

    override suspend fun guardarRecordatorio(
        recordatorio: RecordatorioEntity
    ): ResultadoRemoto<RecordatorioEntity> {

        return remoteDataSource.guardarRecordatorio(
            recordatorio = recordatorio
        )
    }

    override suspend fun eliminarRecordatorio(
        recordatorio: RecordatorioEntity
    ): ResultadoRemoto<RecordatorioEntity> {

        return remoteDataSource.eliminarRecordatorio(
            recordatorio = recordatorio
        )
    }
}