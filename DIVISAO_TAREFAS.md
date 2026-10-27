# Divisão do trabalho entre os integrantes

Cada pessoa fica responsável por uma parte do sistema: estuda o código, explica a parte na apresentação e escreve a seção correspondente do relatório. Todos devem ler o `EXPLICACAO_PROJETO.md` para conseguir responder perguntas gerais.

Troquem "Pessoa 1..5" pelos nomes.

| Pessoa | Parte | Arquivos principais |
|---|---|---|
| Pessoa 1 | Problema e Algoritmo Genético | `ag/AlgoritmoGenetico.java`, `ag/Individuo.java`, `ag/Instancia.java`, `instancias/` |
| Pessoa 2 | Comunicação com gRPC | `servico_no.proto`, `distribuido/ServicoNo.java`, `distribuido/No.java`, `Main.java`, `pom.xml` |
| Pessoa 3 | Eleição de líder (Bully) | `distribuido/EleicaoBully.java` |
| Pessoa 4 | Relógio de Lamport e logs | `distribuido/RelogioLamport.java`, `distribuido/Log.java`, `Ilha.integrarMigrantes` |
| Pessoa 5 | Modelo de ilhas, coordenador e execução | `distribuido/Ilha.java`, `distribuido/Coordenador.java`, `Parametros.java`, `iniciar.ps1` |

## Pessoa 1 - Problema e Algoritmo Genético

**O que fez:** modelou o Job Shop e implementou o AG que roda em cada ilha.

**O que explicar:**

- O que é o Job Shop e o que é o makespan (usar o exemplo da oficina).
- Por que usar uma heurística: o número de ordens possíveis é grande demais para testar todas.
- Representação do indivíduo: sequência de jobs com repetição (a k-ésima ocorrência do job é a k-ésima operação).
- Como o indivíduo é decodificado: cada operação começa quando o job e a máquina estão livres.
- Operadores: elitismo, torneio, cruzamento JOX e mutação por troca.
- Instâncias ft06 e ft10 e seus ótimos conhecidos (55 e 930).

**Seção do relatório:** Explicação do problema.

**Perguntas prováveis:**

- *Por que o cruzamento comum (cortar e juntar) não funciona aqui?* Porque o filho poderia ter um job aparecendo vezes demais ou de menos. O JOX garante que cada job aparece exatamente uma vez por operação.
- *Qualquer cromossomo gera um escalonamento válido?* Sim. A ordem das operações de cada job é sempre respeitada, porque a k-ésima ocorrência é sempre a k-ésima operação.
- *Por que o resultado (997) não é o ótimo (930)?* O AG é uma heurística: encontra soluções boas, sem garantia de ótimo. Mais gerações ou população maior tendem a melhorar.

## Pessoa 2 - Comunicação com gRPC

**O que fez:** definiu as mensagens e o serviço gRPC e montou a estrutura do nó (servidor e cliente).

**O que explicar:**

- O que é RPC: chamar um método em outro processo como se fosse local.
- O arquivo `.proto`: o serviço `ServicoNo` com 5 métodos e as mensagens de cada um.
- O Maven gera as classes Java a partir do `.proto`.
- Cada nó é servidor (`ServicoNo.java` recebe as chamadas) e cliente (`No.stub()` chama os outros).
- O arquivo `nos.txt` com id, host e porta de cada nó.
- O tempo limite de 1 segundo em toda chamada: se o nó não responde, é tratado como inacessível.

**Seção do relatório:** Arquitetura do sistema (quem troca mensagem com quem e o conteúdo das mensagens).

**Perguntas prováveis:**

- *Como um nó sabe o endereço dos outros?* Pelo arquivo `nos.txt`, igual em todos os nós.
- *O que acontece se um nó estiver desligado?* A chamada estoura o tempo limite ou falha na conexão, o erro é capturado e registrado no log, e o sistema segue.
- *Para rodar em máquinas diferentes, o que muda?* Só o `nos.txt`: troca `localhost` pelo IP de cada máquina.

## Pessoa 3 - Eleição de líder (Bully)

**O que fez:** implementou o algoritmo Bully para escolher o coordenador.

**O que explicar:**

- Por que precisa de um coordenador: alguém tem que distribuir o problema e juntar os resultados.
- A regra do Bully: o nó vivo com maior id vira coordenador.
- Passo a passo: envia `Eleicao` para os maiores; se ninguém responder, vira coordenador e anuncia; se alguém responder, espera o anúncio.
- O tempo de espera de 3 segundos: se o anúncio não chegar, recomeça a eleição.
- Se um nó já é coordenador e recebe `Eleicao`, ele só reenvia o anúncio.
- Demonstração: rodar com os 3 nós (vence o 3) e só com 1 e 2 (vence o 2).

**Seção do relatório:** Implementação dos requisitos (eleição de líder).

**Perguntas prováveis:**

- *Por que o nome "Bully" (valentão)?* Porque o nó de maior id sempre "toma" a liderança dos menores.
- *Quantas mensagens são trocadas?* No pior caso, quando o menor nó inicia, a ordem é de n² mensagens.
- *Como o sistema descobre que um nó está morto?* Pelo tempo limite da chamada gRPC: sem resposta em 1 segundo, o nó é considerado morto.

## Pessoa 4 - Relógio de Lamport e logs

**O que fez:** implementou o relógio lógico de Lamport, o log de cada nó e a ordenação dos migrantes.

**O que explicar:**

- Por que relógios físicos não bastam: cada máquina tem seu relógio, e eles divergem.
- As regras: incrementa ao enviar ou em evento local; ao receber, faz `max(local, recebido) + 1`.
- Toda mensagem e toda confirmação levam o campo `relogio`.
- Todo log mostra `[L=...]`. Mostrar no log que o recebimento tem relógio maior que o envio (exemplo: enviado com L=33, recebido com L=38).
- Na migração, os migrantes recebidos são integrados ordenados pelo relógio, com empate pelo id do nó (ordem total).

**Seção do relatório:** Implementação dos requisitos (relógio lógico).

**Perguntas prováveis:**

- *Se L(A) < L(B), A aconteceu antes de B?* Não necessariamente. Lamport só garante o contrário: se A causou B, então L(A) < L(B). Eventos concorrentes podem ter qualquer ordem.
- *Por que desempatar pelo id do nó?* Porque dois eventos podem ter o mesmo relógio, e o id transforma a ordem parcial em uma ordem total.
- *Qual a diferença para um relógio físico sincronizado?* Lamport não mede tempo real, só ordem de eventos.

## Pessoa 5 - Modelo de ilhas, coordenador e execução

**O que fez:** implementou as ilhas (AG com migração), o papel do coordenador, os parâmetros e os scripts de execução.

**O que explicar:**

- O modelo de ilhas: cada nó é uma população independente evoluindo em paralelo.
- A migração em anel (1 -> 2 -> 3 -> 1): a cada 100 gerações, os 3 melhores vão para a próxima ilha e substituem os piores dela.
- O coordenador: lê a instância, envia `IniciarTarefa` para todos (inclusive para si mesmo), recebe os resultados e mostra o melhor global.
- Os parâmetros em `Parametros.java` e por que foram escolhidos.
- Como rodar (`iniciar.ps1`) e onde ver os logs. Fazer a demonstração ao vivo.

**Seção do relatório:** Funcionamento geral e resultados, e Desafios encontrados.

**Perguntas prováveis:**

- *Por que distribuir ajuda o AG?* Várias populações exploram regiões diferentes ao mesmo tempo, e a migração compartilha as melhores soluções.
- *O coordenador também roda uma ilha?* Sim. Ele envia a tarefa para si mesmo e participa da busca como as outras ilhas.
- *O que acontece se uma ilha cair no meio?* A migração para ela falha e é registrada no log; as outras continuam. O tratamento completo de falhas fica para a Entrega 2.

## Partes do relatório que são de todos

- **Desafios e problemas encontrados:** cada pessoa contribui com um parágrafo sobre a sua parte.
- **Papel de cada aluno:** usar a tabela do início deste arquivo.
- Revisão final do texto: todos.
