package clinicalstudypb.membroestudo;

import java.util.List;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import jakarta.validation.Valid;

@RestController
@RequestMapping("/estudos/{estudoId}/membros")
@PreAuthorize("hasRole('ADMINISTRADOR')")
public class MembroEstudoController {

    private final MembroEstudoService membroEstudoService;

    public MembroEstudoController(
            MembroEstudoService membroEstudoService) {

        this.membroEstudoService = membroEstudoService;
    }

    // RF31: lista os vínculos de um estudo.
    @GetMapping
    public ResponseEntity<List<MembroEstudoResponse>> listar(
            @PathVariable Long estudoId) {

        return ResponseEntity.ok(
                membroEstudoService.listarPorEstudo(estudoId)
        );
    }

    // RF31: cria ou reativa um vínculo.
    @PostMapping
    public ResponseEntity<MembroEstudoResponse> criar(
            @PathVariable Long estudoId,
            @Valid @RequestBody MembroEstudoRequest request) {

        MembroEstudoResponse response =
                membroEstudoService.criar(estudoId, request);

        return ResponseEntity
                .status(HttpStatus.CREATED)
                .body(response);
    }

    // RF31: desativa um vínculo, preservando seu histórico.
    @DeleteMapping("/{membroId}")
    public ResponseEntity<Void> remover(
            @PathVariable Long estudoId,
            @PathVariable Long membroId) {

        membroEstudoService.remover(estudoId, membroId);

        return ResponseEntity.noContent().build();
    }
}