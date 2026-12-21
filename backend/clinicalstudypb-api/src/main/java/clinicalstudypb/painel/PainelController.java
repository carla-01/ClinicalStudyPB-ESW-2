package clinicalstudypb.painel;

import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import clinicalstudypb.membroestudo.AutorizacaoEstudoService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RestController;

import clinicalstudypb.painel.dto.PainelResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;

// RF21: painel do estudo. Os perfis vêm da regra GET /estudos/** do SecurityConfig: pesquisador,
// coordenador e administrador.
@RestController
@Tag(name = "Painel", description = "Painel de acompanhamento do estudo")
public class PainelController {

	private final PainelService servico;
    private final AutorizacaoEstudoService autorizacao;

	public PainelController(
            PainelService servico,
            AutorizacaoEstudoService autorizacao) {
		this.servico = servico;
        this.autorizacao = autorizacao;
	}

	@GetMapping("/estudos/{id}/painel")
	@Operation(summary = "Painel de acompanhamento do estudo (RF21)",
			description = "Somente leitura. Candidatos por status, vagas ocupadas x limite, visitas por status "
					+ "e solicitações pendentes.")
	public PainelResponse consultar(@PathVariable Long id, @AuthenticationPrincipal Jwt jwt) {
        autorizacao.exigirConsulta(Long.valueOf(jwt.getSubject()), id);
		return servico.consultar(id);
	}

}
