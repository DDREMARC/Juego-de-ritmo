# Juego-de-ritmo

La app se llama **Muxgara** (mux = mezcla, gara = garabato). El repositorio y el archivo del instalador conservan el nombre Juego-de-ritmo.

Un juego para Android que sigue la música que suena en tu teléfono.

**Hoy es una prueba, todavía sin obstáculos:** dos hilos de luz y un polígono que se mueven con el sonido interno del teléfono, sea una canción, un video o un audio, y un contador de golpes. No abre el micrófono y no graba nada. Usa internet solo para buscar versiones nuevas.

## Instalarla en tu teléfono

1. En el teléfono, abre [Releases](https://github.com/DDREMARC/Juego-de-ritmo/releases) y toca el archivo `.apk` de la versión más nueva.
2. Abre el archivo descargado y acepta instalar apps de esa fuente.

Si ya tenías otra versión, desinstálala primero: las versiones de prueba llevan una firma temporal que cambia cada vez. Lo que la app guarda en el teléfono (un archivo con la memoria de canciones y tu calibración de sincronía) se borra al desinstalar, y no guarda audio ni títulos en claro.

El **modo capturador** del menú (apagado de fábrica) aprende canciones aunque no estés jugando: deja un aviso fijo con el botón **Detener**, escucha solo cuando suena música y guarda lo mismo que el juego, en el mismo archivo. Solo usa el audio del teléfono, nunca el micrófono, y no guarda audio. Necesita el acceso a «Ver la canción» y, en Android 13 o más, el permiso de avisos. Se apaga solo tras 20 minutos sin música.

La pantalla de inicio tiene un botón **Buscar actualización**. Ya encuentra y descarga versiones nuevas, pero Android solo las instalará encima desde la primera versión con firma fija.

## Probarla

1. Pon una canción con el volumen a la mitad.
2. Abre el juego, acepta el permiso y toca **Jugar**. Android lo llama micrófono, pero solo se usa para el sonido interno.
3. Los hilos deben subir y bajar con la música, y el polígono debe latir con cada golpe.

| Qué ves | Qué pasa |
|---|---|
| El polígono late | Funciona con esa app |
| «Pon algo que suene» | No hay nada sonando |
| «Suena algo, pero no puedo oírlo» | Esa app o tu teléfono no lo permiten. Prueba con otra |
| «Tu teléfono no me dejó escuchar» | El teléfono no deja usar este oído. Hay que hacer el otro |

## Memoria de canciones

La primera vez que oye una canción en el piano, el juego la aprende: guarda cada nota, su tecla y cuánto la sostiene (toque corto o nota larga). Las veces siguientes ya sabe qué viene y las notas aparecen desde la memoria, con menos ayuda de lo que se oye en vivo. La ventana de acierto no cambia. El archivo de memoria pasó a la versión 4: esta versión lee los archivos viejos (v1, v2 y v3) y los reescribe en v4, pero las versiones anteriores del juego no pueden leer un archivo v4.

## Qué hay en cada archivo

Todo está en `app/src/main/java/com/dremarc/juegoderitmo/`.

| Archivo | Qué hace |
|---|---|
| `FuenteDeAudio.kt` | Lo que debe saber hacer cualquier «oído» |
| `OidoSimple.kt` | El oído de hoy: escucha la mezcla final del teléfono |
| `Latido.kt` | Calcula la fuerza del sonido y la vuelve un latido |
| `DetectorDeGolpes.kt` | Separa graves, medios y agudos, y avisa cuando hay un golpe |
| `DetectorDeSilencio.kt` | Distingue «no suena nada» de «no me dejan oírlo» |
| `CicloDelMundo.kt` | En cada cuadro junta el sonido, los golpes y el mundo |
| `MundoLateral.kt` y `Hilo.kt` | El mundo visto de lado: los dos hilos y el polígono |
| `Particulas.kt` | Las chispas de cada golpe |
| `JuegoGdx.kt` | Dibuja todo con libGDX |
| `MundoActivity.kt` | La pantalla del juego: abre y cierra el oído |
| `MainActivity.kt` y `PantallaInicio.kt` | El permiso, el botón Jugar y el de actualizar |
| `Actualizador.kt`, `Lanzamiento.kt` y `Version.kt` | Buscan, descargan y comprueban las versiones nuevas |

## Retos para ti

1. Cambia los tres números de `Latido`. ¿Qué pasa si se encoge en 0.05 segundos? ¿Y en 1?
2. Cambia los colores del mundo. Pista: están al final de `JuegoGdx.kt`.
3. Haz que salgan más chispas en cada golpe. Pista: `soltarChispas`.

## Compilar

GitHub lo compila solo en cada subida. En una computadora con el SDK de Android: `sh ./gradlew testDebugUnitTest assembleDebug`.
