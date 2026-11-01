# TP_DIST - Job Shop com Algoritmo Genético Distribuído

Trabalho prático de Computação Distribuída (PUC Minas, 2026.2).

## Integrantes

- Arthur Henrique Tristão Pinto
- Filipi Pereira de Mesquita Faria
- Julio Cesar Thurow Buzzi
- Luis Henrique Ferreira Costa
- Matheus Filipe Rocha Viana

## Objetivo

Resolver o problema de **Job Shop Scheduling** (ordenar operações de jobs em máquinas para minimizar o tempo total, o *makespan*) com um **algoritmo genético distribuído no modelo de ilhas**. Cada nó evolui sua própria população e troca os melhores indivíduos com o próximo nó.

Requisitos da Entrega 1: **gRPC**, **eleição de líder Bully** e **relógio lógico de Lamport**.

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

O resultado final aparece no terminal do coordenador (o nó de maior id) na linha `RESULTADO FINAL`. Os logs de cada nó também ficam em `logs/no-<id>.log`.

## Arquivos editáveis

| Arquivo | O que define |
|---|---|
| `nos.txt` | Nós do sistema, um por linha: `id host porta`. Para usar outras máquinas, troque `localhost` pelo IP |
| `instancias/` | Instâncias do problema: `ft06.txt` (6x6, ótimo 55) e `ft10.txt` (10x10, ótimo 930) |
| `src/main/java/tp/Parametros.java` | Parâmetros do algoritmo e da comunicação (tabela abaixo) |

## Parâmetros (`Parametros.java`)

| Parâmetro | Valor | Significado |
|---|---|---|
| `INSTANCIA` | `instancias/ft10.txt` | Instância a resolver |
| `TAMANHO_POPULACAO` | 100 | Indivíduos em cada ilha |
| `NUMERO_GERACOES` | 3000 | Gerações executadas por ilha |
| `TAXA_CRUZAMENTO` | 0.9 | Chance de cruzar os pais |
| `TAXA_MUTACAO` | 0.2 | Chance de mutar o filho |
| `TAMANHO_TORNEIO` | 3 | Indivíduos sorteados na seleção |
| `ELITISMO` | 2 | Melhores que passam direto para a próxima geração |
| `INTERVALO_MIGRACAO` | 100 | A cada quantas gerações ocorre migração |
| `NUMERO_MIGRANTES` | 3 | Indivíduos enviados em cada migração |
| `ESPERA_INICIAL_MS` | 3000 | Espera antes da primeira eleição (tempo para os nós subirem) |
| `TEMPO_LIMITE_RPC_MS` | 1000 | Tempo máximo de resposta de uma chamada gRPC |
| `ESPERA_COORDENADOR_MS` | 3000 | Espera pelo anúncio do coordenador antes de refazer a eleição |

Após alterar os parâmetros, é preciso compilar de novo (os scripts `iniciar` já fazem isso).
