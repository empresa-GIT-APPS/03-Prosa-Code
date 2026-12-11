package prosacode;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;

public final class Main {
    public static void main(String[] args) throws java.io.IOException {
        var livraria = new Livraria();
        var entrada = new BufferedReader(new InputStreamReader(System.in, StandardCharsets.UTF_8));
        System.out.println("Prosa Code | Versão 0.0.10 | Digite ajuda para ver os comandos.");
        for (String linha; (linha = entrada.readLine()) != null;) {
            if (linha.strip().equalsIgnoreCase("sair")) break;
            if (!linha.isBlank()) System.out.println(livraria.executar(linha));
        }
    }
}
