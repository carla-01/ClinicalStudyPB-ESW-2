package clinicalstudypb.membroestudo;

import java.time.LocalDate;
import java.util.UUID;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import clinicalstudypb.auth.TokenService;
import clinicalstudypb.usuario.Perfil;
import clinicalstudypb.usuario.Usuario;
import clinicalstudypb.usuario.UsuarioRepository;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;
import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest
@AutoConfigureMockMvc
class RF31IntegrationTest {

    @Autowired
    private MockMvc mvc;

    @Autowired
    private TokenService tokens;

    @Autowired
    private UsuarioRepository usuarios;

    @Autowired
    private JdbcTemplate jdbc;

    private Usuario administrador;
    private Usuario pesquisadorA;
    private Usuario pesquisadorB;
    private Usuario coordenador;
    private Usuario participante;

    private Long estudoA;
    private Long estudoB;

    @BeforeEach
    void prepararDados() {
        administrador = usuario(Perfil.ADMINISTRADOR);
        pesquisadorA = usuario(Perfil.PESQUISADOR);
        pesquisadorB = usuario(Perfil.PESQUISADOR);
        coordenador = usuario(Perfil.COORDENADOR);
        participante = usuario(Perfil.PARTICIPANTE);

        estudoA = estudo(pesquisadorA);
        estudoB = estudo(pesquisadorB);

        VinculosTeste.vincular(
                jdbc, estudoA, pesquisadorA, coordenador);

        VinculosTeste.vincular(
                jdbc, estudoB, pesquisadorB);

        // A mesma conta pesquisa no estudo A
        // e participa do estudo B.
        incluirParticipante(estudoB, pesquisadorA);

        // Outra conta participa apenas do estudo A.
        incluirParticipante(estudoA, participante);
    }

    @AfterEach
    void limparDados() {
        for (Long id : new Long[]{estudoA, estudoB}) {
            if (id == null) continue;

            jdbc.update(
                    "DELETE FROM candidato WHERE estudo_id = ?", id);

            jdbc.update(
                    "DELETE FROM membro_estudo WHERE estudo_id = ?", id);

            jdbc.update(
                    "DELETE FROM estudo WHERE id = ?", id);
        }

        for (Usuario usuario : new Usuario[]{
                administrador, pesquisadorA, pesquisadorB,
                coordenador, participante}) {

            if (usuario == null) continue;

            jdbc.update(
                    "DELETE FROM usuario WHERE id = ?",
                    usuario.getId());
        }
    }

    @Test
    void pesquisadorAcessaSomenteSeuEstudo() throws Exception {
        mvc.perform(como(pesquisadorA,
                get("/estudos/" + estudoA)))
                .andExpect(status().isOk());

        mvc.perform(como(pesquisadorA,
                get("/estudos/" + estudoB)))
                .andExpect(status().isForbidden());
    }

    @Test
    void coordenadorAcessaSomenteSeuEstudo() throws Exception {
        mvc.perform(como(coordenador,
                get("/estudos/" + estudoA)))
                .andExpect(status().isOk());

        mvc.perform(como(coordenador,
                get("/estudos/" + estudoB)))
                .andExpect(status().isForbidden());
    }

    @Test
    void pesquisadorListaSomenteEstudosVinculados()
            throws Exception {

        mvc.perform(como(pesquisadorA, get("/estudos")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(1))
                .andExpect(jsonPath("$.content[0].id")
                        .value(estudoA));
    }

    @Test
    void administradorConsultaAmbosEstudos() throws Exception {
        mvc.perform(como(administrador,
                get("/estudos/" + estudoA)))
                .andExpect(status().isOk());

        mvc.perform(como(administrador,
                get("/estudos/" + estudoB)))
                .andExpect(status().isOk());
    }

    @Test
    void mesmaContaPodePesquisarEParticipar()
            throws Exception {

        String token = tokens.gerar(pesquisadorA).valor();

        mvc.perform(get("/estudos/" + estudoA)
                .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk());

        mvc.perform(get("/estudos/" + estudoB)
                .header("Authorization", "Bearer " + token))
                .andExpect(status().isForbidden());

        mvc.perform(get("/participantes/me/estudos")
                .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].id").value(estudoB));
    }

    @Test
    void participanteConsultaSomentePropriasParticipacoes()
            throws Exception {

        mvc.perform(como(participante,
                get("/participantes/me/estudos")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].id").value(estudoA));

        mvc.perform(como(participante,
                get("/estudos/" + estudoA)))
                .andExpect(status().isForbidden());
    }

    @Test
    void meRetornaVinculosEParticipacoes() throws Exception {
        mvc.perform(como(pesquisadorA, get("/auth/me")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id")
                        .value(pesquisadorA.getId()))
                .andExpect(jsonPath("$.perfil")
                        .value("PESQUISADOR"))
                .andExpect(jsonPath("$.vinculos.length()")
                        .value(1))
                .andExpect(jsonPath("$.vinculos[0].estudoId")
                        .value(estudoA))
                .andExpect(jsonPath("$.participacoes.length()")
                        .value(1))
                .andExpect(jsonPath("$.participacoes[0].estudoId")
                        .value(estudoB));
    }

    @Test
    void administradorGerenciaVinculosERevogaAcesso()
            throws Exception {

        String rota = "/estudos/" + estudoB + "/membros";

        String corpo = """
                {
                    "usuarioId": %d,
                    "papel": "COORDENADOR"
                }
                """.formatted(coordenador.getId());

        mvc.perform(como(coordenador,
                get("/estudos/" + estudoB)))
                .andExpect(status().isForbidden());

        mvc.perform(como(administrador, post(rota)
                .contentType(MediaType.APPLICATION_JSON)
                .content(corpo)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.ativo").value(true));

        Long membroId = jdbc.queryForObject("""
                SELECT id FROM membro_estudo
                WHERE usuario_id = ?
                  AND estudo_id = ?
                  AND papel = 'COORDENADOR'
                """, Long.class, coordenador.getId(), estudoB);

        assertNotNull(membroId);

        mvc.perform(como(administrador, get(rota)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(2));

        mvc.perform(como(coordenador,
                get("/estudos/" + estudoB)))
                .andExpect(status().isOk());

        mvc.perform(como(administrador,
                delete(rota + "/" + membroId)))
                .andExpect(status().isNoContent());

        Boolean ativo = jdbc.queryForObject(
                "SELECT ativo FROM membro_estudo WHERE id = ?",
                Boolean.class, membroId);

        assertEquals(Boolean.FALSE, ativo);

        mvc.perform(como(coordenador,
                get("/estudos/" + estudoB)))
                .andExpect(status().isForbidden());

        mvc.perform(como(coordenador,
                get("/estudos/" + estudoA)))
                .andExpect(status().isOk());
    }

    @Test
    void somenteAdministradorGerenciaVinculos()
            throws Exception {

        String rota = "/estudos/" + estudoA + "/membros";

        for (Usuario usuario : new Usuario[]{
                pesquisadorA, coordenador, participante}) {

            mvc.perform(como(usuario, get(rota)))
                    .andExpect(status().isForbidden());

            mvc.perform(como(usuario, post(rota)
                    .contentType(MediaType.APPLICATION_JSON)
                    .content("""
                        {
                            "usuarioId": %d,
                            "papel": "COORDENADOR"
                        }
                        """.formatted(coordenador.getId()))))
                    .andExpect(status().isForbidden());

            mvc.perform(como(usuario, delete(rota + "/1")))
                    .andExpect(status().isForbidden());
        }
    }

    private Usuario usuario(Perfil perfil) {
        return usuarios.save(new Usuario(
                "Usuario RF31 " + perfil.name(),
                UUID.randomUUID() + "@clinical.test",
                null,
                perfil,
                "hash"
        ));
    }

    private Long estudo(Usuario responsavel) {
        return jdbc.queryForObject("""
                INSERT INTO estudo
                    (titulo, objetivo, responsavel_id,
                     data_inicio, limite_participantes, estado)
                VALUES (?, 'Teste RF31', ?, ?, 20, 'EXECUCAO')
                RETURNING id
                """,
                Long.class,
                "Estudo RF31 " + UUID.randomUUID(),
                responsavel.getId(),
                LocalDate.now());
    }

    private void incluirParticipante(
            Long estudoId, Usuario usuario) {

        jdbc.update("""
                INSERT INTO candidato
                    (estudo_id, nome, email, data_nascimento,
                     status, usuario_id, data_inclusao)
                VALUES (?, ?, ?, DATE '1990-01-01',
                        'INCLUIDO', ?, CURRENT_DATE)
                """,
                estudoId,
                usuario.getNome(),
                usuario.getEmail(),
                usuario.getId());
    }

    private MockHttpServletRequestBuilder como(
            Usuario usuario,
            MockHttpServletRequestBuilder requisicao) {

        return requisicao.header(
                "Authorization",
                "Bearer " + tokens.gerar(usuario).valor());
    }
}
