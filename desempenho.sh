#!/bin/sh
# Análise de desempenho (Linux e macOS): roda o sistema com 1, 2, 4 e 8 nós, várias vezes cada,
# e salva o makespan e o tempo de cada execução em resultados/desempenho.csv
# Uso: sh desempenho.sh [execuções, padrão 10] [gerações, padrão 30000]
cd "$(dirname "$0")" || exit 1
EXECUCOES=${1:-10}
GERACOES=${2:-30000}
CSV=resultados/desempenho.csv

# 1 - Java e compilação
. ./java.sh
sh ./mvnw -q package || exit 1

mkdir -p resultados
echo "nos,execucao,makespan,tempo_ms" > "$CSV"
PIDS=""
trap 'kill $PIDS 2> /dev/null; exit 1' INT TERM

# 2 - Execuções
for quantidade in 1 2 4 8; do
    # Arquivo de nós só com a quantidade desta rodada
    nos="resultados/nos_$quantidade.txt"
    : > "$nos"
    id=1
    while [ "$id" -le "$quantidade" ]; do
        echo "$id localhost $((50050 + id))" >> "$nos"
        id=$((id + 1))
    done

    execucao=1
    while [ "$execucao" -le "$EXECUCOES" ]; do
        rm -rf logs
        PIDS=""
        id=1
        while [ "$id" -le "$quantidade" ]; do
            "$JAVA" -Dgeracoes="$GERACOES" -jar target/jobshop-distribuido.jar "$id" "$nos" > /dev/null 2>&1 &
            PIDS="$PIDS $!"
            id=$((id + 1))
        done

        # O coordenador é o nó de maior id; espera até 3 minutos a linha do resultado final no log dele
        linha=""
        espera=0
        while [ -z "$linha" ] && [ "$espera" -lt 180 ]; do
            sleep 1
            espera=$((espera + 1))
            linha=$(grep "RESULTADO FINAL" "logs/no-$quantidade.log" 2> /dev/null)
        done
        kill -9 $PIDS 2> /dev/null
        wait $PIDS 2> /dev/null

        if [ -z "$linha" ]; then
            echo "$quantidade nó(s), execução $execucao: sem resultado no tempo limite"
        else
            # Exemplo da linha: RESULTADO FINAL: melhor makespan = 958 (ilha 2), tempo total = 5173 ms
            valores=$(echo "$linha" | sed 's/.*makespan = \([0-9]*\).*tempo total = \([0-9]*\) ms.*/\1,\2/')
            echo "$quantidade,$execucao,$valores" >> "$CSV"
            echo "$quantidade nó(s), execução $execucao: makespan,tempo = $valores ms"
        fi
        execucao=$((execucao + 1))
    done
    rm -f "$nos"
done

# 3 - Resumo por quantidade de nós
awk -F, 'NR > 1 {
    n[$1]++; soma[$1] += $3; quadrados[$1] += $3 * $3; tempo[$1] += $4
    if (!($1 in melhor) || $3 < melhor[$1]) melhor[$1] = $3
}
END {
    print "nos,execucoes,makespan_medio,desvio_padrao,melhor_makespan,tempo_medio_ms"
    for (q = 1; q <= 8; q *= 2) if (n[q]) {
        media = soma[q] / n[q]
        variancia = quadrados[q] / n[q] - media * media
        if (variancia < 0) variancia = 0
        printf "%d,%d,%.1f,%.1f,%d,%.0f\n", q, n[q], media, sqrt(variancia), melhor[q], tempo[q] / n[q]
    }
}' "$CSV" > resultados/resumo.csv
cat resultados/resumo.csv
