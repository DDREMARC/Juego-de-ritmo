# Juego-de-ritmo

Un juego para Android que sigue la música que suena en tu teléfono.

**Hoy es solo la primera prueba:** un círculo que late con el sonido interno del teléfono, sea una canción, un video o un audio, y un contador de golpes. No abre el micrófono y no graba nada. Usa internet solo para buscar versiones nuevas.

## Instalarla en tu teléfono

1. En el teléfono, abre [Releases](https://github.com/DDREMARC/Juego-de-ritmo/releases) y toca el archivo `.apk` de la versión más nueva.
2. Abre el archivo descargado y acepta instalar apps de esa fuente.

Si ya tenías una versión anterior a la 0.3, desinstálala primero, una sola vez: desde la 0.3 la firma es fija y las versiones nuevas se instalan encima. Después, la app se actualiza sola desde su pantalla de inicio (**Buscar actualización**).

## Probarla

1. Pon una canción con el volumen a la mitad.
2. Abre el juego y acepta el permiso. Android lo llama micrófono, pero solo se usa para el sonido interno.
3. El círculo debe crecer con cada golpe.

| Qué ves | Qué pasa |
|---|---|
| El círculo late | Funciona con esa app |
| «Pon algo que suene» | No hay nada sonando |
| «Suena algo, pero no puedo oírlo» | Esa app o tu teléfono no lo permiten. Prueba con otra |
| «Tu teléfono no me dejó escuchar» | El teléfono no deja usar este oído. Hay que hacer el otro |

## Qué hay en cada archivo

Todo está en `app/src/main/java/com/dremarc/juegoderitmo/`.

| Archivo | Qué hace |
|---|---|
| `FuenteDeAudio.kt` | Lo que debe saber hacer cualquier «oído» |
| `OidoSimple.kt` | El oído de hoy: escucha la mezcla final del teléfono |
| `Latido.kt` | Calcula la fuerza del sonido y la vuelve un latido |
| `DetectorDeGolpes.kt` | Separa graves, medios y agudos, y avisa cuando hay un golpe |
| `DetectorDeSilencio.kt` | Distingue «no suena nada» de «no me dejan oírlo» |
| `PantallaCirculo.kt` | Dibuja el círculo y los mensajes |
| `MainActivity.kt` | Pide el permiso y abre o cierra el oído |

## Retos para ti

1. Cambia los tres números de `Latido`. ¿Qué pasa si se encoge en 0.05 segundos? ¿Y en 1?
2. Cambia el círculo por un triángulo. Pista: `drawPath`.
3. Haz que cambie de color cuando el latido pase de 0.8.

## Compilar

GitHub lo compila solo en cada subida. En una computadora con el SDK de Android: `sh ./gradlew testDebugUnitTest assembleDebug`.
