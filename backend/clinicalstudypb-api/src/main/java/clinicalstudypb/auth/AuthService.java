package clinicalstudypb.auth;

import java.util.List;

import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import clinicalstudypb.auth.dto.LoginResponse;
import clinicalstudypb.auth.dto.ParticipacaoUsuarioResponse;
import clinicalstudypb.auth.dto.UsuarioLogadoResponse;
import clinicalstudypb.candidato.CandidatoRepository;
import clinicalstudypb.candidato.StatusCandidato;
import clinicalstudypb.config.erro.RegraNegocioException;
import clinicalstudypb.membroestudo.MembroEstudoResponse;
import clinicalstudypb.membroestudo.MembroEstudoService;
import clinicalstudypb.usuario.Usuario;
import clinicalstudypb.usuario.UsuarioRepository;

// RF02 e RF31: autenticação e contexto do usuário.
@Service
public class AuthService {

    private final UsuarioRepository usuarios;
    private final PasswordEncoder codificadorSenha;
    private final TokenService tokens;
    private final TokensRevogados tokensRevogados;
    private final MembroEstudoService membros;
    private final CandidatoRepository candidatos;

    public AuthService(
            UsuarioRepository usuarios,
            PasswordEncoder codificadorSenha,
            TokenService tokens,
            TokensRevogados tokensRevogados,
            MembroEstudoService membros,
            CandidatoRepository candidatos) {

        this.usuarios = usuarios;
        this.codificadorSenha = codificadorSenha;
        this.tokens = tokens;
        this.tokensRevogados = tokensRevogados;
        this.membros = membros;
        this.candidatos = candidatos;
    }

    @Transactional(readOnly = true)
    public LoginResponse entrar(String email, String senha) {

        Usuario usuario = usuarios
                .findByEmailIgnoreCase(email.trim())
                .filter(encontrado ->
                        codificadorSenha.matches(
                                senha,
                                encontrado.getSenhaHash()
                        )
                )
                .orElseThrow(() ->
                        naoAutenticado(
                                "CREDENCIAIS_INVALIDAS",
                                "E-mail ou senha incorretos"
                        )
                );

        if (!usuario.isAtivo()) {

            throw naoAutenticado(
                    "USUARIO_INATIVO",
                    "Usuário desativado. Procure o administrador"
            );
        }

        TokenService.TokenGerado token =
                tokens.gerar(usuario);

        return new LoginResponse(
                token.valor(),
                token.expiraEm(),
                montarUsuarioLogado(usuario)
        );
    }

    // Revoga o token utilizado na sessão.
    public void sair(Jwt token) {

        tokensRevogados.revogar(
                token.getId(),
                token.getExpiresAt()
        );
    }

    // RF31: retorna os dados atualizados da conta autenticada.
    @Transactional(readOnly = true)
    public UsuarioLogadoResponse usuarioLogado(Jwt token) {

        Usuario usuario = usuarios
                .findById(Long.valueOf(token.getSubject()))
                .filter(Usuario::isAtivo)
                .orElseThrow(() ->
                        naoAutenticado(
                                "NAO_AUTENTICADO",
                                "Sessão inválida. Entre novamente"
                        )
                );

        return montarUsuarioLogado(usuario);
    }

    // RF31: reúne os vínculos profissionais e as participações.
    private UsuarioLogadoResponse montarUsuarioLogado(
            Usuario usuario) {

        List<MembroEstudoResponse> vinculos =
                membros.listarPorUsuario(usuario.getId());

        List<ParticipacaoUsuarioResponse> participacoes =
                candidatos.findByUsuarioIdAndStatusIn(
                        usuario.getId(),
                        List.of(
                                StatusCandidato.INCLUIDO,
                                StatusCandidato.RETIRADO
                        )
                )
                .stream()
                .map(ParticipacaoUsuarioResponse::de)
                .toList();

        return UsuarioLogadoResponse.de(
                usuario,
                vinculos,
                participacoes
        );
    }

    private static RegraNegocioException naoAutenticado(
            String codigo,
            String mensagem) {

        return new RegraNegocioException(
                codigo,
                mensagem,
                HttpStatus.UNAUTHORIZED
        );
    }
}