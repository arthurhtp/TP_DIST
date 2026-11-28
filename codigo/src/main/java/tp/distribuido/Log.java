package tp.distribuido;

import java.io.FileWriter;
import java.io.IOException;
import java.io.PrintWriter;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;

// Registra os eventos do nó no terminal e no arquivo logs/no-<id>.log
public class Log {

    private static final DateTimeFormatter FORMATO_HORA = DateTimeFormatter.ofPattern("HH:mm:ss.SSS");

    private final int idNo;
    private final RelogioLamport relogio;
    private final PrintWriter arquivo;

    public Log(int idNo, RelogioLamport relogio) throws IOException {
        this.idNo = idNo;
        this.relogio = relogio;
        Files.createDirectories(Path.of("logs"));
        FileWriter escritor = new FileWriter("logs/no-" + idNo + ".log", StandardCharsets.UTF_8);
        this.arquivo = new PrintWriter(escritor, true);
    }

    // Escreve uma linha com hora, id do nó e relógio de Lamport
    public synchronized void registrar(String mensagem) {
        String hora = LocalTime.now().format(FORMATO_HORA);
        String linha = "[" + hora + "] [No " + idNo + "] [L=" + relogio.valor() + "] " + mensagem;
        System.out.println(linha);
        arquivo.println(linha);
    }
}
