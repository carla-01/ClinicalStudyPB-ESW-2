package clinicalstudypb.auth.dto;

import java.time.LocalDate;

import clinicalstudypb.candidato.Candidato;
import clinicalstudypb.candidato.StatusCandidato;

// RF31: participação de uma conta em um estudo.
public record ParticipacaoUsuarioResponse(

        Long candidatoId,
        Long estudoId,
        String tituloEstudo,
        StatusCandidato status,
        LocalDate dataInclusao

) {

    public static ParticipacaoUsuarioResponse de(
            Candidato candidato) {

        return new ParticipacaoUsuarioResponse(
                candidato.getId(),
                candidato.getEstudo().getId(),
                candidato.getEstudo().getTitulo(),
                candidato.getStatus(),
                candidato.getDataInclusao()
        );
    }
}