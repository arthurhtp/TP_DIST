package tp.distribuido;

// Relógio lógico de Lamport do nó
public class RelogioLamport {

    private long valor = 0;

    // Evento local ou envio de mensagem: avança o relógio em uma unidade
    public synchronized long incrementar() {
        valor++;
        return valor;
    }

    // Recebimento de mensagem: assume o maior entre os dois relógios e avança uma unidade
    public synchronized long atualizar(long valorRecebido) {
        valor = Math.max(valor, valorRecebido) + 1;
        return valor;
    }

    public synchronized long valor() {
        return valor;
    }
}
