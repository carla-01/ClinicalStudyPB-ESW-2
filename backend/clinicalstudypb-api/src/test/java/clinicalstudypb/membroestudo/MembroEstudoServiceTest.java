package clinicalstudypb.membroestudo;

import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import clinicalstudypb.config.erro.RecursoNaoEncontradoException;
import clinicalstudypb.config.erro.RegraNegocioException;
import clinicalstudypb.estudo.Estudo;
import clinicalstudypb.estudo.EstudoRepository;
import clinicalstudypb.usuario.Perfil;
import clinicalstudypb.usuario.Usuario;
import clinicalstudypb.usuario.UsuarioRepository;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;
import static org.mockito.ArgumentMatchers.any;

@ExtendWith(MockitoExtension.class)
class MembroEstudoServiceTest {

    @Mock
    private MembroEstudoRepository membros;

    @Mock
    private UsuarioRepository usuarios;

    @Mock
    private EstudoRepository estudos;

    @InjectMocks
    private MembroEstudoService servico;

    private static final Long USUARIO_ID = 1L;
    private static final Long ESTUDO_ID = 10L;

    private Usuario usuario(Perfil perfil, boolean ativo) {
        Usuario usuario = mock(Usuario.class);

        lenient().when(usuario.getId()).thenReturn(USUARIO_ID);
        lenient().when(usuario.getPerfil()).thenReturn(perfil);
        lenient().when(usuario.isAtivo()).thenReturn(ativo);
        lenient().when(usuario.getNome()).thenReturn("Usuario RF31");

        return usuario;
    }

    private Estudo estudo() {
        Estudo estudo = mock(Estudo.class);

        lenient().when(estudo.getId()).thenReturn(ESTUDO_ID);
        lenient().when(estudo.getTitulo()).thenReturn("Estudo RF31");

        return estudo;
    }

    private void prepararCriacao(Usuario usuario, Estudo estudo) {
        when(estudos.buscarParaAtualizar(ESTUDO_ID))
                .thenReturn(Optional.of(estudo));

        when(usuarios.findById(USUARIO_ID))
                .thenReturn(Optional.of(usuario));
    }

    @Test
    void criaVinculoDePesquisador() {
        Usuario usuario = usuario(Perfil.PESQUISADOR, true);
        Estudo estudo = estudo();

        prepararCriacao(usuario, estudo);

        when(membros.saveAndFlush(any(MembroEstudo.class)))
                .thenAnswer(invocacao -> invocacao.getArgument(0));

        MembroEstudoResponse resposta = servico.criar(
                ESTUDO_ID,
                new MembroEstudoRequest(
                        USUARIO_ID,
                        PapelMembroEstudo.PESQUISADOR
                )
        );

        assertTrue(resposta.ativo());
        assertEquals(USUARIO_ID, resposta.usuarioId());
        assertEquals(ESTUDO_ID, resposta.estudoId());
        assertEquals(PapelMembroEstudo.PESQUISADOR, resposta.papel());

        verify(membros).saveAndFlush(any(MembroEstudo.class));
    }

    @Test
    void criaVinculoDeCoordenador() {
        Usuario usuario = usuario(Perfil.COORDENADOR, true);
        Estudo estudo = estudo();

        prepararCriacao(usuario, estudo);

        when(membros.saveAndFlush(any(MembroEstudo.class)))
                .thenAnswer(invocacao -> invocacao.getArgument(0));

        MembroEstudoResponse resposta = servico.criar(
                ESTUDO_ID,
                new MembroEstudoRequest(
                        USUARIO_ID,
                        PapelMembroEstudo.COORDENADOR
                )
        );

        assertTrue(resposta.ativo());
        assertEquals(PapelMembroEstudo.COORDENADOR, resposta.papel());
    }

    @Test
    void impedeVinculoDuplicado() {
        Usuario usuario = usuario(Perfil.PESQUISADOR, true);
        Estudo estudo = estudo();

        prepararCriacao(usuario, estudo);

        MembroEstudo membro = new MembroEstudo(
                usuario, estudo, PapelMembroEstudo.PESQUISADOR);

        when(membros.findByUsuarioIdAndEstudoIdAndPapel(
                USUARIO_ID, ESTUDO_ID, PapelMembroEstudo.PESQUISADOR))
                .thenReturn(Optional.of(membro));

        assertThrows(RegraNegocioException.class, () ->
                servico.criar(ESTUDO_ID, new MembroEstudoRequest(
                        USUARIO_ID, PapelMembroEstudo.PESQUISADOR)));

        verify(membros, never()).saveAndFlush(any());
    }

    @Test
    void reativaVinculoExistente() {
        Usuario usuario = usuario(Perfil.COORDENADOR, true);
        Estudo estudo = estudo();

        prepararCriacao(usuario, estudo);

        MembroEstudo membro = new MembroEstudo(
                usuario, estudo, PapelMembroEstudo.COORDENADOR);

        membro.desativar();

        when(membros.findByUsuarioIdAndEstudoIdAndPapel(
                USUARIO_ID, ESTUDO_ID, PapelMembroEstudo.COORDENADOR))
                .thenReturn(Optional.of(membro));

        when(membros.saveAndFlush(membro)).thenReturn(membro);

        MembroEstudoResponse resposta = servico.criar(
                ESTUDO_ID,
                new MembroEstudoRequest(
                        USUARIO_ID, PapelMembroEstudo.COORDENADOR));

        assertTrue(resposta.ativo());
        verify(membros).saveAndFlush(membro);
    }

    @Test
    void rejeitaUsuarioInativo() {
        prepararCriacao(
                usuario(Perfil.PESQUISADOR, false), estudo());

        assertThrows(RegraNegocioException.class, () ->
                servico.criar(ESTUDO_ID, new MembroEstudoRequest(
                        USUARIO_ID, PapelMembroEstudo.PESQUISADOR)));

        verifyNoInteractions(membros);
    }

    @Test
    void rejeitaPerfilIncompativel() {
        prepararCriacao(
                usuario(Perfil.PARTICIPANTE, true), estudo());

        assertThrows(RegraNegocioException.class, () ->
                servico.criar(ESTUDO_ID, new MembroEstudoRequest(
                        USUARIO_ID, PapelMembroEstudo.PESQUISADOR)));

        verifyNoInteractions(membros);
    }

    @Test
    void rejeitaEstudoInexistente() {
        when(estudos.buscarParaAtualizar(ESTUDO_ID))
                .thenReturn(Optional.empty());

        assertThrows(RecursoNaoEncontradoException.class, () ->
                servico.criar(ESTUDO_ID, new MembroEstudoRequest(
                        USUARIO_ID, PapelMembroEstudo.PESQUISADOR)));
    }

    @Test
    void rejeitaUsuarioInexistente() {
        Estudo estudo = estudo();

        when(estudos.buscarParaAtualizar(ESTUDO_ID))
                .thenReturn(Optional.of(estudo));

        when(usuarios.findById(USUARIO_ID))
                .thenReturn(Optional.empty());

        assertThrows(RecursoNaoEncontradoException.class, () ->
                servico.criar(ESTUDO_ID, new MembroEstudoRequest(
                        USUARIO_ID, PapelMembroEstudo.PESQUISADOR)));
    }

    @Test
    void desativaVinculoSemExcluirHistorico() {
        Estudo estudo = estudo();

        MembroEstudo membro = new MembroEstudo(
                usuario(Perfil.COORDENADOR, true),
                estudo,
                PapelMembroEstudo.COORDENADOR);

        when(estudos.buscarParaAtualizar(ESTUDO_ID))
                .thenReturn(Optional.of(estudo));

        when(membros.findByIdAndEstudoId(5L, ESTUDO_ID))
                .thenReturn(Optional.of(membro));

        servico.remover(ESTUDO_ID, 5L);

        assertFalse(membro.isAtivo());

        verify(membros).save(membro);
        verify(membros, never()).delete(any(MembroEstudo.class));
    }

    @Test
    void impedeRemocaoDoResponsavelAtual() {
        Usuario responsavel = usuario(Perfil.PESQUISADOR, true);
        Estudo estudo = estudo();

        when(estudo.getResponsavel()).thenReturn(responsavel);

        MembroEstudo membro = new MembroEstudo(
                responsavel, estudo, PapelMembroEstudo.PESQUISADOR);

        when(estudos.buscarParaAtualizar(ESTUDO_ID))
                .thenReturn(Optional.of(estudo));

        when(membros.findByIdAndEstudoId(5L, ESTUDO_ID))
                .thenReturn(Optional.of(membro));

        assertThrows(RegraNegocioException.class,
                () -> servico.remover(ESTUDO_ID, 5L));

        assertTrue(membro.isAtivo());
        verify(membros, never()).save(any());
    }

    @Test
    void impedeRemocaoDeVinculoDeOutroEstudo() {
        Estudo estudo = estudo();

        when(estudos.buscarParaAtualizar(ESTUDO_ID))
                .thenReturn(Optional.of(estudo));

        when(membros.findByIdAndEstudoId(5L, ESTUDO_ID))
                .thenReturn(Optional.empty());

        assertThrows(RecursoNaoEncontradoException.class,
                () -> servico.remover(ESTUDO_ID, 5L));

        verify(membros, never()).save(any());
    }

    @Test
    void listaVinculosAtivosDoUsuario() {
        MembroEstudo membro = new MembroEstudo(
                usuario(Perfil.PESQUISADOR, true),
                estudo(),
                PapelMembroEstudo.PESQUISADOR);

        when(membros.findAllByUsuarioIdAndAtivoTrue(USUARIO_ID))
                .thenReturn(List.of(membro));

        List<MembroEstudoResponse> resultado =
                servico.listarPorUsuario(USUARIO_ID);

        assertEquals(1, resultado.size());
        assertTrue(resultado.get(0).ativo());
    }

    @Test
    void garanteVinculoDoResponsavel() {
        Usuario responsavel = usuario(Perfil.PESQUISADOR, true);
        Estudo estudo = estudo();

        when(estudo.getResponsavel()).thenReturn(responsavel);

        servico.garantirVinculoResponsavel(estudo);

        verify(membros).save(argThat(membro ->
                membro.isAtivo()
                && membro.getUsuario() == responsavel
                && membro.getPapel() == PapelMembroEstudo.PESQUISADOR));
    }
}
