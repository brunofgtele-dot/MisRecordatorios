package com.example.misrecordatorios

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.misrecordatorios.data.auth.EstadoAutenticacion
import com.example.misrecordatorios.navigation.AuthNavigation
import com.example.misrecordatorios.ui.auth.AuthViewModel
import com.example.misrecordatorios.viewmodel.PreferenciasViewModel

class MainActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {

        super.onCreate(savedInstanceState)

        setContent {

            val preferenciasViewModel: PreferenciasViewModel =
                viewModel()

            val authViewModel: AuthViewModel =
                viewModel()

            val preferencias by preferenciasViewModel
                .preferencias
                .collectAsStateWithLifecycle()

            val estadoAuth by authViewModel
                .estado
                .collectAsStateWithLifecycle()

            LaunchedEffect(Unit) {
                authViewModel.validarSesion()
            }


            val esquemaColores = if (
                preferencias.temaOscuro
            ) {
                darkColorScheme()
            } else {
                lightColorScheme()
            }

            MaterialTheme(
                colorScheme = esquemaColores
            ) {

                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background
                ) {

                    when (val estado = estadoAuth) {

                        EstadoAutenticacion.Inicializando -> {

                            Box(
                                modifier = Modifier.fillMaxSize(),
                                contentAlignment = Alignment.Center
                            ) {
                                CircularProgressIndicator()
                            }
                        }

                        is EstadoAutenticacion.Autenticado -> {

                            Column(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(24.dp),
                                horizontalAlignment =
                                    Alignment.CenterHorizontally,
                                verticalArrangement =
                                    Arrangement.Center
                            ) {

                                Text(
                                    text = "Sesión iniciada",
                                    style = MaterialTheme
                                        .typography.headlineMedium
                                )

                                Spacer(
                                    modifier = Modifier.height(16.dp)
                                )

                                Text(
                                    text = estado.usuario.correo
                                )

                                Spacer(
                                    modifier = Modifier.height(24.dp)
                                )

                                Button(
                                    onClick = {
                                        authViewModel.cerrarSesion()
                                    }
                                ) {
                                    Text("Cerrar sesión")
                                }
                            }
                        }

                        else -> {

                            AuthNavigation(
                                authViewModel = authViewModel
                            )
                        }
                    }
                }
            }
        }
    }
}