package tp.distribuido;

import io.grpc.StatusRuntimeException;
import tp.grpc.Confirmacao;
import tp.grpc.Sinal;

import java.util.HashMap;
import java.util.Map;

import static tp.Parametros.FALHAS_PARA_SUSPEITA;
import static tp.Parametros.INTERVALO_HEARTBEAT_MS;

// Detecção de falhas por heartbeat: o coordenador vigia as ilhas e as ilhas vigiam o coordenador
public class MonitorFalhas implements Runnable {

    private final No no;
    private final Map<Integer, Integer> falhasSeguidas = new HashMap<>();

    public MonitorFalhas(No no) {
        this.no = no;
    }

    // Verifica periodicamente os nós vigiados por este nó
    @Override
    public void run() {
        while (true) {
            No.dormir(INTERVALO_HEARTBEAT_MS);
            int idCoordenador = no.idCoordenador();

            if (idCoordenador == no.id()) {
                for (int idIlha : no.coordenador().ilhasAtivas()) {
                    if (idIlha != no.id()) {
                        verificar(idIlha);
                    }
                }
            } else if (idCoordenador != -1) {
                verificar(idCoordenador);
            }
        }
    }

    // Envia um heartbeat; depois de várias falhas seguidas o nó é considerado falho
    private void verificar(int idDestino) {
        if (enviarHeartbeat(idDestino)) {
            falhasSeguidas.put(idDestino, 0);
            return;
        }

        int falhas = falhasSeguidas.getOrDefault(idDestino, 0) + 1;
        falhasSeguidas.put(idDestino, falhas);
        no.log().registrar("Nó " + idDestino + " não respondeu ao heartbeat (" + falhas + "/" + FALHAS_PARA_SUSPEITA + ")");

        if (falhas >= FALHAS_PARA_SUSPEITA) {
            falhasSeguidas.put(idDestino, 0);
            aoDetectarFalha(idDestino);
        }
    }

    // Devolve true se o nó respondeu dentro do tempo limite
    private boolean enviarHeartbeat(int idDestino) {
        try {
            long tempo = no.relogio().incrementar();
            Sinal sinal = Sinal.newBuilder().setIdOrigem(no.id()).setRelogio(tempo).build();
            Confirmacao confirmacao = no.stub(idDestino).heartbeat(sinal);
            no.relogio().atualizar(confirmacao.getRelogio());
            return true;
        } catch (StatusRuntimeException erro) {
            return false;
        }
    }

    // Coordenador falho: nova eleição. Ilha falha: o coordenador a retira da execução
    private void aoDetectarFalha(int idFalho) {
        if (idFalho == no.idCoordenador()) {
            no.log().registrar("Coordenador " + idFalho + " FALHOU, iniciando nova eleição");
            no.eleicao().iniciar();
        } else {
            no.log().registrar("Ilha " + idFalho + " FALHOU, retirando da execução");
            no.coordenador().removerIlha(idFalho);
        }
    }
}
