@echo off


rem Путь к JAR — можно передать первым аргументом, иначе берём sample.jar
set "JAR=%~1"
if "%JAR%"=="" set "JAR=%~dp0src\main\resources\sample.jar"

rem Остальные аргументы (--out, --api и т.п.) — со второго
set "EXTRA="
if not "%~2"=="" set "EXTRA=%~2"
if not "%~3"=="" set "EXTRA=%EXTRA% %~3"
if not "%~4"=="" set "EXTRA=%EXTRA% %~4"
if not "%~5"=="" set "EXTRA=%EXTRA% %~5"

echo Running analyzer on: %JAR%
call "%~dp0gradlew.bat" run --args="%JAR% %EXTRA%"

endlocal