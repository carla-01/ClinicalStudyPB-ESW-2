package clinicalstudypb.conta;

import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import clinicalstudypb.candidato.Candidato;
import clinicalstudypb.candidato.CandidatoRepository;
import clinicalstudypb.config.erro.RecursoNaoEncontradoException;
import clinicalstudypb.config.erro.RegraNegocioException;
import clinicalstudypb.conta.dto.ContaParticipanteResponse;
import clinicalstudypb.usuario.Perfil;
import clinicalstudypb.usuario.Usuario;
import clinicalstudypb.usuario.UsuarioRepository;

// RF11 e RF31: criação e reutilização de contas na inclusão.
// Uma mesma conta pode possuir vínculos profissionais e participações.
@Service
public class ContaParticipanteService {

    private final UsuarioRepository usuarios;
    private final CandidatoRepository candidatos;
    private final PasswordEncoder codificadorSenha;
    private final GeradorSenhaProvisoria geradorSenha;

    public ContaParticipanteService(
            UsuarioRepository usuarios,
            CandidatoRepository candidatos,
            PasswordEncoder codificadorSenha,
            GeradorSenhaProvisoria geradorSenha) {

        this.usuarios = usuarios;
        this.candidatos = candidatos;
        this.codificadorSenha = codificadorSenha;
        this.geradorSenha = geradorSenha;
    }

    // RF31: reutiliza uma conta existente independentemente do perfil.
    // Preserva a identidade, a senha, o perfil e o estado da conta.
    @Transactional
    public ContaParticipanteResponse vincularOuCriar(
            Candidato candidato) {

        String email = normalizarEmail(candidato.getEmail());

        Usuario existente = usuarios
                .findByEmailIgnoreCase(email)
                .orElse(null);

        if (existente != null) {

            candidato.vincularConta(existente);

            return resposta(existente, true, null);
        }

        String senha = geradorSenha.gerar();

        Usuario conta = usuarios.save(
                new Usuario(
                        candidato.getNome().trim(),
                        email,
                        null,
                        Perfil.PARTICIPANTE,
                        codificadorSenha.encode(senha)
                )
        );

        candidato.vincularConta(conta);

        return resposta(conta, false, senha);
    }

    @Transactional(readOnly = true)
    public ContaParticipanteResponse consultar(Long candidatoId) {

        Usuario conta = contaDoCandidato(candidatoId);

        return resposta(conta, true, null);
    }

    // RF31: protege contas profissionais e administrativas contra
    // redefinições de senha pelo fluxo de conta do participante.
    @Transactional
    public ContaParticipanteResponse redefinirSenha(Long candidatoId) {

        Usuario conta = contaDoCandidato(candidatoId);

        if (conta.getPerfil() != Perfil.PARTICIPANTE) {

            throw new RegraNegocioException(
                    "REDEFINICAO_SENHA_NAO_PERMITIDA",
                    "A senha desta conta deve ser redefinida pelo fluxo de gerenciamento de usuários",
                    HttpStatus.FORBIDDEN
            );
        }

        String senha = geradorSenha.gerar();

        conta.definirSenhaHash(
                codificadorSenha.encode(senha)
        );

        return resposta(conta, true, senha);
    }

    private Usuario contaDoCandidato(Long candidatoId) {

        Candidato candidato = candidatos
                .findById(candidatoId)
                .orElseThrow(() ->
                        new RecursoNaoEncontradoException(
                                "Candidato não encontrado"
                        )
                );

        if (candidato.getUsuario() == null) {

            throw new RecursoNaoEncontradoException(
                    "Este candidato ainda não tem conta de participante"
            );
        }

        return candidato.getUsuario();
    }

    private static ContaParticipanteResponse resposta(
            Usuario conta,
            boolean contaExistente,
            String senhaProvisoria) {

        return new ContaParticipanteResponse(
                conta.getId(),
                conta.getEmail(),
                conta.isAtivo(),
                contaExistente,
                senhaProvisoria
        );
    }

    private static String normalizarEmail(String email) {

        return email.trim().toLowerCase();
    }
}