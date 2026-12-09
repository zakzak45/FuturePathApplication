#!/bin/bash

echo "🚀 Starting FuturePath Backend with Java 21..."
cd backend
if [ -f .env.local ]; then
    set -a
    source ./.env.local
    set +a
fi
export JAVA_HOME=/usr/lib/jvm/java-21-openjdk-amd64
export PATH=$JAVA_HOME/bin:$PATH
mvn spring-boot:run
