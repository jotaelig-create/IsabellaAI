
package com.example.isabellaai;

import com.sun.net.httpserver.HttpServer;
import com.sun.net.httpserver.HttpExchange;
import java.io.IOException;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;

public class Main {

    public static void main(String[] args) throws IOException {

        int port = Integer.parseInt(
            System.getenv().getOrDefault("PORT", "8080")
        );

        HttpServer server = HttpServer.create(
            new InetSocketAddress("0.0.0.0", port), 0
        );

        server.createContext("/", exchange -> {
            String resposta = "Isabella AI: sistema online!";
            enviarResposta(exchange, resposta);
        });

        server.createContext("/status", exchange -> {
            String resposta = "{\"status\":\"online\",\"personagem\":\"Isabella Monteiro\"}";
            exchange.getResponseHeaders().set(
                "Content-Type", "application/json; charset=UTF-8"
            );
            enviarResposta(exchange, resposta);
        });

        server.start();

        System.out.println("Isabella AI iniciada na porta " + port);
    }

    private static void enviarResposta(
        HttpExchange exchange, String resposta
    ) throws IOException {

        byte[] dados = resposta.getBytes(StandardCharsets.UTF_8);

        exchange.sendResponseHeaders(200, dados.length);

        try (var saida = exchange.getResponseBody()) {
            saida.write(dados);
        }
    }
}
