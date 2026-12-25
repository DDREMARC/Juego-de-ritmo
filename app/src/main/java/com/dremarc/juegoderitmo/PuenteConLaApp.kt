package com.dremarc.juegoderitmo

interface PuenteConLaApp {
    val tienePermiso: Boolean
    val permisoDenegado: Boolean
    val oidoDisponible: Boolean
    val versionActual: String
    val estadoDeActualizacion: EstadoDeActualizacion
    val avisoDeActualizacion: String
    val latenciaDeSalidaMs: Int
    val etiquetaDeSincronia: String

    fun pedirPermiso()
    fun abrirAjustes()
    fun reintentarOido()
    fun buscarActualizacion()
    fun descargar()
    fun instalar()
    fun alEmpezarAJugar()
    fun controlDeMusica(boton: Int)
    fun ajustarSincronia(deltaMs: Int)
}
