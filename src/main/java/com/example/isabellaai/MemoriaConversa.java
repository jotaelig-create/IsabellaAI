
package com.example.isabellaai;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

public class MemoriaConversa {

    private final Map<String, List<Map<String, String>>> conversas =
        new ConcurrentHashMap<>();

    public synchronized List<Map<String, String>> obterHistorico(
        String sessao
    ) {

        List<Map<String, String>> historico =
            conversas.get(sessao);

        if (historico == null) {
            return new ArrayList<>();
        }

        return new ArrayList<>(historico);
    }

    public synchronized void adicionarMensagem(
        String sessao,
        String papel,
        String conteudo
    ) {

        List<Map<String, String>> historico =
            conversas.computeIfAbsent(
                sessao,
                chave -> new ArrayList<>()
            );

        Map<String, String> mensagem = new HashMap<>();

        mensagem.put("role", papel);
        mensagem.put("content", conteudo);

        historico.add(mensagem);

        while (historico.size() > 20) {
            historico.remove(0);
        }
    }

    public synchronized void limparHistorico(String sessao) {
        conversas.remove(sessao);
    }
}
