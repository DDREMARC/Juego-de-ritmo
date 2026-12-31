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
    val musicaSonando: FichaDeMusica? get() = null
    val accesoALaMusica: Boolean get() = false
    val historialDeModos: String get() = ""
    val memoriaDeCanciones: MemoriaDeCanciones? get() = null
    val caducidadDeCanciones: Int get() = 0
    val modoCapturador: Boolean get() = false
    val avisoDeCaptura: String get() = ""
    val silencioJugando: Boolean get() = false
    val textoDeRecords: String get() = ""
    val sinAnimaciones: Boolean get() = false

    fun guardarRecords(texto: String) {}

    fun fijarCaducidadDeCanciones(indice: Int) {}

    fun fijarModoCapturador(encendido: Boolean) {}

    fun fijarSilencioJugando(encendido: Boolean) {}

    fun guardarHistorialDeModos(texto: String) {}

    fun pistaVista(clave: String): Boolean = false

    fun marcarPistaVista(clave: String) {}

    fun fijarSincronia(ms: Int) {}

    fun vibrar(ms: Int) {}

    fun registrarAlPausar(accion: () -> Unit) {}

    fun pedirAccesoALaMusica() {}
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
