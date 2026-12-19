package clinicalstudypb.membroestudo;

import java.time.LocalDateTime;

// RF31: representação de um vínculo para retorno pela API.
public record MembroEstudoResponse(

        Long id,
        Long usuarioId,
        String nomeUsuario,
        Long estudoId,
        String tituloEstudo,
        PapelMembroEstudo papel,
        boolean ativo,
        LocalDateTime criadoEm,
        LocalDateTime atualizadoEm

) {

    public static MembroEstudoResponse de(MembroEstudo membro) {

        return new MembroEstudoResponse(
                membro.getId(),
                membro.getUsuario().getId(),
                membro.getUsuario().getNome(),
                membro.getEstudo().getId(),
                membro.getEstudo().getTitulo(),
                membro.getPapel(),
                membro.isAtivo(),
                membro.getCriadoEm(),
                membro.getAtualizadoEm()
        );
    }
}