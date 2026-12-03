# RUN.md — Comandos rápidos por Assignment

Todos los comandos se corren desde la raíz del repo.

## Requisitos

```bash
mise install                 # instala Java 11 (mise.toml)
java -version                # 11.x
mvn -version
python3 --version
pip install requests         # solo para oasis.py
```

> **Java:** el proyecto compila a bytecode Java 8, pero corre con Java 11 (mise).
> **EvoSuite 1.0.6 necesita Java 8** para ejecutar sus tests generados:
> usar `mise exec java@temurin-8 -- <comando>`.
> **Daikon necesita Java 11+** (el Java del repo).

---

## Comandos generales

```bash
mvn clean compile            # compilar
mvn clean test               # tests manuales (perfil `manual`, activo por defecto)
mvn test -Pmanual            # idem explícito
mvn exec:java -Dexec.mainClass="ar.edu.unrc.game2048.MainCLI"   # jugar (seed aleatoria)
java -ea -cp target/classes ar.edu.unrc.game2048.MainCLI        # jugar con asserts
java -ea -cp target/classes ar.edu.unrc.game2048.MainCLI --seed 12345   # partida reproducible
```

`MainCLI` imprime la seed usada (`Seed: N`). Si no se pasa `--seed`, genera una
aleatoria; para repetir la partida, volver a ejecutar con esa seed. También se
acepta `--seed=N` y un tablero inicial opcional:
`MainCLI --seed 12345 '[0,0,0,0,4,2,0,0,0,0,0,0,2,2,2,2]'`.

---

## Assignment 1 — Tests manuales, bugs y refactor

```bash
mvn clean compile
mvn test                     # correr la suite manual
```

Tests: `src/test/java/ar/edu/unrc/game2048/{CellTest,BoardTest,MovementTest}.java`.

---

## Assignment 2 — Cobertura y mutación (suite manual + Randoop)

### Cobertura y mutación de la suite manual

```bash
mvn clean test jacoco:report -Pmanual     # reporte en target/site/jacoco/
mvn test-compile pitest:mutationCoverage -Pmanual   # reporte en target/pit-reports/
```

### Generar tests con Randoop

```bash
mvn clean compile
java -cp "lib/randoop-all-4.3.4.jar:target/classes" randoop.main.Main gentests \
  --testclass=ar.edu.unrc.game2048.Cell \
  --testclass=ar.edu.unrc.game2048.Board \
  --testclass=ar.edu.unrc.game2048.Movement \
  --randomseed=2048 \
  --deterministic=true \
  --time-limit=0 \
  --generated-limit=1000 \
  --omit-methods='^ar\.edu\.unrc\.game2048\.AddRandomTile\(\)$' \
  --junit-output-dir=src/test/java \
  --junit-package-name=randoopTests
```

Opciones: `--generated-limit=N` (en vez de `--time-limit`, para que no dependa de la velocidad de la máquina), agregar `--testclass=...`, cambiar `--junit-output-dir`.

`--omit-methods` excluye `AddRandomTile()` sin seed. 

### Correr/medir la suite de Randoop

```bash
mvn clean test jacoco:report -Prandoop
mvn test-compile pitest:mutationCoverage -Prandoop
```

---

## Assignment 3 — EvoSuite + Fuzzing

### Generar tests con EvoSuite

```bash
mise exec java@temurin-8 -- ./runEvosuite.sh
```

El script descarga `evosuite-1.0.6.jar` si falta, compila, genera tests para
`Board`, `Cell` y `Movement` con seed fija y presupuesto determinista, y corre
`mvn test -Pevosuite`.

La generación usa `-seed=2048`, `-Dstopping_condition=MaxFitnessEvaluations` y
`-Dsearch_budget=10000`. Con esa stopping condition, `search_budget` se
interpreta como cantidad de evaluaciones de fitness, no como segundos. 10.000
evaluaciones es comparable al presupuesto anterior de 60 s y genera una suite de
tamaño similar. La búsqueda es reproducible; EvoSuite puede reordenar o elegir
aserciones equivalentes, así que el archivo generado no siempre es byte-idéntico.

Equivalente manual por clase:

```bash
mise exec java@temurin-8 -- java -jar evosuite-1.0.6.jar \
  -projectCP "$(pwd)/target/classes" -class ar.edu.unrc.game2048.Board \
  -seed=2048 -Dstopping_condition=MaxFitnessEvaluations \
  -Dsearch_budget=10000 -Dtest_dir=src/test/java \
  -Duse_separate_classloader=false
```

### Correr/medir la suite de EvoSuite

```bash
mise exec java@temurin-8 -- mvn clean test -Pevosuite
mvn clean test jacoco:report -Pevosuite
mvn test-compile pitest:mutationCoverage -Pevosuite
```

### Fuzzer del CLI (Assignment 3)

```bash
mvn clean compile
python3 fuzzer.py              # 20 trials, secuencias de 1000–50000 movimientos
```

El runner ya ejecuta Java con `-ea`. Editar `main()` de `fuzzer.py` para cambiar
`trials` o `RandomFuzzer(min_length, max_length)`.

---

## Assignment 4 — Daikon (trazas e invariantes)

### 1. Traza de tests manuales

```bash
mvn clean test-compile

CP="lib/daikon.jar:target/classes:target/test-classes:$(mvn -q dependency:build-classpath -Dmdep.includeScope=test -DforceStdout)"

java -cp "$CP" daikon.Chicory \
    --ppt-select-pattern='^ar\.edu\.unrc\.game2048\.(Board|Cell)(\.|:::)' \
    --dtrace-file=ConsoleLauncherManual.dtrace.gz \
    --output-dir=daikon-traces \
    org.junit.platform.console.ConsoleLauncher \
    --select-class=ar.edu.unrc.game2048.CellTest \
    --select-class=ar.edu.unrc.game2048.BoardTest

java -cp lib/daikon.jar daikon.Daikon \
    -o daikon-invariants/ConsoleLauncherManual.inv.gz \
    daikon-traces/ConsoleLauncherManual.dtrace.gz \
    > daikon-invariants/daikon-output-manual.txt
```

### 2. Traza de Randoop

```bash
mvn clean test-compile

CP="lib/daikon.jar:target/classes:target/test-classes:$(mvn -q dependency:build-classpath -Dmdep.includeScope=test -DforceStdout)"

java -cp "$CP" daikon.Chicory \
    --ppt-select-pattern='^ar\.edu\.unrc\.game2048\.(Board|Cell)(\.|:::)' \
    --dtrace-file=ConsoleLauncherRandoop.dtrace.gz \
    --output-dir=daikon-traces \
    org.junit.platform.console.ConsoleLauncher \
    --select-package=randoopTests
```

Requisito: haber generado antes los tests de Randoop (Assignment 2).

### 3. Traza del Fuzzer CLI

```bash
mvn clean compile
python3 -c "import random, fuzzer; random.seed(0); print(fuzzer.RandomFuzzer(1000, 50000).fuzz(), end='')" \
  | java -cp "lib/daikon.jar:target/classes" daikon.Chicory \
      --ppt-select-pattern='^ar\.edu\.unrc\.game2048\.(Board|Cell|MainCLI)(\.|:::)' \
      --dtrace-file=FuzzerCLI.dtrace.gz \
      --output-dir=daikon-traces \
      ar.edu.unrc.game2048.MainCLI --seed 0
```

### 4. Inferencia Randoop + Fuzzer

```bash
java -cp lib/daikon.jar daikon.Daikon \
    -o daikon-invariants/ConsoleLauncherRandoop.inv.gz \
    daikon-traces/ConsoleLauncherRandoop.dtrace.gz daikon-traces/FuzzerCLI.dtrace.gz \
    > daikon-invariants/daikon-output-randoop-fuzzer.txt
```

### 5. Traza EvoSuite (script)

```bash
mvn clean
./scripts/daikon-evosuite.sh
# genera daikon-traces/evosuite.dtrace.gz y
# daikon-invariants/daikon-output-evosuite.txt
```

### 6. Traza EvoSuite + Fuzzer (script)

```bash
mvn clean
./scripts/daikon-evosuite-fuzzer.sh
# genera fuzzer1..5.dtrace.gz y
# daikon-invariants/daikon-output-evosuite-fuzzer.txt
```

### 7. Salida legible por clase (a partir de una traza)

```bash
# Cell
java -cp lib/daikon.jar daikon.Daikon \
  --config_option daikon.split.PptSplitter.disable_splitting=true \
  --ppt-select-pattern='^ar\.edu\.unrc\.game2048\.Cell[.:]' \
  --no_text_output -o daikon-invariants/cell.inv.gz daikon-traces/evosuite.dtrace.gz
java -cp lib/daikon.jar daikon.PrintInvariants --suppress_redundant \
  daikon-invariants/cell.inv.gz > daikon-invariants/cell-invariants.txt

# Board
java -cp lib/daikon.jar daikon.Daikon \
  --config_option daikon.split.PptSplitter.disable_splitting=true \
  --ppt-select-pattern='^ar\.edu\.unrc\.game2048\.Board[.:]' \
  --no_text_output -o daikon-invariants/board.inv.gz daikon-traces/evosuite.dtrace.gz
java -cp lib/daikon.jar daikon.PrintInvariants --suppress_redundant \
  daikon-invariants/board.inv.gz > daikon-invariants/board-invariants.txt
```

Formatos alternativos de `PrintInvariants`: `--format daikon|java|jml|esc|dbc`.

### 8. Inferencia con todas las trazas juntas (script)

```bash
./scripts/daikon-all-traces.sh
# genera daikon-invariants/ConsoleLauncherAllTraces.inv.gz y
# daikon-invariants/daikon-output-all-traces.txt
```

Corre Daikon sobre las **9 trazas** ya recolectadas (manual, Randoop, EvoSuite,
`FuzzerCLI` y `fuzzer1`…`fuzzer5`) en vez de sobre subconjuntos. No regenera las
trazas: hay que haber corrido antes los pasos 1–6. Resultado: **142 PPTs** y
**751 invariantes** de `Board`/`Cell`; en `Board:::OBJECT` desaparecen las
espurias `score % this.size == 0` y `spawner == AddTileDeterministic`, mientras
que se mantienen `score % DEFAULT_SIZE == 0`, `size >= 1` y las invariantes
genuinas de `Cell`.

---

## Assignment 5 — Tablero inicial, fuzzing de tableros y OASIs

### Jugar con tablero inicial

```bash
mvn clean -q -DskipTests compile
java -ea -cp target/classes ar.edu.unrc.game2048.MainCLI '[0,0,0,0,4,2,0,0,0,0,0,0,2,2,2,2]'
```

### Fuzzer basado en gramática (tableros válidos)

```bash
mvn clean -q -DskipTests compile
python3 board_fuzzer.py --count 1000 --seed 2048
```

Opciones: `--count N` (default 1000), `--seed N` (reproducible), `--output PATH`
(default `grammar-based-fuzzer/fuzzed_boards.txt`).

### Fuzzer de mutaciones (tableros inválidos)

```bash
python3 mutation_fuzzer.py \
  --input grammar-based-fuzzer/fuzzed_boards.txt \
  --fails grammar-based-fuzzer/fails.txt \
  --mutants 10 --max-mutations 2 --seed 2048
```

Opciones: `--input` (requerido), `--output` (default `grammar-based-fuzzer/mutated_boards.txt`),
`--fails` (default `grammar-based-fuzzer/fails.txt`), `--mutants N` (mutantes por tablero,
default 1), `--max-mutations N` (default 3), `--seed N`.

### OASIs (mejora de oráculos con LLM)

```bash
echo 'LLM_API_KEY=sk-or-...' > .env   # el .env está en .gitignore
set -a; source .env; set +a

python3 oasis.py --case 1             # casos 1, 2 o 3
python3 oasis.py                      # menú interactivo (código/asercion propios)
python3 oasis.py --case 3 --max-iterations 5 --debug
```

Opciones: `--case {1,2,3}`, `--model MODEL`, `--base-url URL`,
`--max-iterations N` (default 3), `--debug` (prompts y respuestas crudas por stderr).

Salidas de ejemplo: `oasis-output.txt`, `oasis-output-case2.txt`, `oasis-output-case3.txt`.

---

## Limpieza

```bash
mvn clean
rm -rf target/daikon-es-src target/daikon-es-classes
```

Los reportes quedan en:
- JaCoCo: `target/site/jacoco/`
- PIT: `target/pit-reports/`
- Daikon: `daikon-invariants/` (trazas en `daikon-traces/`)
