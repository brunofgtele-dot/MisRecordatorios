package com.example.misrecordatorios

import android.app.Application
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.ViewModelStoreOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.misrecordatorios.data.auth.EstadoAutenticacion
import com.example.misrecordatorios.navigation.AppNavigation
import com.example.misrecordatorios.navigation.AuthNavigation
import com.example.misrecordatorios.ui.auth.AuthViewModel
import com.example.misrecordatorios.viewmodel.PreferenciasViewModel
import com.example.misrecordatorios.viewmodel.RecordatoriosViewModel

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

                            key(estado.usuario.uid) {

                                ContenidoAutenticado(
                                    application = application,
                                    uid = estado.usuario.uid,
                                    correo = estado.usuario.correo,
                                    preferenciasViewModel =
                                        preferenciasViewModel,
                                    onCerrarSesion = {
                                        authViewModel.cerrarSesion()
                                    }
                                )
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

@Composable
private fun ContenidoAutenticado(
    application: Application,
    uid: String,
    correo: String,
    preferenciasViewModel: PreferenciasViewModel,
    onCerrarSesion: () -> Unit
) {

    val propietario = remember(uid) {

        object : ViewModelStoreOwner {

            override val viewModelStore =
                ViewModelStore()
        }
    }

    DisposableEffect(propietario) {

        onDispose {

            propietario.viewModelStore.clear()
        }
    }

    val factory = remember(application, uid) {

        object : ViewModelProvider.Factory {

            @Suppress("UNCHECKED_CAST")
            override fun <T : ViewModel> create(
                modelClass: Class<T>
            ): T {

                if (
                    modelClass ==
                    RecordatoriosViewModel::class.java
                ) {

                    return RecordatoriosViewModel(
                        application = application,
                        uid = uid
                    ) as T
                }

                throw IllegalArgumentException(
                    "ViewModel desconocido."
                )
            }
        }
    }

    val recordatoriosViewModel: RecordatoriosViewModel =
        viewModel(
            viewModelStoreOwner = propietario,
            factory = factory
        )

    Column(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
    ) {

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(
                    horizontal = 12.dp,
                    vertical = 4.dp
                ),
            verticalAlignment = Alignment.CenterVertically
        ) {

            Text(
                text = correo,
                modifier = Modifier.weight(1f),
                style = MaterialTheme.typography.bodySmall
            )

            TextButton(
                onClick = onCerrarSesion
            ) {
                Text("Cerrar sesión")
            }
        }

        HorizontalDivider()

        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
        ) {

            AppNavigation(
                preferenciasViewModel =
                    preferenciasViewModel,
                recordatoriosViewModel =
                    recordatoriosViewModel
            )
        }
    }
}