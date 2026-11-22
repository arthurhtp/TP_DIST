package tp;

// Parâmetros principais do sistema, reunidos para facilitar testes e justificativas no relatório
public class Parametros {

    // 1 - Algoritmo genético
    public static final String INSTANCIA = "instancias/ft10.txt";
    public static final int TAMANHO_POPULACAO = 100;
    public static final double TAXA_CRUZAMENTO = 0.9;
    public static final double TAXA_MUTACAO = 0.2;
    public static final int TAMANHO_TORNEIO = 3;
    public static final int ELITISMO = 2;

    // 2 - Critério de parada (podem ser trocados sem recompilar: java -Dgeracoes=5000 -Dalvo=950 -jar ...)
    public static final int NUMERO_GERACOES = Integer.getInteger("geracoes", 30000);
    // Makespan que encerra a execução assim que alguma ilha o atinge (0 desativa)
    public static final int MAKESPAN_ALVO = Integer.getInteger("alvo", 0);

    // 3 - Modelo de ilhas
    public static final int INTERVALO_MIGRACAO = 100;
    public static final int NUMERO_MIGRANTES = 3;

    // 4 - Comunicação entre nós
    public static final int ESPERA_INICIAL_MS = 3000;
    public static final int TEMPO_LIMITE_RPC_MS = 1000;
    public static final int ESPERA_COORDENADOR_MS = 3000;

    // 5 - Tolerância a falhas
    public static final int INTERVALO_HEARTBEAT_MS = 1000;
    public static final int FALHAS_PARA_SUSPEITA = 3;
}
