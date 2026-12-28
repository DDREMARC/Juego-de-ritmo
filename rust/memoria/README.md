# memoria_rs

Libreria nativa (JNI) para leer y escribir el archivo de canciones guardadas. Solo el codec usa Rust en el juego.

- `src/codec.rs`: lee v1, v2, v3 y v4 con CRC32 y escribe v4 (v4 agrega la duracion de cada nota).
- `src/fusion.rs` (feature `fusion`): fusion de escuchas y ritmo. Medida: no gana a Kotlin, queda apagada.
- `src/indice.rs` (feature `indice`): indice por hash. Medida: pierde frente a Kotlin, queda apagado.

Probar en el PC (cargo test, compila el .so del host y corre las pruebas JVM diferenciales):

    rust/memoria/probar_host.sh
    JUEGO_MEDIR=1 rust/memoria/probar_host.sh '*MedicionNativaTest*'

Android: Gradle llama a `cargo ndk` (tarea `compilarRust`). Si falta cargo, cargo-ndk o el NDK, o si `JUEGO_SIN_RUST=1`, se omite y el juego usa Kotlin.

Cambiar `MotorNativo.forzarKotlin` (o `-Djuego.forzarKotlin=1`) fuerza Kotlin.
