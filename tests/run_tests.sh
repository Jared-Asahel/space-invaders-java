#!/bin/sh
# Compila el juego y ejecuta TODAS las pruebas (lógica, campaña, fase 4 y GUI en modo headless).
# Las capturas de pantalla y el recorrido musical de las pruebas se guardan en docs/capturas (se crea si no existe).
cd "$(dirname "$0")/.." || exit 1
SHOTS="docs/capturas"
mkdir -p "$SHOTS" out/classes out/tests || exit 1

# Compilador: javac si existe; si solo hay un JRE, el módulo jdk.compiler (java -m jdk.compiler/com.sun.tools.javac.Main)
if command -v javac >/dev/null 2>&1; then JAVAC="javac"; else JAVAC="java -m jdk.compiler/com.sun.tools.javac.Main"; fi

$JAVAC -encoding UTF-8 -nowarn -d out/classes $(find src -name '*.java') || exit 1
$JAVAC -encoding UTF-8 -nowarn -cp out/classes -d out/tests tests/*.java || exit 1

RUN="java -Djava.awt.headless=true -Dshots.dir=$SHOTS -cp out/classes:resources:out/tests"
for T in LogicTests CampaignTests Phase4Tests GuiPanelTest; do
    echo "################ $T"
    $RUN $T || exit 1
done
echo "TODAS LAS PRUEBAS CORRECTAS"
