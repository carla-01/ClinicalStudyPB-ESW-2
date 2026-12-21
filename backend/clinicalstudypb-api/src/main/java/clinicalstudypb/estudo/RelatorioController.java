package clinicalstudypb.estudo;

import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import clinicalstudypb.membroestudo.AutorizacaoEstudoService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RestController;

import clinicalstudypb.estudo.dto.RelatorioResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;

// RF22: os perfis vêm da regra GET /estudos/** do SecurityConfig: pesquisador, coordenador e administrador
@RestController
@Tag(name = "Relatório", description = "Relatório de recrutamento e acompanhamento do estudo")
public class RelatorioController {

	private final RelatorioService servico;
    private final AutorizacaoEstudoService autorizacao;

	public RelatorioController(
            RelatorioService servico,
            AutorizacaoEstudoService autorizacao) {
		this.servico = servico;
        this.autorizacao = autorizacao;
	}

	@GetMapping("/estudos/{id}/relatorio")
	@Operation(summary = "Relatório do estudo (RF22)",
			description = "Somente leitura. Funil de recrutamento, visitas por status e retiradas com o motivo.")
	public RelatorioResponse consultar(@PathVariable Long id, @AuthenticationPrincipal Jwt jwt) {
        autorizacao.exigirConsulta(Long.valueOf(jwt.getSubject()), id);
		return servico.gerar(id);
	}

}
