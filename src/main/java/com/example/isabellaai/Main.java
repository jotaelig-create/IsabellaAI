
package com.example.isabellaai;

import com.google.gson.Gson;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import com.sun.net.httpserver.HttpServer;
import com.sun.net.httpserver.HttpExchange;

import java.io.IOException;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;

public class Main {

    private static final Gson gson = new Gson();

    private static final MemoriaConversa MEMORIA =
        new MemoriaConversa();

    private static final MotorConversa MOTOR =
        new MotorConversa(
            ConfiguracaoIA.criarGerenciador(),
            MEMORIA
        );

    public static void main(String[] args) throws IOException {

        int port = Integer.parseInt(
            System.getenv().getOrDefault("PORT", "8080")
        );

        HttpServer server = HttpServer.create(
            new InetSocketAddress("0.0.0.0", port), 0
        );

        server.createContext("/", exchange -> {
            enviar(
                exchange,
                200,
                "Isabella AI: sistema online!"
            );
        });

        server.createContext("/status", exchange -> {

            JsonObject resposta = new JsonObject();

            resposta.addProperty("status", "online");
            resposta.addProperty(
                "personagem",
                "Isabella Monteiro"
            );

            enviarJson(exchange, 200, resposta);
        });

        server.createContext("/chat", exchange -> {

            if (!exchange.getRequestMethod().equals("POST")) {
                enviarErro(
                    exchange,
                    405,
                    "Método não permitido."
                );
                return;
            }

            String tokenConfigurado =
                System.getenv("API_ACCESS_TOKEN");

            String autorizacao =
                exchange.getRequestHeaders()
                    .getFirst("Authorization");

            if (tokenConfigurado == null ||
                tokenConfigurado.isBlank()) {

                enviarErro(
                    exchange,
                    503,
                    "Servidor ainda não configurado."
                );
                return;
            }

            String esperado = "Bearer " + tokenConfigurado;

            if (autorizacao == null ||
                !MessageDigest.isEqual(
                    esperado.getBytes(StandardCharsets.UTF_8),
                    autorizacao.getBytes(StandardCharsets.UTF_8)
                )) {

                enviarErro(
                    exchange,
                    401,
                    "Acesso não autorizado."
                );
                return;
            }

            try {

                byte[] dados = exchange.getRequestBody()
                    .readNBytes(32769);

                if (dados.length > 32768) {
                    enviarErro(
                        exchange,
                        413,
                        "Mensagem muito grande."
                    );
                    return;
                }

                String corpo = new String(
                    dados,
                    StandardCharsets.UTF_8
                );

                JsonObject entrada = JsonParser
                    .parseString(corpo)
                    .getAsJsonObject();

                // Mensagem
                if (!entrada.has("message") ||
                    entrada.get("message").isJsonNull() ||
                    !entrada.get("message").isJsonPrimitive()) {

                    enviarErro(
                        exchange,
                        400,
                        "Campo message obrigatório."
                    );
                    return;
                }

                String mensagem =
                    entrada.get("message").getAsString();

                if (mensagem.isBlank()) {
                    enviarErro(
                        exchange,
                        400,
                        "A mensagem não pode estar vazia."
                    );
                    return;
                }

                // Sessão
                String sessao = "painel-principal";

                if (entrada.has("sessionId")) {

                    if (entrada.get("sessionId").isJsonNull() ||
                        !entrada.get("sessionId").isJsonPrimitive()) {

                        enviarErro(
                            exchange,
                            400,
                            "Identificador de sessão inválido."
                        );
                        return;
                    }

                    sessao = entrada.get("sessionId").getAsString();
                }

                if (!sessao.matches("[A-Za-z0-9_-]{1,64}")) {
                    enviarErro(
                        exchange,
                        400,
                        "Identificador de sessão inválido."
                    );
                    return;
                }

                // Plataforma
                // Mantém compatibilidade com o CodeAssist antigo.
                String plataforma = "internal";

                if (entrada.has("platform")) {

                    if (entrada.get("platform").isJsonNull() ||
                        !entrada.get("platform").isJsonPrimitive()) {

                        enviarErro(
                            exchange,
                            400,
                            "Identificador de plataforma inválido."
                        );
                        return;
                    }

                    plataforma =
                        entrada.get("platform").getAsString();
                }

                if (!plataforma.matches("[A-Za-z0-9_-]{1,32}")) {
                    enviarErro(
                        exchange,
                        400,
                        "Identificador de plataforma inválido."
                    );
                    return;
                }

                // Usuário
                // No formato antigo, usa a sessão como identificador.
                String usuarioId = sessao;

                if (entrada.has("userId")) {

                    if (entrada.get("userId").isJsonNull() ||
                        !entrada.get("userId").isJsonPrimitive()) {

                        enviarErro(
                            exchange,
                            400,
                            "Identificador de usuário inválido."
                        );
                        return;
                    }

                    usuarioId =
                        entrada.get("userId").getAsString();
                }

                if (!usuarioId.matches("[A-Za-z0-9_-]{1,128}")) {
                    enviarErro(
                        exchange,
                        400,
                        "Identificador de usuário inválido."
                    );
                    return;
                }

                // Chama o novo método com os três identificadores.
                String resposta = MOTOR.conversar(
                    plataforma,
                    usuarioId,
                    sessao,
                    mensagem
                );

                JsonObject saida = new JsonObject();

                saida.addProperty("status", "success");
                saida.addProperty("response", resposta);

                enviarJson(exchange, 200, saida);

            } catch (Exception e) {

                System.err.println(
                    "=================================="
                );

                System.err.println(
                    "ERRO AO PROCESSAR CONVERSA"
                );

                System.err.println(
                    "Tipo: " + e.getClass().getName()
                );

                System.err.println(
                    "Mensagem: " + e.getMessage()
                );

                System.err.println(
                    "Detalhes completos:"
                );

                e.printStackTrace(System.err);

                System.err.println(
                    "=================================="
                );

                try {
                    enviarErro(
                        exchange,
                        503,
                        "Não foi possível gerar uma resposta agora."
                    );
                } catch (IOException erroResposta) {
                    System.err.println(
                        "Erro ao enviar resposta HTTP:"
                    );
                    erroResposta.printStackTrace(System.err);
                }
            }
        });

        server.start();

        System.out.println(
            "Isabella AI iniciada na porta " + port
        );
    }

    private static void enviarErro(
        HttpExchange exchange,
        int codigo,
        String mensagem
    ) throws IOException {

        JsonObject erro = new JsonObject();

        erro.addProperty("status", "error");
        erro.addProperty("message", mensagem);

        enviarJson(exchange, codigo, erro);
    }

    private static void enviarJson(
        HttpExchange exchange,
        int codigo,
        JsonObject objeto
    ) throws IOException {

        exchange.getResponseHeaders().set(
            "Content-Type",
            "application/json; charset=UTF-8"
        );

        enviar(
            exchange,
            codigo,
            gson.toJson(objeto)
        );
    }

    private static void enviar(
        HttpExchange exchange,
        int codigo,
        String resposta
    ) throws IOException {

        byte[] dados = resposta.getBytes(
            StandardCharsets.UTF_8
        );

        boolean head = exchange.getRequestMethod()
            .equalsIgnoreCase("HEAD");

        exchange.sendResponseHeaders(
            codigo,
            head ? -1 : dados.length
        );

        if (!head) {
            try (var saida = exchange.getResponseBody()) {
                saida.write(dados);
            }
        }
    }
}
