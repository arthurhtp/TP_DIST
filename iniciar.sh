#!/bin/sh
# Compila o projeto e inicia em segundo plano um processo para cada nó listado em nos.txt
# Uso: sh iniciar.sh [gerações por ilha, padrão 30000]
GERACOES=${1:-30000}

# 1 - Compilação
./mvnw -q package || exit 1

# 2 - Um processo por nó (a saída de cada um fica em logs/no-<id>.log)
grep -v '^#' nos.txt | while read id host porta; do
    if [ -n "$id" ]; then
        java -Dgeracoes="$GERACOES" -jar target/jobshop-distribuido.jar "$id" > /dev/null &
        echo "Nó $id iniciado (PID $!)"
    fi
done
