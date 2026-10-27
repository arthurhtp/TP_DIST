package tp.distribuido;

import io.grpc.StatusRuntimeException;
import tp.Parametros;
import tp.grpc.Confirmacao;
import tp.grpc.MensagemCoordenador;
import tp.grpc.MensagemEleicao;

// Eleição de líder pelo algoritmo Bully: o nó vivo com maior id vira coordenador
public class EleicaoBully {

    private final No no;
    private boolean emEleicao = false;

    public EleicaoBully(No no) {
        this.no = no;
    }

    // Inicia uma eleição perguntando aos nós de id maior se estão vivos
    public void iniciar() {
        synchronized (this) {
            if (emEleicao) {
                return;
            }
            emEleicao = true;
        }
        no.log().registrar("Iniciando eleição");

        boolean algumMaiorRespondeu = false;
        for (InfoNo outro : no.nos()) {
            if (outro.id() > no.id() && enviarEleicao(outro.id())) {
                algumMaiorRespondeu = true;
            }
        }

        if (algumMaiorRespondeu) {
            aguardarCoordenador();
        } else {
            assumirCoordenacao();
        }
    }

    // Envia ELEICAO para um nó maior; devolve true se ele respondeu OK
    private boolean enviarEleicao(int idDestino) {
        try {
            long tempo = no.relogio().incrementar();
            MensagemEleicao pedido = MensagemEleicao.newBuilder()
                    .setIdOrigem(no.id())
                    .setRelogio(tempo)
                    .build();
            Confirmacao confirmacao = no.stub(idDestino).eleicao(pedido);
            no.relogio().atualizar(confirmacao.getRelogio());
            no.log().registrar("Nó " + idDestino + " respondeu OK");
            return true;
        } catch (StatusRuntimeException erro) {
            no.log().registrar("Nó " + idDestino + " não respondeu à eleição");
            return false;
        }
    }

    // Nenhum nó maior respondeu: este nó vira coordenador, avisa os outros e distribui a tarefa
    private void assumirCoordenacao() {
        synchronized (this) {
            emEleicao = false;
        }
        no.definirCoordenador(no.id());
        no.log().registrar("Este nó é o novo COORDENADOR");

        for (InfoNo outro : no.nos()) {
            if (outro.id() != no.id()) {
                enviarCoordenador(outro.id());
            }
        }
        no.coordenador().distribuirTarefa();
    }

    // Avisa um nó de que este nó é o coordenador
    private void enviarCoordenador(int idDestino) {
        try {
            long tempo = no.relogio().incrementar();
            MensagemCoordenador anuncio = MensagemCoordenador.newBuilder()
                    .setIdCoordenador(no.id())
                    .setRelogio(tempo)
                    .build();
            Confirmacao confirmacao = no.stub(idDestino).anunciarCoordenador(anuncio);
            no.relogio().atualizar(confirmacao.getRelogio());
        } catch (StatusRuntimeException erro) {
            no.log().registrar("Nó " + idDestino + " não recebeu o anúncio de coordenador");
        }
    }

    // Espera o anúncio do novo coordenador; se não chegar a tempo, recomeça a eleição
    private void aguardarCoordenador() {
        try {
            Thread.sleep(Parametros.ESPERA_COORDENADOR_MS);
        } catch (InterruptedException erro) {
            Thread.currentThread().interrupt();
        }

        boolean semCoordenador;
        synchronized (this) {
            semCoordenador = emEleicao;
            emEleicao = false;
        }
        if (semCoordenador) {
            no.log().registrar("Nenhum coordenador foi anunciado, recomeçando a eleição");
            iniciar();
        }
    }

    // Um nó menor pediu eleição: se já é coordenador só reanuncia, senão disputa a eleição
    public void aoReceberEleicao(int idOrigem) {
        if (no.idCoordenador() == no.id()) {
            new Thread(() -> enviarCoordenador(idOrigem)).start();
        } else {
            new Thread(this::iniciar).start();
        }
    }

    // Registra o coordenador anunciado e encerra a eleição em andamento
    public void aoReceberCoordenador(int idCoordenador) {
        synchronized (this) {
            emEleicao = false;
        }
        no.definirCoordenador(idCoordenador);
        no.log().registrar("Novo coordenador: nó " + idCoordenador);
    }
}
