package clinicalstudypb.membroestudo;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.access.AccessDeniedException;

import clinicalstudypb.candidato.CandidatoRepository;
import clinicalstudypb.estudo.EstudoRepository;
import clinicalstudypb.config.erro.RecursoNaoEncontradoException;
import clinicalstudypb.solicitacao.SolicitacaoRepository;
import clinicalstudypb.usuario.Perfil;
import clinicalstudypb.usuario.Usuario;
import clinicalstudypb.usuario.UsuarioRepository;
import clinicalstudypb.visita.VisitaRepository;

@ExtendWith(MockitoExtension.class)
class AutorizacaoEstudoServiceTest {

    private static final Long USUARIO = 1L;
    private static final Long ESTUDO_A = 10L;
    private static final Long ESTUDO_B = 20L;

    @Mock
    private MembroEstudoRepository membros;

    @Mock
    private UsuarioRepository usuarios;

    @Mock
    private CandidatoRepository candidatos;

    @Mock
    private VisitaRepository visitas;

    @Mock
    private SolicitacaoRepository solicitacoes;

    @Mock
    private EstudoRepository estudos;

    @InjectMocks
    private AutorizacaoEstudoService servico;

    private void configurarUsuario(Perfil perfil, boolean ativo) {
        Usuario usuario = mock(Usuario.class);

        when(usuario.isAtivo()).thenReturn(ativo);

        if (ativo) {
            when(usuario.getPerfil()).thenReturn(perfil);
        }

        when(usuarios.findById(USUARIO))
                .thenReturn(Optional.of(usuario));
    }

    @Test
    void pesquisadorComVinculoAtivoPodeAcessarEstudo() {
        configurarUsuario(Perfil.PESQUISADOR, true);

        when(membros.existsByUsuarioIdAndEstudoIdAndPapelAndAtivoTrue(
                USUARIO, ESTUDO_A, PapelMembroEstudo.PESQUISADOR))
                .thenReturn(true);

        assertTrue(servico.podePesquisar(USUARIO, ESTUDO_A));
    }

    @Test
    void pesquisadorNaoPodeAcessarOutroEstudo() {
        when(estudos.existsById(ESTUDO_B)).thenReturn(true);

        configurarUsuario(Perfil.PESQUISADOR, true);

        when(membros.existsByUsuarioIdAndEstudoIdAndPapelAndAtivoTrue(
                USUARIO, ESTUDO_A, PapelMembroEstudo.PESQUISADOR))
                .thenReturn(true);

        assertTrue(servico.podePesquisar(USUARIO, ESTUDO_A));
        assertFalse(servico.podePesquisar(USUARIO, ESTUDO_B));

        assertThrows(AccessDeniedException.class,
                () -> servico.exigirPesquisador(USUARIO, ESTUDO_B));
    }

    @Test
    void coordenadorComVinculoAtivoPodeAcessarEstudo() {
        configurarUsuario(Perfil.COORDENADOR, true);

        when(membros.existsByUsuarioIdAndEstudoIdAndPapelAndAtivoTrue(
                USUARIO, ESTUDO_A, PapelMembroEstudo.COORDENADOR))
                .thenReturn(true);

        assertTrue(servico.podeCoordenar(USUARIO, ESTUDO_A));
    }

    @Test
    void coordenadorNaoPodeAcessarOutroEstudo() {
        when(estudos.existsById(ESTUDO_B)).thenReturn(true);

        configurarUsuario(Perfil.COORDENADOR, true);

        when(membros.existsByUsuarioIdAndEstudoIdAndPapelAndAtivoTrue(
                USUARIO, ESTUDO_A, PapelMembroEstudo.COORDENADOR))
                .thenReturn(true);

        assertTrue(servico.podeCoordenar(USUARIO, ESTUDO_A));
        assertFalse(servico.podeCoordenar(USUARIO, ESTUDO_B));

        assertThrows(AccessDeniedException.class,
                () -> servico.exigirCoordenador(USUARIO, ESTUDO_B));
    }

    @Test
    void usuarioInativoNaoPossuiAcesso() {
        configurarUsuario(Perfil.PESQUISADOR, false);

        assertFalse(servico.podePesquisar(USUARIO, ESTUDO_A));
        assertFalse(servico.podeConsultar(USUARIO, ESTUDO_A));

        verifyNoInteractions(membros);
    }

    @Test
    void usuarioInexistenteNaoPossuiAcesso() {
        when(usuarios.findById(USUARIO))
                .thenReturn(Optional.empty());

        assertFalse(servico.podeConsultar(USUARIO, ESTUDO_A));
    }

    @Test
    void ausenciaDeVinculoAtivoImpedeAcesso() {
        when(estudos.existsById(ESTUDO_A)).thenReturn(true);

        configurarUsuario(Perfil.PESQUISADOR, true);

        when(membros.existsByUsuarioIdAndEstudoIdAndPapelAndAtivoTrue(
                USUARIO, ESTUDO_A, PapelMembroEstudo.PESQUISADOR))
                .thenReturn(false);

        assertFalse(servico.podePesquisar(USUARIO, ESTUDO_A));

        assertThrows(AccessDeniedException.class,
                () -> servico.exigirConsulta(USUARIO, ESTUDO_A));
    }

    @Test
    void administradorPodeConsultarEstudos() {
        configurarUsuario(Perfil.ADMINISTRADOR, true);

        assertTrue(servico.podeConsultar(USUARIO, ESTUDO_A));
        assertTrue(servico.podeConsultar(USUARIO, ESTUDO_B));

        verifyNoInteractions(membros);
    }

    @Test
    void participanteNaoPossuiAcessoProfissional() {
        configurarUsuario(Perfil.PARTICIPANTE, true);

        assertFalse(servico.podeConsultar(USUARIO, ESTUDO_A));
        assertFalse(servico.podePesquisar(USUARIO, ESTUDO_A));
        assertFalse(servico.podeCoordenar(USUARIO, ESTUDO_A));
    }

    @Test
    void pesquisadorNaoPodeExecutarOperacaoDeCoordenador() {
        when(estudos.existsById(ESTUDO_A)).thenReturn(true);

        configurarUsuario(Perfil.PESQUISADOR, true);

        assertThrows(AccessDeniedException.class,
                () -> servico.exigirCoordenador(USUARIO, ESTUDO_A));
    }

    @Test
    void coordenadorNaoPodeExecutarOperacaoDePesquisador() {
        when(estudos.existsById(ESTUDO_A)).thenReturn(true);

        configurarUsuario(Perfil.COORDENADOR, true);

        assertThrows(AccessDeniedException.class,
                () -> servico.exigirPesquisador(USUARIO, ESTUDO_A));
    }

    @Test
    void candidatoDeOutroEstudoDeveSerBloqueado() {
        when(estudos.existsById(ESTUDO_B)).thenReturn(true);

        configurarUsuario(Perfil.COORDENADOR, true);

        when(candidatos.buscarEstudoId(50L))
                .thenReturn(Optional.of(ESTUDO_B));

        assertThrows(AccessDeniedException.class,
                () -> servico.exigirCoordenadorCandidato(USUARIO, 50L));
    }

    @Test
    void visitaDeOutroEstudoDeveSerBloqueada() {
        when(estudos.existsById(ESTUDO_B)).thenReturn(true);

        configurarUsuario(Perfil.COORDENADOR, true);

        when(visitas.buscarEstudoId(60L))
                .thenReturn(Optional.of(ESTUDO_B));

        assertThrows(AccessDeniedException.class,
                () -> servico.exigirCoordenadorVisita(USUARIO, 60L));
    }

    @Test
    void solicitacaoDeOutroEstudoDeveSerBloqueada() {
        when(estudos.existsById(ESTUDO_B)).thenReturn(true);

        configurarUsuario(Perfil.COORDENADOR, true);

        when(solicitacoes.buscarEstudoId(70L))
                .thenReturn(Optional.of(ESTUDO_B));

        assertThrows(AccessDeniedException.class,
                () -> servico.exigirCoordenadorSolicitacao(USUARIO, 70L));
    }

    @Test
    void candidatoInexistenteDeveRetornarErro() {
        when(candidatos.buscarEstudoId(99L))
                .thenReturn(Optional.empty());

        assertThrows(RecursoNaoEncontradoException.class,
                () -> servico.exigirCoordenadorCandidato(USUARIO, 99L));
    }

    @Test
    void visitaInexistenteDeveRetornarErro() {
        when(visitas.buscarEstudoId(99L))
                .thenReturn(Optional.empty());

        assertThrows(RecursoNaoEncontradoException.class,
                () -> servico.exigirCoordenadorVisita(USUARIO, 99L));
    }

    @Test
    void solicitacaoInexistenteDeveRetornarErro() {
        when(solicitacoes.buscarEstudoId(99L))
                .thenReturn(Optional.empty());

        assertThrows(RecursoNaoEncontradoException.class,
                () -> servico.exigirCoordenadorSolicitacao(USUARIO, 99L));
    }

    @Test
    void estudoInexistenteNaConsultaRetorna404() {
        when(estudos.existsById(99L)).thenReturn(false);

        assertThrows(
                RecursoNaoEncontradoException.class,
                () -> servico.exigirConsulta(USUARIO, 99L)
        );

        verifyNoInteractions(membros);
    }

    @Test
    void estudoInexistenteNaPesquisaRetorna404() {
        when(estudos.existsById(99L)).thenReturn(false);

        assertThrows(
                RecursoNaoEncontradoException.class,
                () -> servico.exigirPesquisador(USUARIO, 99L)
        );

        verifyNoInteractions(membros);
    }

    @Test
    void estudoInexistenteNaCoordenacaoRetorna404() {
        when(estudos.existsById(99L)).thenReturn(false);

        assertThrows(
                RecursoNaoEncontradoException.class,
                () -> servico.exigirCoordenador(USUARIO, 99L)
        );

        verifyNoInteractions(membros);
    }

}
