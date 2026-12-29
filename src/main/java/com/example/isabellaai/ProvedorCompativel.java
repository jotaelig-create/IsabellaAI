
package com.example.isabellaai;

import com.google.gson.*;
import java.net.URI;
import java.net.http.*;
import java.time.Duration;
import java.util.List;
import java.util.Map;

public class ProvedorCompativel implements ProvedorIA {

    private final String nome;
    private final String url;
    private final String modelo;
    private final String chave;

    private final HttpClient cliente;
    private final Gson gson = new Gson();

    public ProvedorCompativel(
        String nome,
        String url,
        String modelo,
        String chave
    ) {
        this.nome = nome;
        this.url = url;
        this.modelo = modelo;
        this.chave = chave;

        this.cliente = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(20))
            .build();
    }

    @Override
    public String nome() {
        return nome;
    }

    @Override
    public String gerarResposta(
        List<Map<String, String>> mensagens
    ) throws Exception {

        if (chave == null || chave.isBlank()) {
            throw new Exception(
                "Chave de API não configurada para " + nome
            );
        }

        JsonObject corpo = new JsonObject();

        corpo.addProperty("model", modelo);
        corpo.add("messages", gson.toJsonTree(mensagens));
        corpo.addProperty("temperature", 0.8);

        String endereco = url.replaceAll("/+$", "")
            + "/chat/completions";

        HttpRequest requisicao = HttpRequest.newBuilder()
            .uri(URI.create(endereco))
            .timeout(Duration.ofSeconds(60))
            .header("Content-Type", "application/json")
            .header("Authorization", "Bearer " + chave)
            .POST(HttpRequest.BodyPublishers.ofString(
                gson.toJson(corpo)
            ))
            .build();

        HttpResponse<String> resposta = cliente.send(
            requisicao,
            HttpResponse.BodyHandlers.ofString()
        );

        if (resposta.statusCode() < 200 ||
            resposta.statusCode() >= 300) {

            throw new Exception(
                nome + " retornou HTTP "
                + resposta.statusCode()
                + ": " + resposta.body()
            );
        }

        JsonObject resultado = JsonParser
            .parseString(resposta.body())
            .getAsJsonObject();

        return resultado
            .getAsJsonArray("choices")
            .get(0)
            .getAsJsonObject()
            .getAsJsonObject("message")
            .get("content")
            .getAsString();
    }
}
