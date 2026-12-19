package clinicalstudypb.membroestudo;

import java.util.List;
import java.util.Objects;
import java.util.Optional;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import clinicalstudypb.config.erro.RecursoNaoEncontradoException;
import clinicalstudypb.config.erro.RegraNegocioException;
import clinicalstudypb.estudo.Estudo;
import clinicalstudypb.estudo.EstudoRepository;
import clinicalstudypb.usuario.Usuario;
import clinicalstudypb.usuario.UsuarioRepository;

@Service
public class MembroEstudoService {

    private final MembroEstudoRepository membroRepository;
    private final UsuarioRepository usuarioRepository;
    private final EstudoRepository estudoRepository;

    public MembroEstudoService(
            MembroEstudoRepository membroRepository,
            UsuarioRepository usuarioRepository,
            EstudoRepository estudoRepository) {

        this.membroRepository = membroRepository;
        this.usuarioRepository = usuarioRepository;
        this.estudoRepository = estudoRepository;
    }

    // Lista todos os vínculos de um estudo.
    @Transactional(readOnly = true)
    public List<MembroEstudoResponse> listarPorEstudo(
            Long estudoId) {

        buscarEstudo(estudoId);

        return membroRepository.findAllByEstudoId(estudoId)
                .stream()
                .map(MembroEstudoResponse::de)
                .toList();
    }

    // Lista os vínculos ativos de um usuário.
    @Transactional(readOnly = true)
    public List<MembroEstudoResponse> listarPorUsuario(
            Long usuarioId) {

        return membroRepository
                .findAllByUsuarioIdAndAtivoTrue(usuarioId)
                .stream()
                .map(MembroEstudoResponse::de)
                .toList();
    }

    // Cria um vínculo ou reativa um vínculo anteriormente desativado.
    @Transactional
    public MembroEstudoResponse criar(
            Long estudoId,
            MembroEstudoRequest request) {

        // Serializa alterações de vínculos do mesmo estudo.
        Estudo estudo = buscarEstudoParaAtualizar(estudoId);

        Usuario usuario = buscarUsuario(request.usuarioId());

        validarUsuario(usuario, request.papel());

        Optional<MembroEstudo> existente =
                membroRepository.findByUsuarioIdAndEstudoIdAndPapel(
                        usuario.getId(),
                        estudo.getId(),
                        request.papel()
                );

        if (existente.isPresent()) {

            MembroEstudo membro = existente.get();

            if (membro.isAtivo()) {
                throw new RegraNegocioException(
                        "VINCULO_JA_EXISTENTE",
                        "O usuário já possui esse vínculo ativo no estudo.",
                        HttpStatus.CONFLICT
                );
            }

            membro.reativar();

            return MembroEstudoResponse.de(
                    membroRepository.saveAndFlush(membro)
            );
        }

        MembroEstudo membro = new MembroEstudo(
                usuario,
                estudo,
                request.papel()
        );

        return MembroEstudoResponse.de(
                membroRepository.saveAndFlush(membro)
        );
    }

    // Desativa um vínculo sem excluir seu histórico.
    @Transactional
    public void remover(Long estudoId, Long membroId) {

        Estudo estudo = buscarEstudoParaAtualizar(estudoId);

        MembroEstudo membro = membroRepository
                .findByIdAndEstudoId(membroId, estudoId)
                .orElseThrow(() ->
                        new RecursoNaoEncontradoException(
                                "Vínculo não encontrado neste estudo."
                        )
                );

        // O responsável atual deve manter seu vínculo de pesquisador.
        if (membro.getPapel() == PapelMembroEstudo.PESQUISADOR
                && Objects.equals(
                        estudo.getResponsavel().getId(),
                        membro.getUsuario().getId())) {

            throw new RegraNegocioException(
                    "VINCULO_RESPONSAVEL",
                    "Não é possível remover o vínculo do responsável atual pelo estudo.",
                    HttpStatus.CONFLICT
            );
        }

        if (membro.isAtivo()) {
            membro.desativar();
            membroRepository.save(membro);
        }
    }

    // Verifica se existe um vínculo ativo com o estudo.
    @Transactional(readOnly = true)
    public boolean possuiVinculoAtivo(
            Long usuarioId,
            Long estudoId) {

        return membroRepository
                .existsByUsuarioIdAndEstudoIdAndAtivoTrue(
                        usuarioId,
                        estudoId
                );
    }

    // Verifica se existe um vínculo ativo com determinado papel.
    @Transactional(readOnly = true)
    public boolean possuiPapelAtivo(
            Long usuarioId,
            Long estudoId,
            PapelMembroEstudo papel) {

        return membroRepository
                .existsByUsuarioIdAndEstudoIdAndPapelAndAtivoTrue(
                        usuarioId,
                        estudoId,
                        papel
                );
    }

    private Estudo buscarEstudo(Long estudoId) {

        return estudoRepository.findById(estudoId)
                .orElseThrow(() ->
                        new RecursoNaoEncontradoException(
                                "Estudo não encontrado."
                        )
                );
    }

    private Estudo buscarEstudoParaAtualizar(Long estudoId) {

        return estudoRepository.buscarParaAtualizar(estudoId)
                .orElseThrow(() ->
                        new RecursoNaoEncontradoException(
                                "Estudo não encontrado."
                        )
                );
    }

    private Usuario buscarUsuario(Long usuarioId) {

        return usuarioRepository.findById(usuarioId)
                .orElseThrow(() ->
                        new RecursoNaoEncontradoException(
                                "Usuário não encontrado."
                        )
                );
    }

    private void validarUsuario(
            Usuario usuario,
            PapelMembroEstudo papel) {

        if (!usuario.isAtivo()) {

            throw new RegraNegocioException(
                    "USUARIO_INATIVO",
                    "Não é possível vincular um usuário inativo.",
                    HttpStatus.UNPROCESSABLE_ENTITY
            );
        }

        if (papel == null
                || usuario.getPerfil() == null
                || !usuario.getPerfil().name().equals(papel.name())) {

            throw new RegraNegocioException(
                    "PERFIL_INCOMPATIVEL",
                    "O papel do vínculo deve ser compatível com o perfil do usuário.",
                    HttpStatus.UNPROCESSABLE_ENTITY
            );
        }
    }



    // RF31: garante o vínculo ativo do responsável pelo estudo.
    @Transactional
    public void garantirVinculoResponsavel(Estudo estudo) {

        Usuario responsavel = estudo.getResponsavel();

        validarUsuario(
                responsavel,
                PapelMembroEstudo.PESQUISADOR
        );

        MembroEstudo membro = membroRepository
                .findByUsuarioIdAndEstudoIdAndPapel(
                        responsavel.getId(),
                        estudo.getId(),
                        PapelMembroEstudo.PESQUISADOR
                )
                .orElseGet(() ->
                        new MembroEstudo(
                                responsavel,
                                estudo,
                                PapelMembroEstudo.PESQUISADOR
                        )
                );

        membro.reativar();

        membroRepository.save(membro);
    }


}