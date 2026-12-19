package clinicalstudypb.membroestudo;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

@Repository
public interface MembroEstudoRepository
        extends JpaRepository<MembroEstudo, Long> {

    // Lista todos os vínculos de um estudo.
    List<MembroEstudo> findAllByEstudoId(Long estudoId);

    // Lista os vínculos ativos de um estudo.
    List<MembroEstudo> findAllByEstudoIdAndAtivoTrue(
            Long estudoId);

    // Lista todos os vínculos de um usuário.
    List<MembroEstudo> findAllByUsuarioId(Long usuarioId);

    // Lista os vínculos ativos de um usuário.
    List<MembroEstudo> findAllByUsuarioIdAndAtivoTrue(
            Long usuarioId);

    // Lista os vínculos ativos de um estudo por papel.
    List<MembroEstudo> findAllByEstudoIdAndPapelAndAtivoTrue(
            Long estudoId,
            PapelMembroEstudo papel);

    // Localiza um vínculo específico, inclusive inativo.
    Optional<MembroEstudo> findByUsuarioIdAndEstudoIdAndPapel(
            Long usuarioId,
            Long estudoId,
            PapelMembroEstudo papel);

    // Verifica se existe um vínculo ativo entre usuário e estudo.
    boolean existsByUsuarioIdAndEstudoIdAndAtivoTrue(
            Long usuarioId,
            Long estudoId);

    // Verifica se o usuário possui determinado papel ativo no estudo.
    boolean existsByUsuarioIdAndEstudoIdAndPapelAndAtivoTrue(
            Long usuarioId,
            Long estudoId,
            PapelMembroEstudo papel);

    // Localiza um vínculo pelo ID dentro de um estudo específico.
    Optional<MembroEstudo> findByIdAndEstudoId(
            Long id,
            Long estudoId);

}