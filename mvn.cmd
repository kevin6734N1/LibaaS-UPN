@echo off
rem La extension Tomcat ejecuta "mvn" desde la carpeta del proyecto.
rem Usar el wrapper del proyecto evita depender de Maven instalado globalmente.
setlocal
set "MAVEN_USER_HOME=%USERPROFILE%\.m2"
call "%~dp0mvnw.cmd" %*
exit /b %ERRORLEVEL%
