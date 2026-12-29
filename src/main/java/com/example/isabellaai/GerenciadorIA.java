
package com.example.isabellaai;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

public class GerenciadorIA {

    private final List<ProvedorIA> provedores = new ArrayList<>();

    public void adicionarProvedor(ProvedorIA provedor) {
        provedores.add(provedor);
    }

    public String gerarResposta(
        List<Map<String, String>> mensagens
    ) throws Exception {

        List<String> erros = new ArrayList<>();

        for (ProvedorIA provedor : provedores) {

            try {
                System.out.println(
                    "Tentando provedor: " + provedor.nome()
                );

                String resposta = provedor.gerarResposta(mensagens);

                if (resposta != null && !resposta.isBlank()) {
                    System.out.println(
                        "Resposta recebida de: " + provedor.nome()
                    );

                    return resposta;
                }

                erros.add(provedor.nome() + ": resposta vazia");

            } catch (Exception e) {

                erros.add(
                    provedor.nome() + ": " + e.getMessage()
                );
            }
        }

        throw new Exception(
            "Nenhum provedor de IA conseguiu responder. "
            + String.join(" | ", erros)
        );
    }
}
