
package com.example.isabellaai;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class MotorConversa {

    private final GerenciadorIA gerenciador;

    public MotorConversa(GerenciadorIA gerenciador) {
        this.gerenciador = gerenciador;
    }

    public String conversar(String mensagem) throws Exception {

        if (mensagem == null || mensagem.isBlank()) {
            throw new IllegalArgumentException(
                "A mensagem não pode estar vazia."
            );
        }

        List<Map<String, String>> mensagens = new ArrayList<>();

        Map<String, String> sistema = new HashMap<>();
        sistema.put("role", "system");
        sistema.put(
            "content",
            PersonalidadeIsabella.criarInstrucoes()
        );

        mensagens.add(sistema);

        Map<String, String> usuario = new HashMap<>();
        usuario.put("role", "user");
        usuario.put("content", mensagem);

        mensagens.add(usuario);

        return gerenciador.gerarResposta(mensagens);
    }
}
