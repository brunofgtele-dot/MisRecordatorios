package com.example.misrecordatorios.ui.auth

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.misrecordatorios.data.auth.AuthRepository
import com.example.misrecordatorios.data.auth.EstadoAutenticacion
import com.example.misrecordatorios.data.auth.UsuarioAutenticado
import com.google.firebase.FirebaseNetworkException
import com.google.firebase.auth.FirebaseAuthInvalidCredentialsException
import com.google.firebase.auth.FirebaseAuthInvalidUserException
import com.google.firebase.auth.FirebaseAuthUserCollisionException
import com.google.firebase.auth.FirebaseAuthWeakPasswordException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeout

class AuthViewModel(
    private val repository: AuthRepository = AuthRepository()
) : ViewModel() {

    private val _estado =
        MutableStateFlow<EstadoAutenticacion>(
            EstadoAutenticacion.Inicializando
        )

    val estado: StateFlow<EstadoAutenticacion> =
        _estado.asStateFlow()

    private var operacionEnCurso = false

    init {
        observarAutenticacion()
    }

    private fun actualizarEstadoSesion() {

        val usuario = repository.usuarioActual

        _estado.value = if (usuario != null) {

            EstadoAutenticacion.Autenticado(
                UsuarioAutenticado(
                    uid = usuario.uid,
                    correo = usuario.email.orEmpty()
                )
            )

        } else {

            EstadoAutenticacion.SinSesion
        }
    }

    private fun observarAutenticacion() {

        viewModelScope.launch {

            repository.estadoAutenticacion.collect {

                if (!operacionEnCurso) {

                    actualizarEstadoSesion()
                }
            }
        }
    }

    fun registrar(
        correo: String,
        contrasena: String
    ) {

        if (operacionEnCurso) return

        if (!validarCampos(correo, contrasena)) return

        operacionEnCurso = true

        viewModelScope.launch {

            _estado.value = EstadoAutenticacion.Cargando

            try {

                repository.registrar(
                    correo,
                    contrasena
                )

                actualizarEstadoSesion()

            } catch (e: CancellationException) {

                throw e

            } catch (e: Exception) {

                _estado.value =
                    EstadoAutenticacion.Error(
                        obtenerMensajeError(e)
                    )

            } finally {

                operacionEnCurso = false
            }
        }
    }

    fun iniciarSesion(
        correo: String,
        contrasena: String
    ) {

        if (operacionEnCurso) return

        if (!validarCampos(correo, contrasena)) return

        operacionEnCurso = true

        viewModelScope.launch {

            _estado.value = EstadoAutenticacion.Cargando

            try {

                repository.iniciarSesion(
                    correo,
                    contrasena
                )

                actualizarEstadoSesion()

            } catch (e: CancellationException) {

                throw e

            } catch (e: Exception) {

                _estado.value =
                    EstadoAutenticacion.Error(
                        obtenerMensajeError(e)
                    )

            } finally {

                operacionEnCurso = false
            }
        }
    }

    fun cerrarSesion() {

        if (operacionEnCurso) return

        repository.cerrarSesion()

        _estado.value = EstadoAutenticacion.SinSesion
    }

    fun validarSesion() {

        if (operacionEnCurso) return

        if (repository.usuarioActual == null) {

            actualizarEstadoSesion()

            return
        }

        operacionEnCurso = true

        viewModelScope.launch {

            try {

                val sesionValida = withTimeout(10000L) {

                    repository.validarSesion()
                }

                if (sesionValida) {

                    actualizarEstadoSesion()

                } else {

                    invalidarSesion()
                }

            } catch (e: TimeoutCancellationException) {

                // Mantener la sesión local si Firebase
                // no responde dentro del tiempo establecido.

                actualizarEstadoSesion()

            } catch (e: CancellationException) {

                throw e

            } catch (e: FirebaseNetworkException) {

                // Permitir funcionamiento offline.

                actualizarEstadoSesion()

            } catch (e: FirebaseAuthInvalidUserException) {

                invalidarSesion()

            } catch (e: FirebaseAuthInvalidCredentialsException) {

                invalidarSesion()

            } catch (e: Exception) {

                _estado.value =
                    EstadoAutenticacion.Error(
                        obtenerMensajeError(e)
                    )

            } finally {

                operacionEnCurso = false

                if (
                    _estado.value ==
                    EstadoAutenticacion.Inicializando
                ) {

                    actualizarEstadoSesion()
                }
            }
        }
    }

    private fun invalidarSesion() {

        repository.cerrarSesion()

        _estado.value =
            EstadoAutenticacion.SesionInvalida
    }

    fun limpiarError() {

        if (
            _estado.value is EstadoAutenticacion.Error ||
            _estado.value is EstadoAutenticacion.SesionInvalida
        ) {

            actualizarEstadoSesion()
        }
    }

    private fun validarCampos(
        correo: String,
        contrasena: String
    ): Boolean {

        if (correo.isBlank() || contrasena.isBlank()) {

            _estado.value =
                EstadoAutenticacion.Error(
                    "Completa todos los campos."
                )

            return false
        }

        return true
    }

    private fun obtenerMensajeError(
        error: Exception
    ): String {

        return when (error) {

            is FirebaseAuthWeakPasswordException ->
                "La contraseña debe tener al menos 6 caracteres."

            is FirebaseAuthUserCollisionException ->
                "El correo electrónico ya está registrado."

            is FirebaseAuthInvalidCredentialsException ->
                "Correo electrónico o contraseña incorrectos."

            is FirebaseAuthInvalidUserException ->
                "La cuenta no existe o está deshabilitada."

            is FirebaseNetworkException ->
                "No hay conexión a Internet."

            else ->
                "No fue posible completar la operación."
        }
    }
}