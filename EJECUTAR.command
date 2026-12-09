#!/bin/bash
# SPACE INVADERS CU2 - ejecución en macOS (doble clic o: ./EJECUTAR.command)
cd "$(dirname "$0")" || exit 1

pause_exit() { echo; read -r -p "Pulsa Enter para cerrar..." _; exit 1; }
DOCK=(-Xdock:name="Space Invaders CU2" -Xdock:icon=resources/images/icon.png)

if javac -version >/dev/null 2>&1; then
    MAJOR=$(javac -version 2>&1 | awk '{print $2}' | cut -d. -f1)
    if [ "${MAJOR:-0}" -lt 17 ]; then
        echo "Se necesita Java 17 o superior (se encontró javac $MAJOR)."; pause_exit
    fi
    echo "Compilando..."
    mkdir -p out/classes
    javac -encoding UTF-8 -nowarn -d out/classes -sourcepath src/main/java src/main/java/com/spaceinvaders/Main.java || { echo "Error de compilación."; pause_exit; }
    echo "Iniciando SPACE INVADERS CU2..."
    exec java "${DOCK[@]}" -cp out/classes:resources com.spaceinvaders.Main
elif java -version >/dev/null 2>&1 && [ -f dist/SpaceInvadersCU2.jar ]; then
    echo "No se encontró el compilador (JDK); se usa el JAR precompilado."
    exec java "${DOCK[@]}" -jar dist/SpaceInvadersCU2.jar
else
    echo "No se encontró Java. Instala un JDK 17 o superior, por ejemplo:"
    echo "    brew install --cask temurin     (o descarga desde https://adoptium.net)"
    pause_exit
fi
