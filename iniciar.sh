#!/bin/sh
# Compila o projeto e inicia um processo para cada nó listado em nos.txt (Linux e macOS)
# Uso: sh iniciar.sh [gerações por ilha, padrão 30000]
# A saída dos nós aparece neste terminal e em logs/no-<id>.log; Ctrl+C encerra todos
cd "$(dirname "$0")" || exit 1
GERACOES=${1:-30000}

# 1 - Java e compilação
. ./java.sh
sh ./mvnw -q package || exit 1

# 2 - Um processo por nó
PIDS=""
trap 'kill $PIDS 2> /dev/null; exit 0' INT TERM
for id in $(awk '!/^#/ && NF { print $1 }' nos.txt); do
    "$JAVA" -Dgeracoes="$GERACOES" -jar target/jobshop-distribuido.jar "$id" &
    PIDS="$PIDS $!"
    echo "Nó $id iniciado (PID $!)"
done
echo "Para simular a queda de um nó, em outro terminal: kill -9 <PID>"
wait
