package clinicalstudypb.estudo;

import org.springframework.data.jpa.domain.Specification;

import clinicalstudypb.membroestudo.MembroEstudo;
import clinicalstudypb.membroestudo.PapelMembroEstudo;
import jakarta.persistence.criteria.Root;
import jakarta.persistence.criteria.Subquery;

final class EstudoFiltros {

    private EstudoFiltros() {
    }

    static Specification<Estudo> comFiltros(
            EstadoEstudo estado,
            String busca) {

        return Specification.allOf(
                comEstado(estado),
                comBusca(busca)
        );
    }

    // RF31: restringe a consulta aos estudos
    // em que o usuário possui vínculo ativo.
    static Specification<Estudo> comVinculoAtivo(
            Long usuarioId,
            PapelMembroEstudo papel) {

        return (raiz, consulta, cb) -> {

            Subquery<Long> subconsulta =
                    consulta.subquery(Long.class);

            Root<MembroEstudo> membro =
                    subconsulta.from(MembroEstudo.class);

            subconsulta.select(membro.<Long>get("id"));

            subconsulta.where(
                    cb.equal(
                            membro.get("estudo").get("id"),
                            raiz.get("id")
                    ),
                    cb.equal(
                            membro.get("usuario").get("id"),
                            usuarioId
                    ),
                    cb.equal(
                            membro.get("papel"),
                            papel
                    ),
                    cb.isTrue(membro.get("ativo"))
            );

            return cb.exists(subconsulta);
        };
    }

    private static Specification<Estudo> comEstado(
            EstadoEstudo estado) {

        return (raiz, consulta, cb) ->
                estado == null
                        ? null
                        : cb.equal(raiz.get("estado"), estado);
    }

    private static Specification<Estudo> comBusca(
            String busca) {

        return (raiz, consulta, cb) ->
                busca == null || busca.isBlank()
                        ? null
                        : cb.like(
                                cb.lower(raiz.get("titulo")),
                                "%" + busca.trim().toLowerCase() + "%"
                        );
    }
}