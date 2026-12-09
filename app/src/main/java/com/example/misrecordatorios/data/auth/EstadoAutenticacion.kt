package com.example.misrecordatorios.data.auth

sealed interface EstadoAutenticacion {

    data object Inicializando : EstadoAutenticacion

    data object SinSesion : EstadoAutenticacion

    data object Cargando : EstadoAutenticacion

    data class Autenticado(
        val usuario: UsuarioAutenticado
    ) : EstadoAutenticacion

    data class Error(
        val mensaje: String
    ) : EstadoAutenticacion

    data object SesionInvalida : EstadoAutenticacion
}