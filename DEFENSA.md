# Defensa oral — Reliable 2048 (Baldevenito, Bernal, Marcial)

Estado medido sobre `main` = `5d26cb9` (02/12/2026). Todos los números marcados
**"hoy"** se midieron con los perfiles Maven existentes, sin tocar código.

---

## 0. Auditoría rápida contra lo que pidió el profe al otro grupo

| Exigencia | Estado | Evidencia | Qué decir |
|---|:-:|---|---|
| Flaky resuelto con random con **seed fija** | ❌ | `AddRandomTile.java:11,13` usa `Math.random()` sin seed. `Board.java:68-71`: `Board(int)` usa `AddTileDeterministic` | Lo resolvimos con Strategy (stub determinístico). Reconocer el trade-off (sección 2) y explicar cómo se haría con seed. |
| `MainCLI`/fuzzer juegan un juego random real | ❌ | `MainCLI.java:13` → `new Board()` → determinístico (siempre un 2 en la "primera" celda vacía del `HashSet`) | Lo admitimos en el informe A3 ("slightly reducing state space diversity"). |
| Randoop re-corrido con Board y Cell después del flaky | ⚠️ | A3: 1243 tests con `--time-limit=30` sobre Cell, Board y Movement, después del refactor. Sin `--randomseed` explícito (usa el default **0**) | Sí se re-corrió después del Strategy, pero con seed implícita y límite por tiempo (no es 100% reproducible). |
| EvoSuite con seed fija | ❌ | `runEvosuite.sh`: solo `-Dsearch_budget=60`, sin `-seed` | EvoSuite igual es estable al *ejecutar* (mockea Random), pero la *generación* no es reproducible. |
| Daikon con **todos** los tests | ⚠️ | 4 inferencias separadas: manual, randoop+fuzzer, evosuite, evosuite+fuzzer (`daikon-invariants/`). Ninguna junta los 4 | No hay una corrida "todo junto". Se puede argumentar con la comparación, pero el profe lo va a notar. |
| Daikon: mostrar invariantes y cuáles son espurias | ✅ | `ASSIGNMENT-4-...md` §3.1–3.4, ≥5 de Board y ≥5 de Cell clasificadas | Bien cubierto. |
| Fuzzer con ~10.000 iteraciones | ⚠️ | CLI fuzzer: 20 + 100 + 30 = **150** corridas (A3). Pero en A5 el **mutation fuzzer de tableros corrió 10.000 mutantes** y el grammar fuzzer 2.000 | Decir que las 10k están en A5. Para el CLI: 1 corrida ≈ 0,13 s → 10k ≈ 22 min secuencial. |
| Arnés que permita enchufar otro fuzzer | ⚠️ | `fuzzer.py`: `Fuzzer`/`Runner` separados, pero hay un solo fuzzer. `board_fuzzer.py` + `mutation_fuzzer.py`: **dos fuzzers distintos sobre el mismo `Fuzzer` base y el mismo `BoardCLIRunner`** (el mutation lo extiende como `MutantCLIRunner`) | Mostrar A5 como la demostración de intercambiabilidad. |
| Tableros de distintos tamaños | ⚠️ | `Board(int)` y `Board(int, AddTileStrategy)` existen. EvoSuite generó 1x1, 3x3. MainCLI y fuzzer solo 4x4. Tests manuales casi todos 4x4 | Daikon dejó la espuria `DEFAULT_SIZE != size-1` ("nunca 5x5") justamente por esto (A4 §3.4.2). |
| OASIs: ~10 candidatas, elegir una e iterar FP/FN | ✅/⚠️ | `oasis.py` + `ASSIGNMENT-5-...md`: 3 casos (`abs`, `Cell.mergeWith`, `Movement.mergeCells`), hasta 3 vueltas, FP con tests y FN con mutantes | Iteramos bien. No generamos "10 candidatas": partimos de **una** (en el caso 2, la de Daikon). |
| Tags por fase | ⚠️ | Solo `testing-baseline` (A1) y `baseline` (A2 fase 1) | El enunciado pedía tags en cada fase de A2/A3. Si preguntan: los commits/PRs marcan cada fase. |

---

## 1. Resumen por assignment

### A1 — Tests unitarios, bugs, refactor
**Pedido:** ≥1 test por método público de `Cell` y `Board`, reportar bugs, corregir, identificar un problema de diseño y refactorizar.

**Hicimos:** `CellTest`, `BoardTest`, `MovementTest` (hoy 26 + 83 + 5 = **114 tests**). Commit `b8228c0` (tag `testing-baseline`).

**Bugs encontrados y corregidos:**
1. **`moveDown` perdía la fila 0**: el loop era `for (row = size-1; row > 0; row--)` → nunca miraba la fila 0. Desapareció con el refactor (`b8228c0`).
2. **`Cell` aceptaba valores inválidos**: solo chequeaba `value < 0`; aceptaba `1`, `3`, `6`… Se agregó `value == 1` y potencia de 2 (`Cell.java`, constructor).
3. **`isLosingBoard` ignoraba la última columna**: `c + 1 < size - 1` → nunca comparaba las columnas `size-2` y `size-1`; declaraba derrota con una fusión posible. Fix `6555044`.
4. **`canMergeWith(null)` tiraba NPE** → ahora devuelve `false` (`4a7e332`).

**Problema de diseño + refactor:** los 4 `moveX()` eran ~50 líneas copiadas cada uno (de ahí salió el bug 1). Se extrajo `Movement.move(board, dir)` y `Board.Direction(dRow, dCol)`, con un único `applyMove` (`Board.java:466`).

**Abrir si piden código:** `Board.java:466` (`applyMove`), `Movement.java:54-118`, `Board.java:392` (`isLosingBoard`), `git show 6555044`.

**Discutible:**
- `Direction.UP(1,0)` no es "mover hacia arriba", es "recorrer de arriba hacia abajo". Confunde.
- `canMergeWith` devuelve `false` si `this == other` (decisión de `4a7e332`). **Ver el hallazgo de la sección 7.**

### A2 — Cobertura, mutación, Randoop, `repOK()`
| Fase | Line | Branch | Mutation | Strength |
|---|--:|--:|--:|--:|
| Baseline (tag `baseline`) | 88% | 85% | 78% | 87% |
| Mejorada | 88% | **90%** | 88% | **98%** |
| Randoop (`--time-limit=10`) | 74% | 65% | 63% | 84% |

- **Flaky:** Randoop generaba aserciones sobre el tablero, pero `addRandomTile` usaba `Math.random()` → fallaban al re-ejecutar. **Solución: Strategy** (`AddTileStrategy`, `AddRandomTile`, `AddTileDeterministic`; `Board(int)` usa el determinístico).
- **`repOK()`** con `@CheckRep` (Randoop lo detecta y lo usa como oráculo): `Cell.java:285`, `Board.java:552`.
- Segunda corrida de Randoop: 0 violaciones de `repOK`, 0 bugs.

### A3 — EvoSuite + fuzzer
| Suite (código de A3, 237 mutantes) | Tests | Line | Branch | Mutation | Strength |
|---|--:|--:|--:|--:|--:|
| Manual | 101 | 76% | 74% | 75% (177) | 100% |
| Randoop (`--time-limit=30`) | 1243 | 71% | 66% | 62% (148) | 95% |
| EvoSuite (`search_budget=60`) | 83 | 82% | 80% | 74% (175) | 89% |

- **Problema técnico:** con `pitest-junit5-plugin`, 197/237 mutantes dieron `RUN_ERROR` (EvoSuite inyecta interfaces y PIT no puede redefinir la clase) → **83% falso**. Sacando el plugin quedan los números reales.
- **Fuzzer:** `RandomFuzzer.fuzz()` (`fuzzer.py:111`), largo uniforme en `[min,max)`, teclas uniformes, termina en `q`. `CLIRunner` con `-ea` → `assert board.repOK()` después de cada movimiento (`MainCLI.java:110`). 150 corridas, 0 fallas.
- **Bugs:** ninguno.

### A4 — Daikon
- 4 trazas/inferencias: manual, Randoop + fuzzer, EvoSuite, EvoSuite + 5 partidas de fuzzer con seed (`scripts/daikon-evosuite*.sh`).
- `--ppt-select-pattern='^ar\.edu\.unrc\.game2048\.(Board|Cell)(\.|:::)'`.
- Manual: 129 PPTs, 734 invariantes. Detalle en la sección 4.

### A5 (por si sale): fuzzer de tableros y OASIs
- `Board(String)` + `MainCLI '[...]'`. Grammar fuzzer: 2.000 tableros, 0 fallas. **Mutation fuzzer: 10.000 mutantes → 100 FAIL → 3 bugs reales en el parser** (aceptaba >2048, `00`/`02`, espacios). Corregidos con tests de regresión; re-corrida: 0 FAIL.
- OASIs: sección 5.

---

## 2. Randoop vs EvoSuite

| | Randoop | EvoSuite |
|---|---|---|
| Estrategia | Aleatoria **dirigida por feedback**: arma secuencias de llamadas, las ejecuta, descarta las que tiran excepción o rompen contratos, y reusa las válidas | **Algoritmo genético** (MOSA/WholeSuite): evoluciona suites que maximizan cobertura de ramas (*branch distance*) y después minimiza |
| Oráculo | Valores observados (regresión) + `@CheckRep` + contratos (`equals`/`hashCode`) | Valores observados (regresión) + excepciones + `repOK` |
| Nuestros números (A3) | 1243 tests, 71/66%, mut 62%, strength 95% | 83 tests, 82/80%, mut 74%, strength 89% |
| **Hoy** (código actual, 281 mutantes) | line 58%, branch 54%, **mut 52%** (147/281), strength 95% | **mut 63%** (177/281), strength 88% |
| Pros | JUnit puro, sin runtime; strength alta; rápido | Pocos tests, más cobertura, llega a ramas defensivas y a `AddRandomTile` |
| Contras | Miles de tests ilegibles; no llega a ramas con condiciones específicas | Necesita runtime y Java 8 (`EvoRunner`); rompe PIT con JUnit5; tests largos con nombres genéricos |

*Por qué bajó Board hoy:* los tests generados son de A3, pero después se agregó `Board(String)` y su parser (A5). Randoop y EvoSuite no lo cubren (manual sí: 157/168 mutantes de Board).

### Cómo evita los flaky cada herramienta
- **Randoop:**
  1. Seed fija **por defecto: `--randomseed=0`**. Con el mismo comando genera lo mismo, salvo que corte por `--time-limit` (depende de la velocidad de la máquina). `--deterministic=true` exige reemplazar el límite de tiempo por `--generated-limit`/`--output-limit`.
  2. Ejecuta cada secuencia mientras genera y **re-ejecuta los tests antes de emitirlos**. Si un test se comporta distinto, lo trata como flaky según `--flaky-test-behavior` (`HALT`/`DISCARD`/`OUTPUT`) y lista los métodos sospechosos de no determinismo.
  3. No pone aserciones sobre valores que sabe no deterministas (por ejemplo, el `hashCode` de `Object`).
- **EvoSuite:**
  1. Instrumenta el bytecode con su **runtime** (`evosuite-standalone-runtime` + `*_scaffolding`): reemplaza `java.util.Random`/`Math.random` (`Random.setNextRandom(...)`), el reloj (`System.currentTimeMillis`), el sistema de archivos (VFS), la red, `System.in` y los hilos.
  2. Resetea el estado estático entre tests.
  3. `-seed N` fija la búsqueda genética. Con `search_budget` en **segundos** igual no es 100% reproducible; para eso hay que usar `-Dstopping_condition=MaxFitnessEvaluations`.
- **Nosotros:** Strategy + stub determinístico. **Trade-off:** es fácil y los tests quedan estables, pero **se testea un stub y no el código random real**:
  - `AddRandomTile` tiene 0% en las suites manual y Randoop.
  - En EvoSuite tiene línea 88%, pero hoy **0/6 mutantes muertos**, porque el Random está mockeado.
  - Los invariantes de Daikon salieron sesgados (`spawner` siempre determinístico).
  - El juego del CLI nunca fue random.

  **Con seed** se inyecta `java.util.Random(seed)` en `AddRandomTile`: se ejecuta **el código de producción**, el test es reproducible y una falla del fuzzer se reproduce con la misma seed. Por eso el profe prefiere seed.

---

## 3. Fuzzer

- **Arquitectura (Fuzzing Book):** `Fuzzer.fuzz()` genera **un** input; `Runner.run(inp)` ejecuta el programa y clasifica el resultado como `PASS`, `FAIL` (exit ≠ 0 o algo en stderr, por ejemplo un `AssertionError` de `repOK`) o `UNRESOLVED` (timeout de 10 s). `Fuzzer.runs(runner, n)` combina **cualquier** fuzzer con **cualquier** runner.
- **Corridas CLI:** 20 (1.000–50.000 movimientos) + 100 (10–50) + 30 (500–2.000) = 150, todas PASS. Más las partidas de Daikon: 1 `FuzzerCLI` y 5 con seed.
- **Corridas A5:** 2.000 grammar + **10.000 mutation** de tableros.
- **Por qué no llega a 2048:** con teclas uniformes al azar, en 4x4 el tablero se llena y llega a *Game Over* con fichas de 128 a 256 (máximo 256 en A3). Ganar requiere estrategia (mantener la ficha grande en una esquina). Además, en nuestro CLI siempre sale un 2 en la "primera" celda vacía (estrategia determinística), lo que reduce la variedad. Los movimientos que sobran después del *Game Over* se ignoran.
- **Debilidad del oráculo:** `repOK` es **estructural**. Un bug que fusione `[2,2,2,2]` en `[8]`, o que sume mal el puntaje, deja el tablero estructuralmente válido y pasa.
- **10k corridas:** 1 corrida ≈ 0,13 s (medido hoy: 20 trials en 2,6 s) → 10.000 ≈ 22 min en secuencia, o 2 a 3 min con 12 procesos en paralelo.

---

## 4. Daikon

**Comandos** (detalle en `ASSIGNMENT-4-...md` §1.2):
```bash
java -cp "$CP" daikon.Chicory --ppt-select-pattern='^ar\.edu\.unrc\.game2048\.(Board|Cell)(\.|:::)' \
  --dtrace-file=ConsoleLauncherManual.dtrace.gz --output-dir=daikon-traces \
  org.junit.platform.console.ConsoleLauncher --select-class=...CellTest --select-class=...BoardTest
java -cp lib/daikon.jar daikon.Daikon -o X.inv.gz daikon-traces/*.dtrace.gz > X.txt
./scripts/daikon-evosuite.sh ; ./scripts/daikon-evosuite-fuzzer.sh
```
**Cómo funciona:** Chicory instrumenta la entrada y la salida de cada método y vuelca las variables visibles en el `.dtrace`. Daikon prueba plantillas (`x > 0`, `x == y`, `x one of {…}`, `a % b == 0`, …) y reporta las que **nunca** fueron falsificadas: ENTER = pre, EXIT = post, OBJECT = invariante de clase.

**Invariantes clave** (`daikon-invariants/*.txt`):

| Invariante | PPT | Clasificación | Por qué |
|---|---|---|---|
| `this.value >= 0` | Cell OBJECT | Correcta y útil | Está en `repOK` |
| `this.value >= Cell.EMPTY.value` | Cell OBJECT | Trivial | Es lo mismo que la anterior (EMPTY = 0) |
| `2*this.value - return.value == 0` | `Cell.mergeWith` EXIT | Correcta y útil | La ley de la fusión (aparece con el fuzzer) |
| `this.value one of {2,4}` (si `return==true`) | `canMergeWith` | **Espuria** | Los tests solo fusionaban 2 y 4. `new Cell(8).canMergeWith(new Cell(8))` la rompe |
| `return.value one of {4,8}` | `mergeWith` | **Espuria** | Ídem; la eliminan las partidas del fuzzer |
| `this.score >= 0` | Board OBJECT | Correcta y útil | Está en `repOK` |
| `this.size == size(this.grid[])` | Board OBJECT | Correcta y útil | Parcialmente en `repOK` |
| `this.score % DEFAULT_SIZE == 0` | Board OBJECT | **Correcta, pero por casualidad de nombre** | El score solo suma fichas ≥ 4 que son potencias de 2 → siempre múltiplo de 4. Daikon usó la constante que vale 4. Candidata para `repOK` |
| `this.score % this.size == 0` | Board OBJECT | **Espuria** | En 3x3 una fusión de 2+2 da 4 y 4 % 3 ≠ 0. Persiste porque nadie juega en otros tamaños |
| `DEFAULT_SIZE != size(grid[])-1` | Board OBJECT | **Espuria** | "Nunca 5x5". `new Board(5)` la rompe |
| `WINNING_VALUE > this.score` | Board OBJECT | **Espuria** | Aparece en manual **y en Randoop + fuzzer**; la eliminó EvoSuite + fuzzer (una partida de 2268) |
| `spawner` siempre `AddTileDeterministic` | Board OBJECT | **Espuria, consecuencia del Strategy** | El juego real usa `AddRandomTile`. Sigue en Randoop + fuzzer |
| `this.spawner != null` | Board OBJECT (manual) | Útil, pero **falsa** en el código actual | EvoSuite construye `new Board(2, null)` y desaparece → el constructor no valida `spawner` |

**Daikon vs `repOK()`:**
- Daikon encontró: `value >= 0`, `score >= 0`, `grid != null`, `size >= 1` (solo con EvoSuite).
- **No puede expresar** "potencia de 2" como invariante global, `value != 1`, ni "toda celda cumple `repOK`" (cuantificación anidada sobre una matriz 2D).
- Aportó lo que `repOK` no tiene: `score % 4 == 0`, la ley de `mergeWith` y `spawner != null`.

**⚠️ Ojo con el informe A4 §3.4.1:** dice que la traza Randoop + fuzzer tiene "complete games with high-value tiles such as 2048". Pero `daikon-output-randoop-fuzzer.txt` todavía muestra `WINNING_VALUE > this.score` y `spawner == AddTileDeterministic`. Esa frase está exagerada: si la marcan, corregirla en el momento.

---

## 5. OASIs explicado simple

Un **oráculo** (aserción/postcondición) decide si una ejecución es correcta. Puede fallar de dos maneras:

- **Falso positivo (demasiado fuerte):** la aserción **falla con el programa correcto**. Ejemplo: `\result >= 0` para `abs` falla con `abs(Integer.MIN_VALUE)` (desbordamiento). *Se busca con tests/inputs* que el programa maneja bien pero la aserción rechaza.
- **Falso negativo (demasiado débil):** la aserción **no falla con un programa incorrecto**. Ejemplo: `\result.size() <= nonEmpty.size()` en `mergeCells` acepta un mutante que nunca fusiona. *Se busca con mutantes* que la aserción no detecta.

**Loop OASIs (paper):** EvoSuite genera inputs que violan la aserción en el programa original (→ FP); se generan mutantes y se ve cuáles sobreviven a la aserción (→ FN); el **humano** decide cómo corregir la aserción; se repite hasta que no haya FP ni FN. Hay que iterar porque al reforzar por un FN se puede crear un FP nuevo, y viceversa.

**Lo que hicimos (`oasis.py`, A5):** en lugar de EvoSuite y PIT usamos un **LLM** (OpenRouter, `nvidia/nemotron-3-ultra-550b-a55b:free`). Fase 1: pedirle tests que rompan la aserción (FP). Fase 2: pedirle mutantes que sobrevivan (FN). El usuario acepta la sugerencia, escribe la suya o mantiene la actual. Máximo 3 vueltas.
- **`abs`:** `\result >= 0` → FP con `MIN_VALUE` → `\result >= x && (\result >= 0 || \result == MIN_VALUE)` → FN (mutantes `0`, `1`, `-x-1`) → `(\result == x || \result == -x) && (...)` → la vuelta 2 no encuentra ni FP ni FN → fin.
- **`Cell.mergeWith`:** partimos del contrato **de Daikon** `return.value one of {4,8}` → FP con 8+8 → quedó `canMergeWith(other) ==> \result.value == 2*this.value` + `\signals IllegalArgumentException`. Las vueltas 2 y 3 del LLM sobreajustaron (mutantes que no compilan, el mensaje exacto) → las rechazamos.
- **`Movement.mergeCells`:** `size <`  → FP con `[2,4]` → `<=` → FN (nunca fusiona) → el LLM propuso "no quedan vecinas iguales" → **la vuelta 2 encontró el FP `[2,2,4]→[4,4]`** → se quedó con "la suma se conserva". El mutante de doble fusión `[2,2,4]→[8]` **no apareció** (conserva la suma).
- **Lecciones:** el LLM no ejecuta ni ve la clase completa → propone `Cell(1)`, mutantes de un campo `final` y aserciones circulares (`mergeCellsSpec`). Por eso decide el humano.
- **Diferencia con lo que hizo el otro grupo:** ellos generaron ~10 candidatas y eligieron una. Nosotros partimos de una sola (en un caso, la de Daikon) e iteramos.

**Mini-iteración para hacer en vivo si la piden** (`Board.moveLeft()`, sin LLM):
1. Candidata: `\result == true ==> score > \old(score)`. **FP:** `[0,2,0,0…]` → moveLeft mueve sin fusionar, devuelve `true` y el score no sube.
2. Relajar a `\result ==> score >= \old(score)`; `!\result ==> board == \old(board)`. **FN:** el mutante que no agrega la ficha nueva sobrevive.
3. Agregar `\result ==> #empty <= \old(#empty) - fusiones + ...`. Discutir que se vuelve una copia del algoritmo; un buen punto de corte es `score - \old(score) == suma de las fichas nuevas`.

---

## 6. Qué cambiamos hoy

**Nada de código.** Hoy solo se midió y se documentó. Los arreglos posibles, explicados para defenderlos como "lo que haríamos":

1. **Seed:**
   - `AddRandomTile` recibe un `java.util.Random` (constructor con `long seed`).
   - `MainCLI` acepta `--seed N`, imprime la seed usada y juega con `AddRandomTile`.
   - `Board(int)` queda determinístico para no invalidar las suites de regresión ya generadas.
   - Tests con seed fija sobre el random real (misma seed → misma partida; ~90% de 2).
2. **Fuzzer:**
   - `--trials`, `--seed`, `--sizes`, `--jobs`, archivo de fallas y `--replay`.
   - Generar todos los inputs en secuencia desde la seed y ejecutar en paralelo, así el resultado depende solo de la seed.
3. **Arnés:** un `WeightedFuzzer` (más peso a ← y ↓) y un `MutationFuzzer` de secuencias de teclas, con el mismo `CLIRunner`.
4. **Tamaños:** `MainCLI --size N` y `@ParameterizedTest @ValueSource(ints={2,3,4,5,8})`.
5. **Randoop reproducible:**
   - `--randomseed=2048 --deterministic=true --time-limit=0 --generated-limit=N`.
   - Excluir `AddRandomTile()` sin seed con `--omit-methods`.
   - *Gotcha observado:* Randoop usa `WINNING_VALUE` = 2048 como literal y arma `new Board(2048)` (2048×2048), que lo cuelga. `--usethreads` no se puede combinar con `--deterministic`, así que hay que omitir ese campo o limitar los tamaños.
6. **EvoSuite:** `-seed 2048 -Dstopping_condition=MaxFitnessEvaluations`.
7. **Daikon:** una inferencia sobre las 4 trazas juntas, con el mismo `--ppt-select-pattern`.

---

## 7. Hallazgo de hoy: bug latente en `Cell.canMergeWith`

`Cell.java:218` → `if (this == other) return false;` compara **identidad**, pero `Cell` es un value object (`equals` por valor). Si la **misma instancia** queda en dos celdas vecinas (posible con `setCell`), no se fusionan:

```
Cell c = new Cell(2); board(2x2): [c, c / 4, 8]
isLosingBoard() == true      // pero moveLeft debería fusionar 2+2
moveLeft() == false
```
Verificado hoy contra el código actual. En el juego normal no pasa, porque cada ficha nueva es `new Cell(...)` y `mergeWith` crea otra instancia. Pero la API pública lo permite. Hay dos respuestas posibles:
- Se decidió así para que `c.mergeWith(c)` no "duplique" una celda.
- Lo correcto es comparar por valor, y que la celda no se fusione consigo misma lo garantiza la posición en el tablero, no la identidad.

---

## 8. Preguntas probables

1. **¿Qué hicieron en A1?** 114 tests JUnit 5 sobre Cell, Board y Movement; 4 bugs (`moveDown` fila 0, `Cell` aceptaba no potencias de 2, `isLosingBoard` ignoraba la última columna, NPE con null); refactor de los 4 `moveX` duplicados → `Movement` + `Direction`.
2. **¿Cuál fue el bug más interesante?** `isLosingBoard` con `c + 1 < size - 1`: el juego terminaba cuando todavía había una fusión posible entre las dos últimas columnas.
3. **¿Por qué el refactor?** Código copiado 4 veces → un bug en una sola copia (`moveDown`). Ahora la lógica vive en un solo lugar y la dirección se parametriza.
4. **¿Cómo resolvieron el flaky?** Strategy: `AddTileStrategy` con `AddRandomTile` (producción) y `AddTileDeterministic` (tests). `Board(int)` usa el determinístico.
5. **Trampa: "¿y eso por qué no es una buena solución?"** Porque testeamos un stub: `AddRandomTile` queda en 0% y `MainCLI` nunca juega random. Mejor: inyectar `Random(seed)`, que ejecuta el código real y es reproducible.
6. **¿Por qué Randoop generaba flaky?** Capturaba como aserción el estado del tablero después de un `Math.random()`; al re-ejecutar, la ficha caía en otro lugar.
7. **¿Cómo evita flaky Randoop?** Seed 0 por defecto, ejecuta y re-ejecuta lo que genera, maneja flaky con `--flaky-test-behavior`, `--deterministic` con límites que no son de tiempo.
8. **¿Cómo evita flaky EvoSuite?** Runtime que mockea Random, reloj, archivos, red y `System.in`, y resetea los estáticos (scaffolding + `EvoRunner`).
9. **¿Corrieron Randoop con seed?** Implícita (default 0), pero con `--time-limit=30`, que depende de la máquina. No es reproducible al 100%.
10. **¿EvoSuite con seed?** No; solo `search_budget=60`. Se haría con `-seed` + `stopping_condition=MaxFitnessEvaluations`.
11. **¿Qué tuvo de bueno y de malo Randoop?** Bueno: JUnit puro, sin runtime, strength 95%, usa `@CheckRep`. Malo: 1243 tests ilegibles, 71/66% de cobertura y no llega a ramas condicionadas.
12. **¿Y EvoSuite?** Bueno: 83 tests, 82/80%, mut 74%, llega a ramas defensivas. Malo: necesita runtime y Java 8, rompe PIT con JUnit 5 (197 `RUN_ERROR` → 83% falso), las aserciones son de regresión y `AddRandomTile` tiene línea 88% con 0/6 mutantes muertos.
13. **¿Qué pasó con PIT y EvoSuite?** PIT redefine clases en caliente; el runtime de EvoSuite les cambia las interfaces → `class redefinition failed`. PIT cuenta los errores como muertos. Sacamos `pitest-junit5-plugin` del perfil evosuite.
14. **¿Encontraron bugs con Randoop, EvoSuite o el fuzzer?** No en A2–A4. Significa que, **dentro de lo que miran sus oráculos** (excepciones y `repOK` estructural), el código está bien; no que sea correcto. Los bugs semánticos (fusión, score) no los ve ningún oráculo automático. En A5 el mutation fuzzer sí encontró 3 bugs en el parser.
15. **¿Cuántas veces corrieron el fuzzer?** 150 en el CLI (A3) + 6 partidas para Daikon + 2.000 grammar + **10.000 mutation** de tableros (A5). Una corrida del CLI tarda ~0,13 s → 10k ≈ 22 min.
16. **¿Por qué el fuzzer no llega a 2048?** Las teclas al azar llenan el tablero con fichas de 128 a 256; ganar requiere estrategia. Además, el spawner determinístico reduce la variedad. Mejoras: pesos por tecla y tableros más grandes.
17. **¿Cómo se enchufa otro fuzzer?** Cualquier subclase de `Fuzzer` con `fuzz()` se combina con cualquier `Runner` vía `fuzzer.runs(runner, n)`. Ejemplo real: `GrammarBasedBoardFuzzer` y `MutationBoardFuzzer` sobre la misma base y el mismo `BoardCLIRunner`.
18. **¿Qué detecta el runner?** Exit ≠ 0, stderr no vacío (por ejemplo el `AssertionError` de `assert board.repOK()` con `-ea`) o timeout.
19. **¿Probaron otros tamaños?** Poco. EvoSuite generó 1x1 y 3x3; el resto es 4x4. Por eso Daikon dejó "nunca 5x5" y `score % size == 0`.
20. **¿Con qué tests alimentaron Daikon?** Manual, Randoop + fuzzer, EvoSuite y EvoSuite + 5 partidas con seed, en inferencias separadas. No hicimos una con todo junto.
21. **¿Qué invariante espuria te gusta mostrar?** `return.value one of {4,8}` en `mergeWith`: los tests solo fusionaban 2 y 4; las partidas del fuzzer la reemplazan por `return.value == 2*this.value`.
22. **¿Qué invariante útil no estaba en `repOK`?** `score % 4 == 0` (Daikon la escribió con `DEFAULT_SIZE`) y `spawner != null`.
23. **¿Qué no puede inferir Daikon?** "Es potencia de 2" como invariante de objeto, `value != 1` y propiedades cuantificadas sobre la matriz 2D (todas las celdas válidas).
24. **¿Por qué Randoop + fuzzer todavía dice `WINNING_VALUE > score`?** Porque esa partida no superó 2048 puntos. La eliminó EvoSuite + fuzzer (2268). En el informe 3.4.1 la frase "tiles such as 2048" está exagerada.
25. **¿Qué es un falso positivo y uno negativo de un oráculo?** FP: la aserción falla con el programa correcto (demasiado fuerte). FN: la aserción no falla con un programa con bug (demasiado débil). Los FP se buscan con tests y los FN con mutantes.
26. **¿Qué hicieron con OASIs?** `oasis.py`: un LLM genera tests (FP) y mutantes (FN), decide el humano y se itera hasta 3 vueltas. Casos `abs`, `Cell.mergeWith` (desde el contrato de Daikon) y `Movement.mergeCells`.
27. **Trampa: "el otro grupo generó 10 candidatas, ¿ustedes?"** Partimos de una candidata por caso e iteramos. En `mergeCells` la iteración corrigió un refinamiento demasiado fuerte (`[2,2,4]→[4,4]`). Generar varias candidatas sería el paso previo natural.
28. **¿Por qué un LLM y no EvoSuite + PIT como en el paper?** Simplicidad y lenguaje natural. El costo: no ejecuta nada, así que propone valores inválidos y mutantes que no compilan; eso lo filtramos a mano.
29. **¿`MainCLI` está testeado?** 0% en las 3 suites de unidad. Solo lo ejercitan el fuzzer y Chicory sobre `MainCLI`.
30. **¿Qué suite elegirían?** La manual para la semántica (strength 97%, mut 82% hoy), EvoSuite como red de regresión y el fuzzer + `repOK` para el end-to-end. Daikon como auditor de especificaciones.
31. **Trampa: "¿este bug lo vieron?" (`canMergeWith` por identidad).** Sí: `this == other` hace que la misma instancia en dos celdas vecinas no se fusione e `isLosingBoard` mienta. No se dispara en el juego normal; habría que comparar por valor (sección 7).
32. **¿Por qué `Board(int, null)` no falla?** El constructor no valida `spawner`. Lo detectamos con Daikon (`spawner != null` desaparece con EvoSuite). Se arregla validando el parámetro o agregándolo a `repOK`.

---

## 9. Chuleta (1 página)

**Números**

| | Tests | Line | Branch | Mut | Strength |
|---|--:|--:|--:|--:|--:|
| A2 baseline | — | 88 | 85 | 78 | 87 |
| A2 mejorada | — | 88 | 90 | 88 | 98 |
| A2 Randoop t=10 | — | 74 | 65 | 63 | 84 |
| A3 Manual | 101 | 76 | 74 | 75 | 100 |
| A3 Randoop t=30 | 1243 | 71 | 66 | 62 | 95 |
| A3 EvoSuite b=60 | 83 | 82 | 80 | 74 | 89 |
| **Hoy** Manual | 114 | 78 | 82 | 82 (231/281) | 97 |
| **Hoy** Randoop | 1243 | 58 | 54 | 52 (147/281) | 95 |
| **Hoy** EvoSuite | 83 | (A3) | (A3) | 63 (177/281) | 88 |

Por clase hoy (mutación, manual): Board 157/168 · Cell 38/42 · Movement 33/33 · AddRandomTile **0/6** · MainCLI **0/29**.

Fuzzer: 150 CLI (0 fallas) · 10.000 mutation de tableros (100 fallas → 3 bugs → 0) · 2.000 grammar · ~0,13 s por corrida.
Daikon manual: 129 PPTs · 734 invariantes · 26 llamadas con excepción sin EXIT.

**Comandos**
```bash
mvn clean test jacoco:report -P{manual|randoop}          # cobertura
mvn test-compile pitest:mutationCoverage -P{manual|randoop}
mise exec java@temurin-8 -- mvn test-compile pitest:mutationCoverage -Pevosuite
python3 fuzzer.py                                        # 20 trials, -ea + repOK
python3 board_fuzzer.py --count 1000 --seed 2048
python3 mutation_fuzzer.py --input grammar-based-fuzzer/fuzzed_boards.txt \
  --fails grammar-based-fuzzer/fails.txt --mutants 10 --max-mutations 2 --seed 2048
./scripts/daikon-evosuite.sh ; ./scripts/daikon-evosuite-fuzzer.sh
java -cp lib/daikon.jar daikon.PrintInvariants daikon-invariants/ConsoleLauncherManual.inv.gz
python3 oasis.py --case 3                                # requiere LLM_API_KEY
java -ea -cp target/classes ar.edu.unrc.game2048.MainCLI '[0,0,0,0,4,2,0,0,0,0,0,0,2,2,2,2]'
```

**Archivos para abrir:**
- `Board.java`: `applyMove` (466), `isLosingBoard` (392), `repOK` (552)
- `Movement.java`: `mergeCells` (103)
- `AddRandomTile.java`
- `Cell.java`: `canMergeWith` (214), `repOK` (285)
- `MainCLI.java`: `assert repOK` (110)
- `fuzzer.py`: `fuzz` (111), `CLIRunner` (42)
- `board_fuzzer.py` / `mutation_fuzzer.py`
- `scripts/daikon-*.sh`
- `oasis.py`
