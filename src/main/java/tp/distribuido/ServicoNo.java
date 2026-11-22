package tp.distribuido;

import io.grpc.stub.StreamObserver;
import tp.grpc.Confirmacao;
import tp.grpc.EstadoCoordenador;
import tp.grpc.MensagemCoordenador;
import tp.grpc.MensagemEleicao;
import tp.grpc.Migracao;
import tp.grpc.Resultado;
import tp.grpc.ServicoNoGrpc;
import tp.grpc.Sinal;
import tp.grpc.Tarefa;

// Implementação do serviço gRPC: recebe as mensagens dos outros nós e repassa para a parte certa
public class ServicoNo extends ServicoNoGrpc.ServicoNoImplBase {

    private final No no;

    public ServicoNo(No no) {
        this.no = no;
    }

    // Recebe um pedido de eleição de um nó com id menor e responde OK
    @Override
    public void eleicao(MensagemEleicao pedido, StreamObserver<Confirmacao> resposta) {
        no.relogio().atualizar(pedido.getRelogio());
        no.log().registrar("Recebeu ELEICAO do nó " + pedido.getIdOrigem() + ", respondendo OK");
        responder(resposta);
        no.eleicao().aoReceberEleicao(pedido.getIdOrigem());
    }

    // Recebe o anúncio do novo coordenador
    @Override
    public void anunciarCoordenador(MensagemCoordenador anuncio, StreamObserver<Confirmacao> resposta) {
        no.relogio().atualizar(anuncio.getRelogio());
        no.eleicao().aoReceberCoordenador(anuncio.getIdCoordenador());
        responder(resposta);
    }

    // Recebe a instância do Job Shop e inicia a ilha
    @Override
    public void iniciarTarefa(Tarefa tarefa, StreamObserver<Confirmacao> resposta) {
        no.relogio().atualizar(tarefa.getRelogio());
        no.log().registrar("Recebeu TAREFA do coordenador " + tarefa.getIdOrigem() + ": " + tarefa.getNomeInstancia());
        no.iniciarIlha(tarefa);
        responder(resposta);
    }

    // Recebe indivíduos de outra ilha
    @Override
    public void migrar(Migracao migracao, StreamObserver<Confirmacao> resposta) {
        no.relogio().atualizar(migracao.getRelogio());
        Ilha ilha = no.ilha();
        if (ilha == null) {
            no.log().registrar("Migração do nó " + migracao.getIdOrigem() + " ignorada: ilha ainda não iniciada");
        } else {
            ilha.receberMigrantes(migracao);
        }
        responder(resposta);
    }

    // Recebe o resultado final de uma ilha (só o coordenador usa)
    @Override
    public void reportarResultado(Resultado resultado, StreamObserver<Confirmacao> resposta) {
        no.relogio().atualizar(resultado.getRelogio());
        no.coordenador().receberResultado(resultado);
        responder(resposta);
    }

    // Responde ao heartbeat, mostrando que este nó está vivo
    @Override
    public void heartbeat(Sinal sinal, StreamObserver<Confirmacao> resposta) {
        no.relogio().atualizar(sinal.getRelogio());
        responder(resposta);
    }

    // Recebe a cópia do estado do coordenador (este nó é um backup)
    @Override
    public void replicarEstado(EstadoCoordenador estado, StreamObserver<Confirmacao> resposta) {
        no.relogio().atualizar(estado.getRelogio());
        no.coordenador().aplicarReplica(estado);
        responder(resposta);
    }

    // Recebe o aviso de que outra ilha atingiu o makespan-alvo
    @Override
    public void parar(Sinal sinal, StreamObserver<Confirmacao> resposta) {
        no.relogio().atualizar(sinal.getRelogio());
        Ilha ilha = no.ilha();
        if (ilha != null) {
            no.log().registrar("Recebeu PARAR do coordenador " + sinal.getIdOrigem());
            ilha.parar();
        }
        responder(resposta);
    }

    // Envia a confirmação com o relógio atual do nó
    private void responder(StreamObserver<Confirmacao> resposta) {
        long tempo = no.relogio().incrementar();
        Confirmacao confirmacao = Confirmacao.newBuilder().setRelogio(tempo).build();
        resposta.onNext(confirmacao);
        resposta.onCompleted();
    }
}
