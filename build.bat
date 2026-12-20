@echo off
REM Needs JDK 25 and Gradle 9.1+ on PATH.
gradle build --no-daemon
echo.
echo Your plugin jar is in build\libs\
pause
