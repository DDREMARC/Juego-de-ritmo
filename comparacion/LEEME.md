# Comparación de lenguajes para oír el ritmo

Misma lógica (FFT, 3 bandas, solo subidas, umbral del último segundo) en cuatro lenguajes.
Misma prueba: bombo falso a 174 BPM, 12 segundos, 200 vueltas, un cuadro cada 1/60 s.

| Lenguaje | Golpes (esperados ~34) | Tiempo por cuadro |
|---|---|---|
| Kotlin (el de la app) | 35 | 23,7 µs |
| C++ (`-O2`) | 35 | 23,3 µs |
| Rust (`-O`) | 35 | 23,4 µs |
| C# (.NET 8, Release) | 35 | 27,2 µs |

Un cuadro dura 16 700 µs. Los cuatro gastan menos de 0,17 % de ese tiempo. Empatan.

Se corre con `g++ -O2 detector.cpp`, `rustc -O detector.rs` y `dotnet run -c Release` dentro de `csharp/`. El de Kotlin es `DetectorDeGolpes.kt`.
