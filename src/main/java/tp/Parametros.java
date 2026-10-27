package tp;

// Parâmetros principais do sistema, reunidos para facilitar testes e justificativas no relatório
public class Parametros {

    // 1 - Algoritmo genético
    public static final String INSTANCIA = "instancias/ft10.txt";
    public static final int TAMANHO_POPULACAO = 100;
    public static final int NUMERO_GERACOES = 3000;
    public static final double TAXA_CRUZAMENTO = 0.9;
    public static final double TAXA_MUTACAO = 0.2;
    public static final int TAMANHO_TORNEIO = 3;
    public static final int ELITISMO = 2;

    // 2 - Modelo de ilhas
    public static final int INTERVALO_MIGRACAO = 100;
    public static final int NUMERO_MIGRANTES = 3;

    // 3 - Comunicação entre nós
    public static final int ESPERA_INICIAL_MS = 3000;
    public static final int TEMPO_LIMITE_RPC_MS = 1000;
    public static final int ESPERA_COORDENADOR_MS = 3000;
}
