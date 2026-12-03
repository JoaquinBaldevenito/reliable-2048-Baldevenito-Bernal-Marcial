# Reliable 2048


**Grupo:** Joaquín Baldevenito, Emiliano Bernal, Valentín Marcial  

Implementación mínima del juego **2048** en Java, utilizada como caso de estudio
para un trabajo práctico de **testing y confiabilidad de software**.

El proyecto no se limita a implementar el juego: recorre un ciclo completo de
pruebas unitarias, corrección de defectos, refactorización, medición de
cobertura y mutación, generación automática de tests, fuzzing, inferencia de
invariantes y mejora de oráculos.

## Inicio rápido

Requisitos:

- Java 11 (configurado con `mise`)
- Maven 3.9+
- Python 3

```bash
mvn clean test
mvn clean compile
java -ea -cp target/classes ar.edu.unrc.game2048.MainCLI --seed 12345
```

`MainCLI` imprime la semilla utilizada. Para repetir una partida, se ejecuta
nuevamente con el mismo valor de `--seed`. También acepta un tablero inicial:

```bash
java -ea -cp target/classes ar.edu.unrc.game2048.MainCLI \
  --seed 12345 '[0,0,0,0,4,2,0,0,0,0,0,0,2,2,2,2]'
```

## Documentación

- [Guía para la defensa](GUIA-DEFENSA.md): defectos encontrados, métricas,
  comparación de herramientas, problemas de reproducibilidad, invariantes
  espurias y preguntas probables.
- [RUN.md](RUN.md): comandos reproducibles para cada assignment.

### Assignments

Las consignas están en `assignments/actividades/` y los informes en
`assignments/reportes/`.

- [Assignment 1 — informe](assignments/reportes/ASSIGNMENT-1-BALDEVENITO-BERNAL-MARCIAL.md)
  · [consigna](assignments/actividades/ASSIGNMENT-1.md): tests unitarios,
  detección de defectos, corrección y refactorización.
- [Assignment 2 — informe](assignments/reportes/ASSIGNMENT-2-BALDEVENITO-BERNAL-MARCIAL.md)
  · [consigna](assignments/actividades/ASSIGNMENT-2.md): cobertura, mutación,
  Randoop y `repOK()`.
- [Assignment 3 — informe](assignments/reportes/ASSIGNMENT-3-BALDEVENITO-BERNAL-MARCIAL.md)
  · [consigna](assignments/actividades/ASSIGNMENT-3.md): EvoSuite y fuzzing.
- [Assignment 4 — informe](assignments/reportes/ASSIGNMENT-4-BALDEVENITO-BERNAL-MARCIAL.md)
  · [consigna](assignments/actividades/ASSIGNMENT-4.md): invariantes con Daikon.
- [Assignment 5 — informe](assignments/reportes/ASSIGNMENT-5-BALDEVENITO-BERNAL-MARCIAL.md)
  · [consigna](assignments/actividades/ASSIGNMENT-5.pdf): tablero inicial,
  fuzzing de tableros y OASIs.

## Estado del proyecto

La suite manual actual tiene **134 tests**. Sobre el código actual:

| Técnica | Tests | Line | Branch | Mutation | Strength |
| --- | ---: | ---: | ---: | ---: | ---: |
| Manual | 134 | 75.5% | 85.1% | 82% | 98% |
| Randoop | 530 | 53.8% | 52.9% | 51% | 91% |
| EvoSuite | 85 | 63.6% | 66.9% | 58% | 84% |

Además, el fuzzer del CLI completó **20/20** ejecuciones en la configuración
base y **20,000/20,000** en una corrida extra con seed 42, sin fallos. Daikon
infirió **137 PPTs** y **911 líneas de invariantes** sobre la traza de EvoSuite.
La inferencia con las **9 trazas juntas** (`scripts/daikon-all-traces.sh`)
produjo **142 PPTs** y **751 invariantes** de `Board`/`Cell`, y eliminó las
espurias `score % this.size == 0` y `spawner == AddTileDeterministic`.
Los detalles, la comparación histórica y las limitaciones están en el
[guía para la defensa](GUIA-DEFENSA.md).

## Estructura

```text
assignments/actividades/             Consignas de los assignments
assignments/reportes/                Informes de los assignments
src/main/java/ar/edu/unrc/game2048/   Código del juego
src/test/java/ar/edu/unrc/game2048/   Tests manuales
src/test/java/randoopTests/           Tests generados por Randoop
src/test/java/ar/edu/unrc/game2048/   Tests generados por EvoSuite (*_ESTest.java)
scripts/                              Trazas y scripts de Daikon
daikon-traces/                        Trazas instrumentadas
daikon-invariants/                    Invariantes inferidas
grammar-based-fuzzer/                 Corpus y fallos del fuzzer de tableros
fuzzer.py                             Fuzzer del CLI
board_fuzzer.py                       Fuzzer basado en gramática
mutation_fuzzer.py                    Fuzzer de mutaciones de tableros
oasis.py                              Mejora de oráculos con LLM
```

## Requisitos específicos de las herramientas

- **EvoSuite 1.0.6** requiere Java 8:
  `mise exec java@temurin-8 -- ./runEvosuite.sh`
- **Daikon** requiere Java 11 o superior.
- El bytecode del proyecto se compila para Java 8, pero la ejecución normal usa
  Java 11.

Los comandos completos y las advertencias de reproducibilidad están en
[RUN.md](RUN.md).
