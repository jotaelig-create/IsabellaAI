
package com.example.isabellaai;

import com.google.gson.Gson;
import com.google.gson.JsonObject;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.IOException;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;

public class ElevenLabsService {

    private static final Gson GSON = new Gson();

    private static final String MODEL_ID =
        "eleven_multilingual_v2";

    public byte[] gerarAudio(String texto) throws Exception {

        if (texto == null || texto.isBlank()) {
            throw new IllegalArgumentException(
                "O texto não pode estar vazio."
            );
        }

        String apiKey =
            System.getenv("ELEVENLABS_API_KEY");

        String voiceId =
            System.getenv("ELEVENLABS_VOICE_ID");

        if (apiKey == null || apiKey.isBlank()) {
            throw new IllegalStateException(
                "ELEVENLABS_API_KEY não configurada."
            );
        }

        if (voiceId == null || voiceId.isBlank()) {
            throw new IllegalStateException(
                "ELEVENLABS_VOICE_ID não configurado."
            );
        }

        String endpoint =
            "https://api.elevenlabs.io/v1/text-to-speech/"
            + voiceId
            + "?output_format=mp3_44100_128";

        HttpURLConnection conexao =
            (HttpURLConnection) new URL(endpoint).openConnection();

        try {

            conexao.setRequestMethod("POST");
            conexao.setConnectTimeout(30000);
            conexao.setReadTimeout(90000);
            conexao.setDoOutput(true);

            conexao.setRequestProperty(
                "xi-api-key",
                apiKey
            );

            conexao.setRequestProperty(
                "Content-Type",
                "application/json"
            );

            JsonObject dados = new JsonObject();

            dados.addProperty("text", texto);
            dados.addProperty("model_id", MODEL_ID);

            byte[] corpo = GSON.toJson(dados)
                .getBytes(StandardCharsets.UTF_8);

            try (OutputStream saida = conexao.getOutputStream()) {
                saida.write(corpo);
            }

            int codigo = conexao.getResponseCode();

            if (codigo != 200) {

                InputStream erro = conexao.getErrorStream();

                String detalhes = "";

                if (erro != null) {
                    try (erro) {
                        detalhes = new String(
                            erro.readAllBytes(),
                            StandardCharsets.UTF_8
                        );
                    }
                }

                throw new IOException(
                    "Erro ElevenLabs HTTP "
                    + codigo + ": " + detalhes
                );
            }

            try (
                InputStream audio = conexao.getInputStream();
                ByteArrayOutputStream resultado =
                    new ByteArrayOutputStream()
            ) {

                audio.transferTo(resultado);

                byte[] arquivo = resultado.toByteArray();

                if (arquivo.length == 0) {
                    throw new IOException(
                        "O ElevenLabs retornou um áudio vazio."
                    );
                }

                return arquivo;
            }

        } finally {
            conexao.disconnect();
        }
    }
}
