package com.dremarc.juegoderitmo

class Caracteristicas {
    var nivel = 0f
    var flujo = 0f
    var planitud = 0f
    var centroideHz = 0f
    var percusivo = 0f
    var golpes = 0

    fun copiarDe(otra: Caracteristicas) {
        nivel = otra.nivel
        flujo = otra.flujo
        planitud = otra.planitud
        centroideHz = otra.centroideHz
        percusivo = otra.percusivo
        golpes = otra.golpes
    }
}
