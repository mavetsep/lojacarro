package br.org.edu.ifrn.carros.testdrive;

import br.org.edu.ifrn.carros.model.Carro;
import br.org.edu.ifrn.carros.model.Perfil;
import br.org.edu.ifrn.carros.model.StatusTestDrive;
import br.org.edu.ifrn.carros.model.TestDrive;
import br.org.edu.ifrn.carros.model.Usuario;
import br.org.edu.ifrn.carros.support.BaseIntegrationTest;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;

import java.time.LocalDateTime;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Seguranca dos agendamentos: quem nao esta logado nao ve nada e um cliente nunca alcanca os dados de outro. */
class SegurancaTestDriveIT extends BaseIntegrationTest {
    Usuario ana;
    Usuario bruno;
    TestDrive doBruno;

    @BeforeEach
    void preparar() {
        ana = criarUsuario(Perfil.CLIENT);
        bruno = criarUsuario(Perfil.CLIENT);
        Carro carro = criarCarro();
        doBruno = testDrives.save(new TestDrive(carro.getId(), bruno.getId(),
                LocalDateTime.of(2030, 1, 8, 10, 0), LocalDateTime.of(2030, 1, 7, 9, 0)));
    }

    @Test
    @DisplayName("visitante (sem token) nao consegue listar, consultar, criar, cancelar nem concluir agendamentos: 401")
    void visitanteBloqueado() throws Exception {
        mvc.perform(get("/test-drives")).andExpect(status().isUnauthorized());
        mvc.perform(get("/test-drives/meus")).andExpect(status().isUnauthorized());
        mvc.perform(get("/test-drives/" + doBruno.getId())).andExpect(status().isUnauthorized());
        mvc.perform(post("/test-drives").contentType(MediaType.APPLICATION_JSON)
                .content("{\"carroId\":" + doBruno.getCarroId() + ",\"dataHora\":\"2030-01-09T10:00:00\"}")).andExpect(status().isUnauthorized());
        mvc.perform(patch("/test-drives/" + doBruno.getId() + "/cancelar")).andExpect(status().isUnauthorized());
        mvc.perform(patch("/test-drives/" + doBruno.getId() + "/status").contentType(MediaType.APPLICATION_JSON)
                .content("{\"status\":\"CONCLUIDO\"}")).andExpect(status().isUnauthorized());
        assertThat(testDrives.count()).isEqualTo(1);
        assertThat(testDrives.findById(doBruno.getId()).orElseThrow().getStatus()).isEqualTo(StatusTestDrive.AGENDADO);
    }

    @Test
    @DisplayName("token invalido ou expirado nao da acesso aos agendamentos: 401")
    void tokenInvalidoOuExpirado() throws Exception {
        mvc.perform(get("/test-drives/meus").header("Authorization", "Bearer lixo")).andExpect(status().isUnauthorized());
        mvc.perform(get("/test-drives/meus").header("Authorization", "Bearer " + tokenExpirado(bruno))).andExpect(status().isUnauthorized());
        mvc.perform(get("/test-drives/" + doBruno.getId()).header("Authorization", "Bearer " + tokenExpirado(bruno)))
                .andExpect(status().isUnauthorized());
    }

    @Test
    @DisplayName("cliente nao enxerga o agendamento de outro cliente por ID (404, sem revelar que existe)")
    void clienteNaoLeAgendamentoAlheio() throws Exception {
        mvc.perform(get("/test-drives/" + doBruno.getId()).header("Authorization", bearer(ana))).andExpect(status().isNotFound());
        mvc.perform(get("/test-drives/meus").header("Authorization", bearer(ana)))
                .andExpect(status().isOk()).andExpect(jsonPath("$.length()").value(0));
    }

    @Test
    @DisplayName("cliente nao cancela o agendamento de outro cliente manipulando o ID")
    void clienteNaoCancelaAlheio() throws Exception {
        mvc.perform(patch("/test-drives/" + doBruno.getId() + "/cancelar").header("Authorization", bearer(ana)))
                .andExpect(status().isNotFound());
        assertThat(testDrives.findById(doBruno.getId()).orElseThrow().getStatus()).isEqualTo(StatusTestDrive.AGENDADO);
    }

    @Test
    @DisplayName("cliente nao acessa a listagem geral nem altera status (403)")
    void clienteNaoUsaRotasDeFuncionario() throws Exception {
        mvc.perform(get("/test-drives").header("Authorization", bearer(ana))).andExpect(status().isForbidden());
        mvc.perform(get("/test-drives").param("clienteId", String.valueOf(bruno.getId())).header("Authorization", bearer(ana)))
                .andExpect(status().isForbidden());
        mvc.perform(patch("/test-drives/" + doBruno.getId() + "/status").header("Authorization", bearer(ana))
                .contentType(MediaType.APPLICATION_JSON).content("{\"status\":\"CANCELADO\"}")).andExpect(status().isForbidden());
    }

    @Test
    @DisplayName("o dono do agendamento continua conseguindo consultar e cancelar o proprio")
    void donoAcessa() throws Exception {
        mvc.perform(get("/test-drives/" + doBruno.getId()).header("Authorization", bearer(bruno))).andExpect(status().isOk());
        mvc.perform(patch("/test-drives/" + doBruno.getId() + "/cancelar").header("Authorization", bearer(bruno)))
                .andExpect(status().isOk()).andExpect(jsonPath("$.status").value("CANCELADO"));
    }

    @Test
    @DisplayName("o perfil do token define as permissoes: token de cliente nao vira funcionario por ter id de funcionario")
    void perfilVemDoToken() throws Exception {
        Usuario vendedor = criarUsuario(Perfil.VENDEDOR);
        mvc.perform(get("/test-drives").header("Authorization", bearer(vendedor))).andExpect(status().isOk());
        mvc.perform(get("/test-drives").header("Authorization", bearer(ana))).andExpect(status().isForbidden());
    }

    @Test
    @DisplayName("rota de agendamento inexistente exige autenticacao (padrao seguro)")
    void rotaDesconhecida() throws Exception {
        mvc.perform(get("/test-drives/1/qualquer-coisa")).andExpect(status().isUnauthorized());
        mvc.perform(get("/test-drives/1/qualquer-coisa").header("Authorization", bearer(ana))).andExpect(status().isForbidden());
    }
}
