package clinicalstudypb.membroestudo;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

// RF31: dados necessários para criar um vínculo.
public record MembroEstudoRequest(

        @NotNull(message = "O usuário é obrigatório")
        @Positive(message = "O ID do usuário deve ser positivo")
        Long usuarioId,

        @NotNull(message = "O papel é obrigatório")
        PapelMembroEstudo papel

) {
}