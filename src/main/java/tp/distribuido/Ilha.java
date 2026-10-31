package tp.distribuido;

import io.grpc.StatusRuntimeException;
import tp.ag.AlgoritmoGenetico;
import tp.ag.Individuo;
import tp.ag.Instancia;
import tp.grpc.Confirmacao;
import tp.grpc.Cromossomo;
import tp.grpc.Migracao;
import tp.grpc.Resultado;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

import static tp.Parametros.INTERVALO_MIGRACAO;
import static tp.Parametros.NUMERO_GERACOES;
import static tp.Parametros.NUMERO_MIGRANTES;
import static tp.Parametros.TAMANHO_POPULACAO;

// Ilha do modelo de ilhas: roda o AG localmente e troca os melhores indivíduos com a próxima ilha
public class Ilha implements Runnable {

    private final No no;
    private final AlgoritmoGenetico algoritmo;
    private final List<Migracao> migracoesRecebidas = new ArrayList<>();

    public Ilha(No no, Instancia instancia) {
        this.no = no;
        this.algoritmo = new AlgoritmoGenetico(instancia);
    }

    // Executa todas as gerações, migrando de tempos em tempos, e reporta o melhor ao coordenador
    @Override
    public void run() {
        long inicio = System.currentTimeMillis();
        no.log().registrar("Ilha iniciada: população de " + TAMANHO_POPULACAO + ", " + NUMERO_GERACOES + " gerações");

        for (int geracao = 1; geracao <= NUMERO_GERACOES; geracao++) {
            algoritmo.proximaGeracao();
            integrarMigrantes();

            if (geracao % INTERVALO_MIGRACAO == 0) {
                no.log().registrar("Geração " + geracao + ": melhor makespan = " + algoritmo.melhor().makespan());
                enviarMigrantes(geracao);
            }
        }

        long duracao = System.currentTimeMillis() - inicio;
        no.log().registrar("Ilha terminou: melhor makespan = " + algoritmo.melhor().makespan());
        reportarResultado(duracao);
    }

    // Guarda uma migração recebida para ser integrada na próxima geração
    public synchronized void receberMigrantes(Migracao migracao) {
        migracoesRecebidas.add(migracao);
    }

    // Coloca os migrantes na população, na ordem dos relógios de Lamport
    private void integrarMigrantes() {
        List<Migracao> pendentes;
        synchronized (this) {
            pendentes = new ArrayList<>(migracoesRecebidas);
            migracoesRecebidas.clear();
        }

        // Ordem total de Lamport: primeiro pelo relógio, empate decidido pelo id do nó de origem
        pendentes.sort(Comparator.comparingLong(Migracao::getRelogio).thenComparingInt(Migracao::getIdOrigem));

        for (Migracao migracao : pendentes) {
            List<Individuo> migrantes = new ArrayList<>();
            for (Cromossomo recebido : migracao.getIndividuosList()) {
                int[] genes = recebido.getGenesList().stream().mapToInt(Integer::intValue).toArray();
                migrantes.add(algoritmo.avaliar(genes));
            }
            algoritmo.substituirPiores(migrantes);
            no.log().registrar("Integrou " + migrantes.size() + " migrantes do nó " + migracao.getIdOrigem()
                    + " (enviados com L=" + migracao.getRelogio() + ")");
        }
    }

    // Envia os melhores indivíduos para a próxima ilha do anel
    private void enviarMigrantes(int geracao) {
        int destino = no.proximoNoDoAnel();
        if (destino == no.id()) {
            return;
        }

        long tempo = no.relogio().incrementar();
        Migracao.Builder migracao = Migracao.newBuilder()
                .setIdOrigem(no.id())
                .setRelogio(tempo)
                .setGeracao(geracao);
        for (Individuo individuo : algoritmo.melhores(NUMERO_MIGRANTES)) {
            migracao.addIndividuos(paraMensagem(individuo));
        }

        try {
            Confirmacao confirmacao = no.stub(destino).migrar(migracao.build());
            no.relogio().atualizar(confirmacao.getRelogio());
            no.log().registrar("Enviou " + NUMERO_MIGRANTES + " migrantes para o nó " + destino);
        } catch (StatusRuntimeException erro) {
            no.log().registrar("Falha ao migrar para o nó " + destino + ": nó inacessível");
        }
    }

    // Envia o melhor indivíduo da ilha para o coordenador atual
    private void reportarResultado(long duracao) {
        int idCoordenador = no.idCoordenador();
        Individuo melhor = algoritmo.melhor();

        long tempo = no.relogio().incrementar();
        Resultado resultado = Resultado.newBuilder()
                .setIdOrigem(no.id())
                .setRelogio(tempo)
                .setMelhor(paraMensagem(melhor))
                .setMakespan(melhor.makespan())
                .setTempoMs(duracao)
                .build();

        try {
            Confirmacao confirmacao = no.stub(idCoordenador).reportarResultado(resultado);
            no.relogio().atualizar(confirmacao.getRelogio());
            no.log().registrar("Resultado enviado ao coordenador " + idCoordenador);
        } catch (StatusRuntimeException erro) {
            no.log().registrar("Falha ao enviar resultado: coordenador " + idCoordenador + " inacessível");
        }
    }

    // Converte um indivíduo do AG para a mensagem gRPC
    private Cromossomo paraMensagem(Individuo individuo) {
        Cromossomo.Builder cromossomo = Cromossomo.newBuilder();
        for (int gene : individuo.genes()) {
            cromossomo.addGenes(gene);
        }
        return cromossomo.build();
    }
}
