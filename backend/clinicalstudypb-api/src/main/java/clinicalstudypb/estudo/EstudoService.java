package clinicalstudypb.estudo;

import java.util.EnumMap;
import java.util.Map;
import java.util.Set;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import clinicalstudypb.config.erro.RecursoNaoEncontradoException;
import clinicalstudypb.config.erro.RegraNegocioException;
import clinicalstudypb.config.erro.ValidacaoException;
import clinicalstudypb.estudo.dto.EstudoEstadoRequest;
import clinicalstudypb.estudo.dto.EstudoRequest;
import clinicalstudypb.membroestudo.MembroEstudoService;
import clinicalstudypb.membroestudo.PapelMembroEstudo;
import clinicalstudypb.usuario.Perfil;
import clinicalstudypb.usuario.Usuario;
import clinicalstudypb.usuario.UsuarioRepository;

// RF04: regras de cadastro e edição de estudos.
// RF31: sincronização dos vínculos do responsável.
@Service
public class EstudoService {

    private static final Map<EstadoEstudo, Set<EstadoEstudo>>
            TRANSICOES = transicoesValidas();

    private final EstudoRepository repositorio;
    private final UsuarioRepository usuarios;
    private final MembroEstudoService membros;

    public EstudoService(
            EstudoRepository repositorio,
            UsuarioRepository usuarios,
            MembroEstudoService membros) {

        this.repositorio = repositorio;
        this.usuarios = usuarios;
        this.membros = membros;
    }

    @Transactional(readOnly = true)
    public Page<Estudo> listar(
            EstadoEstudo estado,
            String busca,
            Pageable paginacao) {

        return repositorio.findAll(
                EstudoFiltros.comFiltros(estado, busca),
                paginacao
        );
    }
    // RF31: listagem restrita aos vínculos do usuário.
    @Transactional(readOnly = true)
    public Page<Estudo> listar(
            EstadoEstudo estado,
            String busca,
            Pageable paginacao,
            Long usuarioId) {

        Usuario usuario = usuarios.findById(usuarioId)
                .filter(Usuario::isAtivo)
                .orElseThrow(() ->
                        new AccessDeniedException(
                                "Usuário sem permissão"
                        )
                );

        Specification<Estudo> filtros =
                EstudoFiltros.comFiltros(estado, busca);

        switch (usuario.getPerfil()) {

            case ADMINISTRADOR:
                break;

            case PESQUISADOR:
                filtros = filtros.and(
                        EstudoFiltros.comVinculoAtivo(
                                usuarioId,
                                PapelMembroEstudo.PESQUISADOR
                        )
                );
                break;

            case COORDENADOR:
                filtros = filtros.and(
                        EstudoFiltros.comVinculoAtivo(
                                usuarioId,
                                PapelMembroEstudo.COORDENADOR
                        )
                );
                break;

            default:
                throw new AccessDeniedException(
                        "Usuário sem permissão para consultar estudos"
                );
        }

        return repositorio.findAll(filtros, paginacao);
    }
    @Transactional(readOnly = true)
    public Estudo buscar(Long id) {

        return repositorio.findById(id)
                .orElseThrow(() ->
                        new RecursoNaoEncontradoException(
                                "Estudo não encontrado"
                        )
                );
    }

    // O estudo sempre nasce no estado PLANEJAMENTO.
    // RF31: cria automaticamente o vínculo do responsável.
    @Transactional
    public Estudo criar(EstudoRequest dados) {

        validarPeriodo(dados);
        validarLimite(dados);

        Usuario responsavel =
                buscarResponsavel(dados.responsavelId());

        Estudo estudo = new Estudo(
                dados.titulo().trim(),
                dados.objetivo().trim(),
                responsavel,
                dados.dataInicio(),
                dados.dataFim(),
                dados.limiteParticipantes()
        );

        Estudo salvo = repositorio.save(estudo);

        membros.garantirVinculoResponsavel(salvo);

        return salvo;
    }

    // Edita os dados sem mudar o estado.
    // RF31: sincroniza o vínculo do responsável.
    @Transactional
    public Estudo atualizar(Long id, EstudoRequest dados) {

        Estudo estudo = repositorio.buscarParaAtualizar(id)
                .orElseThrow(() ->
                        new RecursoNaoEncontradoException(
                                "Estudo não encontrado"
                        )
                );

        if (estudo.isEncerrado()) {

            throw new RegraNegocioException(
                    "ESTUDO_ENCERRADO",
                    "Estudo encerrado não pode ser editado",
                    HttpStatus.CONFLICT
            );
        }

        validarPeriodo(dados);
        validarLimite(dados);

        Usuario responsavel =
                buscarResponsavel(dados.responsavelId());

        estudo.atualizarDados(
                dados.titulo().trim(),
                dados.objetivo().trim(),
                responsavel,
                dados.dataInicio(),
                dados.dataFim(),
                dados.limiteParticipantes()
        );

        membros.garantirVinculoResponsavel(estudo);

        return estudo;
    }

    @Transactional
    public Estudo alterarEstado(
            Long id,
            EstudoEstadoRequest dados) {

        Estudo estudo = buscar(id);

        EstadoEstudo atual = estudo.getEstado();
        EstadoEstudo novo = dados.estado();

        if (!TRANSICOES
                .getOrDefault(atual, Set.of())
                .contains(novo)) {

            throw new RegraNegocioException(
                    "TRANSICAO_ESTADO_INVALIDA",
                    "Transição de estado inválida: %s -> %s"
                            .formatted(atual, novo),
                    HttpStatus.CONFLICT
            );
        }

        estudo.alterarEstado(novo);

        return estudo;
    }

    private static Map<EstadoEstudo, Set<EstadoEstudo>>
            transicoesValidas() {

        Map<EstadoEstudo, Set<EstadoEstudo>> transicoes =
                new EnumMap<>(EstadoEstudo.class);

        transicoes.put(
                EstadoEstudo.PLANEJAMENTO,
                Set.of(EstadoEstudo.RECRUTAMENTO)
        );

        transicoes.put(
                EstadoEstudo.RECRUTAMENTO,
                Set.of(
                        EstadoEstudo.PLANEJAMENTO,
                        EstadoEstudo.EXECUCAO
                )
        );

        transicoes.put(
                EstadoEstudo.EXECUCAO,
                Set.of(EstadoEstudo.ENCERRADO)
        );

        transicoes.put(
                EstadoEstudo.ENCERRADO,
                Set.of()
        );

        return Map.copyOf(transicoes);
    }

    private static void validarPeriodo(EstudoRequest dados) {

        if (dados.dataFim() != null
                && dados.dataFim().isBefore(dados.dataInicio())) {

            throw new ValidacaoException(
                    "dataFim",
                    "A data de término não pode ser anterior à data de início"
            );
        }
    }

    private static void validarLimite(EstudoRequest dados) {

        if (dados.limiteParticipantes() == null
                || dados.limiteParticipantes() <= 0) {

            throw new ValidacaoException(
                    "limiteParticipantes",
                    "O limite de participantes deve ser maior que zero"
            );
        }
    }

    // O responsável precisa ser um pesquisador ativo.
    private Usuario buscarResponsavel(Long responsavelId) {

        Usuario responsavel = usuarios.findById(responsavelId)
                .orElseThrow(() ->
                        new ValidacaoException(
                                "responsavelId",
                                "Responsável não encontrado"
                        )
                );

        if (responsavel.getPerfil() != Perfil.PESQUISADOR
                || !responsavel.isAtivo()) {

            throw new ValidacaoException(
                    "responsavelId",
                    "O responsável deve ser um pesquisador ativo"
            );
        }

        return responsavel;
    }
}