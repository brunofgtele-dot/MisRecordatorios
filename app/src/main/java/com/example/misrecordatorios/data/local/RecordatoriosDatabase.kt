package com.example.misrecordatorios.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import java.security.MessageDigest

@Database(
    entities = [
        RecordatorioEntity::class
    ],
    version = 1,
    exportSchema = false
)
abstract class RecordatoriosDatabase : RoomDatabase() {

    abstract fun recordatorioDao(): RecordatorioDao

    companion object {

        private val instancias =
            mutableMapOf<String, RecordatoriosDatabase>()

        fun obtenerInstancia(
            context: Context,
            uid: String
        ): RecordatoriosDatabase {

            require(uid.isNotBlank()) {
                "El UID del usuario no puede estar vacio."
            }

            return synchronized(this) {

                instancias.getOrPut(uid) {

                    Room.databaseBuilder(
                        context.applicationContext,
                        RecordatoriosDatabase::class.java,
                        obtenerNombreDatabase(uid)
                    ).build()
                }
            }
        }

        private fun obtenerNombreDatabase(
            uid: String
        ): String {

            val hash = MessageDigest
                .getInstance("SHA-256")
                .digest(uid.toByteArray(Charsets.UTF_8))
                .joinToString("") {
                    "%02x".format(it.toInt() and 0xff)
                }

            return "mis_recordatorios_$hash.db"
        }
    }
}