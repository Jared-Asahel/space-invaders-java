# SPACE INVADERS CU2 · Fase 4 (música adaptativa, mejoras, objetivos, jefe final)

Proyecto final de **Programación Avanzada** · BUAP · Facultad de Ciencias de la Computación.
Videojuego arcade 2D en **Java 17 estándar (AWT/Swing/Java2D)**, sin frameworks, sin internet y sin rutas absolutas.

## 1. Cómo ejecutarlo

Requisito: **JDK 17 o superior** (probado con 21). En macOS: `brew install --cask temurin` o https://adoptium.net

| Sistema | Qué hacer |
|---|---|
| **macOS** | Doble clic en `EJECUTAR.command` (o `./EJECUTAR.command`). Si macOS lo bloquea: clic derecho → *Abrir*, o `chmod +x EJECUTAR.command` y `xattr -d com.apple.quarantine EJECUTAR.command`. |
| **Windows** | Doble clic en `EJECUTAR.bat`. |
| **Manual** | `javac -encoding UTF-8 -d out/classes -sourcepath src/main/java src/main/java/com/spaceinvaders/Main.java` y `java -cp out/classes:resources com.spaceinvaders.Main` (en Windows `;` en vez de `:`). |
| **Solo JRE** | `java -jar dist/SpaceInvadersCU2.jar`, ejecutado desde la carpeta del proyecto (así `data/` queda junto al juego). |

Los scripts compilan y arrancan solos; si no hay `javac` usan el JAR precompilado. No se usa Maven.

## 2. Modos y controles

El botón **JUGAR** abre una pantalla de selección con dos tarjetas que **muestran los controles antes de empezar**.

| Modo | Mover | Disparar | Disparo cargado (mantener y soltar) | Bomba | Esquiva |
|---|---|---|---|---|---|
| **1 jugador** | ← → (también A / D) | Espacio | **Z** | **X** | **C** |
| **2 jugadores · cooperativo local** | **J1:** A / D · **J2:** ← / → | **J1:** F · **J2:** Espacio | **J1:** Q · **J2:** ↑ | **J1:** E · **J2:** Enter | **J1:** R · **J2:** ↓ |

**Entre oleadas** eliges una mejora: 1 jugador ← → (o A/D) + Espacio/Enter, o las teclas 1-2-3, o un clic en la tarjeta; 2 jugadores: J1 A/D + F, J2 ←/→ + Espacio. En la conclusión de campaña, **T** termina y guarda. Las tres habilidades de la derecha se consiguen con cápsulas (ver sección 3b). En la pantalla de victoria de sector, **Enter, Espacio o un clic** en CONTINUAR avanzan la campaña.

* **Esc** (o **P**, o el botón ❚❚ del HUD) pausa en ambos modos. El juego se pausa solo si la ventana pierde el foco.
* El estado de **cada tecla se guarda por separado**: soltar la tecla de un jugador no cancela la del otro, y las cuatro teclas pueden estar pulsadas a la vez.
* Cooperativo: **puntuación, oleadas y objetivos compartidos**; **vidas y habilidades independientes**. Termina cuando **ambos** se quedan sin vidas (o los aliens llegan abajo). Un jugador eliminado puede ser **revivido** con una vida extra de su compañero. En 2P los enemigos disparan algo más (+15 % de cadencia, +1 disparo simultáneo).
* Menús: ↑ ↓ + Enter; atajos `Ctrl/Cmd+N`, `F1`, `F2`, `F3`, `Ctrl/Cmd+Q`.
* **Pantalla completa:** `F11` o `Alt+Enter` (también en el menú *Ver → Pantalla completa*) alternan entre ventana y pantalla completa sin bordes, en Windows y macOS, sin interrumpir la partida. El campo de juego se escala de forma uniforme (se mantiene la proporción 800×720, con barras oscuras a los lados si hace falta), así que la lógica, las colisiones y la velocidad no cambian; el ratón también funciona correctamente. Las pantallas de menú se muestran centradas. En pantalla completa la barra de menús se oculta: `F11` vuelve a la ventana.

## 3. Novedades de la fase 2

**Aspecto arcade**
* Sprites pixel art nuevos con sombreado coherente (luz arriba, sombra abajo, ojos oscuros), escala 3× sin suavizado; **dos naves de silueta y color distintos** (J1 cian en flecha, J2 magenta con cañones gemelos), 4 tipos de alien con 2 fotogramas, OVNI con luces parpadeantes y 5 cápsulas de bonus.
* Fondo espacial azul marino con **nebulosas** que se desplazan, estrellas con parpadeo en 3 capas y estrellas fugaces ocasionales; cada nivel tiñe el fondo de un color.
* Brillos (glow) bajo cada sprite, proyectiles luminosos por jugador, destello del cañón, motores con llama que crece al moverse y estela de chispas, vaivén suave de la formación, explosiones de partículas con onda expansiva, textos flotantes y temblor/destello de pantalla.
* **Fundido** entre pantallas (Timer de Swing) y entrada animada de «NIVEL N».
* Interfaz coherente: menú rediseñado con ambas naves, selección de modo, instrucciones con teclas dibujadas, pausa con panel y título que «respira», HUD animado (la puntuación «salta» al sumar, vida perdida marcada en rojo, última vida latiendo, «¡NUEVO RÉCORD!» al superar el anterior).
* **Controles propios** (interruptor ON/OFF, deslizadores, selector ◄ ►, diálogos y tabla) pintados a mano: el contraste no depende del Look and Feel de macOS/Windows. Se instala Metal con colores oscuros para menús y barras.

**Bonus y habilidades** (los aliens destruidos sueltan cápsulas: 7 %, 14 % los blindados, garantizada tras 16 bajas; el OVNI siempre suelta una; máx. 2 a la vez)

| Cápsula | Efecto | Duración |
|---|---|---|
| 🛡 **Escudo** | burbuja que absorbe 2 impactos | 10 s |
| ⚡ **Disparo rápido** | cadencia 0,32 → 0,15 s y hasta 5 disparos simultáneos | 8 s |
| ⑂ **Disparo triple** | abanico de 3 proyectiles (hasta 6 simultáneos) | 8 s |
| ♥ **Vida extra** | +1 vida (máx. 5); revive a un compañero eliminado; al tope da +500 | instantáneo |
| 💣 **Bomba** | daña 2 veces a los aliens en un radio de 95 px, borra disparos cercanos; de equipo | instantáneo |

Cada jugador ve sus habilidades activas con **icono y barra de tiempo** en su zona del HUD (parpadean al agotarse). Las habilidades con tiempo afectan solo a quien las recoge y **no se acumulan** (recoger la misma renueva el tiempo). Cada cápsula tiene su sonido y animación (anillo + chispas + texto).

**Audio** (todo WAV local generado por `tools/AssetGenerator.java`, original del proyecto)
* Música arcade en bucle de 32 s (bajo, arpegio, bombo, caja y charles) que se atenúa durante la pausa.
* Efectos: disparo J1 y J2 (tono distinto), disparo enemigo, impacto en blindado, explosión, daño, golpe de escudo, OVNI (bucle) y OVNI destruido, bonus, bonus agotado, vida extra, bomba, cambio de nivel, game over y clic.
* **Efectos y música se activan y se regulan por separado** (interruptor + volumen cada uno) con vista previa inmediata; si se sale sin guardar, vuelve lo guardado. Los `Clip` se crean una sola vez, se reutilizan y se cierran al salir; sin dispositivo de audio el juego sigue en silencio.

## 3b. Fase 3: campaña, jefes y poderes

**Campaña por sectores.** Cada sector tiene **5 oleadas + 1 jefe** (6 niveles: el nivel global es `(sector-1)·6 + etapa`). El HUD muestra `SECTOR 2 · OLEADA 3 DE 5`, el nivel y una **barra de progreso hacia el jefe** que se calcula en el momento (`GameEngine.getCampaignProgress()`): sube con cada enemigo eliminado y con cada oleada completada (5 unidades de bonus por oleada) y llega al 100 % al despejar la oleada 5. Después: resumen de oleada (enemigos eliminados, puntos y poderes obtenidos) → **«¡JEFE INMINENTE!»** (alarma, luces y sirena) → entrada del jefe (invulnerable) → pelea. **El jefe nunca empieza con enemigos normales activos** (si quedara alguno se vuelve a la oleada). Al vencerlo hay animación de derrota en cadena y una **pantalla de victoria de sector** con puntuación del sector, bonus del jefe y recompensas; el jugador decide cuándo continuar (hay un tiempo mínimo de 1,2 s para no saltarla sin querer). Las barricadas se reconstruyen antes de cada jefe. Más allá del sector 3 los jefes se repiten con *tier* mayor (campaña abierta).

| Sector | Jefe | Cómo es la pelea |
|---|---|---|
| 1, 4, 7… | **Destructor** (nave pesada) | Ráfagas en abanico (5/7/9 proyectiles), ráfaga apuntada de 3 y, en la fase 3, **cañón láser** que primero muestra una columna de aviso. Se mueve de lado a lado. |
| 2, 5, 8… | **Portador** | Recorre toda la pantalla y lanza **drones** (hasta 6 a la vez; en V en la fase 3) que bajan ondulando; abanico corto de apoyo. Hay que seguirlo con la mira y limpiar drones a la vez. |
| 3, 6, 9… | **Núcleo** | Alterna **escudo activo** (invulnerable, rebota todo, dispara proyectiles dirigidos) y **vulnerable** (lanza anillos de proyectiles). El escudo parpadea antes de cambiar. |

Cada jefe tiene sprite grande de 2 fotogramas, nombre y barra de vida con rastro de daño y marcas de fase, **3 fases** (al 66 % y 33 % de vida: aviso, pausa breve invulnerable, se borran sus proyectiles y cae una ayuda), **aviso visual y sonoro antes de cada ataque** (el jefe se tiñe de rojo, carga el cañón/hangar/núcleo y aparece un triángulo «!»; el láser tiene su propia columna de aviso), entrada y derrota con animación y sonido propios, y una caja de colisión algo menor que el dibujo. Los patrones siguen un **ciclo fijo por fase**, así que se pueden aprender.

**Dificultad.** La vida del jefe crece con el sector (+25 % por sector), con la dificultad (×0,8 / ×1 / ×1,2) y en cooperativo (×1,7, no ×2); la velocidad (+12 %/sector) y la cadencia (−6 %/sector) suben gradualmente; a partir del sector 4 cada patrón **añade ataques nuevos** (no solo más vida). En cooperativo el jefe dispara algo más **solo mientras ambos jugadores siguen vivos**. Recompensas: Destructor → +1 bomba por piloto; Portador → +1 vida (reparación); Núcleo → escudo + disparo cargado al empezar el siguiente sector; en cooperativo el compañero eliminado regresa con 1 vida.

**Poderes** (todos con icono, descripción breve en la pantalla de instrucciones, sonido, animación y duración/cargas visibles en el HUD con la tecla correspondiente):

| Poder | Efecto | Alcance |
|---|---|---|
| Escudo | 10 s, absorbe 2 impactos (también de jefes: proyectiles, drones y láser) | un jugador |
| **Disparo cargado** | 20 s; mantener la tecla carga una esfera, al soltar sale un rayo ancho que **atraviesa 3–6 objetivos** (y hace 3–8 de daño a un jefe) | un jugador |
| **Bomba** | **cargas almacenadas (máx. 3)**: área contra oleadas; contra jefes 10 % de su vida (nada si está protegido), destruye drones y **borra todos los disparos enemigos** | equipo |
| **Esquiva** | 25 s; impulso de 0,22 s **invulnerable** con recarga de 2,5 s (se ve en el HUD) | un jugador |
| **Reparación** | +1 vida (máx. 5 y **máx. 2 cápsulas por sector**) | equipo (revive al compañero) |
| **Escudo de equipo** | solo 2 jugadores: barrera de 8 s al compañero (4 s al que lo recoge) o **reanima** al compañero eliminado sin gastar vidas | equipo |
| Disparo rápido / triple | como antes | un jugador |

*Sin efectos incompatibles:* el disparo cargado **reemplaza** a rápido y triple (y viceversa). *Frecuencia:* los poderes avanzados caen desde el **sector 2**; la probabilidad de caída sube ×1,25 en difícil y hasta +40 % en sectores altos; el escudo de equipo solo cae en cooperativo; hay un máximo de 2–3 cápsulas en pantalla.

**Progreso y registro.** `ScoreEntry` y la última partida guardan el **sector y el nivel** alcanzados y la tabla de récords muestra las columnas `SECTOR` (ej. `S3`) y `NIVEL`; también se guarda el **mejor avance de campaña** (se ve en el menú y en récords). Los archivos anteriores siguen cargando (sus récords muestran «—» en el sector). **No se guarda la partida en curso**: solo se conservan los récords y el mejor avance, y así se indica en el selector de modo, en las instrucciones y en la pantalla de récords. Cada partida nueva, reinicio o regreso al menú crea un `GameEngine` nuevo y llama a `GameRenderer.reset()`, de modo que no quedan jefes, drones, láseres ni barras de la partida anterior.

**Para probar jefes sin jugar todo el sector** (solo desarrollo): `java -Dsi.startSector=3 -cp out/classes:resources com.spaceinvaders.Main` empieza en el sector indicado.

## 3c. Fase 4: música adaptativa, mejoras, objetivos, jefe final y evaluación

Todo se construyó **sobre** los sistemas existentes (motor, `Boss`, `PowerUpType`, `ScoreManager`, `GameRenderer`), sin duplicarlos.

**Música adaptativa (sustituye a la pista única).** Hay tres temas hechos de **capas (stems)** con el mismo tempo y la misma longitud de bucle exacta (se comprueba en las pruebas): *menú* (84 bpm: pad, arpegio, campanas), *combate* (140 bpm: pad, bajo, batería, arpegio, melodía) y *jefe* (150 bpm: coro, bajo, batería, melodía, percusión de doble tiempo). `MusicDirector` decide qué suena según el estado del juego y `MusicMixer` mezcla todas las capas con **un único contador de posición** (por eso van sincronizadas) y filtros de un polo para que cada capa suba o baje **suavemente** (~0,5 s). Combate: la **intensidad (1-5) enciende capas** (base → +arpegio → +melodía → todo) según la oleada y el sector, no solo sube el volumen; entre oleadas y al elegir mejora queda solo pad y bajo (respiro). Las capas que **suben** esperan a la **siguiente línea de compás** (cuantización) para entrar «en el tiempo». Al cambiar de tema (menú → combate → jefe) los volúmenes se cruzan más despacio y el tema nuevo empieza por el principio. Jefe: aviso/entrada = coro y bajo en tensión; **fase 1** base rítmica; **fase 2** añade melodía y percusión; **fase 3** percusión de doble tiempo a tope; el **jefe final** tiene melodía desde la fase 1. Pausa: la música baja de volumen; Game Over: se apaga; menús: vuelve el tema tranquilo. Los temas se componen en `tools/MusicGenerator.java` (`java tools/MusicGenerator.java resources`); las notas y patrones están en ese archivo. `SoundManager` toca la mezcla con un hilo y una `SourceDataLine`; sin dispositivo de audio el juego sigue en silencio sin errores.

**Mejoras entre oleadas.** Tras el resumen de cada oleada aparecen **3 tarjetas** (siempre con al menos una «de toda la partida» y una «de la próxima oleada», sin repetir y sin ofrecer lo que ya está al máximo; antes del jefe no sale «ralentización»). Se elige con teclado o ratón; en cooperativo cada piloto elige la suya (la fase espera a los dos; un piloto eliminado no elige; a los 25 s se confirma la tarjeta marcada).

| Tipo | Mejora | Efecto exacto |
|---|---|---|
| Toda la partida (máx. 2-3 niveles) | Reactor rápido ×3 · Cargador ampliado ×2 · Propulsores ×3 · Casco reforzado ×2 · Generador de escudo ×2 · Arsenal ×2 · Capacitor ×2 · Chatarrero ×2 · Suerte ×2 | cadencia +15 % (recarga ×0,87) · +1 disparo simultáneo · velocidad +10 % · +0,75 s de invulnerabilidad · escudos +4 s · +1 bomba y capacidad +1 · cargado 30 % más rápido y +10 s · puntos +25 % · cápsulas +35 % |
| Próxima oleada | Escudo de arranque · Puntos dobles · Campo de ralentización · Carga de arranque · Impulso de arranque | escudo 10 s · puntos ×2 · enemigos −25 % de velocidad · cargado 25 s · esquiva 30 s |

**Objetivos alternativos.** Las oleadas impares eliminan enemigos; las pares rotan entre tres objetivos según el sector (sector 1: supervivencia y generadores; 2: satélite y supervivencia; 3: generadores y satélite…), con banner y barra en pantalla, bonus y resumen propio: **SUPERVIVENCIA** (22 s + 3 s por sector; la flota se retira al llegar el refuerzo), **PROTEGE EL SATÉLITE** (6 de integridad; los aliens le disparan el 45 % de las veces; a salvo da bonus por integridad y una bomba a cada piloto) y **DESTRUYE LOS GENERADORES** (2-3 generadores con vida creciente; no basta con despejar a los aliens; al caer el último hay *sobrecarga* que destruye a la flota). Cuentan para la barra de progreso de campaña.

**Peligros y ambiente.** Desde el sector 2 caen **meteoros señalizados**: columna de aviso de 1,6 s con triángulos y sonido, luego caen (se destruyen de un disparo, dañan al tocar, aplastan escudos, máx. 2 a la vez). El decorado (planeta con anillos, cinturón de asteroides, nebulosas, gigante roja según el sector) llena el campo vacío **muy tenue y por debajo de todo**: una prueba mide que un proyectil enemigo encima del planeta se sigue viendo con claridad.

**Jefes con decisiones y coordinación.** Los jefes tienen ahora **zonas** (`BossPart`): *Destructor* — dos torretas destruibles; mientras queden, el casco tiene armadura ×0,5; la torreta izquierda lanza las ráfagas apuntadas y la derecha el láser, y cada una deja de disparar su lado del abanico al caer (hay que decidir cuál destruir primero); sin ambas se enfurece. *Portador* — el **hangar** es punto débil (×3) solo mientras se abre para lanzar drones. *Núcleo* — con el escudo abierto el centro vale ×2. En **cooperativo**: **golpe sincronizado** (dos pilotos aciertan en < 0,4 s → ×2, con texto y sonido), reparto natural (uno limpia drones y otro dispara al hangar) y, en el Leviatán, los pilares y el doble láser.

**Jefe final: el Leviatán (sector 4).** Único en la campaña (sprite propio de 198×93, música con melodía desde la fase 1). Entra con un **escudo sostenido por dos pilares**: al caer uno empieza una cuenta atrás de 7 s para destruir el otro (si no llegas, se repara a la mitad); con los dos a tiempo el escudo cae 9 s y el núcleo recibe ×2; cada cambio de fase vuelve a levantar los pilares. En cooperativo y fase 3 lanza dos láseres a la vez. Al vencerlo: **conclusión de campaña** (evaluación, medalla CAMPEÓN, +10 000 y +1 vida/bomba) con dos opciones: **MODO INFINITO** (sector 5+: los tres jefes en ciclo con *tier* creciente, sin fin) o **TERMINAR Y GUARDAR** (récord marcado con ★ «campaña completada»).

**Evaluación y medallas.** Al terminar cada sector: **precisión** (aciertos/disparos, 40 pts), **tiempo** frente al de referencia (200 s + 20 s por sector; solo cuenta el tiempo de juego, 30 pts) y **vidas perdidas** (30 pts) → rango **S ≥ 88, A ≥ 72, B ≥ 52, C**, con bonus de 3000/1800/800/0 puntos. Medallas: Francotirador (≥ 75 % con ≥ 40 disparos), Relámpago (< 80 % del tiempo), Intacto (0 vidas perdidas), Misionero (todos los objetivos alternativos), Campeón (jefe final) y Veterano (superar el sector 8 del infinito). Se muestran en la victoria de sector (con «NUEVA» y el mejor rango anterior) y se **guardan** (mejor rango por sector, medallas, campañas completadas) y se ven en la pantalla de récords; borrar récords también los borra. Los archivos de fases anteriores siguen cargando.

## 4. Arquitectura

```
src/main/java/com/spaceinvaders/
├── Main.java
├── config/       GameConfig, Difficulty, GameSettings (Serializable)
├── entities/     Entity, Player, Alien, AlienType, Projectile, Shield, Ufo, PowerUp, PowerUpType, Boss, BossType, BossPart, BossBeam, Drone, Satellite, Generator, Hazard, UpgradeType
├── game/         GameEngine (lógica pura, campaña, jefes, 1–2 jugadores), AlienFormation, LevelConfig, GameEvent, GameResult, InputState, WaveSummary, SectorReport, WaveObjective, ObjectiveType, SectorEvaluation, Medal
├── managers/     CollisionManager, LevelManager, ScoreManager, ResourceManager, EffectsManager, NameValidator, AppContext
├── persistence/  GameData, ScoreEntry, DataRepository, DataLocator
├── exceptions/   InvalidPlayerName, InvalidGameConfiguration, ScorePersistence, CorruptedData, ResourceLoading
├── audio/        SoundManager, SoundEffect, GameAudioAdapter
└── gui/          MainFrame, ScreenRouter (+TransitionPanel), Navigator, Dialogs/ArcadeDialogs,
                  GamePanel, GameRenderer, HudRenderer, SpaceBackground, Theme,
                  MenuPanel, ModeSelectPanel, InstructionsPanel, OptionsPanel, ScoresPanel, PausePanel, GameOverPanel,
                  ArcadeButton, ArcadeToggle, ArcadeSlider, ArcadeSelector, Controls
```

* **La lógica no conoce Swing.** `GameEngine` avanza con `update(dt)` en pasos fijos de 1/120 s y avisa con `GameEventListener`. `paintComponent` solo dibuja el estado; el avance de lógica y de animaciones ocurre en el `tick()` del `javax.swing.Timer` (no bloquea el EDT).
* `CollisionManager` resuelve colisiones y notifica a un `Handler` (el motor): puntos, efectos, bonus, daño, disparos perforantes, jefe y drones. `Boss` lleva su propia máquina de estados y solo habla con el mundo a través de la interfaz `Boss.World` (que implementa el motor), sin conocer Swing.
* `ScreenRouter` (CardLayout) gestiona la navegación y los fundidos; `MainFrame` solo aporta ventana, `JMenuBar` e icono.
* `ScoreManager` es la única puerta de la GUI hacia récords y configuración.

## 5. Rúbrica

**Excepciones** — comprobadas: `InvalidPlayerNameException`, `ScorePersistenceException` (+`CorruptedDataException`), `ResourceLoadingException`; no comprobada: `InvalidGameConfigurationException` (volúmenes, dificultad, nº de jugadores, nivel). `throw/throws` en `NameValidator`, `ScoreManager`, `DataRepository`, `ResourceManager`, `GameEngine`; `try-catch` con mensajes distintos en `OptionsPanel.save`, `GameOverPanel.saveScore`, `SoundManager.loadAll`, `GamePanel.tick`; `finally` en `DataRepository.save/load`, `ResourceManager.loadImage`, `GamePanel.tick`, `ScreenRouter.exit`.

**Persistencia** — `GameData` (`Serializable`) con `ObjectOutputStream/ObjectInputStream`, `FileOutputStream/FileInputStream` y *try-with-resources*; escritura atómica; guarda nombre, puntuación, nivel, fecha **y modo (1P/2P)** de cada récord, récord histórico, última partida, efectos/música (con volumen independiente) y dificultad. Archivo inexistente → valores por defecto; dañado/truncado/incompatible → se aparta como `.corrupt` y se avisa en el menú. **Compatibilidad:** los archivos de la fase 1 siguen cargando (se comprobó con un archivo real generado por el código anterior: `tests/fixtures/legacy_phase1.dat`); sus récords cuentan como 1P y la música toma su volumen por defecto. Ubicación: `data/spaceinvaders.dat` (si no es escribible, `~/.spaceinvaders-cu2/`).

**GUI** — `JFrame`, `JPanel`, `JMenuBar`, `JTable`, `JTextField`, componentes propios, Key Bindings, `ActionListener`, `MouseListener` (hover, tarjetas de modo, botón de pausa), `Graphics2D`, `Timer`.

**Modularidad** — ver sección 4.

## 6. Pruebas (resultados reales)

`tests/run_tests.sh` compila (con `javac`, o con el módulo `jdk.compiler` si solo hay JRE) y ejecuta las cuatro suites sin JUnit ni internet; **crea antes `docs/capturas`** (donde se guardan las capturas y el recorrido musical de las pruebas). Bytecode del JAR compilado con `-source 17 -target 17` (versión 61). Resultado de la última ejecución: **LogicTests 146/146 · CampaignTests 102/102 · Phase4Tests 136/136 · GuiPanelTest 68/68**.

**Phase4Tests (fase 4) — 136 comprobaciones, 136 correctas:**
* *Música:* 13 capas distintas y audibles; **todas las capas de un tema miden exactamente un bucle de su tempo**; intensidad 1→5 enciende capas (3→5); fases del jefe añaden melodía y percusión (la fase 3 tiene ×más energía de agudos que la 1, medido); jefe final con melodía desde la fase 1; estado musical según el motor; transiciones **sin saltos** (paso máximo por 20 ms medido); capas que suben **cuantizadas al compás**; cruce combate → jefe monótono y el combate se apaga; bucle completo; sin saturación; volumen maestro a 0 = silencio; `SoundManager` sin dispositivo; ya no existe `music_ambient.wav`. Además genera `musica_recorrido.wav` y `musica_espectrograma.png` (menú → combate 1-5 → respiro → jefe 1-3).
* *Mejoras:* 3 tarjetas distintas con texto, mezcla de tipos, espera a la elección, cursor, tiempo límite, no ofrecer ralentización antes del jefe, **efecto numérico de cada mejora**, topes, puntos ×1,25/×2, arranques y caducidad, cooperativo (esperar a los dos, jugador eliminado).
* *Objetivos:* rotación por sector, supervivencia (temporizador, retirada, bonus), satélite (daño, atraviesan los disparos propios, bonus/bomba, fallo, **los aliens le apuntan**), generadores (no basta con despejar, sobrecarga, bonus), progreso de campaña.
* *Meteoros:* ninguno en el sector 1, aviso ≥ 1,6 s medido, máx. 2, daño, destrucción, esquiva.
* *Jefes:* torretas, armadura ×0,5/×0,75, abanico por lados, ráfaga/láser según torretas, hangar cerrado/abierto (×3), núcleo ×2, **pilares y cuenta atrás del Leviatán**, reparación a medias, escudo caído, reconstrucción por fase; **golpes sincronizados** (ventana, mismo piloto, 1 jugador) y doble láser en cooperativo.
* *Final e infinito:* jefe final único, derrota, conclusión (CAMPEÓN, +10 000), música de conclusión, opción infinito (sector 5, 6…) y opción terminar y guardar (`GameResult` con campaña completada), VETERANO.
* *Evaluación:* rangos y umbrales, estadísticas con **30 s de juego real** (aciertos y fallos), tiempo solo de juego, medallas coherentes con sus reglas, vidas perdidas, mejor rango anterior y medallas nuevas; guardado (mejor rango, medallas, campañas, reinicio, archivos antiguos, ★).
* *Dibujo:* 24 escenas nuevas (mejoras 1P/2P, objetivos, meteoros, jefes con zonas, conclusión, evaluación, 4 ambientes) y recorrido por **todas** las fases del motor, incluida `UPGRADE_CHOICE`; un proyectil sobre el decorado sigue visible.

**CampaignTests (fase 3) — 102 comprobaciones, 102 correctas** (adaptadas a mejoras, objetivos y jefe final): estructura de sectores/niveles y jefes; barra de progreso (sube al instante, nunca retrocede, 100 % al terminar la oleada 5); aparición del jefe (orden BOSS_WARNING → BOSS_INTRO → BOSS_FIGHT, **no empieza con enemigos normales activos**, invulnerable al entrar); ataques con aviso previo, fases al 66 %/33 %, pausa invulnerable, láser (advertencia, daño único, escudo lo absorbe); los tres jefes (Portador con tope de drones, Núcleo con escudo que rebota y se abre/cierra, bombas contra cada uno); derrota, recompensas, pantalla de victoria, tiempo mínimo para continuar y paso al sector siguiente; **reinicio sin restos**; disparo cargado (carga, aviso, perforación, cancelación), esquiva (invulnerable, recarga), escudo de equipo (protege/reanima), bomba con cargas, exclusión entre poderes; frecuencia de caída por sector/dificultad/modo y **límite de 2 reparaciones por sector**; cooperativo; guardado de sector/nivel y mejor avance; dibujo de todas las fases con 1 y 2 jugadores; los 37 eventos tienen sonido y existen los 28 archivos de efectos (la música son 13 capas aparte).

**LogicTests — 146 comprobaciones, 146 correctas** (las de bomba se adaptaron a las cargas almacenadas). Incluye lo de la fase 1 (persistencia con archivos dañados/truncados/ajenos, validación, niveles, escudos, OVNI, invasión, 6 partidas simuladas por un bot, recursos) y, nuevo:
* **Cooperativo:** 2 jugadores con posiciones/vidas propias; mover y disparar a la vez en direcciones opuestas; crédito de puntos por jugador; vidas independientes; un jugador eliminado deja seguir al otro; vida extra que revive; Game Over solo con ambos sin vidas (reparto de puntos suma el total); reinicio conserva el modo; invasión; los aliens reparten disparos entre ambos; nº de jugadores inválido.
* **Bonus:** recogida solo al tocar la cápsula; escudo (absorbe 2 impactos, expira a los 10 s con evento); disparo rápido (cadencia y disparos mucho mayores medidos en 3 s, expira a los 8 s); triple (3 proyectiles en abanico, vuelve a 1); **no acumulación** (renovar no suma tiempo); vida extra (tope 5, +500 al tope); bomba (área limitada, puntos, evento); frecuencia de caída medida (8,8 % de 1280 bajas, nunca más de 16 seguidas sin soltar); el OVNI siempre suelta; la cápsula cae y desaparece en el suelo; no se recoge si no se toca.
* **Datos y audio:** carga de datos de la fase 1; récord 2P guardado y recuperado; volúmenes separados persistentes; silenciar efectos no silencia música y viceversa; ningún método de audio falla sin dispositivo ni tras `shutdown()`; los 16 eventos del motor tienen sonido; existen todos los archivos de audio.
* **Renderizado:** escenas de 1 y 2 jugadores con bonus, escudos, OVNI y efectos, y las fases READY/PLAYING, se dibujan sin excepciones.

**GuiPanelTest — 68 comprobaciones, 68 correctas** (nuevas: columnas SECTOR/NIVEL, segunda página de instrucciones, teclas Z/X/C y partida nueva sin jefe), con los paneles reales: los 5 botones del menú; selección de modo (botones y clic en tarjeta); opciones con los controles propios, validación de nombre, guardado y vista previa que se revierte; 1 jugador (←, →, A, D, Espacio; F no dispara); **2 jugadores: A/D/F y ←/→/Espacio simultáneos, independientes y sin bloquearse**; pausa con Esc y P, continuar/reiniciar (conserva el modo)/opciones/menú; Game Over cooperativo, nombre de equipo, guardado con modo 2P, récords con columna MODO; confirmaciones de salir y borrar; **fundidos reales** (opacidad máxima medida, cambios rápidos consecutivos); diálogo propio; «cerrar y reabrir»; arranque con archivo dañado. Ambas suites se repitieron varias veces sin fallos intermitentes.

**Rendimiento medido** (este equipo, render por software, sin GPU): 6,7 ms de dibujo + 0,4 ms de lógica por fotograma con 2 jugadores, escudo, triple y efectos (el presupuesto a 60 FPS es 16,7 ms). Se optimizó el fondo (de 9,7 a 6,7 ms). Con aceleración gráfica real debería ir mejor, pero no se pudo medir.

### Qué se verificó y qué NO (declarado por separado)

**Entorno de esta verificación:** solo hay un JRE *headless* (sin `libawt_xawt`), sin tarjeta de sonido y sin red. Se probó expresamente: `xvfb-run java … Main` falla con `HeadlessException` (el JRE no tiene soporte de ventanas aunque exista Xvfb); `AudioSystem.getMixerInfo()` devuelve 0 mezcladores y `SourceDataLine` no está soportada; `apt` no encuentra un JRE completo. **No hay entorno gráfico ni de audio disponible**, así que lo siguiente se probó solo de forma *headless*:

*Probado headless (sin dispositivo ni ventana):*
* **Música:** la lógica del director y el mezclador se probaron **offline** renderizando el audio a un búfer y midiendo sus propiedades (sincronía, volúmenes, cuantización, cruces, energía, saturación) y volcando un WAV y un espectrograma. Es decir, se comprobó que la señal se comporta como se diseñó, no cómo **suena**.
* **GUI:** los paneles reales (`GamePanel`, menú, récords, instrucciones…) con el mismo `ScreenRouter`; el renderizador volcado a imagen (`docs/capturas/`); las acciones de teclado se ejecutan por su `InputMap`, sin teclado físico.

*NO probado (hay que hacerlo en tu equipo):*
* **No se abrió ninguna ventana real** (`MainFrame`, marco, menú, icono, pausa por pérdida de foco, Cmd+Q compilan pero no se ejecutaron) ni se vio la apariencia en macOS/Windows.
* **No se oyó la música ni los efectos:** el hilo `MusicPlayer` y la `SourceDataLine` **no se ejecutaron nunca** (sin dispositivo). Falta comprobar de oído el timbre, el volumen relativo de las capas, que las transiciones suenen suaves, que no haya clics en el empalme del bucle, la latencia de la línea de audio y el ducking de la pausa. La música la compuse por código (síntesis simple): puede que quieras retocar `tools/MusicGenerator.java`.
* **No se probó el teclado físico** (ghosting con 3-4 teclas, repetición de teclas del sistema) ni el ratón real (clics en tarjetas y botones se simularon por coordenadas).
* **El equilibrio no se jugó:** dificultad, vida/ritmo de los jefes (incluido el Leviatán), frecuencia de mejoras y cápsulas, duración de objetivos, umbrales de rango y medallas se ajustaron por simulación con bots muy básicos. Un jugador humano puede encontrarlos fáciles o difíciles: valores en `Boss`/`BossType`, `LevelManager` (`surviveSeconds`, `generatorHp`, `parSeconds`), `UpgradeType` y `SectorEvaluation`.
* **Rendimiento:** no se midió de nuevo tras añadir ambiente, mejoras y mezcla de audio (la medida anterior fue 6,7 ms de dibujo por fotograma sin GPU).
* La imagen de referencia adjunta original no llegó en la conversación.

## 7. Recursos y licencias

*Música:* generada por código (`tools/MusicGenerator.java`), sin muestras de terceros.
Sprites, iconos y efectos de sonido: generados por `tools/AssetGenerator.java` (`java tools/AssetGenerator.java resources`); música: `tools/MusicGenerator.java` (`java tools/MusicGenerator.java resources`). Todo original del proyecto. Fuente: *DejaVu Sans Mono Bold* (licencia libre, `resources/fonts/LICENSE-DejaVu.txt`); si falta se usa la monoespaciada del sistema.
