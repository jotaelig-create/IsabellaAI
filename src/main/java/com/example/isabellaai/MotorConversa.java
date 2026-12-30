
package com.example.isabellaai;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class MotorConversa {

    private final GerenciadorIA gerenciador;
    private final MemoriaConversa memoria;

    public MotorConversa(
        GerenciadorIA gerenciador,
        MemoriaConversa memoria
    ) {
        this.gerenciador = gerenciador;
        this.memoria = memoria;
    }

    public synchronized String conversar(
        String sessao,
        String mensagem
    ) throws Exception {

        if (sessao == null || sessao.isBlank()) {
            throw new IllegalArgumentException(
                "Identificador de conversa inválido."
            );
        }

        if (mensagem == null || mensagem.isBlank()) {
            throw new IllegalArgumentException(
                "A mensagem não pode estar vazia."
            );
        }

        List<Map<String, String>> mensagens =
            new ArrayList<>();

        Map<String, String> sistema = new HashMap<>();

        sistema.put("role", "system");
        sistema.put(
            "content",
            PersonalidadeIsabella.criarInstrucoes()
        );

        mensagens.add(sistema);

        mensagens.addAll(
            memoria.obterHistorico(sessao)
        );

        Map<String, String> usuario = new HashMap<>();

        usuario.put("role", "user");
        usuario.put("content", mensagem);

        mensagens.add(usuario);

        String resposta = gerenciador.gerarResposta(mensagens);

        memoria.adicionarMensagem(
            sessao,
            "user",
            mensagem
        );

        memoria.adicionarMensagem(
            sessao,
            "assistant",
            resposta
        );

        return resposta;
    }
}
