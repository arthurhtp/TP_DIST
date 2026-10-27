package tp.ag;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.Random;

import static tp.Parametros.ELITISMO;
import static tp.Parametros.TAMANHO_POPULACAO;
import static tp.Parametros.TAMANHO_TORNEIO;
import static tp.Parametros.TAXA_CRUZAMENTO;
import static tp.Parametros.TAXA_MUTACAO;

// Algoritmo genético para o Job Shop que roda dentro de uma ilha
public class AlgoritmoGenetico {

    private final Instancia instancia;
    private final Random aleatorio = new Random();
    private List<Individuo> populacao = new ArrayList<>();

    public AlgoritmoGenetico(Instancia instancia) {
        this.instancia = instancia;
        criarPopulacaoInicial();
    }

    // 1 - População inicial

    // Cria a população com indivíduos aleatórios
    private void criarPopulacaoInicial() {
        for (int i = 0; i < TAMANHO_POPULACAO; i++) {
            int[] genes = criarGenesAleatorios();
            populacao.add(avaliar(genes));
        }
        ordenarPopulacao();
    }

    // Monta uma sequência com cada job repetido uma vez por operação e embaralha
    private int[] criarGenesAleatorios() {
        List<Integer> sequencia = new ArrayList<>();
        for (int job = 0; job < instancia.numeroJobs(); job++) {
            for (int operacao = 0; operacao < instancia.numeroMaquinas(); operacao++) {
                sequencia.add(job);
            }
        }
        Collections.shuffle(sequencia, aleatorio);

        int[] genes = new int[sequencia.size()];
        for (int i = 0; i < genes.length; i++) {
            genes[i] = sequencia.get(i);
        }
        return genes;
    }

    // 2 - Avaliação

    // Decodifica os genes em um escalonamento e calcula o makespan
    public Individuo avaliar(int[] genes) {
        int[] proximaOperacao = new int[instancia.numeroJobs()];
        int[] fimDoJob = new int[instancia.numeroJobs()];
        int[] fimDaMaquina = new int[instancia.numeroMaquinas()];
        int makespan = 0;

        for (int job : genes) {
            int operacao = proximaOperacao[job];
            int maquina = instancia.maquina(job, operacao);
            int tempo = instancia.tempo(job, operacao);

            // A operação começa quando o job e a máquina estão livres
            int inicio = Math.max(fimDoJob[job], fimDaMaquina[maquina]);
            int fim = inicio + tempo;

            fimDoJob[job] = fim;
            fimDaMaquina[maquina] = fim;
            proximaOperacao[job]++;
            makespan = Math.max(makespan, fim);
        }
        return new Individuo(genes, makespan);
    }

    // Deixa os melhores indivíduos (menor makespan) no início da lista
    private void ordenarPopulacao() {
        populacao.sort(Comparator.comparingInt(Individuo::makespan));
    }

    // 3 - Evolução

    // Gera a próxima população com elitismo, torneio, cruzamento e mutação
    public void proximaGeracao() {
        List<Individuo> novaPopulacao = new ArrayList<>();

        // Os melhores passam direto para a próxima geração
        for (int i = 0; i < ELITISMO; i++) {
            novaPopulacao.add(populacao.get(i));
        }

        while (novaPopulacao.size() < TAMANHO_POPULACAO) {
            Individuo pai1 = torneio();
            Individuo pai2 = torneio();
            int[] genes = pai1.genes().clone();

            if (aleatorio.nextDouble() < TAXA_CRUZAMENTO) {
                genes = cruzamentoJox(pai1.genes(), pai2.genes());
            }
            if (aleatorio.nextDouble() < TAXA_MUTACAO) {
                mutacaoTroca(genes);
            }
            novaPopulacao.add(avaliar(genes));
        }

        populacao = novaPopulacao;
        ordenarPopulacao();
    }

    // Sorteia alguns indivíduos e devolve o melhor entre eles
    private Individuo torneio() {
        Individuo vencedor = null;
        for (int i = 0; i < TAMANHO_TORNEIO; i++) {
            Individuo candidato = populacao.get(aleatorio.nextInt(populacao.size()));
            if (vencedor == null || candidato.makespan() < vencedor.makespan()) {
                vencedor = candidato;
            }
        }
        return vencedor;
    }

    // Cruzamento JOX: mantém as posições de alguns jobs do pai 1 e preenche o resto na ordem do pai 2
    private int[] cruzamentoJox(int[] pai1, int[] pai2) {
        boolean[] jobMantido = new boolean[instancia.numeroJobs()];
        for (int job = 0; job < jobMantido.length; job++) {
            jobMantido[job] = aleatorio.nextBoolean();
        }

        int[] filho = new int[pai1.length];
        for (int i = 0; i < pai1.length; i++) {
            if (jobMantido[pai1[i]]) {
                filho[i] = pai1[i];
            } else {
                filho[i] = -1;
            }
        }

        int posicao = 0;
        for (int job : pai2) {
            if (jobMantido[job]) {
                continue;
            }
            // Avança até a próxima posição vazia do filho
            while (filho[posicao] != -1) {
                posicao++;
            }
            filho[posicao] = job;
        }
        return filho;
    }

    // Mutação: troca dois genes de posição
    private void mutacaoTroca(int[] genes) {
        int posicao1 = aleatorio.nextInt(genes.length);
        int posicao2 = aleatorio.nextInt(genes.length);
        int temporario = genes[posicao1];
        genes[posicao1] = genes[posicao2];
        genes[posicao2] = temporario;
    }

    // 4 - Migração

    // Devolve os melhores indivíduos para enviar a outra ilha
    public List<Individuo> melhores(int quantidade) {
        return new ArrayList<>(populacao.subList(0, quantidade));
    }

    // Troca os piores indivíduos da população pelos migrantes recebidos
    public void substituirPiores(List<Individuo> migrantes) {
        for (int i = 0; i < migrantes.size(); i++) {
            int posicaoPior = populacao.size() - 1 - i;
            populacao.set(posicaoPior, migrantes.get(i));
        }
        ordenarPopulacao();
    }

    public Individuo melhor() {
        return populacao.get(0);
    }
}
