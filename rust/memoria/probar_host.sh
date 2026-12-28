#!/bin/bash
set -e
AQUI="$(cd "$(dirname "$0")" && pwd)"
RAIZ="$(cd "$AQUI/../.." && pwd)"
TRABAJO="${TRABAJO:-$(mktemp -d)}"
FILTRO="${1:-}"
cd "$AQUI"
cargo test --release --features fusion,indice
cargo build --release --features fusion,indice
LIB="$AQUI/target/release/libmemoria_rs.so"
[ -f "$LIB" ] || LIB="$AQUI/target/release/libmemoria_rs.dylib"
export JUEGO_MEMORIA_RS="$LIB"
PRINCIPAL="$RAIZ/app/src/main/java/com/dremarc/juegoderitmo"
PRUEBAS="$RAIZ/app/src/test/java/com/dremarc/juegoderitmo"
mkdir -p "$TRABAJO/src/main/kotlin" "$TRABAJO/src/test/kotlin"
for f in MotorNativo CodecDeCanciones FusionDeNotas IndiceDeHashes MemoriaDeCanciones RegistroDeNotas MemoriaDeLaCancion CancionesCapturadas FichaDeMusica; do
  cp "$PRINCIPAL/$f.kt" "$TRABAJO/src/main/kotlin/"
done
for f in MotorNativoTest FusionDeNotasTest; do
  [ -f "$PRUEBAS/$f.kt" ] && cp "$PRUEBAS/$f.kt" "$TRABAJO/src/test/kotlin/"
done
[ -f "$AQUI/medicion/MedicionNativaTest.kt" ] && cp "$AQUI/medicion/MedicionNativaTest.kt" "$TRABAJO/src/test/kotlin/"
cat > "$TRABAJO/settings.gradle.kts" <<'GRADLE'
rootProject.name = "probar-host"
GRADLE
cat > "$TRABAJO/build.gradle.kts" <<'GRADLE'
plugins { kotlin("jvm") version "2.0.21" }
repositories { maven("https://repo1.maven.org/maven2") }
dependencies {
    testImplementation("junit:junit:4.13.2")
    implementation("org.json:json:20240303")
    implementation("com.badlogicgames.gdx:gdx:1.12.1")
    implementation("com.badlogicgames.gdx:gdx-freetype:1.12.1")
}
tasks.test {
    maxHeapSize = "2g"
    environment("JUEGO_MEMORIA_RS", System.getenv("JUEGO_MEMORIA_RS") ?: "")
    systemProperty("juego.medir", System.getenv("JUEGO_MEDIR") ?: "")
    testLogging {
        events("passed", "failed", "skipped")
        showStandardStreams = true
        exceptionFormat = org.gradle.api.tasks.testing.logging.TestExceptionFormat.FULL
    }
}
GRADLE
cd "$TRABAJO"
if [ -n "$FILTRO" ]; then
  gradle test --offline --console=plain --tests "$FILTRO"
else
  gradle test --offline --console=plain
fi
