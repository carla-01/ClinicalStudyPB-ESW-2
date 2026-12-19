package clinicalstudypb.membroestudo;

import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import clinicalstudypb.usuario.Perfil;
import clinicalstudypb.usuario.Usuario;
import clinicalstudypb.usuario.UsuarioRepository;

// RF31: autorização profissional baseada no vínculo com o estudo.
@Service
public class AutorizacaoEstudoService {

    private final MembroEstudoRepository membros;
    private final UsuarioRepository usuarios;

    public AutorizacaoEstudoService(
            MembroEstudoRepository membros,
            UsuarioRepository usuarios) {

        this.membros = membros;
        this.usuarios = usuarios;
    }

    @Transactional(readOnly = true)
    public boolean podePesquisar(
            Long usuarioId,
            Long estudoId) {

        return possuiPapel(
                usuarioId,
                estudoId,
                Perfil.PESQUISADOR,
                PapelMembroEstudo.PESQUISADOR
        );
    }

    @Transactional(readOnly = true)
    public boolean podeCoordenar(
            Long usuarioId,
            Long estudoId) {

        return possuiPapel(
                usuarioId,
                estudoId,
                Perfil.COORDENADOR,
                PapelMembroEstudo.COORDENADOR
        );
    }

    @Transactional(readOnly = true)
    public boolean podeConsultar(
            Long usuarioId,
            Long estudoId) {

        Usuario usuario = usuarios
                .findById(usuarioId)
                .filter(Usuario::isAtivo)
                .orElse(null);

        if (usuario == null) {
            return false;
        }

        return switch (usuario.getPerfil()) {

            case ADMINISTRADOR -> true;

            case PESQUISADOR ->
                    membros.existsByUsuarioIdAndEstudoIdAndPapelAndAtivoTrue(
                            usuarioId,
                            estudoId,
                            PapelMembroEstudo.PESQUISADOR
                    );

            case COORDENADOR ->
                    membros.existsByUsuarioIdAndEstudoIdAndPapelAndAtivoTrue(
                            usuarioId,
                            estudoId,
                            PapelMembroEstudo.COORDENADOR
                    );

            case PARTICIPANTE -> false;
        };
    }

    @Transactional(readOnly = true)
    public void exigirPesquisador(
            Long usuarioId,
            Long estudoId) {

        if (!podePesquisar(usuarioId, estudoId)) {
            negarAcesso();
        }
    }

    @Transactional(readOnly = true)
    public void exigirCoordenador(
            Long usuarioId,
            Long estudoId) {

        if (!podeCoordenar(usuarioId, estudoId)) {
            negarAcesso();
        }
    }

    @Transactional(readOnly = true)
    public void exigirConsulta(
            Long usuarioId,
            Long estudoId) {

        if (!podeConsultar(usuarioId, estudoId)) {
            negarAcesso();
        }
    }

    private boolean possuiPapel(
            Long usuarioId,
            Long estudoId,
            Perfil perfil,
            PapelMembroEstudo papel) {

        return usuarios.findById(usuarioId)
                .filter(Usuario::isAtivo)
                .filter(usuario -> usuario.getPerfil() == perfil)
                .map(usuario ->
                        membros.existsByUsuarioIdAndEstudoIdAndPapelAndAtivoTrue(
                                usuarioId,
                                estudoId,
                                papel
                        )
                )
                .orElse(false);
    }

    private static void negarAcesso() {

        throw new AccessDeniedException(
                "O usuário não possui permissão neste estudo"
        );
    }
}