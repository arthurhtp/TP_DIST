package tp.distribuido;

import io.grpc.StatusRuntimeException;
import tp.Parametros;
import tp.ag.Instancia;
import tp.grpc.Confirmacao;
import tp.grpc.EstadoCoordenador;
import tp.grpc.Resultado;
import tp.grpc.Sinal;
import tp.grpc.Tarefa;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;

import static tp.Parametros.MAKESPAN_ALVO;

// Papel de coordenador: distribui a instância, junta os resultados e replica seu estado nos outros nós
public class Coordenador {

    private final No no;
    private boolean tarefaDistribuida = false;
    private boolean pararEnviado = false;
    private boolean finalizado = false;
    private long inicioMs;
    private final Set<Integer> ilhasAtivas = new TreeSet<>();
    private final Map<Integer, Resultado> resultados = new TreeMap<>();

    public Coordenador(No no) {
        this.no = no;
    }

    // 1 - Início da coordenação

    // Chamado ao vencer a eleição: distribui a tarefa ou continua a execução a partir da réplica
    public void assumir() {
        synchronized (this) {
            if (tarefaDistribuida) {
                no.log().registrar("Assumindo a execução a partir da réplica: ilhas ativas " + ilhasAtivas
                        + ", " + resultados.size() + " resultado(s) já recebido(s)");
                verificarAlvo();
                verificarFim();
                return;
            }
        }
        distribuirTarefa();
    }

    // Lê a instância e envia a mesma tarefa para todos os nós, inclusive para si mesmo
    private void distribuirTarefa() {
        Instancia instancia;
        try {
            instancia = Instancia.lerArquivo(Parametros.INSTANCIA);
        } catch (IOException erro) {
            no.log().registrar("Não foi possível ler a instância " + Parametros.INSTANCIA);
            return;
        }

        synchronized (this) {
            if (tarefaDistribuida) {
                return;
            }
            no.log().registrar("Distribuindo " + Parametros.INSTANCIA + " (" + instancia.numeroJobs()
                    + " jobs x " + instancia.numeroMaquinas() + " máquinas)");

            inicioMs = System.currentTimeMillis();
            for (InfoNo destino : no.nos()) {
                if (enviarTarefa(destino.id(), instancia)) {
                    ilhasAtivas.add(destino.id());
                }
            }
            tarefaDistribuida = true;
            no.log().registrar("Tarefa enviada para as ilhas " + ilhasAtivas);
            replicar();
        }
    }

    // Envia a tarefa para uma ilha, com a instância em vetores linha a linha
    private boolean enviarTarefa(int idDestino, Instancia instancia) {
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
            return true;
        } catch (StatusRuntimeException erro) {
            no.log().registrar("Nó " + idDestino + " não recebeu a tarefa");
            return false;
        }
    }

    // 2 - Durante a execução

    // Guarda o resultado de uma ilha, replica o estado e verifica se a execução terminou
    public synchronized void receberResultado(Resultado resultado) {
        resultados.put(resultado.getIdOrigem(), resultado);
        no.log().registrar("Resultado da ilha " + resultado.getIdOrigem() + ": makespan = "
                + resultado.getMakespan() + " em " + resultado.getTempoMs() + " ms");
        replicar();
        verificarAlvo();
        verificarFim();
    }

    // Retira da execução uma ilha que falhou, para não esperar o resultado dela
    public synchronized void removerIlha(int idIlha) {
        if (!ilhasAtivas.remove(idIlha)) {
            return;
        }
        no.log().registrar("Ilhas ativas agora: " + ilhasAtivas);
        replicar();
        verificarFim();
    }

    // Se alguma ilha já atingiu o makespan-alvo, avisa as outras para pararem
    private void verificarAlvo() {
        if (MAKESPAN_ALVO == 0 || pararEnviado) {
            return;
        }
        for (Resultado resultado : resultados.values()) {
            if (resultado.getMakespan() <= MAKESPAN_ALVO) {
                pararEnviado = true;
                no.log().registrar("Makespan-alvo " + MAKESPAN_ALVO + " atingido, avisando as ilhas para pararem");
                enviarParar();
                return;
            }
        }
    }

    // Envia PARAR para as ilhas ativas que ainda não entregaram resultado
    private void enviarParar() {
        for (int idIlha : ilhasAtivas) {
            if (resultados.containsKey(idIlha)) {
                continue;
            }
            try {
                long tempo = no.relogio().incrementar();
                Sinal sinal = Sinal.newBuilder().setIdOrigem(no.id()).setRelogio(tempo).build();
                Confirmacao confirmacao = no.stub(idIlha).parar(sinal);
                no.relogio().atualizar(confirmacao.getRelogio());
            } catch (StatusRuntimeException erro) {
                no.log().registrar("Nó " + idIlha + " não recebeu o aviso de parada");
            }
        }
    }

    // Mostra o resultado final quando todas as ilhas ativas já entregaram o seu
    private void verificarFim() {
        if (finalizado || !tarefaDistribuida || !resultados.keySet().containsAll(ilhasAtivas)) {
            return;
        }
        finalizado = true;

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

    // 3 - Réplica primário-backup

    // Primário: envia o estado atual para os outros nós ativos (os backups)
    private void replicar() {
        EstadoCoordenador estado = EstadoCoordenador.newBuilder()
                .setIdOrigem(no.id())
                .setTarefaDistribuida(tarefaDistribuida)
                .setInicioMs(inicioMs)
                .addAllIlhasAtivas(ilhasAtivas)
                .addAllResultados(resultados.values())
                .build();

        for (int idDestino : ilhasAtivas) {
            if (idDestino == no.id()) {
                continue;
            }
            try {
                long tempo = no.relogio().incrementar();
                EstadoCoordenador mensagem = estado.toBuilder().setRelogio(tempo).build();
                Confirmacao confirmacao = no.stub(idDestino).replicarEstado(mensagem);
                no.relogio().atualizar(confirmacao.getRelogio());
            } catch (StatusRuntimeException erro) {
                no.log().registrar("Réplica não chegou ao nó " + idDestino);
            }
        }
    }

    // Backup: guarda o estado recebido do coordenador para poder assumir no lugar dele
    public synchronized void aplicarReplica(EstadoCoordenador estado) {
        tarefaDistribuida = estado.getTarefaDistribuida();
        inicioMs = estado.getInicioMs();

        ilhasAtivas.clear();
        ilhasAtivas.addAll(estado.getIlhasAtivasList());

        resultados.clear();
        for (Resultado resultado : estado.getResultadosList()) {
            resultados.put(resultado.getIdOrigem(), resultado);
        }
        no.log().registrar("Réplica do coordenador atualizada: ilhas ativas " + ilhasAtivas
                + ", " + resultados.size() + " resultado(s)");
    }

    public synchronized List<Integer> ilhasAtivas() {
        return new ArrayList<>(ilhasAtivas);
    }
}
