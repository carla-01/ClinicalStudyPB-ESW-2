package clinicalstudypb.membroestudo;

import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import clinicalstudypb.candidato.CandidatoRepository;
import clinicalstudypb.config.erro.RecursoNaoEncontradoException;
import clinicalstudypb.estudo.EstudoRepository;
import clinicalstudypb.solicitacao.SolicitacaoRepository;
import clinicalstudypb.usuario.Perfil;
import clinicalstudypb.usuario.Usuario;
import clinicalstudypb.usuario.UsuarioRepository;
import clinicalstudypb.visita.VisitaRepository;
// RF31: autorização profissional baseada no vínculo com o estudo.
@Service
public class AutorizacaoEstudoService {

    private final MembroEstudoRepository membros;
    private final UsuarioRepository usuarios;
    private final CandidatoRepository candidatos;
private final VisitaRepository visitas;
private final SolicitacaoRepository solicitacoes;
private final EstudoRepository estudos;

public AutorizacaoEstudoService(
        MembroEstudoRepository membros,
        UsuarioRepository usuarios,
        CandidatoRepository candidatos,
        VisitaRepository visitas,
        SolicitacaoRepository solicitacoes,
        EstudoRepository estudos) {

    this.membros = membros;
    this.usuarios = usuarios;
    this.candidatos = candidatos;
    this.visitas = visitas;
    this.solicitacoes = solicitacoes;
    this.estudos = estudos;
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

    verificarExistenciaEstudo(estudoId);

    if (!podePesquisar(usuarioId, estudoId)) {
        negarAcesso();
    }
}

@Transactional(readOnly = true)
public void exigirCoordenador(
        Long usuarioId,
        Long estudoId) {

    verificarExistenciaEstudo(estudoId);

    if (!podeCoordenar(usuarioId, estudoId)) {
        negarAcesso();
    }
}

@Transactional(readOnly = true)
public void exigirConsulta(
        Long usuarioId,
        Long estudoId) {

    verificarExistenciaEstudo(estudoId);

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

// RF31: autorização de acesso aos candidatos.
@Transactional(readOnly = true)
public void exigirConsultaCandidato(
        Long usuarioId, Long candidatoId) {

    exigirConsulta(
            usuarioId,
            estudoDoCandidato(candidatoId)
    );
}

@Transactional(readOnly = true)
public void exigirCoordenadorCandidato(
        Long usuarioId, Long candidatoId) {

    exigirCoordenador(
            usuarioId,
            estudoDoCandidato(candidatoId)
    );
}

// RF31: autorização de acesso às visitas.
@Transactional(readOnly = true)
public void exigirConsultaVisita(
        Long usuarioId, Long visitaId) {

    exigirConsulta(
            usuarioId,
            estudoDaVisita(visitaId)
    );
}

@Transactional(readOnly = true)
public void exigirCoordenadorVisita(
        Long usuarioId, Long visitaId) {

    exigirCoordenador(
            usuarioId,
            estudoDaVisita(visitaId)
    );
}

// RF31: autorização de acesso às solicitações.
@Transactional(readOnly = true)
public void exigirCoordenadorSolicitacao(
        Long usuarioId, Long solicitacaoId) {

    Long estudoId = solicitacoes
            .buscarEstudoId(solicitacaoId)
            .orElseThrow(() ->
                    new RecursoNaoEncontradoException(
                            "Solicitação não encontrada"
                    )
            );

    exigirCoordenador(usuarioId, estudoId);
}

private Long estudoDoCandidato(Long candidatoId) {

    return candidatos.buscarEstudoId(candidatoId)
            .orElseThrow(() ->
                    new RecursoNaoEncontradoException(
                            "Candidato não encontrado"
                    )
            );
}

private Long estudoDaVisita(Long visitaId) {

    return visitas.buscarEstudoId(visitaId)
            .orElseThrow(() ->
                    new RecursoNaoEncontradoException(
                            "Visita não encontrada"
                    )
            );
}

private void verificarExistenciaEstudo(Long estudoId) {

    if (!estudos.existsById(estudoId)) {
        throw new RecursoNaoEncontradoException(
                "Estudo não encontrado"
        );
    }
}

}