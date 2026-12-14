@echo off
setlocal EnableExtensions DisableDelayedExpansion
set "KA_EXIT=0"
set "KA_JAVA="
set "KA_FOUND_JAVA="
pushd "%~dp0" >nul 2>&1
if errorlevel 1 goto folder_error
if not exist "KA-Barbershop.jar" goto missing_jar

set "KA_LOG=%TEMP%\KA-Barbershop-startup-%RANDOM%-%RANDOM%.log"
type nul >"%KA_LOG%" 2>nul
if errorlevel 1 goto log_error
if exist "%CD%\java\bin\java.exe" call :check_java "%CD%\java\bin\java.exe"
if not defined KA_JAVA if defined JAVA_HOME call :check_java "%JAVA_HOME%\bin\java.exe"
if not defined KA_JAVA for /f "delims=" %%J in ('%SystemRoot%\System32\where.exe $PATH:java.exe 2^>nul') do if not defined KA_JAVA call :check_java "%%J"
if not defined KA_JAVA goto java_error
if /i "%~1"=="--check-java" goto java_ok

"%KA_JAVA%" -jar "%CD%\KA-Barbershop.jar" >"%KA_LOG%" 2>&1
set "KA_EXIT=%ERRORLEVEL%"
if not "%KA_EXIT%"=="0" goto launch_error
for %%L in ("%KA_LOG%") do if %%~zL GTR 0 goto launch_output
del "%KA_LOG%" >nul 2>&1
goto done

:check_java
if not exist "%~1" exit /b 1
set "KA_FOUND_JAVA=1"
set "KA_JAVA_MAJOR="
"%~1" -XshowSettings:properties -version >"%KA_LOG%" 2>&1
if errorlevel 1 exit /b 1
for /f "usebackq tokens=1,2,*" %%V in ("%KA_LOG%") do if "%%V"=="java.specification.version" set "KA_JAVA_MAJOR=%%X"
if not defined KA_JAVA_MAJOR exit /b 1
for /f "delims=0123456789" %%V in ("%KA_JAVA_MAJOR%") do exit /b 1
if %KA_JAVA_MAJOR% LSS 21 exit /b 1
set "KA_JAVA=%~1"
exit /b 0

:java_ok
echo Java %KA_JAVA_MAJOR% detected.
del "%KA_LOG%" >nul 2>&1
goto done

:folder_error
echo Could not open the folder that contains START.bat. Extract the ZIP and try again.
set "KA_EXIT=3"
goto finish

:missing_jar
echo KA-Barbershop.jar is missing. Extract the entire Windows ZIP into one folder.
set "KA_EXIT=3"
goto done

:log_error
echo Could not write to your Windows temporary folder. Check the TEMP setting and try again.
set "KA_EXIT=4"
goto done

:java_error
if defined KA_FOUND_JAVA (
    echo Java was found, but it could not be used. KA-Barbershop requires Java 21 or later.
    echo Java diagnostics: "%KA_LOG%"
) else (
    echo Java was not found. Install Java 21 and enable the PATH or JAVA_HOME option.
    del "%KA_LOG%" >nul 2>&1
)
set "KA_EXIT=2"
goto done

:launch_error
echo KA-Barbershop exited with code %KA_EXIT%.
echo Startup diagnostics: "%KA_LOG%"
goto done

:launch_output
echo KA-Barbershop wrote diagnostics to "%KA_LOG%".
if /i not "%~1"=="--check-java" pause

:done
popd
:finish
if not "%KA_EXIT%"=="0" if /i not "%~1"=="--check-java" pause
exit /b %KA_EXIT%
