package clinicalstudypb.membroestudo;

import org.springframework.jdbc.core.JdbcTemplate;

import clinicalstudypb.usuario.Perfil;
import clinicalstudypb.usuario.Usuario;

public final class VinculosTeste {

    private VinculosTeste() {
    }

    public static void vincular(
            JdbcTemplate jdbc,
            Long estudoId,
            Usuario... usuarios) {

        for (Usuario usuario : usuarios) {

            Perfil perfil = usuario.getPerfil();

            if (perfil != Perfil.PESQUISADOR
                    && perfil != Perfil.COORDENADOR) {
                continue;
            }

            jdbc.update("""
                    INSERT INTO membro_estudo
                        (usuario_id, estudo_id, papel, ativo)
                    VALUES (?, ?, ?, TRUE)
                    ON CONFLICT (usuario_id, estudo_id, papel)
                    DO UPDATE SET
                        ativo = TRUE,
                        atualizado_em = CURRENT_TIMESTAMP
                    """,
                    usuario.getId(),
                    estudoId,
                    perfil.name());
        }
    }
}