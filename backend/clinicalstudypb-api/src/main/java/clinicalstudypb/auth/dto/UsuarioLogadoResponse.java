package clinicalstudypb.auth.dto;

import java.util.List;

import clinicalstudypb.membroestudo.MembroEstudoResponse;
import clinicalstudypb.usuario.Perfil;
import clinicalstudypb.usuario.Usuario;

// RF02 e RF31: dados, permissões, vínculos e participações.
public record UsuarioLogadoResponse(

        Long id,
        String nome,
        String email,
        String matricula,
        Perfil perfil,
        boolean ativo,
        List<String> permissoes,
        List<MembroEstudoResponse> vinculos,
        List<ParticipacaoUsuarioResponse> participacoes

) {

    // Mantém compatibilidade com chamadas existentes.
    public UsuarioLogadoResponse(
            Long id,
            String nome,
            String email,
            String matricula,
            Perfil perfil,
            boolean ativo,
            List<String> permissoes) {

        this(
                id,
                nome,
                email,
                matricula,
                perfil,
                ativo,
                permissoes,
                List.of(),
                List.of()
        );
    }

    public static UsuarioLogadoResponse de(Usuario usuario) {

        return de(
                usuario,
                List.of(),
                List.of()
        );
    }

    public static UsuarioLogadoResponse de(
            Usuario usuario,
            List<MembroEstudoResponse> vinculos,
            List<ParticipacaoUsuarioResponse> participacoes) {

        return new UsuarioLogadoResponse(
                usuario.getId(),
                usuario.getNome(),
                usuario.getEmail(),
                usuario.getMatricula(),
                usuario.getPerfil(),
                usuario.isAtivo(),
                usuario.getPerfil().getPermissoes(),
                List.copyOf(vinculos),
                List.copyOf(participacoes)
        );
    }
}