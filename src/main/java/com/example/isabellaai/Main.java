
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
import java.text.Normalizer;
import java.util.Base64;
import java.util.Locale;

public class Main {

    private static final Gson gson = new Gson();

    private static final MemoriaConversa MEMORIA =
        new MemoriaConversa();

    private static final MotorConversa MOTOR =
        new MotorConversa(
            ConfiguracaoIA.criarGerenciador(),
            MEMORIA
        );

    private static final ElevenLabsService ELEVENLABS =
        new ElevenLabsService();

    private static final ControleAudio CONTROLE_AUDIO =
        new ControleAudio();

    public static void main(String[] args) throws IOException {

        int port = Integer.parseInt(
            System.getenv().getOrDefault("PORT", "8080")
        );

        HttpServer server = HttpServer.create(
            new InetSocketAddress("0.0.0.0", port), 0
        );

        server.createContext("/", exchange -> {
            enviar(exchange, 200, "Isabella AI: sistema online!");
        });

        server.createContext("/status", exchange -> {

            JsonObject resposta = new JsonObject();

            resposta.addProperty("status", "online");
            resposta.addProperty("personagem", "Isabella Monteiro");

            enviarJson(exchange, 200, resposta);
        });

        // ENDPOINT DE CONVERSA COM INTEGRAÇÃO DE ÁUDIO
        server.createContext("/chat", exchange -> {

            if (!exchange.getRequestMethod().equals("POST")) {
                enviarErro(exchange, 405, "Método não permitido.");
                return;
            }

            if (!autorizado(exchange)) {
                enviarErro(exchange, 401, "Acesso não autorizado.");
                return;
            }

            try {

                byte[] dados = exchange.getRequestBody()
                    .readNBytes(32769);

                if (dados.length > 32768) {
                    enviarErro(exchange, 413, "Mensagem muito grande.");
                    return;
                }

                JsonObject entrada = JsonParser
                    .parseString(new String(
                        dados,
                        StandardCharsets.UTF_8
                    ))
                    .getAsJsonObject();

                if (!entrada.has("message") ||
                    !entrada.get("message").isJsonPrimitive()) {

                    enviarErro(exchange, 400,
                        "Campo message obrigatório.");
                    return;
                }

                String mensagem =
                    entrada.get("message").getAsString();

                if (mensagem.isBlank()) {
                    enviarErro(exchange, 400,
                        "A mensagem não pode estar vazia.");
                    return;
                }

                String sessao = entrada.has("sessionId")
                    ? entrada.get("sessionId").getAsString()
                    : "painel-principal";

                String plataforma = entrada.has("platform")
                    ? entrada.get("platform").getAsString()
                    : "internal";

                String usuarioId = entrada.has("userId")
                    ? entrada.get("userId").getAsString()
                    : sessao;

                if (!sessao.matches("[A-Za-z0-9_-]{1,64}") ||
                    !plataforma.matches("[A-Za-z0-9_-]{1,32}") ||
                    !usuarioId.matches("[A-Za-z0-9_-]{1,128}")) {

                    enviarErro(exchange, 400,
                        "Identificador inválido.");
                    return;
                }

                // Gera primeiro a resposta textual.
                String resposta = MOTOR.conversar(
                    plataforma,
                    usuarioId,
                    sessao,
                    mensagem
                );

                JsonObject saida = new JsonObject();

                saida.addProperty("status", "success");
                saida.addProperty("response", resposta);

                // Verifica se existe motivo para enviar áudio.
                boolean deveEnviarAudio =
                    deveEnviarAudio(mensagem);

                if (deveEnviarAudio) {

                    if (resposta == null || resposta.isBlank()) {

                        saida.addProperty(
                            "audioStatus",
                            "no_response"
                        );

                    } else if (resposta.length() > 10000) {

                        saida.addProperty(
                            "audioStatus",
                            "text_too_long"
                        );

                    } else {

                        // Reserva um dos três áudios.
                        int numeroAudio =
                            CONTROLE_AUDIO.reservarAudio(
                                plataforma,
                                usuarioId,
                                sessao
                            );

                        if (numeroAudio == -1) {

                            saida.addProperty(
                                "audioStatus",
                                "limit_reached"
                            );

                            saida.addProperty(
                                "audioCount",
                                3
                            );

                        } else {

                            try {

                                byte[] audio =
                                    ELEVENLABS.gerarAudio(resposta);

                                String audioBase64 =
                                    Base64.getEncoder()
                                        .encodeToString(audio);

                                saida.addProperty(
                                    "audioStatus",
                                    "success"
                                );

                                saida.addProperty(
                                    "audioIncluded",
                                    true
                                );

                                saida.addProperty(
                                    "audioFormat",
                                    "mp3"
                                );

                                saida.addProperty(
                                    "audioBase64",
                                    audioBase64
                                );

                                saida.addProperty(
                                    "audioCount",
                                    numeroAudio
                                );

                            } catch (Exception erroGeracao) {

                                try {

                                    CONTROLE_AUDIO.cancelarReserva(
                                        plataforma,
                                        usuarioId,
                                        sessao
                                    );

                                } catch (Exception erroCancelamento) {

                                    registrarErro(
                                        "ERRO AO DEVOLVER RESERVA",
                                        erroCancelamento
                                    );
                                }

                                registrarErro(
                                    "ERRO AO GERAR ÁUDIO NO CHAT",
                                    erroGeracao
                                );

                                saida.addProperty(
                                    "audioStatus",
                                    "generation_failed"
                                );
                            }
                        }
                    }

                } else {

                    saida.addProperty(
                        "audioStatus",
                        "not_requested"
                    );
                }

                enviarJson(exchange, 200, saida);

            } catch (Exception e) {

                registrarErro("ERRO AO PROCESSAR CONVERSA", e);

                try {
                    enviarErro(exchange, 503,
                        "Não foi possível gerar uma resposta agora.");
                } catch (IOException erro) {
                    registrarErro(
                        "ERRO AO ENVIAR RESPOSTA",
                        erro
                    );
                }
            }
        });

        // ENDPOINT INDEPENDENTE DE GERAÇÃO DE ÁUDIO
        server.createContext("/audio", exchange -> {

            if (!exchange.getRequestMethod().equals("POST")) {
                enviarErro(exchange, 405, "Método não permitido.");
                return;
            }

            if (!autorizado(exchange)) {
                enviarErro(exchange, 401, "Acesso não autorizado.");
                return;
            }

            try {

                byte[] dados = exchange.getRequestBody()
                    .readNBytes(40001);

                if (dados.length > 40000) {
                    enviarErro(exchange, 413,
                        "Solicitação muito grande.");
                    return;
                }

                JsonObject entrada = JsonParser
                    .parseString(new String(
                        dados,
                        StandardCharsets.UTF_8
                    ))
                    .getAsJsonObject();

                if (!entrada.has("text") ||
                    !entrada.get("text").isJsonPrimitive()) {

                    enviarErro(exchange, 400,
                        "Campo text obrigatório.");
                    return;
                }

                String texto = entrada.get("text").getAsString();

                if (texto.isBlank()) {
                    enviarErro(exchange, 400,
                        "O texto não pode estar vazio.");
                    return;
                }

                if (texto.length() > 10000) {
                    enviarErro(exchange, 413,
                        "Texto excede 10.000 caracteres.");
                    return;
                }

                String sessao = entrada.has("sessionId")
                    ? entrada.get("sessionId").getAsString()
                    : "painel-principal";

                String plataforma = entrada.has("platform")
                    ? entrada.get("platform").getAsString()
                    : "internal";

                String usuarioId = entrada.has("userId")
                    ? entrada.get("userId").getAsString()
                    : sessao;

                if (!sessao.matches("[A-Za-z0-9_-]{1,64}") ||
                    !plataforma.matches("[A-Za-z0-9_-]{1,32}") ||
                    !usuarioId.matches("[A-Za-z0-9_-]{1,128}")) {

                    enviarErro(exchange, 400,
                        "Identificador inválido.");
                    return;
                }

                int numeroAudio = CONTROLE_AUDIO.reservarAudio(
                    plataforma,
                    usuarioId,
                    sessao
                );

                if (numeroAudio == -1) {

                    JsonObject limite = new JsonObject();

                    limite.addProperty("status", "limit_reached");
                    limite.addProperty(
                        "message",
                        "Esta conversa já utilizou os três áudios disponíveis."
                    );
                    limite.addProperty("audioCount", 3);

                    enviarJson(exchange, 429, limite);
                    return;
                }

                byte[] audio;

                try {

                    audio = ELEVENLABS.gerarAudio(texto);

                } catch (Exception erroGeracao) {

                    try {
                        CONTROLE_AUDIO.cancelarReserva(
                            plataforma,
                            usuarioId,
                            sessao
                        );
                    } catch (Exception erroCancelamento) {
                        registrarErro(
                            "ERRO AO DEVOLVER RESERVA DE ÁUDIO",
                            erroCancelamento
                        );
                    }

                    throw erroGeracao;
                }

                exchange.getResponseHeaders().set(
                    "Content-Type",
                    "audio/mpeg"
                );

                exchange.getResponseHeaders().set(
                    "Content-Disposition",
                    "attachment; filename=isabella.mp3"
                );

                exchange.getResponseHeaders().set(
                    "X-Audio-Count",
                    String.valueOf(numeroAudio)
                );

                exchange.sendResponseHeaders(200, audio.length);

                try (var saida = exchange.getResponseBody()) {
                    saida.write(audio);
                }

            } catch (Exception e) {

                registrarErro("ERRO AO GERAR ÁUDIO", e);

                try {
                    enviarErro(exchange, 503,
                        "Não foi possível gerar o áudio agora.");
                } catch (IOException erro) {
                    registrarErro(
                        "ERRO AO ENVIAR ERRO DE ÁUDIO",
                        erro
                    );
                }
            }
        });

        server.start();

        System.out.println(
            "Isabella AI iniciada na porta " + port
        );
    }

    // DECIDE QUANDO O CHAT DEVE GERAR ÁUDIO
    private static boolean deveEnviarAudio(String mensagem) {

        String texto = normalizar(mensagem);

        String[] pedidosDeAudio = {

            "manda um audio",
            "me manda um audio",
            "envia um audio",
            "quero um audio",
            "responde por audio",
            "responda por audio",
            "fala por audio",
            "me responde por voz",
            "responde com sua voz",
            "quero ouvir sua voz",
            "manda sua voz",
            "grava um audio",
            "grave um audio",
            "pode mandar audio",
            "fala comigo por audio"
        };

        String[] duvidasSobreIA = {

            "voce e uma ia",
            "voce e ia",
            "voce e inteligencia artificial",
            "voce e um robo",
            "voce e virtual",
            "voce e uma personagem",
            "voce e um bot",
            "voce e uma pessoa real",
            "voce existe de verdade",
            "voce e humana",
            "voce e uma mulher real",
            "foi feita por uma ia",
            "foi criada por inteligencia artificial",
            "estou falando com uma ia",
            "estou falando com um bot",
            "isso e uma ia",
            "parece uma ia",
            "duvido que seja humana",
            "prova que nao e ia",
            "nao acredito que voce seja real"
        };

        return contemAlgumTermo(texto, pedidosDeAudio)
            || contemAlgumTermo(texto, duvidasSobreIA);
    }

    private static boolean contemAlgumTermo(
        String texto,
        String[] termos
    ) {

        for (String termo : termos) {
            if (texto.contains(termo)) {
                return true;
            }
        }

        return false;
    }

    private static String normalizar(String texto) {

        if (texto == null) {
            return "";
        }

        return Normalizer.normalize(
            texto.toLowerCase(Locale.ROOT),
            Normalizer.Form.NFD
        ).replaceAll("\\p{M}", "");
    }

    // AUTENTICAÇÃO
    private static boolean autorizado(HttpExchange exchange) {

        String tokenConfigurado =
            System.getenv("API_ACCESS_TOKEN");

        String autorizacao =
            exchange.getRequestHeaders().getFirst("Authorization");

        if (tokenConfigurado == null ||
            tokenConfigurado.isBlank() ||
            autorizacao == null) {
            return false;
        }

        String esperado = "Bearer " + tokenConfigurado;

        return MessageDigest.isEqual(
            esperado.getBytes(StandardCharsets.UTF_8),
            autorizacao.getBytes(StandardCharsets.UTF_8)
        );
    }

    private static void registrarErro(
        String titulo,
        Exception e
    ) {

        System.err.println(titulo);
        System.err.println("Tipo: " + e.getClass().getName());
        System.err.println("Mensagem: " + e.getMessage());

        e.printStackTrace(System.err);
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

        enviar(exchange, codigo, gson.toJson(objeto));
    }

    private static void enviar(
        HttpExchange exchange,
        int codigo,
        String resposta
    ) throws IOException {

        byte[] dados = resposta.getBytes(StandardCharsets.UTF_8);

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
