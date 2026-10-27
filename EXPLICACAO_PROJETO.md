# Explicação do projeto para o grupo

Este documento explica, em linguagem simples, o que o sistema faz e como cada parte funciona. A ideia é que todos consigam entender o projeto inteiro e responder perguntas gerais na apresentação.

## 1 - O problema: Job Shop Scheduling

Temos **jobs** (tarefas) e **máquinas**. Cada job precisa passar por todas as máquinas, numa **ordem fixa** que é dele, e cada operação demora um tempo. Uma máquina só processa **um job por vez**.

O objetivo é escolher a ordem de atendimento que faz **tudo terminar o mais cedo possível**. Esse tempo total se chama **makespan**.

Exemplo com uma oficina de 2 estações (Lavagem e Mecânica):

- Carro A: Lavagem (2h) e depois Mecânica (3h)
- Carro B: Lavagem (3h) e depois Mecânica (1h)

```
Lavar A primeiro:                 Lavar B primeiro:
hora:      0 1 2 3 4 5 6          hora:      0 1 2 3 4 5 6 7 8
Lavagem    A A B B B              Lavagem    B B B A A
Mecânica       A A A B            Mecânica         B . A A A
-> termina em 6h                  -> termina em 8h
```

Mesmos carros, mesmas estações, ordem diferente, resultado diferente. Com 10 jobs e 10 máquinas o número de ordens possíveis é astronômico, por isso usamos uma heurística: o **Algoritmo Genético**.

A instância usada é a **ft10** (10 jobs x 10 máquinas), um problema clássico da literatura com **ótimo conhecido de 930**. Também existe a **ft06** (6 x 6, ótimo 55), menor, boa para testes.

## 2 - O Algoritmo Genético (AG)

O AG imita a evolução natural: soluções boas "sobrevivem" e se combinam para gerar soluções melhores.

**Indivíduo (cromossomo):** uma lista de números de jobs, em que cada job aparece uma vez por operação. A 1ª vez que o job 3 aparece é a 1ª operação dele, a 2ª vez é a 2ª operação, e assim por diante.

```
[1, 2, 0, 1, 0, 2, ...]
```

**Avaliação (fitness):** o cromossomo é "lido" da esquerda para a direita. Cada operação começa quando o job e a máquina estão livres. O makespan é o fim da última operação. Quanto **menor**, melhor.

**A cada geração:**

1. **Elitismo:** os 2 melhores passam direto para a próxima geração.
2. **Seleção por torneio:** sorteia 3 indivíduos e escolhe o melhor como pai. Faz isso duas vezes.
3. **Cruzamento JOX:** sorteia alguns jobs. O filho mantém esses jobs nas mesmas posições do pai 1 e preenche o resto na ordem em que aparecem no pai 2. Assim, cada job continua aparecendo o número certo de vezes.
4. **Mutação:** com uma certa chance, troca dois genes de lugar.
5. Repete até completar a população.

Arquivo: `src/main/java/tp/ag/AlgoritmoGenetico.java`.

## 3 - Como o AG fica distribuído: modelo de ilhas

- Cada **nó** (processo) é uma **ilha**, com sua própria população evoluindo em paralelo.
- A cada 100 gerações, a ilha envia seus **3 melhores indivíduos** para a **próxima ilha do anel** (1 -> 2 -> 3 -> 1). Isso é a **migração**.
- Quem recebe troca seus piores indivíduos pelos migrantes.
- Um nó é o **coordenador**: ele envia o problema para todas as ilhas e, no final, junta os resultados e mostra o melhor.

Vantagem: várias populações exploram regiões diferentes do espaço de soluções, e a migração espalha as boas descobertas entre elas.

## 4 - As peças do sistema distribuído

### gRPC (comunicação)

Todos os nós conversam por **chamadas de procedimento remoto (RPC)** usando gRPC. As mensagens são definidas no arquivo `src/main/proto/servico_no.proto`, e o Maven gera as classes Java automaticamente.

Cada nó é ao mesmo tempo **servidor** (recebe chamadas) e **cliente** (chama os outros). Toda chamada tem tempo limite de 1 segundo: se o outro nó não responder, ele é tratado como inacessível.

| Mensagem | Quem envia -> quem recebe | Para quê |
|---|---|---|
| `Eleicao` | nó -> nós de id maior | Bully: "estou fazendo eleição, você está vivo?" |
| `AnunciarCoordenador` | novo coordenador -> todos | Bully: "eu sou o coordenador" |
| `IniciarTarefa` | coordenador -> todos | Envia a instância do Job Shop |
| `Migrar` | ilha -> próxima ilha | Envia os melhores indivíduos |
| `ReportarResultado` | ilha -> coordenador | Envia o melhor resultado da ilha |

Toda resposta é uma `Confirmacao`, que também leva o relógio de Lamport.

### Eleição de líder: algoritmo Bully

Regra: **o nó vivo com maior id vira coordenador**.

1. Um nó começa a eleição enviando `Eleicao` para todos os nós de **id maior**.
2. Se **nenhum** responder, ele vira coordenador e envia `AnunciarCoordenador` para todos.
3. Se **algum** responder (o "OK"), ele espera o anúncio do novo coordenador. Quem respondeu inicia a sua própria eleição.
4. Se o anúncio não chegar em 3 segundos, recomeça a eleição.

Com 3 nós vivos, o nó 3 sempre ganha. Se o nó 3 estiver desligado, o nó 2 ganha.

Arquivo: `src/main/java/tp/distribuido/EleicaoBully.java`.

### Relógio lógico de Lamport

Em sistemas distribuídos, cada máquina tem seu próprio relógio físico, e eles não são confiáveis para dizer o que aconteceu antes. O relógio de Lamport é um **contador** que garante: se o evento A **causou** o evento B, então `L(A) < L(B)`.

Regras (em `RelogioLamport.java`):

- **Evento local ou envio de mensagem:** `L = L + 1`, e o valor vai junto na mensagem.
- **Recebimento:** `L = max(L local, L recebido) + 1`.

Onde usamos:

- **Logs:** toda linha mostra `[L=...]`. Dá para juntar os logs de todos os nós e ordená-los de forma coerente com a causalidade (um envio sempre aparece antes do recebimento).
- **Migração:** os migrantes que chegaram são integrados na população na ordem do relógio de Lamport, com empate decidido pelo id do nó. Isso dá uma ordem total, igual em qualquer execução.

## 5 - O fluxo completo de uma execução

Trecho real de um teste com 3 nós:

```
[No 1] [L=0]  Iniciando eleição
[No 3] [L=0]  Iniciando eleição
[No 3] [L=0]  Este nó é o novo COORDENADOR          <- ninguém maior que 3
[No 1] [L=4]  Nó 2 respondeu OK                      <- 1 desiste, 2 está vivo
[No 2] [L=10] Nó 3 respondeu OK                      <- 2 desiste, 3 está vivo
[No 1] [L=6]  Novo coordenador: nó 3
[No 3] [L=18] Distribuindo instancias/ft10.txt (10 jobs x 10 máquinas)
[No 1] [L=20] Recebeu TAREFA do coordenador 3
[No 1] [L=38] Integrou 3 migrantes do nó 3 (enviados com L=33)
...
[No 3] [L=260] RESULTADO FINAL: melhor makespan = 997 (ilha 1), tempo total = 964 ms
```

Note que o recebimento da migração (`L=38`) tem relógio maior que o envio (`L=33`), como Lamport garante.

## 6 - Como rodar

Pré-requisito: Java 21. Não precisa instalar o Maven (o projeto usa o `mvnw`).

```
powershell -ExecutionPolicy Bypass -File iniciar.ps1
```

Abre uma janela por nó. Os logs também ficam em `logs/no-1.log`, `logs/no-2.log` e `logs/no-3.log`. O resultado final aparece no log do coordenador (nó 3).

Para testar a eleição com outro vencedor, rode só os nós 1 e 2, cada um no seu terminal:

```
java -jar target/jobshop-distribuido.jar 1
java -jar target/jobshop-distribuido.jar 2
```

Os parâmetros (população, gerações, migração, tempos limite) ficam todos em `src/main/java/tp/Parametros.java`.

## 7 - Mapa dos arquivos

| Arquivo | O que faz |
|---|---|
| `servico_no.proto` | Define as mensagens e o serviço gRPC |
| `Main.java` | Lê o id do nó e o `nos.txt` e inicia o nó |
| `Parametros.java` | Todos os parâmetros principais |
| `ag/Instancia.java` | Lê o arquivo da instância do Job Shop |
| `ag/Individuo.java` | Genes e makespan de uma solução |
| `ag/AlgoritmoGenetico.java` | População, avaliação, torneio, JOX, mutação |
| `distribuido/No.java` | Estado do nó, servidor e conexões gRPC |
| `distribuido/ServicoNo.java` | Recebe as chamadas gRPC e repassa para a parte certa |
| `distribuido/EleicaoBully.java` | Eleição de líder |
| `distribuido/RelogioLamport.java` | Relógio lógico |
| `distribuido/Coordenador.java` | Distribui a tarefa e junta os resultados |
| `distribuido/Ilha.java` | Roda o AG e faz a migração |
| `distribuido/Log.java` | Log no terminal e em arquivo |

## 8 - Limitações atuais (pontos para a Entrega 2)

- Não há **heartbeat**: se o coordenador cair no meio da execução, ninguém percebe até as ilhas tentarem enviar o resultado. A Entrega 2 deve detectar a queda e refazer a eleição.
- Se uma ilha cair, a migração para ela falha (o erro é registrado no log), mas o anel não é refeito.
- A execução é muito rápida (cerca de 1 segundo). Para a análise de desempenho, vale aumentar a população e o número de gerações e comparar 1 nó contra 3 nós.
