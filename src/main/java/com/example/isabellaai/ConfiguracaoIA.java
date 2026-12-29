
package com.example.isabellaai;

public class ConfiguracaoIA {

    public static GerenciadorIA criarGerenciador() {

        GerenciadorIA gerenciador = new GerenciadorIA();

        String groqKey = System.getenv("GROQ_API_KEY");
        String openRouterKey = System.getenv("OPENROUTER_API_KEY");

        String groqModel = System.getenv().getOrDefault(
            "GROQ_MODEL",
            "llama-3.3-70b-versatile"
        );

        String openRouterModel = System.getenv().getOrDefault(
            "OPENROUTER_MODEL",
            "openrouter/free"
        );

        if (groqKey != null && !groqKey.isBlank()) {

            gerenciador.adicionarProvedor(
                new ProvedorCompativel(
                    "Groq",
                    "https://api.groq.com/openai/v1",
                    groqModel,
                    groqKey
                )
            );
        }

        if (openRouterKey != null && !openRouterKey.isBlank()) {

            gerenciador.adicionarProvedor(
                new ProvedorCompativel(
                    "OpenRouter",
                    "https://openrouter.ai/api/v1",
                    openRouterModel,
                    openRouterKey
                )
            );
        }

        return gerenciador;
    }
}
