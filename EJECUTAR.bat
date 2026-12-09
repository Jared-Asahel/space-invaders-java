@echo off
REM SPACE INVADERS CU2 - ejecucion en Windows (doble clic)
chcp 65001 >nul
cd /d "%~dp0"

where javac >nul 2>nul
if %errorlevel%==0 goto compilar

where java >nul 2>nul
if %errorlevel%==0 if exist dist\SpaceInvadersCU2.jar (
    echo No se encontro el compilador JDK; se usa el JAR precompilado.
    java -jar dist\SpaceInvadersCU2.jar
    goto fin
)
echo No se encontro Java. Instala un JDK 17 o superior desde https://adoptium.net
pause
exit /b 1

:compilar
echo Compilando...
if not exist out\classes mkdir out\classes
javac -encoding UTF-8 -nowarn -d out\classes -sourcepath src\main\java src\main\java\com\spaceinvaders\Main.java
if errorlevel 1 (
    echo Error de compilacion.
    pause
    exit /b 1
)
echo Iniciando SPACE INVADERS CU2...
java -cp "out\classes;resources" com.spaceinvaders.Main
:fin
