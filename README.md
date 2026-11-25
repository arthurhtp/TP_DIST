# TP_DIST - Job Shop com Algoritmo Genético Distribuído

Trabalho prático de Computação Distribuída (PUC Minas, 2026.2).

## Integrantes

- Arthur Henrique Tristão Pinto
- Filipi Pereira de Mesquita Faria
- Julio Cesar Thurow Buzzi
- Luis Henrique Ferreira Costa
- Matheus Filipe Rocha Viana

## Uso de IA

O código e a primeira versão do relatório foram produzidos com apoio do assistente Claude (Anthropic).

## Objetivo

Resolver o problema de **Job Shop Scheduling** (ordenar operações de jobs em máquinas para minimizar o tempo total, o *makespan*) com um **algoritmo genético distribuído no modelo de ilhas**. Cada nó evolui sua própria população e troca os melhores indivíduos com o próximo nó.

- Entrega 1: **gRPC**, **eleição de líder Bully** e **relógio lógico de Lamport**.
- Entrega 2: **tratamento de falhas** (heartbeat, nova eleição e anel de migração refeito), **réplica primário-backup** do estado do coordenador e **análise de desempenho**.

## Como rodar

Pré-requisito: **Java 21**. O Maven não precisa estar instalado (o projeto usa o `mvnw`).

**Windows** (compila e abre uma janela por nó):

```
powershell -ExecutionPolicy Bypass -File iniciar.ps1
```

**Linux / macOS:**

```
sh iniciar.sh
```

**Manual** (um terminal por nó):

```
mvnw.cmd package
java -jar target/jobshop-distribuido.jar 1
java -jar target/jobshop-distribuido.jar 2
java -jar target/jobshop-distribuido.jar 3
```

O resultado final aparece no terminal do coordenador (o nó de maior id vivo) na linha `RESULTADO FINAL`. Os logs de cada nó também ficam em `logs/no-<id>.log`.

## Como simular falhas

Para ter mais tempo durante a demonstração, aumente o número de gerações (cerca de 20 s de execução):

```
powershell -ExecutionPolicy Bypass -File iniciar.ps1 -Geracoes 100000
```

| Teste | Como fazer | O que aparece nos logs |
|---|---|---|
| Queda do coordenador | Fechar a janela do nó 3 durante a execução | As ilhas detectam a falha pelo heartbeat, o nó 2 vence a nova eleição e assume a partir da réplica |
| Queda de uma ilha | Fechar a janela do nó 1 durante a execução | O anel de migração é refeito sem o nó 1 e o coordenador deixa de esperar o resultado dele |

## Análise de desempenho

Roda o sistema com 1, 2, 4 e 8 nós (10 execuções cada) e salva os resultados em `resultados/desempenho.csv` e `resultados/resumo.csv`:

```
powershell -ExecutionPolicy Bypass -File desempenho.ps1
```

## Arquivos editáveis

| Arquivo | O que define |
|---|---|
| `nos.txt` | Nós do sistema, um por linha: `id host porta`. Para usar outras máquinas, troque `localhost` pelo IP |
| `instancias/` | Instâncias do problema: `ft06.txt` (6x6, ótimo 55) e `ft10.txt` (10x10, ótimo 930) |
| `src/main/java/tp/Parametros.java` | Parâmetros do algoritmo, da comunicação e da tolerância a falhas (tabela abaixo) |

## Parâmetros (`Parametros.java`)

| Parâmetro | Valor | Significado |
|---|---|---|
| `INSTANCIA` | `instancias/ft10.txt` | Instância a resolver |
| `TAMANHO_POPULACAO` | 100 | Indivíduos em cada ilha |
| `TAXA_CRUZAMENTO` | 0.9 | Chance de cruzar os pais |
| `TAXA_MUTACAO` | 0.2 | Chance de mutar o filho |
| `TAMANHO_TORNEIO` | 3 | Indivíduos sorteados na seleção |
| `ELITISMO` | 2 | Melhores que passam direto para a próxima geração |
| `NUMERO_GERACOES` | 30000 | Máximo de gerações por ilha (também pode ser passado com `-Dgeracoes=`) |
| `MAKESPAN_ALVO` | 0 | Encerra a execução quando alguma ilha atinge esse valor; 0 desativa (também com `-Dalvo=`) |
| `INTERVALO_MIGRACAO` | 100 | A cada quantas gerações ocorre migração |
| `NUMERO_MIGRANTES` | 3 | Indivíduos enviados em cada migração |
| `ESPERA_INICIAL_MS` | 3000 | Espera antes da primeira eleição (tempo para os nós subirem) |
| `TEMPO_LIMITE_RPC_MS` | 1000 | Tempo máximo de resposta de uma chamada gRPC |
| `ESPERA_COORDENADOR_MS` | 3000 | Espera pelo anúncio do coordenador antes de refazer a eleição |
| `INTERVALO_HEARTBEAT_MS` | 1000 | Intervalo entre heartbeats |
| `FALHAS_PARA_SUSPEITA` | 3 | Heartbeats seguidos sem resposta para considerar um nó falho |

Após alterar `Parametros.java`, é preciso compilar de novo (os scripts `iniciar` já fazem isso).
