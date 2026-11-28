#!/bin/sh
# Compila o projeto e abre uma janela do Terminal para cada nó listado em nos.txt (macOS)
# Uso: sh iniciar-mac.sh [gerações por ilha, padrão 30000]
cd "$(dirname "$0")" || exit 1
PASTA=$(pwd)
GERACOES=${1:-30000}

# 1 - Java e compilação
. ./java.sh
sh ./mvnw -q package || exit 1

# 2 - Uma janela por nó
for id in $(awk '!/^#/ && NF { print $1 }' nos.txt); do
    COMANDO="cd '$PASTA' && '$JAVA' -Dgeracoes=$GERACOES -jar target/jobshop-distribuido.jar $id"
    osascript -e "tell application \"Terminal\" to do script \"$COMANDO\"" > /dev/null || exit 1
    echo "Nó $id aberto em outra janela"
done
osascript -e 'tell application "Terminal" to activate'
echo "Para derrubar um nó, aperte Ctrl+C na janela dele"
