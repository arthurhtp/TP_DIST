# TP_DIST - Job Shop com Algoritmo Genético Distribuído

Trabalho prático de Computação Distribuída (PUC Minas, 2026.2).

O sistema resolve o problema de **Job Shop Scheduling** com um **Algoritmo Genético distribuído no modelo de ilhas**: cada nó roda sua própria população e, de tempos em tempos, envia seus melhores indivíduos para a próxima ilha do anel.

Requisitos da Entrega 1 implementados:

- **RPC com gRPC**: toda a comunicação entre nós (`src/main/proto/servico_no.proto`).
- **Eleição de líder (Bully)**: o nó vivo de maior id vira coordenador (`EleicaoBully.java`).
- **Relógio lógico de Lamport**: toda mensagem carrega o relógio de quem enviou, e os migrantes são integrados na ordem de Lamport (`RelogioLamport.java`, `Ilha.java`).

## Pré-requisitos

- Java 21 (JDK).
- Não é preciso instalar o Maven: o projeto usa o Maven Wrapper (`mvnw` / `mvnw.cmd`), que baixa o Maven sozinho na primeira vez.
- VS Code: instale as extensões recomendadas (o VS Code sugere ao abrir a pasta).

## Como executar

### Windows (abre uma janela por nó)

```
powershell -ExecutionPolicy Bypass -File iniciar.ps1
```

### Linux / macOS (processos em segundo plano)

```
sh iniciar.sh
```

### Manualmente (um terminal por nó)

```
mvnw.cmd package
java -jar target/jobshop-distribuido.jar 1
java -jar target/jobshop-distribuido.jar 2
java -jar target/jobshop-distribuido.jar 3
```

Os nós são lidos de `nos.txt` (`id host porta`). Para rodar em máquinas diferentes da rede, basta trocar `localhost` pelo IP de cada máquina.

Cada nó escreve no terminal e em `logs/no-<id>.log`. O resultado final aparece no log do coordenador (linha `RESULTADO FINAL`).

## Funcionamento

1. Todos os nós sobem o servidor gRPC e esperam alguns segundos.
2. **Eleição Bully**: cada nó envia `Eleicao` para os nós de id maior. Quem não recebe nenhuma resposta vira coordenador e envia `AnunciarCoordenador` para todos.
3. O coordenador lê a instância (`instancias/ft10.txt`) e envia `IniciarTarefa` para todos os nós, inclusive para si mesmo.
4. Cada nó roda o AG. A cada `INTERVALO_MIGRACAO` gerações, envia `Migrar` com seus melhores indivíduos para o próximo nó do anel (1 -> 2 -> 3 -> 1).
5. As migrações recebidas são integradas na ordem dos relógios de Lamport (empate decidido pelo id do nó).
6. Ao final, cada ilha envia `ReportarResultado` ao coordenador, que mostra o melhor makespan global.

Toda mensagem carrega o campo `relogio` (Lamport): o nó incrementa o relógio ao enviar e, ao receber, faz `max(local, recebido) + 1`. A resposta (`Confirmacao`) também leva o relógio.

### Mensagens gRPC

| Mensagem | De -> Para | Conteúdo principal |
|---|---|---|
| `Eleicao` | nó -> nós de id maior | id de origem, relógio |
| `AnunciarCoordenador` | novo coordenador -> todos | id do coordenador, relógio |
| `IniciarTarefa` | coordenador -> todos | instância (jobs, máquinas, tempos), relógio |
| `Migrar` | ilha -> próxima ilha | melhores indivíduos, geração, relógio |
| `ReportarResultado` | ilha -> coordenador | melhor indivíduo, makespan, tempo, relógio |

### Algoritmo genético

- **Indivíduo**: sequência de jobs em que cada job aparece uma vez por operação. A k-ésima ocorrência do job j é a k-ésima operação de j.
- **Fitness**: makespan (tempo até a última operação terminar). Quanto menor, melhor.
- **Seleção**: torneio. **Cruzamento**: JOX. **Mutação**: troca de dois genes. **Elitismo**: os melhores passam direto.

## Estrutura do código

```
src/main/proto/servico_no.proto      Definição do serviço e das mensagens gRPC
src/main/java/tp/
  Main.java                          Ponto de entrada (lê o id e o nos.txt)
  Parametros.java                    Parâmetros do AG e da comunicação
  ag/
    Instancia.java                   Leitura da instância do Job Shop
    Individuo.java                   Genes + makespan
    AlgoritmoGenetico.java           População, avaliação, seleção, cruzamento, mutação
  distribuido/
    No.java                          Estado do nó e conexões gRPC
    ServicoNo.java                   Recebe as chamadas gRPC
    EleicaoBully.java                Eleição de líder
    RelogioLamport.java              Relógio lógico
    Coordenador.java                 Distribui a tarefa e junta resultados
    Ilha.java                        Executa o AG e faz a migração
    Log.java                         Log no terminal e em arquivo
instancias/                          ft06 (ótimo 55) e ft10 (ótimo 930), da OR-Library
```

## Parâmetros

Todos ficam em `Parametros.java`. Os principais:

| Parâmetro | Valor | Significado |
|---|---|---|
| `INSTANCIA` | `instancias/ft10.txt` | Problema a resolver |
| `TAMANHO_POPULACAO` | 100 | Indivíduos por ilha |
| `NUMERO_GERACOES` | 3000 | Gerações por ilha |
| `TAXA_CRUZAMENTO` / `TAXA_MUTACAO` | 0.9 / 0.2 | Probabilidades dos operadores |
| `INTERVALO_MIGRACAO` | 100 | A cada quantas gerações há migração |
| `NUMERO_MIGRANTES` | 3 | Indivíduos enviados por migração |
| `TEMPO_LIMITE_RPC_MS` | 1000 | Tempo máximo de espera de uma chamada gRPC |
