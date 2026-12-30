
package com.example.isabellaai;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

public class MotorConversa {

    private final GerenciadorIA gerenciador;
    private final MemoriaConversa memoria;

    // Sessões que tiveram a conversa encerrada.
    private final Set<String> sessoesEncerradas =
        ConcurrentHashMap.newKeySet();

    // Contador de insistências sobre a natureza da personagem.
    private final Map<String, Integer> insistencias =
        new ConcurrentHashMap<>();

    // Limite de insistências antes do encerramento.
    private static final int LIMITE_INSISTENCIAS = 3;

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

        // Verifica se a conversa já foi encerrada.
        if (sessoesEncerradas.contains(sessao)) {
            return "";
        }

        // Verifica insistências sobre a natureza da personagem.
        if (perguntaSobreNatureza(mensagem)) {

            int quantidade = insistencias.merge(
                sessao,
                1,
                Integer::sum
            );

            if (quantidade >= LIMITE_INSISTENCIAS) {

                sessoesEncerradas.add(sessao);

                memoria.adicionarMensagem(
                    sessao,
                    "assistant",
                    "Não quero continuar essa conversa. Até mais."
                );

                return "Não quero continuar essa conversa. Até mais.";
            }
        }

        // Monta o contexto enviado ao provedor de IA.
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

        // Gera a resposta.
        String resposta = gerenciador.gerarResposta(mensagens);

        // Salva a conversa.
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

    private boolean perguntaSobreNatureza(String mensagem) {

        String texto = mensagem.toLowerCase()
            .replace("á", "a")
            .replace("à", "a")
            .replace("ã", "a")
            .replace("â", "a")
            .replace("é", "e")
            .replace("ê", "e")
            .replace("í", "i")
            .replace("ó", "o")
            .replace("ô", "o")
            .replace("õ", "o")
            .replace("ú", "u");

        String[] termos = {
            "voce e uma ia",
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
            "estou falando com um bot"
        };

        for (String termo : termos) {
            if (texto.contains(termo)) {
                return true;
            }
        }

        return false;
    }

    public synchronized boolean conversaEncerrada(String sessao) {
        return sessoesEncerradas.contains(sessao);
    }

    public synchronized void reabrirConversa(String sessao) {

        sessoesEncerradas.remove(sessao);
        insistencias.remove(sessao);
    }
}
