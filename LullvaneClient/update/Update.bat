@echo off
setlocal EnableExtensions DisableDelayedExpansion
title Lullvane Mod Update 1.1.0
set "NEWNAME=lullvane-client-1.1.0.jar"
set "NEW=%~dp0%NEWNAME%"
set /a DONE=0
set /a LOCKED=0
echo.
echo  Lullvane Mod Update 1.1.0
echo  -------------------------
echo.
if exist "%NEW%" goto search
echo  Die Datei %NEWNAME% liegt nicht neben dieser Update.bat.
echo  Bitte zuerst die ZIP-Datei komplett entpacken und dann nochmal starten.
goto end

:search
for /d %%P in ("%APPDATA%\ModrinthApp\profiles\*") do call :one "%%~P\mods" "%%~nxP"
for /d %%P in ("%APPDATA%\com.modrinth.theseus\profiles\*") do call :one "%%~P\mods" "%%~nxP"
for /d %%P in ("%APPDATA%\PrismLauncher\instances\*") do call :one "%%~P\.minecraft\mods" "%%~nxP"
for /d %%P in ("%APPDATA%\PrismLauncher\instances\*") do call :one "%%~P\minecraft\mods" "%%~nxP"
call :one "%APPDATA%\.minecraft\mods" ".minecraft"
echo.
if %LOCKED% gtr 0 goto locked
if %DONE% equ 0 goto none
echo  Fertig. Einstellungen, Shader und Server-Liste sind unangetastet.
echo  Einfach das Spiel wie immer starten.
goto end

:locked
echo  Mindestens ein Profil war gesperrt: Minecraft ist noch offen.
echo  Bitte Minecraft beenden und diese Datei nochmal starten.
goto end

:none
echo  Kein Profil mit der Lullvane-Mod gefunden.
echo  Von Hand geht es so: In der Modrinth App das Lullvane-Profil anklicken,
echo  oben auf das Ordner-Symbol, dort in den Ordner "mods". Die alte Datei
echo  lullvane-client-1.0.0.jar entfernen und %NEWNAME% hineinlegen.
goto end

:end
echo.
pause
exit /b 0

:one
rem %1 = ein mods-Ordner, %2 = Name des Profils. Nur Profile, in denen die Lullvane-Mod schon liegt.
if not exist "%~1\lullvane-client-*.jar" goto :eof
del /f /q "%~1\lullvane-client-*.jar" >nul 2>&1
if exist "%~1\lullvane-client-*.jar" goto one_locked
copy /y "%NEW%" "%~1\%NEWNAME%" >nul 2>&1
if not exist "%~1\%NEWNAME%" goto one_failed
echo  [aktualisiert] "%~2"
set /a DONE+=1
goto :eof

:one_locked
echo  [gesperrt]     "%~2"
set /a LOCKED+=1
goto :eof

:one_failed
echo  [Fehler]       "%~2": die neue Datei konnte nicht kopiert werden
set /a LOCKED+=1
goto :eof
