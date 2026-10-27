package tp.distribuido;

import io.grpc.ManagedChannel;
import io.grpc.ManagedChannelBuilder;
import io.grpc.Server;
import io.grpc.ServerBuilder;
import tp.Parametros;
import tp.ag.Instancia;
import tp.grpc.ServicoNoGrpc;
import tp.grpc.Tarefa;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.TimeUnit;

// Um nó do sistema: guarda o estado compartilhado e liga as partes (Bully, coordenador e ilha)
public class No {

    private final int id;
    private final List<InfoNo> nos;
    private final RelogioLamport relogio = new RelogioLamport();
    private final Log log;
    private final Map<Integer, ServicoNoGrpc.ServicoNoBlockingStub> stubs = new HashMap<>();
    private final EleicaoBully eleicao;
    private final Coordenador coordenador;
    private volatile Ilha ilha;
    private volatile int idCoordenador = -1;

    public No(int id, List<InfoNo> nos) throws Exception {
        this.id = id;
        this.nos = nos;
        this.log = new Log(id, relogio);
        this.eleicao = new EleicaoBully(this);
        this.coordenador = new Coordenador(this);
        criarConexoes();
    }

    // Abre um canal gRPC para cada nó da lista (inclusive para ele mesmo)
    private void criarConexoes() {
        for (InfoNo outro : nos) {
            ManagedChannel canal = ManagedChannelBuilder.forAddress(outro.host(), outro.porta())
                    .usePlaintext()
                    .build();
            stubs.put(outro.id(), ServicoNoGrpc.newBlockingStub(canal));
        }
    }

    // Sobe o servidor gRPC, espera os outros nós subirem e começa a primeira eleição
    public void iniciar() throws Exception {
        int porta = buscarInfo(id).porta();
        Server servidor = ServerBuilder.forPort(porta)
                .addService(new ServicoNo(this))
                .build()
                .start();
        log.registrar("Servidor gRPC escutando na porta " + porta);

        Thread.sleep(Parametros.ESPERA_INICIAL_MS);
        eleicao.iniciar();
        servidor.awaitTermination();
    }

    // Cria a ilha com a instância recebida do coordenador e começa a evolução em outra thread
    public void iniciarIlha(Tarefa tarefa) {
        if (ilha != null) {
            log.registrar("Tarefa ignorada: a ilha já foi iniciada");
            return;
        }

        int[][] maquinas = new int[tarefa.getNumeroJobs()][tarefa.getNumeroMaquinas()];
        int[][] tempos = new int[tarefa.getNumeroJobs()][tarefa.getNumeroMaquinas()];
        for (int job = 0; job < tarefa.getNumeroJobs(); job++) {
            for (int operacao = 0; operacao < tarefa.getNumeroMaquinas(); operacao++) {
                int posicao = job * tarefa.getNumeroMaquinas() + operacao;
                maquinas[job][operacao] = tarefa.getMaquinas(posicao);
                tempos[job][operacao] = tarefa.getTempos(posicao);
            }
        }
        Instancia instancia = new Instancia(tarefa.getNumeroJobs(), tarefa.getNumeroMaquinas(), maquinas, tempos);

        ilha = new Ilha(this, instancia);
        new Thread(ilha).start();
    }

    // Devolve o stub para chamar outro nó, com tempo limite para cada chamada
    public ServicoNoGrpc.ServicoNoBlockingStub stub(int idDestino) {
        return stubs.get(idDestino).withDeadlineAfter(Parametros.TEMPO_LIMITE_RPC_MS, TimeUnit.MILLISECONDS);
    }

    // Próximo nó no anel de migração (ordem da lista em nos.txt, voltando ao início no final)
    public int proximoNoDoAnel() {
        for (int i = 0; i < nos.size(); i++) {
            if (nos.get(i).id() == id) {
                int proximo = (i + 1) % nos.size();
                return nos.get(proximo).id();
            }
        }
        return id;
    }

    private InfoNo buscarInfo(int idProcurado) {
        for (InfoNo info : nos) {
            if (info.id() == idProcurado) {
                return info;
            }
        }
        throw new IllegalArgumentException("Nó " + idProcurado + " não está em nos.txt");
    }

    public void definirCoordenador(int idNovoCoordenador) {
        idCoordenador = idNovoCoordenador;
    }

    public int idCoordenador() {
        return idCoordenador;
    }

    public int id() {
        return id;
    }

    public List<InfoNo> nos() {
        return nos;
    }

    public RelogioLamport relogio() {
        return relogio;
    }

    public Log log() {
        return log;
    }

    public EleicaoBully eleicao() {
        return eleicao;
    }

    public Coordenador coordenador() {
        return coordenador;
    }

    public Ilha ilha() {
        return ilha;
    }
}
