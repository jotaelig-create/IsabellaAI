
package com.example.isabellaai;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;

public class ControleAudio {

    private Connection conectar() throws SQLException {

        String url = System.getenv("DATABASE_URL");
        String user = System.getenv("DB_USER");
        String password = System.getenv("DB_PASSWORD");

        if (url == null || user == null || password == null) {
            throw new SQLException(
                "Configuração do banco incompleta."
            );
        }

        return DriverManager.getConnection(url, user, password);
    }

    // Reserva um áudio de forma segura.
    // Retorna o número do áudio ou -1 se o limite foi atingido.
    public int reservarAudio(
        String plataforma,
        String usuarioId,
        String sessao
    ) {

        String sql = """
            INSERT INTO public.isabella_audio_usage
            (platform, external_user_id, session_id, audio_count)
            VALUES (?, ?, ?, 1)

            ON CONFLICT (platform, external_user_id, session_id)
            DO UPDATE SET
                audio_count =
                    public.isabella_audio_usage.audio_count + 1,
                updated_at = NOW()

            WHERE public.isabella_audio_usage.audio_count < 3

            RETURNING audio_count
            """;

        try (
            Connection conexao = conectar();
            PreparedStatement comando = conexao.prepareStatement(sql)
        ) {

            comando.setString(1, plataforma);
            comando.setString(2, usuarioId);
            comando.setString(3, sessao);

            try (ResultSet resultado = comando.executeQuery()) {

                if (resultado.next()) {
                    return resultado.getInt("audio_count");
                }

                return -1;
            }

        } catch (SQLException e) {

            throw new RuntimeException(
                "Erro ao reservar áudio.",
                e
            );
        }
    }

    // Devolve a reserva caso a geração do áudio falhe.
    public void cancelarReserva(
        String plataforma,
        String usuarioId,
        String sessao
    ) {

        String sql = """
            UPDATE public.isabella_audio_usage
            SET audio_count = GREATEST(audio_count - 1, 0),
                updated_at = NOW()
            WHERE platform = ?
            AND external_user_id = ?
            AND session_id = ?
            AND audio_count > 0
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
                "Erro ao cancelar reserva de áudio.",
                e
            );
        }
    }
}
