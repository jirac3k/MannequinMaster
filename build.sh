#!/bin/sh
# Needs JDK 25 and Gradle 9.1+ on PATH.
gradle build --no-daemon && echo "Plugin jar is in build/libs/"
