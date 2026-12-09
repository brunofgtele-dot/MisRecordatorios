package com.example.misrecordatorios.data.auth

import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await

class AuthRepository(
    private val auth: FirebaseAuth = FirebaseAuth.getInstance()
) {

    val usuarioActual: FirebaseUser?
        get() = auth.currentUser

    val uidActual: String?
        get() = auth.currentUser?.uid

    val estadoAutenticacion: Flow<FirebaseUser?> = callbackFlow {

        val listener = FirebaseAuth.AuthStateListener {
            trySend(it.currentUser)
        }

        auth.addAuthStateListener(listener)

        awaitClose {
            auth.removeAuthStateListener(listener)
        }
    }

    suspend fun registrar(
        correo: String,
        contrasena: String
    ): FirebaseUser {

        val resultado = auth
            .createUserWithEmailAndPassword(
                correo.trim(),
                contrasena
            )
            .await()

        return requireNotNull(resultado.user)
    }

    suspend fun iniciarSesion(
        correo: String,
        contrasena: String
    ): FirebaseUser {

        val resultado = auth
            .signInWithEmailAndPassword(
                correo.trim(),
                contrasena
            )
            .await()

        return requireNotNull(resultado.user)
    }

    fun cerrarSesion() {
        auth.signOut()
    }

    suspend fun validarSesion(): Boolean {

        val usuario = auth.currentUser ?: return false

        usuario.reload().await()

        return auth.currentUser != null
    }
}