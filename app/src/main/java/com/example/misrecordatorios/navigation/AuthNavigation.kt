package com.example.misrecordatorios.navigation

import androidx.compose.runtime.Composable
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.example.misrecordatorios.ui.auth.AuthViewModel
import com.example.misrecordatorios.ui.auth.LoginScreen
import com.example.misrecordatorios.ui.auth.RegisterScreen

@Composable
fun AuthNavigation(
    authViewModel: AuthViewModel
) {

    val navController = rememberNavController()

    NavHost(
        navController = navController,
        startDestination = "login"
    ) {

        composable("login") {

            LoginScreen(
                viewModel = authViewModel,
                onIrRegistro = {
                    navController.navigate("registro") {
                        launchSingleTop = true
                    }
                }
            )
        }

        composable("registro") {

            RegisterScreen(
                viewModel = authViewModel,
                onVolverLogin = {
                    navController.popBackStack()
                }
            )
        }
    }
}