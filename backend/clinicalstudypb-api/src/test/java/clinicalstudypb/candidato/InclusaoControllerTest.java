package clinicalstudypb.candidato;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.test.web.servlet.request.RequestPostProcessor;


import clinicalstudypb.membroestudo.AutorizacaoEstudoService;

import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpStatus;

import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import clinicalstudypb.auth.JwtConfig;
import clinicalstudypb.auth.TokensRevogados;
import clinicalstudypb.candidato.dto.InclusaoResponse;
import clinicalstudypb.conta.dto.ContaParticipanteResponse;
import clinicalstudypb.config.SecurityConfig;
import clinicalstudypb.config.erro.RecursoNaoEncontradoException;
import clinicalstudypb.config.erro.RegraNegocioException;
import clinicalstudypb.config.erro.RespostaNaoAutenticado;
import clinicalstudypb.config.erro.RespostaSemPermissao;

@WebMvcTest(InclusaoController.class)
@Import({ SecurityConfig.class, JwtConfig.class, TokensRevogados.class, RespostaNaoAutenticado.class,
		RespostaSemPermissao.class })
class InclusaoControllerTest {

    private static RequestPostProcessor jwtDoPerfil(String perfil) {
        String id = switch (perfil) {
            case "ADMINISTRADOR" -> "1";
            case "PESQUISADOR" -> "2";
            case "COORDENADOR" -> "3";
            default -> "4";
        };

        return jwt()
                .jwt(token -> token.subject(id))
                .authorities(new SimpleGrantedAuthority("ROLE_" + perfil));
    }



    @org.springframework.test.context.bean.override.mockito.MockitoBean
    private AutorizacaoEstudoService autorizacao;


    @org.springframework.test.context.bean.override.mockito.MockitoBean
    private clinicalstudypb.usuario.UsuarioRepository usuariosRf31;


	@Autowired
	private MockMvc mvc;

	@MockitoBean
	private InclusaoService servico;

	@Test
	
	void incluirRetornaAsVagasOcupadasEOTotal() throws Exception {
		when(servico.incluir(5L)).thenReturn(new InclusaoResponse(12, 30,
				new ContaParticipanteResponse(40L, "joao@teste.com", true, false, "Ab3dEf5hJk")));

		mvc.perform(post("/candidatos/5/inclusao").with(jwtDoPerfil("COORDENADOR")))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.vagasOcupadas").value(12))
				.andExpect(jsonPath("$.limiteParticipantes").value(30))
				.andExpect(jsonPath("$.conta.email").value("joao@teste.com"))
				.andExpect(jsonPath("$.conta.contaExistente").value(false))
				.andExpect(jsonPath("$.conta.senhaProvisoria").value("Ab3dEf5hJk"));
	}

	@Test
	
	void vagasEsgotadasRetorna409() throws Exception {
		when(servico.incluir(5L)).thenThrow(new RegraNegocioException("VAGAS_ESGOTADAS",
				"Todas as vagas do estudo estão ocupadas", HttpStatus.CONFLICT));

		mvc.perform(post("/candidatos/5/inclusao").with(jwtDoPerfil("COORDENADOR")))
				.andExpect(status().isConflict())
				.andExpect(jsonPath("$.codigo").value("VAGAS_ESGOTADAS"))
				.andExpect(jsonPath("$.mensagem").value("Todas as vagas do estudo estão ocupadas"));
	}

	@Test
	
	void candidatoInexistenteRetorna404() throws Exception {
		when(servico.incluir(99L)).thenThrow(new RecursoNaoEncontradoException("Candidato não encontrado"));

		mvc.perform(post("/candidatos/99/inclusao").with(jwtDoPerfil("COORDENADOR")))
				.andExpect(status().isNotFound())
				.andExpect(jsonPath("$.codigo").value("NAO_ENCONTRADO"));
	}

	@Test
	
	void outroPerfilNaoInclui() throws Exception {
		mvc.perform(post("/candidatos/5/inclusao").with(jwtDoPerfil("PESQUISADOR")))
				.andExpect(status().isForbidden());
		verifyNoInteractions(servico);
	}

}
