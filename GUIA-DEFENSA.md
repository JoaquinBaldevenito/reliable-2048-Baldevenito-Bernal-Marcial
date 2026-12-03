# Conclusiones — Reliable 2048


## 1. Recorrido por assignments

| Assignment | Objetivo | Resultado principal |
| --- | --- | --- |
| A1 | Tests unitarios, detección de defectos y refactorización | 4 defectos corregidos; refactor de `Movement` |
| A2 | Cobertura, mutación, Randoop y `repOK()` | Suite mejorada; inestabilidad resuelta con Strategy |
| A3 | EvoSuite y fuzzing | Cobertura y fuzzing sin defectos de producto; problema de PIT detectado |
| A4 | Invariantes con Daikon | Invariantes espurias y defecto latente en `Board(int, null)` |
| A5 | Tablero inicial, fuzzing de tableros y OASIs | 3 defectos del parser corregidos; análisis de oráculos |

### A1 — Tests, defectos y refactorización

Se escribieron `CellTest`, `BoardTest` y `MovementTest`. Las clases de A1 suman
hoy 132 tests; la suite manual actual, que incluye tests posteriores, tiene 134.

Defectos corregidos:

1. `moveDown` no procesaba la fila 0.
2. `Cell` aceptaba valores inválidos como `1`, `3` o `6`.
3. `isLosingBoard` ignoraba la última columna.
4. `canMergeWith(null)` producía `NullPointerException`.

El problema de diseño era la duplicación de los cuatro métodos `moveX()`. Se
extrajo `Movement.move(board, direction)` y un único `applyMove`.

### A2 — Cobertura, mutación y Randoop

Se midió cobertura con JaCoCo y mutación con PIT. Randoop se utilizó como
generador de tests de regresión y `repOK()` como oráculo adicional.

La suite manual mejoró de 88/85/78/87 a 88/90/88/98
(line/branch/mutation/strength). Randoop alcanzó 74/65/63/84. La segunda corrida
de Randoop no produjo violaciones de `repOK` ni defectos nuevos.

El problema principal fue la inestabilidad: `AddRandomTile` usaba
`Math.random()`, por lo que las aserciones sobre el tablero fallaban al
re-ejecutar. Se resolvió con el patrón Strategy y, más tarde, con semillas.

### A3 — EvoSuite y fuzzing

EvoSuite generó una suite de 83 tests en la entrega original, con
82/80/74/89. El fuzzer del CLI ejecutó 150 partidas sin fallos, con un máximo de
256 en una ficha: el fuzzing uniforme no alcanza 2048 porque no juega con
estrategia.

Se detectó un problema de medición: con `pitest-junit5-plugin`, 197 de 237
mutantes daban `RUN_ERROR` y el 83% de mutación era falso. Al quitar el plugin,
los números reflejaron el comportamiento real.

No aparecieron defectos de producto en esta etapa.

### A4 — Daikon

Se recolectaron trazas de cinco fuentes (manual, Randoop, `FuzzerCLI`,
EvoSuite y 5 partidas del fuzzer con seed) y se hicieron cuatro inferencias
separadas: manual, Randoop + fuzzer, EvoSuite y EvoSuite + fuzzer. La traza
manual produjo 129 PPTs y 734 invariantes. Además se corrió una inferencia
única con las **9 trazas juntas** (`scripts/daikon-all-traces.sh`): 142 PPTs y
751 invariantes de `Board`/`Cell`.

Daikon permitió identificar supuestos ocultos y varias invariantes espurias.
La más importante fue `spawner != null`: era verdadera en los tests manuales,
pero falsa en el código actual porque `Board(int, AddTileStrategy)` acepta
`null`. Es un defecto latente.

También aportó invariantes útiles: `score % 4 == 0`, la ley de `mergeWith`
(`2 * this.value == return.value`) y la necesidad de validar `spawner`. La
corrida con todas las trazas es la más estricta: elimina las espurias
`score % this.size == 0` y `spawner == AddTileDeterministic`, y mantiene las
invariantes genuinas. No agrega una invariante genuina nueva e importante (solo
`WINNING_VALUE >= this.size`, que es débil).

### A5 — Tablero inicial, fuzzing de tableros y OASIs

Se agregó `Board(String)` y `MainCLI` con tablero inicial. El fuzzer basado en
gramática generó 2.000 tableros válidos sin fallos. El fuzzer de mutaciones
generó 10.000 tableros inválidos: 100 fueron aceptados y se identificaron tres
defectos del parser.

1. Se aceptaban fichas mayores que 2048, como `4096` o `65536`.
2. Se aceptaban ceros a la izquierda, como `"00"` o `"02"`.
3. Se aceptaban espacios alrededor del tablero.

Los tres se corrigieron con tests de regresión. La re-ejecución del fuzzer de
mutaciones terminó con 0 fallos sobre 10.000 casos.

OASIs se utilizó para analizar oráculos demasiado fuertes o demasiado débiles en
tres casos: `abs`, `Cell.mergeWith` y `Movement.mergeCells`. El caso más útil fue
`mergeCells`: la segunda iteración encontró que una aserción aparentemente
correcta fallaba con `[2,2,4] -> [4,4]`. El mutante de doble fusión
`[2,2,4] -> [8]` no fue detectado porque conserva la suma.

## 2. Defectos encontrados

| Assignment | Defecto | Detección | Estado |
| --- | --- | --- | --- |
| A1 | `moveDown` no miraba la fila 0 | Test manual | Corregido |
| A1 | `Cell` aceptaba `1`, `3`, `6` | Test manual | Corregido |
| A1 | `isLosingBoard` ignoraba la última columna | Test manual | Corregido |
| A1 | `canMergeWith(null)` producía NPE | Test manual | Corregido |
| A5 | Se aceptaban fichas mayores que 2048 | Fuzzer de mutaciones | Corregido |
| A5 | Se aceptaban ceros a la izquierda | Fuzzer de mutaciones | Corregido |
| A5 | Se aceptaban espacios alrededor del tablero | Fuzzer de mutaciones | Corregido |
| A4 | `Board(int, null)` acepta `null` | Daikon | Sin corregir |
| A1 | `canMergeWith` compara identidad, no valor | Revisión de API | Sin corregir |
| Transversal | `Cell.mergeWith` no impone tope a la fusión | Revisión de código | Discutible |

## 3. Métricas

### Medición actual

Corrida realizada el 3 de diciembre de 2026 sobre el código actual. PIT generó
298 mutantes.

| Técnica | Tests | Line | Branch | Mutation | Strength | Tiempo |
| --- | ---: | ---: | ---: | ---: | ---: | ---: |
| Manual | 134 | 75.5% | 85.1% | 82% (243/298) | 98% | ~25 s |
| Randoop | 530 | 53.8% | 52.9% | 51% (151/298) | 91% | ~64 s |
| EvoSuite | 85 | 63.6% | 66.9% | 58% (173/298) | 84% | ~23 s |
| Fuzzer CLI | 20 ejecuciones | — | — | — | — | ~7 s |
| Daikon | 78 tests / 137 PPTs | — | — | — | — | ~10 s |

La suite manual incorpora los tests nuevos de `Board` para el parser y
`repOK()`, y los tests de `AddRandomTile`; `Board` queda en 100% de líneas y
ramas. `MainCLI` queda fuera de la suite manual.

El fuzzer del CLI terminó 20/20 ejecuciones en la configuración base y
20,000/20,000 en una corrida extra con seed 42, sin fallos. Daikon produjo 911
líneas de invariantes sobre la traza de EvoSuite.

> Las filas de fuzzing basado en gramática, fuzzing de mutaciones y OASIs no
> forman parte de esta medición final; sus resultados están en la sección de A5.

### Números históricos de las entregas

- **A2:** baseline 88/85/78/87; suite mejorada 88/90/88/98; Randoop
  74/65/63/84.
- **A3:** manual 101 tests, 76/74/75/100; Randoop 1243 tests, 71/66/62/95;
  EvoSuite 83 tests, 82/80/74/89.
- **A4:** manual 129 PPTs y 734 invariantes; Randoop + fuzzer 718; EvoSuite 802;
  EvoSuite + fuzzer 790; todas las trazas 142 PPTs y 751 invariantes de
  `Board`/`Cell`.
- **A5:** 2.000 tableros válidos; 10.000 mutantes, 100 fallos iniciales y 0
  fallos después de las correcciones.

> Los porcentajes históricos no son directamente comparables con la medición
> actual: el código cambió, se agregó `Board(String)` y PIT ahora genera 298
> mutantes en lugar de 281 o 237.

## 4. Herramientas: ventajas y límites

| Herramienta | Aporte | Límite |
| --- | --- | --- |
| Randoop | Tests JUnit de regresión; detecta `repOK`; alta `test strength`; rápido | Miles de tests ilegibles; no llega a ramas específicas; congela comportamiento observado |
| EvoSuite | Menos tests; mejor cobertura; alcanza ramas defensivas y `AddRandomTile` | Requiere runtime y Java 8; interfiere con PIT y JUnit 5; no es byte-idéntico ni con semilla |
| Daikon | Descubre supuestos e invariantes que no se escribieron a mano | Muchas invariantes espurias; depende de las trazas|
| Fuzzing | Encuentra fallos, asserts y casos límite; reproducible con semilla | Sin un buen oráculo solo detecta fallos; `repOK` estructural no ve errores de lógica |
| OASIs | Ataca falsos positivos y falsos negativos del oráculo; obliga a iterar | Depende del LLM; no ejecuta el código ni ve toda la clase |
| `repOK()` | Barato; detecta estados estructuralmente inválidos; se integra con Randoop y el fuzzer | No valida fusión, puntaje ni estado ganado/perdido |

### Randoop frente a EvoSuite

- Randoop construye secuencias de llamadas y descarta las que violan contratos.
- EvoSuite evoluciona una suite con un algoritmo genético para maximizar
  cobertura.
- En este proyecto, EvoSuite tendió a lograr mejor cobertura y Randoop mejor
  `test strength`, aunque los números dependen de la versión del código y del
  conjunto de mutantes.

## 5. Inestabilidad y reproducibilidad

El problema original era `Math.random()` en `AddRandomTile`. Generaba tests
inestables en Randoop, obligaba a EvoSuite a simular el random y sesgaba las
invariantes de Daikon.

Solución aplicada:

1. Strategy para separar `AddTileStrategy`, `AddRandomTile` y
   `AddTileDeterministic`.
2. `Board(int)` determinístico para no invalidar las suites anteriores.
3. `AddRandomTile(long seed)` y `MainCLI --seed` para partidas reproducibles.
4. Randoop con `--randomseed=2048`, `--deterministic=true` y
   `--generated-limit=1000`.
5. EvoSuite con `-seed=2048` y
   `-Dstopping_condition=MaxFitnessEvaluations`.

Precauciones:

- Randoop debe excluir `AddRandomTile()` sin semilla.
- EvoSuite mantiene las secuencias, pero puede reordenar o elegir aserciones
  equivalentes; el archivo generado no siempre es byte-idéntico.
- La traza manual de Daikon no es completamente reproducible si se ejecuta con
  `Math.random()`.

## 6. Invariantes espurias

| Invariante | Por qué es espuria | Contraejemplo | Lección |
| --- | --- | --- | --- |
| `this.value one of {2,4}` en `canMergeWith` | Los tests solo usaban 2 y 4 | `new Cell(8).canMergeWith(new Cell(8))` | Los tests estaban sesgados a valores pequeños |
| `return.value one of {4,8}` en `mergeWith` | Ídem | `8 + 8 = 16` | La traza ampliada con fuzzer la elimina |
| `this.score % this.size == 0` | En 4×4 parece cierta | En 3×3, `2 + 2 = 4` y `4 % 3 != 0` | La elimina la corrida con todas las trazas (Randoop mezcla tamaños con puntaje) |
| `DEFAULT_SIZE != size(grid[]) - 1` | “Nunca 5×5” | `new Board(5)` | Faltaban tests de tamaños |
| `WINNING_VALUE > this.score` | Parecía siempre cierta | Una partida con puntaje 2268 | El fuzzer con semilla la refuta |
| `spawner is AddTileDeterministic` | El juego real usa `AddRandomTile` | `new Board()` con spawner aleatorio | El Strategy sesgó la traza; la elimina EvoSuite y también la corrida con todas las trazas |
| `this.spawner != null` | No es espuria: es falsa en el código actual | `new Board(2, null)` | Reveló un defecto latente |
| `grid.getClass().getName() != spawner.getClass().getName()` | Compara clases sin relación | Siempre verdadera | Daikon puede inferir invariantes sin sentido |
| `score % 4 == 0` | Correcta, pero por casualidad de nombre | — | Candidata a `repOK` |
| `2 * this.value == return.value` | Correcta y útil | — | Ley de la fusión |

La conclusión es que una invariante espuria no es inútil: indica qué casos no se
probaron. Una invariante falsa puede ser un defecto. Y una invariante “obvia”
puede ocultar un error, como ocurrió con `WINNING_VALUE > score`.

## 7. OASIs

OASIs analiza dos problemas de un oráculo:

- **Falso positivo:** la aserción falla aunque el programa sea correcto.
- **Falso negativo:** la aserción no falla aunque el programa sea incorrecto.

El flujo pide tests que rompan la aserción y mutantes que la aserción no detecte;
el usuario decide si acepta, modifica o descarta la propuesta.

Resultados:

- **`abs`:** `\result >= 0` falla con `Integer.MIN_VALUE`. La aserción final
  fija `(\result == x || \result == -x) && (\result >= 0 || \result == Integer.MIN_VALUE)`.
- **`Cell.mergeWith`:** el contrato de Daikon `return.value one of {4,8}` falla
  con `8 + 8`. La aserción correcta incluye `canMergeWith(other)` y
  `\signals IllegalArgumentException`.
- **`Movement.mergeCells`:** `size <` falla con `[2,4]`; `<=` deja pasar el
  mutante que nunca fusiona. La segunda iteración detecta el falso positivo
  `[2,2,4] -> [4,4]` y conserva la suma.

El LLM propuso tests con valores inválidos, mutantes que no compilan y
aserciones circulares. Por eso el criterio humano es imprescindible.


## 11. Limitaciones y próximos pasos

- Corregir `Board(int, null)`.
- Decidir si `canMergeWith` debe comparar por valor o por identidad.
- Evaluar si `Cell.mergeWith` debe imponer el tope `< WINNING_VALUE`.
- Incorporar invariantes funcionales a `repOK()`.
- Regenerar Randoop y EvoSuite para cubrir `Board(String)`.
- Versionar los tests nuevos de `Board`.
- Unificar la medición histórica con la actual y documentar las diferencias.
- Agregar una sección de *Threats to Validity* si se solicita.

