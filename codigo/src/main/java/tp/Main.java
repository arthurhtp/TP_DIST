package tp;

import tp.distribuido.InfoNo;
import tp.distribuido.No;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

// Ponto de entrada: java -jar jobshop-distribuido.jar <id do nó> [arquivo de nós, padrão nos.txt]
public class Main {

    // Lê o id do nó e a lista de nós e inicia o nó
    public static void main(String[] args) throws Exception {
        int id = Integer.parseInt(args[0]);
        String arquivoNos = "nos.txt";
        // A análise de desempenho usa outro arquivo para variar a quantidade de nós
        if (args.length > 1) {
            arquivoNos = args[1];
        }

        No no = new No(id, lerNos(arquivoNos));
        no.iniciar();
    }

    // Lê o arquivo com "id host porta" de cada nó, ignorando linhas vazias e comentários
    private static List<InfoNo> lerNos(String caminho) throws Exception {
        List<InfoNo> nos = new ArrayList<>();
        for (String linha : Files.readAllLines(Path.of(caminho))) {
            linha = linha.trim();
            if (linha.isEmpty() || linha.startsWith("#")) {
                continue;
            }
            String[] partes = linha.split("\\s+");
            int id = Integer.parseInt(partes[0]);
            String host = partes[1];
            int porta = Integer.parseInt(partes[2]);
            nos.add(new InfoNo(id, host, porta));
        }
        return nos;
    }
}
