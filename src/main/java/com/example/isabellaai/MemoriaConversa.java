
package com.example.isabellaai;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class MemoriaConversa {

    private Connection conectar() throws SQLException {

        String databaseUrl = System.getenv("DATABASE_URL");
        String dbUser = System.getenv("DB_USER");
        String dbPassword = System.getenv("DB_PASSWORD");

        if (databaseUrl == null || databaseUrl.isBlank()) {
            throw new SQLException("DATABASE_URL não configurada.");
        }

        if (dbUser == null || dbUser.isBlank()) {
            throw new SQLException("DB_USER não configurado.");
        }

        if (dbPassword == null || dbPassword.isBlank()) {
            throw new SQLException("DB_PASSWORD não configurada.");
        }

        return DriverManager.getConnection(
            databaseUrl,
            dbUser,
            dbPassword
        );
    }

    // Compatibilidade com o CodeAssist atual
    public synchronized List<Map<String, String>> obterHistorico(
        String sessao
    ) {
        return obterHistorico("internal", sessao, sessao);
    }

    // Recupera histórico por plataforma, usuário e sessão
    public synchronized List<Map<String, String>> obterHistorico(
        String plataforma,
        String usuarioId,
        String sessao
    ) {

        List<Map<String, String>> historico = new ArrayList<>();

        String sql = """
            SELECT role, content
            FROM public.isabella_messages
            WHERE platform = ?
            AND external_user_id = ?
            AND session_id = ?
            ORDER BY created_at DESC, id DESC
            LIMIT 20
            """;

        try (
            Connection conexao = conectar();
            PreparedStatement comando = conexao.prepareStatement(sql)
        ) {

            comando.setString(1, plataforma);
            comando.setString(2, usuarioId);
            comando.setString(3, sessao);

            try (ResultSet resultado = comando.executeQuery()) {

                while (resultado.next()) {

                    Map<String, String> mensagem = new HashMap<>();

                    mensagem.put("role", resultado.getString("role"));
                    mensagem.put("content", resultado.getString("content"));

                    historico.add(0, mensagem);
                }
            }

        } catch (SQLException e) {

            throw new RuntimeException(
                "Erro ao recuperar histórico do Supabase.",
                e
            );
        }

        return historico;
    }

    // Compatibilidade com o CodeAssist atual
    public synchronized void adicionarMensagem(
        String sessao,
        String papel,
        String conteudo
    ) {
        adicionarMensagem(
            "internal",
            sessao,
            sessao,
            papel,
            conteudo
        );
    }

    // Salva mensagem identificando plataforma, usuário e sessão
    public synchronized void adicionarMensagem(
        String plataforma,
        String usuarioId,
        String sessao,
        String papel,
        String conteudo
    ) {

        String inserir = """
            INSERT INTO public.isabella_messages
            (platform, external_user_id, session_id, role, content)
            VALUES (?, ?, ?, ?, ?)
            """;

        String limitar = """
            DELETE FROM public.isabella_messages
            WHERE platform = ?
            AND external_user_id = ?
            AND session_id = ?
            AND id NOT IN (
                SELECT id
                FROM public.isabella_messages
                WHERE platform = ?
                AND external_user_id = ?
                AND session_id = ?
                ORDER BY created_at DESC, id DESC
                LIMIT 20
            )
            """;

        try (Connection conexao = conectar()) {

            conexao.setAutoCommit(false);

            try {

                try (PreparedStatement comando =
                    conexao.prepareStatement(inserir)) {

                    comando.setString(1, plataforma);
                    comando.setString(2, usuarioId);
                    comando.setString(3, sessao);
                    comando.setString(4, papel);
                    comando.setString(5, conteudo);

                    comando.executeUpdate();
                }

                try (PreparedStatement comando =
                    conexao.prepareStatement(limitar)) {

                    comando.setString(1, plataforma);
                    comando.setString(2, usuarioId);
                    comando.setString(3, sessao);
                    comando.setString(4, plataforma);
                    comando.setString(5, usuarioId);
                    comando.setString(6, sessao);

                    comando.executeUpdate();
                }

                conexao.commit();

            } catch (SQLException e) {

                conexao.rollback();
                throw e;
            }

        } catch (SQLException e) {

            throw new RuntimeException(
                "Erro ao salvar mensagem no Supabase.",
                e
            );
        }
    }

    // Compatibilidade com o CodeAssist atual
    public synchronized void limparHistorico(String sessao) {
        limparHistorico("internal", sessao, sessao);
    }

    // Limpa somente a sessão especificada daquele usuário e plataforma
    public synchronized void limparHistorico(
        String plataforma,
        String usuarioId,
        String sessao
    ) {

        String sql = """
            DELETE FROM public.isabella_messages
            WHERE platform = ?
            AND external_user_id = ?
            AND session_id = ?
            """;

        try (
            Connection conexao = conectar();
            PreparedStatement comando = conexao.prepareStatement(sql)
        ) {

            comando.setString(1, plataforma);
            comando.setString(2, usuarioId);
            comando.setString(3, sessao);

            comando.executeUpdate();

        } catch (SQLException e) {

            throw new RuntimeException(
                "Erro ao limpar histórico no Supabase.",
                e
            );
        }
    }
}
