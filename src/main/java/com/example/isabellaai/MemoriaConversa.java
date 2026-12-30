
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

    private static final String DATABASE_URL =
        System.getenv("DATABASE_URL");

    private static final String DB_USER =
        System.getenv("DB_USER");

    private static final String DB_PASSWORD =
        System.getenv("DB_PASSWORD");

    private Connection conectar() throws SQLException {

        if (DATABASE_URL == null || DATABASE_URL.isBlank()) {
            throw new SQLException("DATABASE_URL não configurada.");
        }

        if (DB_USER == null || DB_USER.isBlank()) {
            throw new SQLException("DB_USER não configurado.");
        }

        if (DB_PASSWORD == null || DB_PASSWORD.isBlank()) {
            throw new SQLException("DB_PASSWORD não configurada.");
        }

        return DriverManager.getConnection(
            DATABASE_URL,
            DB_USER,
            DB_PASSWORD
        );
    }

    public synchronized List<Map<String, String>> obterHistorico(
        String sessao
    ) {

        List<Map<String, String>> historico = new ArrayList<>();

        String sql = """
            SELECT role, content
            FROM public.isabella_messages
            WHERE platform = ?
            AND session_id = ?
            ORDER BY created_at DESC, id DESC
            LIMIT 20
            """;

        try (
            Connection conexao = conectar();
            PreparedStatement comando = conexao.prepareStatement(sql)
        ) {

            comando.setString(1, "internal");
            comando.setString(2, sessao);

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

    public synchronized void adicionarMensagem(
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
            AND session_id = ?
            AND id NOT IN (
                SELECT id
                FROM public.isabella_messages
                WHERE platform = ?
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

                    comando.setString(1, "internal");
                    comando.setString(2, sessao);
                    comando.setString(3, sessao);
                    comando.setString(4, papel);
                    comando.setString(5, conteudo);

                    comando.executeUpdate();
                }

                try (PreparedStatement comando =
                    conexao.prepareStatement(limitar)) {

                    comando.setString(1, "internal");
                    comando.setString(2, sessao);
                    comando.setString(3, "internal");
                    comando.setString(4, sessao);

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

    public synchronized void limparHistorico(String sessao) {

        String sql = """
            DELETE FROM public.isabella_messages
            WHERE platform = ?
            AND session_id = ?
            """;

        try (
            Connection conexao = conectar();
            PreparedStatement comando = conexao.prepareStatement(sql)
        ) {

            comando.setString(1, "internal");
            comando.setString(2, sessao);

            comando.executeUpdate();

        } catch (SQLException e) {

            throw new RuntimeException(
                "Erro ao limpar histórico no Supabase.",
                e
            );
        }
    }
}
