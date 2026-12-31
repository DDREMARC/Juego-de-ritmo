package com.dremarc.juegoderitmo

enum class Pictograma {
    TELEFONO_CON_MUSICA, FLECHAS_DE_JUGAR, EL_JUEGO_ESCUCHA,
    ORBE_Y_DEDO, ANILLO_CON_HUECO, DARDO_Y_ABANICO,
    TRES_TECLAS, NOTA_QUE_LLEGA, NOTA_LARGA,
    TRES_DEDOS, TECLA_QUE_SE_DIVIDE, DOS_DEDOS_ABIERTOS,
    NAVE_SUBE_Y_BAJA, NAVE_CON_PUERTA, NAVE_GOLPEADA,
    OLA_SUBE_Y_BAJA, OLA_CON_OBSTACULOS, OLA_AL_RITMO,
    MONIGOTE_SALTA, MONIGOTE_CON_MOCHILA, PAR_DE_CIRCULOS,
    MONIGOTE_VUELCA, MONIGOTE_PLANEA, MONIGOTE_EMBISTE,
    PUNTERIA, VIDA_Y_RACHA, COPA,
    BOTON_VOLVER, BOTON_CAMBIAR, BOTON_FIJAR,
    CANCION_APRENDIDA, LISTA_CON_RECORD, RECAPTURAR_Y_BORRAR,
}

class PanelDelManual(val titulo: String, val texto: String, val dibujo: Pictograma)

class PaginaDelManual(val titulo: String, val paneles: Array<PanelDelManual>)

object ContenidoDelManual {
    const val PANELES_MAXIMOS = 3

    val paginas: Array<PaginaDelManual> = arrayOf(
        PaginaDelManual(
            TextosDelManual.EMPEZAR,
            arrayOf(
                PanelDelManual(TextosDelManual.EMPEZAR_1_T, TextosDelManual.EMPEZAR_1, Pictograma.TELEFONO_CON_MUSICA),
                PanelDelManual(TextosDelManual.EMPEZAR_2_T, TextosDelManual.EMPEZAR_2, Pictograma.FLECHAS_DE_JUGAR),
                PanelDelManual(TextosDelManual.EMPEZAR_3_T, TextosDelManual.EMPEZAR_3, Pictograma.EL_JUEGO_ESCUCHA),
            ),
        ),
        PaginaDelManual(
            TextosDelManual.ORBE,
            arrayOf(
                PanelDelManual(TextosDelManual.ORBE_1_T, TextosDelManual.ORBE_1, Pictograma.ORBE_Y_DEDO),
                PanelDelManual(TextosDelManual.ORBE_2_T, TextosDelManual.ORBE_2, Pictograma.ANILLO_CON_HUECO),
                PanelDelManual(TextosDelManual.ORBE_3_T, TextosDelManual.ORBE_3, Pictograma.DARDO_Y_ABANICO),
            ),
        ),
        PaginaDelManual(
            TextosDelManual.PIANO,
            arrayOf(
                PanelDelManual(TextosDelManual.PIANO_1_T, TextosDelManual.PIANO_1, Pictograma.TRES_TECLAS),
                PanelDelManual(TextosDelManual.PIANO_2_T, TextosDelManual.PIANO_2, Pictograma.NOTA_QUE_LLEGA),
                PanelDelManual(TextosDelManual.PIANO_3_T, TextosDelManual.PIANO_3, Pictograma.NOTA_LARGA),
            ),
        ),
        PaginaDelManual(
            TextosDelManual.CUATRO,
            arrayOf(
                PanelDelManual(TextosDelManual.CUATRO_1_T, TextosDelManual.CUATRO_1, Pictograma.TRES_DEDOS),
                PanelDelManual(TextosDelManual.CUATRO_2_T, TextosDelManual.CUATRO_2, Pictograma.TECLA_QUE_SE_DIVIDE),
                PanelDelManual(TextosDelManual.CUATRO_3_T, TextosDelManual.CUATRO_3, Pictograma.DOS_DEDOS_ABIERTOS),
            ),
        ),
        PaginaDelManual(
            TextosDelManual.NAVE,
            arrayOf(
                PanelDelManual(TextosDelManual.NAVE_1_T, TextosDelManual.NAVE_1, Pictograma.NAVE_SUBE_Y_BAJA),
                PanelDelManual(TextosDelManual.NAVE_2_T, TextosDelManual.NAVE_2, Pictograma.NAVE_CON_PUERTA),
                PanelDelManual(TextosDelManual.NAVE_3_T, TextosDelManual.NAVE_3, Pictograma.NAVE_GOLPEADA),
            ),
        ),
        PaginaDelManual(
            TextosDelManual.OLA,
            arrayOf(
                PanelDelManual(TextosDelManual.OLA_1_T, TextosDelManual.OLA_1, Pictograma.OLA_SUBE_Y_BAJA),
                PanelDelManual(TextosDelManual.OLA_2_T, TextosDelManual.OLA_2, Pictograma.OLA_CON_OBSTACULOS),
                PanelDelManual(TextosDelManual.OLA_3_T, TextosDelManual.OLA_3, Pictograma.OLA_AL_RITMO),
            ),
        ),
        PaginaDelManual(
            TextosDelManual.MONIGOTE_1,
            arrayOf(
                PanelDelManual(TextosDelManual.MONIGOTE_1_1_T, TextosDelManual.MONIGOTE_1_1, Pictograma.MONIGOTE_SALTA),
                PanelDelManual(TextosDelManual.MONIGOTE_1_2_T, TextosDelManual.MONIGOTE_1_2, Pictograma.MONIGOTE_CON_MOCHILA),
                PanelDelManual(TextosDelManual.MONIGOTE_1_3_T, TextosDelManual.MONIGOTE_1_3, Pictograma.PAR_DE_CIRCULOS),
            ),
        ),
        PaginaDelManual(
            TextosDelManual.MONIGOTE_2,
            arrayOf(
                PanelDelManual(TextosDelManual.MONIGOTE_2_1_T, TextosDelManual.MONIGOTE_2_1, Pictograma.MONIGOTE_VUELCA),
                PanelDelManual(TextosDelManual.MONIGOTE_2_2_T, TextosDelManual.MONIGOTE_2_2, Pictograma.MONIGOTE_PLANEA),
                PanelDelManual(TextosDelManual.MONIGOTE_2_3_T, TextosDelManual.MONIGOTE_2_3, Pictograma.MONIGOTE_EMBISTE),
            ),
        ),
        PaginaDelManual(
            TextosDelManual.PARTIDA,
            arrayOf(
                PanelDelManual(TextosDelManual.PARTIDA_1_T, TextosDelManual.PARTIDA_1, Pictograma.PUNTERIA),
                PanelDelManual(TextosDelManual.PARTIDA_2_T, TextosDelManual.PARTIDA_2, Pictograma.VIDA_Y_RACHA),
                PanelDelManual(TextosDelManual.PARTIDA_3_T, TextosDelManual.PARTIDA_3, Pictograma.COPA),
            ),
        ),
        PaginaDelManual(
            TextosDelManual.BOTONES,
            arrayOf(
                PanelDelManual(TextosDelManual.BOTONES_1_T, TextosDelManual.BOTONES_1, Pictograma.BOTON_VOLVER),
                PanelDelManual(TextosDelManual.BOTONES_2_T, TextosDelManual.BOTONES_2, Pictograma.BOTON_CAMBIAR),
                PanelDelManual(TextosDelManual.BOTONES_3_T, TextosDelManual.BOTONES_3, Pictograma.BOTON_FIJAR),
            ),
        ),
        PaginaDelManual(
            TextosDelManual.CANCIONES,
            arrayOf(
                PanelDelManual(TextosDelManual.CANCIONES_1_T, TextosDelManual.CANCIONES_1, Pictograma.CANCION_APRENDIDA),
                PanelDelManual(TextosDelManual.CANCIONES_2_T, TextosDelManual.CANCIONES_2, Pictograma.LISTA_CON_RECORD),
                PanelDelManual(TextosDelManual.CANCIONES_3_T, TextosDelManual.CANCIONES_3, Pictograma.RECAPTURAR_Y_BORRAR),
            ),
        ),
    )
}
