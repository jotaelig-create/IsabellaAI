
package com.example.isabellaai;

import java.util.List;
import java.util.Map;

public interface ProvedorIA {

    String nome();

    String gerarResposta(
        List<Map<String, String>> mensagens
    ) throws Exception;
}
