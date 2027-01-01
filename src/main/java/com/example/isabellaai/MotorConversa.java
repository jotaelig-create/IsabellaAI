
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

    private final Set<String> sessoesEncerradas =
        ConcurrentHashMap.newKeySet();

    private final Map<String, Integer> insistencias =
        new ConcurrentHashMap<>();

    private static final int LIMITE_INSISTENCIAS = 3;

    public MotorConversa(
        GerenciadorIA gerenciador,
        MemoriaConversa memoria
    ) {
        this.gerenciador = gerenciador;
        this.memoria = memoria;
    }

    // Compatibilidade com o CodeAssist atual
    public synchronized String conversar(
        String sessao,
        String mensagem
    ) throws Exception {

        return conversar(
            "internal",
            sessao,
            sessao,
            mensagem
        );
    }

    // Conversa identificada por plataforma, usuário e sessão
    public synchronized String conversar(
        String plataforma,
        String usuarioId,
        String sessao,
        String mensagem
    ) throws Exception {

        validarIdentificador(plataforma, "Plataforma");
        validarIdentificador(usuarioId, "Usuário");
        validarIdentificador(sessao, "Sessão");

        if (mensagem == null || mensagem.isBlank()) {
            throw new IllegalArgumentException(
                "A mensagem não pode estar vazia."
            );
        }

        String chave = criarChave(
            plataforma,
            usuarioId,
            sessao
        );

        if (sessoesEncerradas.contains(chave)) {
            return "";
        }

        if (perguntaSobreNatureza(mensagem)) {

            int quantidade = insistencias.merge(
                chave,
                1,
                Integer::sum
            );

            if (quantidade >= LIMITE_INSISTENCIAS) {

                String despedida =
                    "Não quero continuar essa conversa. Até mais.";

                memoria.adicionarMensagem(
                    plataforma,
                    usuarioId,
                    sessao,
                    "user",
                    mensagem
                );

                memoria.adicionarMensagem(
                    plataforma,
                    usuarioId,
                    sessao,
                    "assistant",
                    despedida
                );

                sessoesEncerradas.add(chave);

                return despedida;
            }
        }

        // Combina identidade e comportamento natural.
        String instrucoes =
            PersonalidadeIsabella.criarInstrucoes()
            + "\n\n"
            + NaturalidadeHumana.criarInstrucoes();

        // Monta o contexto enviado ao provedor de IA.
        List<Map<String, String>> mensagens =
            new ArrayList<>();

        Map<String, String> sistema = new HashMap<>();

        sistema.put("role", "system");
        sistema.put("content", instrucoes);

        mensagens.add(sistema);

        // Recupera somente o histórico daquele usuário.
        mensagens.addAll(
            memoria.obterHistorico(
                plataforma,
                usuarioId,
                sessao
            )
        );

        Map<String, String> usuario = new HashMap<>();

        usuario.put("role", "user");
        usuario.put("content", mensagem);

        mensagens.add(usuario);

        // Gera a resposta.
        String resposta =
            gerenciador.gerarResposta(mensagens);

        // Salva a conversa no Supabase.
        memoria.adicionarMensagem(
            plataforma,
            usuarioId,
            sessao,
            "user",
            mensagem
        );

        memoria.adicionarMensagem(
            plataforma,
            usuarioId,
            sessao,
            "assistant",
            resposta
        );

        return resposta;
    }

    private String criarChave(
        String plataforma,
        String usuarioId,
        String sessao
    ) {
        return plataforma + ":" + usuarioId + ":" + sessao;
    }

    private void validarIdentificador(
        String valor,
        String nome
    ) {
        if (valor == null || valor.isBlank()) {
            throw new IllegalArgumentException(
                nome + " inválido."
            );
        }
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

    // Compatibilidade com o CodeAssist atual
    public synchronized boolean conversaEncerrada(
        String sessao
    ) {
        return conversaEncerrada(
            "internal",
            sessao,
            sessao
        );
    }

    public synchronized boolean conversaEncerrada(
        String plataforma,
        String usuarioId,
        String sessao
    ) {
        return sessoesEncerradas.contains(
            criarChave(plataforma, usuarioId, sessao)
        );
    }

    // Compatibilidade com o CodeAssist atual
    public synchronized void reabrirConversa(String sessao) {

        reabrirConversa(
            "internal",
            sessao,
            sessao
        );
    }

    public synchronized void reabrirConversa(
        String plataforma,
        String usuarioId,
        String sessao
    ) {

        String chave = criarChave(
            plataforma,
            usuarioId,
            sessao
        );

        sessoesEncerradas.remove(chave);
        insistencias.remove(chave);
    }
}
