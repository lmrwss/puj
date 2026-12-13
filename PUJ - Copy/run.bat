@echo off
rem ==========================================================
rem  JeepSync (Java Swing) - compile and start
rem  Needs a Java JDK 11 or newer (javac and java).
rem  Uses JAVA_HOME if it is set, otherwise java from the PATH.
rem  The SQLite JDBC driver in the lib folder is added to the
rem  class path; without it JeepSync saves to text files.
rem ==========================================================

setlocal
cd /d "%~dp0"

set "JAVAC=javac"
set "JAVA=java"
if defined JAVA_HOME set "JAVAC=%JAVA_HOME%\bin\javac.exe"
if defined JAVA_HOME set "JAVA=%JAVA_HOME%\bin\java.exe"

"%JAVAC%" -version >nul 2>&1
if errorlevel 1 goto noJdk

rem compile over the old class files (a JeepSync window may still be open)
if not exist bin mkdir bin

rem Compiling Main also compiles every class it uses (-sourcepath src)
"%JAVAC%" -encoding UTF-8 -d bin -sourcepath src src\jeepsync\Main.java
if errorlevel 1 goto compileFailed

rem Saved records go in data\jeepsync.db (the database) next to this file
"%JAVA%" -cp "bin;lib\*" jeepsync.Main
goto :eof

:noJdk
echo Could not find the Java compiler (javac).
echo Install a JDK 11 or newer, or set JAVA_HOME to the JDK folder.
pause
exit /b 1

:compileFailed
echo Compiling failed. See the errors above.
pause
exit /b 1
