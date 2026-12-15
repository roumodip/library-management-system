@echo off
setlocal
cd /d "%~dp0"

if not "%~2"=="" goto usage
if not "%~1"=="" if not "%~1"=="test" goto usage
set "JAVAC=javac"
set "JAR=jar"
set "JAVA=java"
if defined JAVA_HOME (
    set "JAVAC=%JAVA_HOME%\bin\javac.exe"
    set "JAR=%JAVA_HOME%\bin\jar.exe"
    set "JAVA=%JAVA_HOME%\bin\java.exe"
)
"%JAVAC%" -version >nul 2>&1
if errorlevel 1 (
    echo Install JDK 17 or later and set JAVA_HOME or add the JDK bin directory to PATH.
    exit /b 1
)

if exist build\classes rmdir /s /q build\classes
if exist build\test-classes rmdir /s /q build\test-classes
mkdir build\classes
mkdir build\test-classes
(for %%f in (src\main\java\library\*.java) do @echo "src/main/java/library/%%~nxf") > build\main-sources.txt
"%JAVAC%" --release 17 -encoding UTF-8 -Xlint:all -Werror -d build\classes @build\main-sources.txt
if errorlevel 1 exit /b 1
"%JAR%" --create --file build\LibraryManagementSystem.jar --main-class library.Main -C build\classes . -C src\main\resources .
if errorlevel 1 exit /b 1

if "%~1"=="test" (
    (for %%f in (src\test\java\library\*.java) do @echo "src/test/java/library/%%~nxf") > build\test-sources.txt
    "%JAVAC%" --release 17 -encoding UTF-8 -Xlint:all -Werror -cp build\classes -d build\test-classes @build\test-sources.txt
    if errorlevel 1 exit /b 1
    "%JAVA%" "-Djava.util.logging.config.file=src/test/resources/logging.properties" -cp "build\classes;build\test-classes" library.LibrarySystemTest
    if errorlevel 1 exit /b 1
)
echo Built build\LibraryManagementSystem.jar
exit /b 0

:usage
echo Usage: build.cmd [test]
exit /b 2
