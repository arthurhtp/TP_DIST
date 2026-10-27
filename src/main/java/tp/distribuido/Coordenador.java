package tp.distribuido;

import io.grpc.StatusRuntimeException;
import tp.Parametros;
import tp.ag.Instancia;
import tp.grpc.Confirmacao;
import tp.grpc.Resultado;
import tp.grpc.Tarefa;

import java.io.IOException;
import java.util.Map;
import java.util.TreeMap;

// Papel de coordenador: distribui a instância para as ilhas e junta os resultados
public class Coordenador {

    private final No no;
    private boolean tarefaDistribuida = false;
    private int ilhasComTarefa = 0;
    private long inicioMs;
    private final Map<Integer, Resultado> resultados = new TreeMap<>();

    public Coordenador(No no) {
        this.no = no;
    }

    // Lê a instância e envia a mesma tarefa para todos os nós, inclusive para si mesmo
    public void distribuirTarefa() {
        synchronized (this) {
            if (tarefaDistribuida) {
                return;
            }
            tarefaDistribuida = true;
        }

        Instancia instancia;
        try {
            instancia = Instancia.lerArquivo(Parametros.INSTANCIA);
        } catch (IOException erro) {
            no.log().registrar("Não foi possível ler a instância " + Parametros.INSTANCIA);
            return;
        }
        no.log().registrar("Distribuindo " + Parametros.INSTANCIA + " (" + instancia.numeroJobs()
                + " jobs x " + instancia.numeroMaquinas() + " máquinas)");

        inicioMs = System.currentTimeMillis();
        for (InfoNo destino : no.nos()) {
            enviarTarefa(destino.id(), instancia);
        }
        no.log().registrar("Tarefa enviada para " + ilhasComTarefa + " ilha(s)");
    }

    // Envia a tarefa para uma ilha, com a instância em vetores linha a linha
    private void enviarTarefa(int idDestino, Instancia instancia) {
        long tempo = no.relogio().incrementar();
        Tarefa.Builder tarefa = Tarefa.newBuilder()
                .setIdOrigem(no.id())
                .setRelogio(tempo)
                .setNomeInstancia(Parametros.INSTANCIA)
                .setNumeroJobs(instancia.numeroJobs())
                .setNumeroMaquinas(instancia.numeroMaquinas());

        for (int job = 0; job < instancia.numeroJobs(); job++) {
            for (int operacao = 0; operacao < instancia.numeroMaquinas(); operacao++) {
                tarefa.addMaquinas(instancia.maquina(job, operacao));
                tarefa.addTempos(instancia.tempo(job, operacao));
            }
        }

        try {
            Confirmacao confirmacao = no.stub(idDestino).iniciarTarefa(tarefa.build());
            no.relogio().atualizar(confirmacao.getRelogio());
            synchronized (this) {
                ilhasComTarefa++;
            }
        } catch (StatusRuntimeException erro) {
            no.log().registrar("Nó " + idDestino + " não recebeu a tarefa");
        }
    }

    // Guarda o resultado de uma ilha e mostra o melhor global quando todas terminarem
    public synchronized void receberResultado(Resultado resultado) {
        resultados.put(resultado.getIdOrigem(), resultado);
        no.log().registrar("Resultado da ilha " + resultado.getIdOrigem() + ": makespan = "
                + resultado.getMakespan() + " em " + resultado.getTempoMs() + " ms");

        if (resultados.size() < ilhasComTarefa) {
            return;
        }

        Resultado melhor = null;
        for (Resultado atual : resultados.values()) {
            if (melhor == null || atual.getMakespan() < melhor.getMakespan()) {
                melhor = atual;
            }
        }
        long tempoTotal = System.currentTimeMillis() - inicioMs;
        no.log().registrar("RESULTADO FINAL: melhor makespan = " + melhor.getMakespan()
                + " (ilha " + melhor.getIdOrigem() + "), tempo total = " + tempoTotal + " ms");
        no.log().registrar("Sequência de jobs: " + melhor.getMelhor().getGenesList());
    }
}
