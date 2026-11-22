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
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import static tp.Parametros.ESPERA_COORDENADOR_MS;
import static tp.Parametros.INTERVALO_MIGRACAO;
import static tp.Parametros.MAKESPAN_ALVO;
import static tp.Parametros.NUMERO_GERACOES;
import static tp.Parametros.NUMERO_MIGRANTES;
import static tp.Parametros.TAMANHO_POPULACAO;

// Ilha do modelo de ilhas: roda o AG localmente e troca os melhores indivíduos com a próxima ilha viva
public class Ilha implements Runnable {

    private final No no;
    private final AlgoritmoGenetico algoritmo;
    private final List<Migracao> migracoesRecebidas = new ArrayList<>();
    private final Set<Integer> nosInacessiveis = new HashSet<>();
    private volatile boolean parada = false;

    public Ilha(No no, Instancia instancia) {
        this.no = no;
        this.algoritmo = new AlgoritmoGenetico(instancia);
    }

    // Executa as gerações até o limite, o makespan-alvo ou um aviso de parada, e reporta o melhor ao coordenador
    @Override
    public void run() {
        long inicio = System.currentTimeMillis();
        no.log().registrar("Ilha iniciada: população de " + TAMANHO_POPULACAO + ", até " + NUMERO_GERACOES + " gerações");

        int geracao = 0;
        while (geracao < NUMERO_GERACOES && !parada) {
            geracao++;
            algoritmo.proximaGeracao();
            integrarMigrantes();

            if (geracao % INTERVALO_MIGRACAO == 0) {
                enviarMigrantes(geracao);
            }
            if (geracao % (INTERVALO_MIGRACAO * 10) == 0) {
                no.log().registrar("Geração " + geracao + ": melhor makespan = " + algoritmo.melhor().makespan());
            }
            if (MAKESPAN_ALVO > 0 && algoritmo.melhor().makespan() <= MAKESPAN_ALVO) {
                no.log().registrar("Makespan-alvo atingido na geração " + geracao);
                parada = true;
            }
        }

        long duracao = System.currentTimeMillis() - inicio;
        no.log().registrar("Ilha terminou na geração " + geracao + ": melhor makespan = " + algoritmo.melhor().makespan());
        reportarResultado(duracao);
    }

    // Aviso do coordenador de que outra ilha atingiu o makespan-alvo
    public void parar() {
        parada = true;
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

    // Envia os melhores indivíduos para a próxima ilha do anel, pulando as que ficaram inacessíveis
    private void enviarMigrantes(int geracao) {
        for (int destino : no.anelAPartirDeMim()) {
            if (nosInacessiveis.contains(destino)) {
                continue;
            }
            if (migrarPara(destino, geracao)) {
                return;
            }
            // O anel é refeito: as próximas migrações vão direto para o nó seguinte
            nosInacessiveis.add(destino);
            no.log().registrar("Nó " + destino + " inacessível, anel de migração refeito sem ele");
        }
    }

    // Tenta enviar os migrantes para um nó; devolve true se ele confirmou
    private boolean migrarPara(int destino, int geracao) {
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
            return true;
        } catch (StatusRuntimeException erro) {
            return false;
        }
    }

    // Envia o melhor indivíduo ao coordenador; se ele falhou, espera o novo coordenador e tenta de novo
    private void reportarResultado(long duracao) {
        Individuo melhor = algoritmo.melhor();

        while (true) {
            int idCoordenador = no.idCoordenador();
            if (idCoordenador != -1 && enviarResultado(idCoordenador, melhor, duracao)) {
                no.log().registrar("Resultado enviado ao coordenador " + idCoordenador);
                return;
            }
            no.log().registrar("Coordenador " + idCoordenador + " inacessível, tentando de novo em "
                    + ESPERA_COORDENADOR_MS + " ms");
            No.dormir(ESPERA_COORDENADOR_MS);
        }
    }

    // Faz uma tentativa de envio do resultado; devolve true se o coordenador confirmou
    private boolean enviarResultado(int idCoordenador, Individuo melhor, long duracao) {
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
            return true;
        } catch (StatusRuntimeException erro) {
            return false;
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
