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

- Entrega 1: **gRPC**, **eleição de líder Bully** e **relógio lógico de Lamport**.
- Entrega 2: **tratamento de falhas** (heartbeat, nova eleição e anel de migração refeito), **réplica primário-backup** do estado do coordenador e **análise de desempenho**.

## Estrutura

| Caminho | Conteúdo |
|---|---|
| [`Relatorio.pdf`](Relatorio.pdf) | Relatório no formato de artigo da SBC |
| [`Apresentacao.pdf`](Apresentacao.pdf) | Slides da apresentação |
| [`codigo/`](codigo) | Código-fonte, scripts de execução, instâncias e resultados da análise de desempenho |
| [`relatorio-latex/`](relatorio-latex) | Fonte LaTeX do relatório (`artigo.tex` e `referencias.bib`), compilado com o template da SBC |

## Como rodar

Pré-requisito: **JDK 21 ou mais novo** (por exemplo, o [Temurin 21](https://adoptium.net/temurin/releases/?version=21)). O Maven não precisa estar instalado: o projeto usa o Maven Wrapper (`mvnw`), que precisa de internet na primeira compilação.

Todos os comandos abaixo são executados dentro da pasta `codigo`:

```
cd codigo
```

Os scripts procuram o Java no `JAVA_HOME` e depois no `PATH`. Se a máquina tiver várias versões, basta apontar o `JAVA_HOME` para o JDK 21.

**Windows** (compila e abre uma janela por nó):

```
powershell -ExecutionPolicy Bypass -File iniciar.ps1
```

**macOS** (compila e abre uma janela do Terminal por nó; o número de gerações é opcional):

```
sh iniciar-mac.sh 300000
```

Na primeira vez, o macOS pode pedir permissão para controlar o Terminal. Em Mac com chip Apple, a compilação precisa do Rosetta 2 (`softwareupdate --install-rosetta`), porque o plugin do gRPC é feito para Intel.

**Linux / macOS em um terminal só** (compila e mostra a saída de todos os nós no mesmo terminal; Ctrl+C encerra todos):

```
sh iniciar.sh
```

**Manual** (um terminal por nó, com os três iniciados em até 3 segundos):

```
sh mvnw package          (no Windows: mvnw.cmd package)
java -jar target/jobshop-distribuido.jar 1
java -jar target/jobshop-distribuido.jar 2
java -jar target/jobshop-distribuido.jar 3
```

O resultado final aparece no terminal do coordenador (o nó de maior id vivo) na linha `RESULTADO FINAL`. Os logs de cada nó também ficam em `logs/no-<id>.log`. Os nós continuam abertos depois do resultado: feche as janelas (ou use Ctrl+C) antes de rodar de novo, para liberar as portas.

### Em máquinas diferentes

1. Em todas as máquinas, use o mesmo `nos.txt`, trocando `localhost` pelo IP de cada uma:

```
1 192.168.0.11 50051
2 192.168.0.12 50052
3 192.168.0.13 50053
```

2. Libere no firewall a porta TCP do nó de cada máquina.
3. Aumente `ESPERA_INICIAL_MS` em `Parametros.java` (por exemplo, para 15000), para dar tempo de iniciar todos os nós.
4. Compile em cada máquina e inicie só o nó dela: `java -jar target/jobshop-distribuido.jar <id>`.

## Como simular falhas

Para ter mais tempo durante a demonstração, aumente o número de gerações (o tempo depende da máquina; nos nossos testes, 100000 gerações levaram cerca de 15 s):

```
powershell -ExecutionPolicy Bypass -File iniciar.ps1 -Geracoes 200000
sh iniciar.sh 200000
```

| Teste | Windows | Linux / macOS | O que aparece nos logs |
|---|---|---|---|
| Queda do coordenador | Fechar a janela do nó 3 | `kill -9 <PID do nó 3>` em outro terminal | As ilhas detectam a falha pelo heartbeat, o nó 2 vence a nova eleição e assume a partir da réplica |
| Queda de uma ilha | Fechar a janela do nó 1 | `kill -9 <PID do nó 1>` em outro terminal | O anel de migração é refeito sem o nó 1 e o coordenador deixa de esperar o resultado dele |

Com o `iniciar.sh`, o PID de cada nó é mostrado quando ele inicia. Com o `iniciar-mac.sh`, basta apertar Ctrl+C na janela do nó.

## Análise de desempenho

Roda o sistema com 1, 2, 4 e 8 nós (10 execuções cada) e salva os resultados em `resultados/desempenho.csv` e `resultados/resumo.csv`, substituindo os anteriores:

```
powershell -ExecutionPolicy Bypass -File desempenho.ps1
sh desempenho.sh
```

## Arquivos editáveis (dentro de `codigo/`)

| Arquivo | O que define |
|---|---|
| `nos.txt` | Nós do sistema, um por linha: `id host porta`. Para usar outras máquinas, veja "Em máquinas diferentes" |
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
