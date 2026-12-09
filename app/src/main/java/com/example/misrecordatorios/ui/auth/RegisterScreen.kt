package com.example.misrecordatorios.ui.auth

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.misrecordatorios.data.auth.EstadoAutenticacion

@Composable
fun RegisterScreen(
    viewModel: AuthViewModel,
    onVolverLogin: () -> Unit
) {

    val estado by viewModel.estado.collectAsStateWithLifecycle()

    var correo by rememberSaveable {
        mutableStateOf("")
    }

    var contrasena by remember {
        mutableStateOf("")
    }

    var confirmarContrasena by remember {
        mutableStateOf("")
    }

    var mostrarContrasena by remember {
        mutableStateOf(false)
    }

    val cargando =
        estado is EstadoAutenticacion.Cargando ||
                estado is EstadoAutenticacion.Inicializando

    val contrasenasCoinciden =
        contrasena == confirmarContrasena

    val contrasenaValida =
        contrasena.length >= 6

    Column(
        modifier = Modifier
            .fillMaxSize()
            .imePadding()
            .verticalScroll(rememberScrollState())
            .padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {

        Text(
            text = "MisRecordatorios",
            style = MaterialTheme.typography.headlineLarge
        )

        Spacer(modifier = Modifier.height(8.dp))

        Text(
            text = "Crear cuenta",
            style = MaterialTheme.typography.titleLarge
        )

        Spacer(modifier = Modifier.height(32.dp))

        OutlinedTextField(
            value = correo,
            onValueChange = {
                correo = it
                viewModel.limpiarError()
            },
            label = {
                Text("Correo electrónico")
            },
            keyboardOptions = KeyboardOptions(
                keyboardType = KeyboardType.Email
            ),
            singleLine = true,
            enabled = !cargando,
            modifier = Modifier.fillMaxWidth()
        )

        Spacer(modifier = Modifier.height(16.dp))

        OutlinedTextField(
            value = contrasena,
            onValueChange = {
                contrasena = it
                viewModel.limpiarError()
            },
            label = {
                Text("Contraseña")
            },
            keyboardOptions = KeyboardOptions(
                keyboardType = KeyboardType.Password
            ),
            visualTransformation =
                if (mostrarContrasena) {
                    VisualTransformation.None
                } else {
                    PasswordVisualTransformation()
                },
            trailingIcon = {
                TextButton(
                    onClick = {
                        mostrarContrasena = !mostrarContrasena
                    },
                    enabled = !cargando
                ) {
                    Text(
                        if (mostrarContrasena) {
                            "Ocultar"
                        } else {
                            "Mostrar"
                        }
                    )
                }
            },
            supportingText = {
                Text("Mínimo 6 caracteres")
            },
            isError = contrasena.isNotEmpty() &&
                    !contrasenaValida,
            singleLine = true,
            enabled = !cargando,
            modifier = Modifier.fillMaxWidth()
        )

        Spacer(modifier = Modifier.height(16.dp))

        OutlinedTextField(
            value = confirmarContrasena,
            onValueChange = {
                confirmarContrasena = it
                viewModel.limpiarError()
            },
            label = {
                Text("Confirmar contraseña")
            },
            keyboardOptions = KeyboardOptions(
                keyboardType = KeyboardType.Password
            ),
            visualTransformation =
                if (mostrarContrasena) {
                    VisualTransformation.None
                } else {
                    PasswordVisualTransformation()
                },
            isError = confirmarContrasena.isNotEmpty() &&
                    !contrasenasCoinciden,
            supportingText = {
                if (
                    confirmarContrasena.isNotEmpty() &&
                    !contrasenasCoinciden
                ) {
                    Text("Las contraseñas no coinciden")
                }
            },
            singleLine = true,
            enabled = !cargando,
            modifier = Modifier.fillMaxWidth()
        )

        Spacer(modifier = Modifier.height(16.dp))

        when (val estadoActual = estado) {

            is EstadoAutenticacion.Error -> {

                Text(
                    text = estadoActual.mensaje,
                    color = MaterialTheme.colorScheme.error,
                    style = MaterialTheme.typography.bodyMedium
                )
            }

            else -> Unit
        }

        Spacer(modifier = Modifier.height(24.dp))

        Button(
            onClick = {
                viewModel.registrar(
                    correo = correo,
                    contrasena = contrasena
                )
            },
            enabled = !cargando &&
                    correo.isNotBlank() &&
                    contrasenaValida &&
                    contrasenasCoinciden,
            modifier = Modifier.fillMaxWidth()
        ) {

            if (cargando) {

                CircularProgressIndicator(
                    modifier = Modifier.size(24.dp),
                    color = MaterialTheme.colorScheme.onPrimary,
                    strokeWidth = 2.dp
                )

            } else {

                Text("Crear cuenta")
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

        TextButton(
            onClick = {
                contrasena = ""
                confirmarContrasena = ""
                viewModel.limpiarError()
                onVolverLogin()
            },
            enabled = !cargando
        ) {

            Text("¿Ya tienes una cuenta? Inicia sesión")
        }
    }
}