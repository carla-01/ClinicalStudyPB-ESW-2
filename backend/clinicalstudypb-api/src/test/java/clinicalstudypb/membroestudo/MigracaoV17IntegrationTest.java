package clinicalstudypb.membroestudo;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.Statement;
import java.sql.ResultSet;
import java.util.UUID;

import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class MigracaoV17IntegrationTest {

    @Test
    void preservaDadosEVinculosDaRelease2() throws Exception {

        String url = System.getenv("SPRING_DATASOURCE_URL");
        String usuario = System.getenv("SPRING_DATASOURCE_USERNAME");
        String senha = System.getenv("SPRING_DATASOURCE_PASSWORD");

        assertNotNull(url, "Configure SPRING_DATASOURCE_URL");
        assertNotNull(usuario, "Configure SPRING_DATASOURCE_USERNAME");
        assertNotNull(senha, "Configure SPRING_DATASOURCE_PASSWORD");

        String schema = "rf31_" +
                UUID.randomUUID().toString().replace("-", "");

        try (Connection conexao =
                     DriverManager.getConnection(url, usuario, senha);
             Statement sql = conexao.createStatement()) {

            sql.execute("CREATE SCHEMA " + schema);

            try {

                Flyway.configure()
                        .dataSource(url, usuario, senha)
                        .schemas(schema)
                        .defaultSchema(schema)
                        .locations("classpath:db/migration")
                        .target("16")
                        .load()
                        .migrate();

                sql.execute("SET search_path TO " + schema);

                sql.execute("""
                    INSERT INTO usuario
                        (nome, email, perfil, senha_hash)
                    VALUES
                        ('Pesquisador A', 'rf31-pesq-a@test.com',
                         'PESQUISADOR', 'hash-a'),
                        ('Pesquisador B', 'rf31-pesq-b@test.com',
                         'PESQUISADOR', 'hash-b'),
                        ('Coordenador', 'rf31-coord@test.com',
                         'COORDENADOR', 'hash-c'),
                        ('Participante', 'rf31-part@test.com',
                         'PARTICIPANTE', 'hash-p')
                    """);

                sql.execute("""
                    INSERT INTO estudo
                        (titulo, objetivo, responsavel_id,
                         data_inicio, limite_participantes)
                    VALUES
                        ('Estudo RF31 A', 'Teste de migracao',
                         (SELECT id FROM usuario
                          WHERE email = 'rf31-pesq-a@test.com'),
                         CURRENT_DATE, 20),
                        ('Estudo RF31 B', 'Teste de migracao',
                         (SELECT id FROM usuario
                          WHERE email = 'rf31-pesq-b@test.com'),
                         CURRENT_DATE, 20)
                    """);

                sql.execute("""
                    INSERT INTO candidato
                        (estudo_id, nome, email,
                         data_nascimento, status, usuario_id)
                    VALUES
                        ((SELECT id FROM estudo
                          WHERE titulo = 'Estudo RF31 A'),
                         'Participante',
                         'rf31-part@test.com',
                         DATE '1990-01-01',
                         'INCLUIDO',
                         (SELECT id FROM usuario
                          WHERE email = 'rf31-part@test.com'))
                    """);

                long usuariosAntes =
                        contar(sql, "SELECT COUNT(*) FROM usuario");

                long estudosAntes =
                        contar(sql, "SELECT COUNT(*) FROM estudo");

                long candidatosAntes =
                        contar(sql, "SELECT COUNT(*) FROM candidato");

                long visitasAntes =
                        contar(sql, "SELECT COUNT(*) FROM visita");

                long solicitacoesAntes =
                        contar(sql, "SELECT COUNT(*) FROM solicitacao");

                long atividadesAntes =
                        contar(sql, "SELECT COUNT(*) FROM atividade");

                long resultadosAntes =
                        contar(sql, "SELECT COUNT(*) FROM resultado_atividade");

                long coordenadoresAntes = contar(sql, """
                    SELECT COUNT(*) FROM usuario
                    WHERE perfil = 'COORDENADOR'
                    """);

                long participanteId = contar(sql, """
                    SELECT usuario_id FROM candidato
                    WHERE email = 'rf31-part@test.com'
                    """);

                Flyway.configure()
                        .dataSource(url, usuario, senha)
                        .schemas(schema)
                        .defaultSchema(schema)
                        .locations("classpath:db/migration")
                        .target("17")
                        .load()
                        .migrate();

                assertEquals(usuariosAntes,
                        contar(sql, "SELECT COUNT(*) FROM usuario"));

                assertEquals(estudosAntes,
                        contar(sql, "SELECT COUNT(*) FROM estudo"));

                assertEquals(candidatosAntes,
                        contar(sql, "SELECT COUNT(*) FROM candidato"));

                assertEquals(visitasAntes,
                        contar(sql, "SELECT COUNT(*) FROM visita"));

                assertEquals(solicitacoesAntes,
                        contar(sql, "SELECT COUNT(*) FROM solicitacao"));

                assertEquals(atividadesAntes,
                        contar(sql, "SELECT COUNT(*) FROM atividade"));

                assertEquals(resultadosAntes,
                        contar(sql, "SELECT COUNT(*) FROM resultado_atividade"));

                assertEquals(estudosAntes, contar(sql, """
                    SELECT COUNT(*) FROM membro_estudo
                    WHERE papel = 'PESQUISADOR'
                      AND ativo = TRUE
                    """));

                assertEquals(coordenadoresAntes * estudosAntes,
                        contar(sql, """
                    SELECT COUNT(*) FROM membro_estudo
                    WHERE papel = 'COORDENADOR'
                      AND ativo = TRUE
                    """));

                assertEquals(0, contar(sql, """
                    SELECT COUNT(*)
                    FROM estudo e
                    WHERE NOT EXISTS (
                        SELECT 1 FROM membro_estudo m
                        WHERE m.estudo_id = e.id
                          AND m.usuario_id = e.responsavel_id
                          AND m.papel = 'PESQUISADOR'
                          AND m.ativo = TRUE
                    )
                    """));

                assertEquals(0, contar(sql, """
                    SELECT COUNT(*)
                    FROM membro_estudo m
                    JOIN usuario u ON u.id = m.usuario_id
                    WHERE m.papel <> u.perfil
                    """));

                assertEquals(0, contar(sql, """
                    SELECT COUNT(*)
                    FROM usuario u CROSS JOIN estudo e
                    WHERE u.perfil = 'COORDENADOR'
                      AND NOT EXISTS (
                        SELECT 1 FROM membro_estudo m
                        WHERE m.usuario_id = u.id
                          AND m.estudo_id = e.id
                          AND m.papel = 'COORDENADOR'
                          AND m.ativo = TRUE
                      )
                    """));

                assertEquals(participanteId, contar(sql, """
                    SELECT usuario_id FROM candidato
                    WHERE email = 'rf31-part@test.com'
                    """));

                assertEquals(1, contar(sql, """
                    SELECT COUNT(*) FROM usuario
                    WHERE email = 'rf31-part@test.com'
                      AND senha_hash = 'hash-p'
                    """));

                assertEquals(1, contar(sql, """
                    SELECT COUNT(*) FROM flyway_schema_history
                    WHERE version = '17' AND success = TRUE
                    """));

            } finally {
                sql.execute("SET search_path TO public");
                sql.execute("DROP SCHEMA " + schema + " CASCADE");
            }
        }
    }

    private long contar(Statement sql, String consulta)
            throws Exception {

        try (ResultSet resultado = sql.executeQuery(consulta)) {
            assertTrue(resultado.next());
            return resultado.getLong(1);
        }
    }
}
