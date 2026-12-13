#!/bin/sh
# Refuse to start with a wrong setting. Then run the program with the arguments given to the container.
set -e
java -jar /app/app.jar config-check
exec java -jar /app/app.jar "$@"
