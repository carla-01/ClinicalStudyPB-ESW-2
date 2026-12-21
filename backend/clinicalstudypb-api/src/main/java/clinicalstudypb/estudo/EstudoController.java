package clinicalstudypb.estudo;

import java.net.URI;

import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import clinicalstudypb.config.PaginaResponse;
import clinicalstudypb.estudo.dto.EstudoEstadoRequest;
import clinicalstudypb.estudo.dto.EstudoRequest;
import clinicalstudypb.estudo.dto.EstudoResponse;
import clinicalstudypb.membroestudo.AutorizacaoEstudoService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;

// RF04: cadastro de estudos.
// RF31: autorização e isolamento por estudo.
@RestController
@RequestMapping("/estudos")
@Tag(
    name = "Estudos",
    description = "Cadastro, consulta e alteração de estudos clínicos"
)
public class EstudoController {

    private final EstudoService servico;
    private final AutorizacaoEstudoService autorizacao;

    public EstudoController(
            EstudoService servico,
            AutorizacaoEstudoService autorizacao) {

        this.servico = servico;
        this.autorizacao = autorizacao;
    }

    @GetMapping
    @Operation(
        summary = "Lista estudos",
        description = "Lista estudos conforme os vínculos do usuário."
    )
    public PaginaResponse<EstudoResponse> listar(
            @RequestParam(required = false) EstadoEstudo estado,
            @RequestParam(required = false) String busca,
            @RequestParam(defaultValue = "0") @Min(0) int page,
            @RequestParam(defaultValue = "20") @Min(1) @Max(100) int size,
            @AuthenticationPrincipal Jwt jwt) {

        Long usuarioId = Long.valueOf(jwt.getSubject());

        PageRequest paginacao = PageRequest.of(
                page,
                size,
                Sort.by(Sort.Direction.DESC, "dataInicio")
                        .and(Sort.by("id"))
        );

        return PaginaResponse.de(
                servico.listar(
                        estado,
                        busca,
                        paginacao,
                        usuarioId
                ),
                EstudoResponse::de
        );
    }

    @GetMapping("/{id}")
    @Operation(
        summary = "Consulta um estudo",
        description = "Retorna os dados de um estudo autorizado."
    )
    public EstudoResponse buscar(
            @PathVariable Long id,
            @AuthenticationPrincipal Jwt jwt) {

        Long usuarioId = Long.valueOf(jwt.getSubject());

        autorizacao.exigirConsulta(usuarioId, id);

        return EstudoResponse.de(servico.buscar(id));
    }

    @PostMapping
    @Operation(
        summary = "Cadastra um estudo",
        description = "Cria um novo estudo clínico."
    )
    public ResponseEntity<EstudoResponse> criar(
            @RequestBody @Valid EstudoRequest dados) {

        Estudo estudo = servico.criar(dados);

        return ResponseEntity
                .created(URI.create("/api/estudos/" + estudo.getId()))
                .body(EstudoResponse.de(estudo));
    }

    @PutMapping("/{id}")
    @Operation(
        summary = "Atualiza um estudo",
        description = "Atualiza os dados cadastrais de um estudo autorizado."
    )
    public EstudoResponse atualizar(
            @PathVariable Long id,
            @RequestBody @Valid EstudoRequest dados,
            @AuthenticationPrincipal Jwt jwt) {

        Long usuarioId = Long.valueOf(jwt.getSubject());

        autorizacao.exigirPesquisador(usuarioId, id);

        return EstudoResponse.de(
                servico.atualizar(id, dados)
        );
    }

    @PatchMapping("/{id}/estado")
    @Operation(
        summary = "Altera o estado do estudo",
        description = "Aplica uma transição válida ao estado de um estudo autorizado."
    )
    public EstudoResponse alterarEstado(
            @PathVariable Long id,
            @RequestBody @Valid EstudoEstadoRequest dados,
            @AuthenticationPrincipal Jwt jwt) {

        Long usuarioId = Long.valueOf(jwt.getSubject());

        autorizacao.exigirPesquisador(usuarioId, id);

        return EstudoResponse.de(
                servico.alterarEstado(id, dados)
        );
    }
}