#!/usr/bin/env bash
# Maven wrapper script for IntelliChat
set -e

DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")" >/dev/null 2>&1 && pwd)"
MAVEN_HOME="$DIR/.tools/maven"

if [ ! -d "$MAVEN_HOME" ]; then
    echo "Maven not found in $MAVEN_HOME" >&2
    exit 1
fi

export MAVEN_OPTS="-Dmaven.repo.local=$DIR/.m2/repository $MAVEN_OPTS"
exec "$MAVEN_HOME/bin/mvn" "$@"
