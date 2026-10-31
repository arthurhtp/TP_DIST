package tp.ag;

import tp.grpc.Tarefa;

import java.io.IOException;
import java.nio.file.Path;
import java.util.Scanner;

// Instância do Job Shop: para cada job, a máquina e o tempo de cada operação, em ordem
public class Instancia {

    private final int numeroJobs;
    private final int numeroMaquinas;
    private final int[][] maquinas;
    private final int[][] tempos;

    public Instancia(int numeroJobs, int numeroMaquinas, int[][] maquinas, int[][] tempos) {
        this.numeroJobs = numeroJobs;
        this.numeroMaquinas = numeroMaquinas;
        this.maquinas = maquinas;
        this.tempos = tempos;
    }

    // Lê um arquivo no formato da OR-Library: "jobs máquinas" e depois uma linha de pares "máquina tempo" por job
    public static Instancia lerArquivo(String caminho) throws IOException {
        try (Scanner leitor = new Scanner(Path.of(caminho))) {
            int numeroJobs = leitor.nextInt();
            int numeroMaquinas = leitor.nextInt();
            int[][] maquinas = new int[numeroJobs][numeroMaquinas];
            int[][] tempos = new int[numeroJobs][numeroMaquinas];

            for (int job = 0; job < numeroJobs; job++) {
                for (int operacao = 0; operacao < numeroMaquinas; operacao++) {
                    maquinas[job][operacao] = leitor.nextInt();
                    tempos[job][operacao] = leitor.nextInt();
                }
            }
            return new Instancia(numeroJobs, numeroMaquinas, maquinas, tempos);
        }
    }

    // Monta a instância recebida do coordenador (máquinas e tempos vêm job por job em vetores)
    public static Instancia deTarefa(Tarefa tarefa) {
        int numeroJobs = tarefa.getNumeroJobs();
        int numeroMaquinas = tarefa.getNumeroMaquinas();
        int[][] maquinas = new int[numeroJobs][numeroMaquinas];
        int[][] tempos = new int[numeroJobs][numeroMaquinas];

        for (int job = 0; job < numeroJobs; job++) {
            for (int operacao = 0; operacao < numeroMaquinas; operacao++) {
                int posicao = job * numeroMaquinas + operacao;
                maquinas[job][operacao] = tarefa.getMaquinas(posicao);
                tempos[job][operacao] = tarefa.getTempos(posicao);
            }
        }
        return new Instancia(numeroJobs, numeroMaquinas, maquinas, tempos);
    }

    public int numeroJobs() {
        return numeroJobs;
    }

    public int numeroMaquinas() {
        return numeroMaquinas;
    }

    public int maquina(int job, int operacao) {
        return maquinas[job][operacao];
    }

    public int tempo(int job, int operacao) {
        return tempos[job][operacao];
    }
}
