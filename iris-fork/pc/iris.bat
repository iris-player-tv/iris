@echo off
setlocal EnableDelayedExpansion
rem IRIS sur PC : recuperer le code, compiler (avec R8), installer sur la box. Double-clic.
rem Prerequis : Android Studio (SDK), Git, local.properties rempli, cle de signature en place,
rem debogage ADB active sur la box. L'adresse de la box est demandee une fois puis gardee.
cd /d "%~dp0..\.."
set "ADB=%LOCALAPPDATA%\Android\Sdk\platform-tools\adb.exe"
if not exist "%ADB%" (
  echo ADB introuvable : termine l'installation du SDK dans Android Studio.
  goto :fin
)
rem Gradle 8.13 ne tourne pas sous Java 25 (celui d'Android Studio recent) : chercher un 21 ou un 17.
if not defined JAVA_HOME for /d %%j in ("%USERPROFILE%\.jdks\*21*" "%USERPROFILE%\.jdks\*17*" "%ProgramFiles%\Java\jdk-21*" "%ProgramFiles%\Java\jdk-17*" "%ProgramFiles%\Eclipse Adoptium\jdk-21*" "%ProgramFiles%\Eclipse Adoptium\jdk-17*") do if not defined JAVA_HOME if exist "%%~j\bin\java.exe" set "JAVA_HOME=%%~j"
if not defined JAVA_HOME if exist "%ProgramFiles%\Android\Android Studio\jbr\bin\java.exe" set "JAVA_HOME=%ProgramFiles%\Android\Android Studio\jbr"
if not defined JAVA_HOME (
  echo Java introuvable : installe Android Studio dans son dossier par defaut.
  goto :fin
)
set "BOXFILE=%USERPROFILE%\.iris-box"
if not exist "%BOXFILE%" (
  set /p "BOX=Adresse IP de la box (ex. 192.168.1.42) : "
  >"%BOXFILE%" echo !BOX!
)
set /p BOX=<"%BOXFILE%"

rem Signature : la cle de release d'IRIS (CN=IRIS), sinon la box refuse la mise a jour.
set "IRIS_DEBUG_KEYSTORE=%USERPROFILE%\.android\iris-release.p12"
if not exist "%IRIS_DEBUG_KEYSTORE%" (
  echo Cle IRIS introuvable : %IRIS_DEBUG_KEYSTORE%
  goto :fin
)
set /p IRIS_KEYSTORE_PASSWORD=<"%USERPROFILE%\.android\iris-keystore.pass"
set "IRIS_KEY_ALIAS=iris"

echo [1/4] Recuperation du code...
git pull --ff-only || goto :erreur

echo [2/4] Numero de version...
set "N="
for /f "delims=" %%v in ('powershell -NoProfile -Command "try { (Invoke-RestMethod https://api.github.com/repos/iris-player-tv/iris/releases/latest).tag_name -replace '.*iris\.','' } catch { '' }"') do set "N=%%v"
if "%N%"=="" (
  echo Impossible de lire la derniere version sur GitHub.
  goto :erreur
)
set /a CODE=1568+N

echo [3/4] Compilation de la 1.1.1-iris.%N%-pc ...
call gradlew.bat :app:assembleFullDebug -PnuvioAppIdSuffix=.iris -PirisMinify=true -ParcVersionCode=%CODE% -ParcVersionName=1.1.1-iris.%N%-pc || goto :erreur

echo [4/4] Installation sur la box %BOX% ...
"%ADB%" connect %BOX%:5555
"%ADB%" -s %BOX%:5555 install -r "app\build\outputs\apk\full\debug\app-full-armeabi-v7a-debug.apk" || goto :erreur
echo.
echo C'est installe. Relance IRIS sur la box.
goto :fin

:erreur
echo.
echo ECHEC : copie tout ce qui est au-dessus et envoie-le.

:fin
pause
