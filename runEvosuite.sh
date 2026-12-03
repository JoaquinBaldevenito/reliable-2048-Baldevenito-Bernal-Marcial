#!/bin/bash
set -euo pipefail

EVOSUITE_JAR="evosuite-1.0.6.jar"
EVOSUITE_URL="https://github.com/EvoSuite/evosuite/releases/download/v1.0.6/evosuite-1.0.6.jar"
CLASSES=(
    "ar.edu.unrc.game2048.Board"
    "ar.edu.unrc.game2048.Cell"
    "ar.edu.unrc.game2048.Movement"
)
SEARCH_BUDGET=10000
SEED=2048

# 1. Verificar que esté activo Java 8 (requerido por EvoSuite 1.0.6)
JAVA_VER=$(java -version 2>&1 | awk -F '"' '/version/ {print $2}')
if [[ ! "$JAVA_VER" == 1.8* ]]; then
    echo "Error: EvoSuite 1.0.6 requiere Java 8 (detectado: $JAVA_VER)." >&2
    exit 1
fi

# 2. Descargar EvoSuite si no existe
if [ ! -f "$EVOSUITE_JAR" ]; then
    echo "Downloading EvoSuite..."
    wget -q "$EVOSUITE_URL" || curl -fL -o "$EVOSUITE_JAR" "$EVOSUITE_URL"
fi

# 3. Compilar proyecto y limpiar suites anteriores de EvoSuite
mvn clean compile
rm -f src/test/java/ar/edu/unrc/game2048/*_ESTest*.java

CLASS_PATH="$(pwd)/target/classes"

# 4. Generar tests con semilla fija y presupuesto determinista.
# Con MaxFitnessEvaluations, search_budget se interpreta como evaluaciones (no segundos).
for TARGET_CLASS in "${CLASSES[@]}"; do
    printf "\nGenerating EvoSuite tests for %s...\n" "$TARGET_CLASS"
    java -jar "$EVOSUITE_JAR" \
        -projectCP "$CLASS_PATH" \
        -class "$TARGET_CLASS" \
        -seed="$SEED" \
        -Dstopping_condition=MaxFitnessEvaluations \
        -Dsearch_budget="$SEARCH_BUDGET" \
        -Dtest_dir=src/test/java \
        -Duse_separate_classloader=false
done

# 5. Ejecutar la suite generada
mvn test -Pevosuite