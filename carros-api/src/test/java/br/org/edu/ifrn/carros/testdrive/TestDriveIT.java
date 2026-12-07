package br.org.edu.ifrn.carros.testdrive;

import br.org.edu.ifrn.carros.model.Carro;
import br.org.edu.ifrn.carros.model.Perfil;
import br.org.edu.ifrn.carros.model.StatusCarro;
import br.org.edu.ifrn.carros.model.StatusTestDrive;
import br.org.edu.ifrn.carros.model.TestDrive;
import br.org.edu.ifrn.carros.model.Usuario;
import br.org.edu.ifrn.carros.support.BaseIntegrationTest;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.amqp.AmqpConnectException;
import org.springframework.amqp.core.MessagePostProcessor;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.atLeastOnce;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.verify;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** O relogio dos testes esta fixo em segunda-feira, 07/01/2030, 10:00 (ver RelogioDeTesteConfig). */
class TestDriveIT extends BaseIntegrationTest {
    static final String AMANHA_10H = "2030-01-08T10:00:00";
    static final String AMANHA_10H30 = "2030-01-08T10:30:00";

    Usuario ana;
    Usuario bruno;
    Usuario vendedor;
    Usuario admin;
    Carro carro;

    @BeforeEach
    void preparar() {
        ana = criarUsuario(Perfil.CLIENT);
        bruno = criarUsuario(Perfil.CLIENT);
        vendedor = criarUsuario(Perfil.VENDEDOR);
        admin = criarUsuario(Perfil.ADMIN);
        carro = criarCarro();
    }

    ResultActions agendar(Usuario quem, Map<String, Object> corpo) throws Exception {
        MockHttpServletRequestBuilder req = post("/test-drives").contentType(MediaType.APPLICATION_JSON)
                .content(json.writeValueAsString(corpo));
        if (quem != null) req.header("Authorization", bearer(quem));
        return mvc.perform(req);
    }

    Map<String, Object> pedido(Long carroId, String dataHora) {
        Map<String, Object> m = new HashMap<>();
        m.put("carroId", carroId);
        m.put("dataHora", dataHora);
        return m;
    }

    long idDoAgendamento(Usuario quem, Long carroId, String dataHora) throws Exception {
        String corpo = agendar(quem, pedido(carroId, dataHora)).andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        return json.readTree(corpo).get("id").asLong();
    }

    ResultActions cancelar(Usuario quem, long id) throws Exception {
        return mvc.perform(patch("/test-drives/" + id + "/cancelar").header("Authorization", bearer(quem)));
    }

    // ---------------- criacao e consulta ----------------

    @Test
    @DisplayName("cliente cria agendamento valido para si mesmo e ele e gravado no banco")
    void criacaoValida() throws Exception {
        agendar(ana, pedido(carro.getId(), AMANHA_10H))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.clienteId").value(ana.getId()))
                .andExpect(jsonPath("$.carroId").value(carro.getId()))
                .andExpect(jsonPath("$.status").value("AGENDADO"))
                .andExpect(jsonPath("$.fim").value("2030-01-08T10:30:00"));
        List<TestDrive> salvos = testDrives.findAll();
        assertThat(salvos).hasSize(1);
        assertThat(salvos.get(0).getUsuarioId()).isEqualTo(ana.getId());
        assertThat(salvos.get(0).getDataHora()).isEqualTo(LocalDateTime.of(2030, 1, 8, 10, 0));
    }

    @Test
    @DisplayName("cliente ve em /meus apenas os proprios agendamentos")
    void clienteVeSoOsProprios() throws Exception {
        Carro outro = criarCarro("Honda", "Fit", 2020, 50000);
        agendar(ana, pedido(carro.getId(), AMANHA_10H)).andExpect(status().isCreated());
        agendar(bruno, pedido(outro.getId(), AMANHA_10H)).andExpect(status().isCreated());
        mvc.perform(get("/test-drives/meus").header("Authorization", bearer(ana)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].clienteId").value(ana.getId()));
    }

    @Test
    @DisplayName("sem agendamentos, /meus devolve lista vazia")
    void listaVazia() throws Exception {
        mvc.perform(get("/test-drives/meus").header("Authorization", bearer(ana)))
                .andExpect(status().isOk()).andExpect(jsonPath("$.length()").value(0));
    }

    // ---------------- validacao dos dados ----------------

    @Test
    @DisplayName("campos obrigatorios vazios retornam 400")
    void camposObrigatorios() throws Exception {
        Map<String, Object> semData = new HashMap<>();
        semData.put("carroId", carro.getId());
        agendar(ana, semData).andExpect(status().isBadRequest());
        Map<String, Object> semCarro = new HashMap<>();
        semCarro.put("dataHora", AMANHA_10H);
        agendar(ana, semCarro).andExpect(status().isBadRequest());
        agendar(ana, new HashMap<>()).andExpect(status().isBadRequest());
        agendar(ana, pedido(carro.getId(), "amanha de manha")).andExpect(status().isBadRequest());
        agendar(ana, pedido(-5L, AMANHA_10H)).andExpect(status().isBadRequest());
        assertThat(testDrives.count()).isZero();
    }

    @Test
    @DisplayName("data ou horario no passado (ou igual ao momento atual) retorna 400")
    void dataPassada() throws Exception {
        agendar(ana, pedido(carro.getId(), "2030-01-04T10:00:00")).andExpect(status().isBadRequest());
        agendar(ana, pedido(carro.getId(), "2030-01-07T09:30:00")).andExpect(status().isBadRequest());
        agendar(ana, pedido(carro.getId(), "2030-01-07T10:00:00")).andExpect(status().isBadRequest());
        assertThat(testDrives.count()).isZero();
    }

    @Test
    @DisplayName("hoje mais tarde dentro do expediente e aceito")
    void horarioFuturoDeHoje() throws Exception {
        agendar(ana, pedido(carro.getId(), "2030-01-07T10:30:00")).andExpect(status().isCreated());
    }

    @Test
    @DisplayName("horarios fora do expediente, domingo, minutos quebrados e antecedencia acima de 90 dias retornam 400")
    void regrasDeHorario() throws Exception {
        agendar(ana, pedido(carro.getId(), "2030-01-08T08:30:00")).andExpect(status().isBadRequest());
        agendar(ana, pedido(carro.getId(), "2030-01-08T18:00:00")).andExpect(status().isBadRequest());
        agendar(ana, pedido(carro.getId(), "2030-01-08T10:15:00")).andExpect(status().isBadRequest());
        agendar(ana, pedido(carro.getId(), "2030-01-08T10:00:30")).andExpect(status().isBadRequest());
        agendar(ana, pedido(carro.getId(), "2030-01-13T10:00:00")).andExpect(status().isBadRequest());   // domingo
        agendar(ana, pedido(carro.getId(), "2030-06-10T10:00:00")).andExpect(status().isBadRequest());   // > 90 dias
        agendar(ana, pedido(carro.getId(), "2030-01-08T17:30:00")).andExpect(status().isCreated());       // ultimo horario do dia
    }

    // ---------------- veiculo ----------------

    @Test
    @DisplayName("veiculo inexistente retorna 404")
    void carroInexistente() throws Exception {
        agendar(ana, pedido(999999L, AMANHA_10H)).andExpect(status().isNotFound());
    }

    @Test
    @DisplayName("veiculo excluido retorna 404")
    void carroExcluido() throws Exception {
        carro.excluirLogicamente();
        carros.save(carro);
        agendar(ana, pedido(carro.getId(), AMANHA_10H)).andExpect(status().isNotFound());
    }

    @Test
    @DisplayName("veiculo vendido ou reservado retorna 409")
    void carroIndisponivel() throws Exception {
        carro.alterarStatus(StatusCarro.VENDIDO);
        carros.save(carro);
        agendar(ana, pedido(carro.getId(), AMANHA_10H)).andExpect(status().isConflict());
        carro.alterarStatus(StatusCarro.RESERVADO);
        carros.save(carro);
        agendar(ana, pedido(carro.getId(), AMANHA_10H)).andExpect(status().isConflict());
        assertThat(testDrives.count()).isZero();
    }

    @Test
    @DisplayName("vender ou excluir o veiculo cancela os agendamentos futuros dele")
    void indisponibilizarCancelaFuturos() throws Exception {
        Carro outro = criarCarro("Honda", "Fit", 2020, 50000);
        long a = idDoAgendamento(ana, carro.getId(), AMANHA_10H);
        long b = idDoAgendamento(bruno, outro.getId(), AMANHA_10H);
        mvc.perform(patch("/carros/" + carro.getId() + "/status").header("Authorization", bearer(admin))
                .contentType(MediaType.APPLICATION_JSON).content("{\"status\":\"VENDIDO\"}")).andExpect(status().isOk());
        mvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete("/carros/" + outro.getId())
                .header("Authorization", bearer(admin))).andExpect(status().isNoContent());
        assertThat(testDrives.findById(a).orElseThrow().getStatus()).isEqualTo(StatusTestDrive.CANCELADO);
        assertThat(testDrives.findById(b).orElseThrow().getStatus()).isEqualTo(StatusTestDrive.CANCELADO);
    }

    // ---------------- conflitos e duplicidade ----------------

    @Test
    @DisplayName("mesmo veiculo no mesmo horario para outro cliente retorna 409")
    void conflitoDeHorario() throws Exception {
        agendar(ana, pedido(carro.getId(), AMANHA_10H)).andExpect(status().isCreated());
        agendar(bruno, pedido(carro.getId(), AMANHA_10H)).andExpect(status().isConflict());
        assertThat(testDrives.count()).isEqualTo(1);
    }

    @Test
    @DisplayName("outro veiculo no mesmo horario, ou o mesmo veiculo em outro horario, e permitido")
    void semConflito() throws Exception {
        Carro outro = criarCarro("Honda", "Fit", 2020, 50000);
        agendar(ana, pedido(carro.getId(), AMANHA_10H)).andExpect(status().isCreated());
        agendar(bruno, pedido(outro.getId(), AMANHA_10H)).andExpect(status().isCreated());
        agendar(bruno, pedido(carro.getId(), AMANHA_10H30)).andExpect(status().isCreated());
    }

    @Test
    @DisplayName("agendamento duplicado do mesmo cliente para o mesmo veiculo retorna 409")
    void duplicado() throws Exception {
        agendar(ana, pedido(carro.getId(), AMANHA_10H)).andExpect(status().isCreated());
        agendar(ana, pedido(carro.getId(), AMANHA_10H)).andExpect(status().isConflict());
        agendar(ana, pedido(carro.getId(), AMANHA_10H30)).andExpect(status().isConflict());
        assertThat(testDrives.count()).isEqualTo(1);
    }

    @Test
    @DisplayName("cancelar libera o horario para outro cliente e para o proprio cliente")
    void cancelamentoLiberaHorario() throws Exception {
        long id = idDoAgendamento(ana, carro.getId(), AMANHA_10H);
        cancelar(ana, id).andExpect(status().isOk()).andExpect(jsonPath("$.status").value("CANCELADO"));
        agendar(bruno, pedido(carro.getId(), AMANHA_10H)).andExpect(status().isCreated());
        agendar(ana, pedido(carro.getId(), AMANHA_10H30)).andExpect(status().isCreated());
    }

    @Test
    @DisplayName("cancelar duas vezes retorna 409")
    void cancelarDuasVezes() throws Exception {
        long id = idDoAgendamento(ana, carro.getId(), AMANHA_10H);
        cancelar(ana, id).andExpect(status().isOk());
        cancelar(ana, id).andExpect(status().isConflict());
    }

    // ---------------- concorrencia ----------------

    private List<Integer> dispararEmParalelo(List<Callable<Integer>> tarefas) throws Exception {
        ExecutorService pool = Executors.newFixedThreadPool(tarefas.size());
        CountDownLatch largada = new CountDownLatch(1);
        List<Future<Integer>> futuros = new ArrayList<>();
        for (Callable<Integer> tarefa : tarefas) {
            futuros.add(pool.submit(() -> {
                largada.await();
                return tarefa.call();
            }));
        }
        largada.countDown();
        List<Integer> codigos = new ArrayList<>();
        for (Future<Integer> f : futuros) codigos.add(f.get());
        pool.shutdown();
        return codigos;
    }

    @Test
    @DisplayName("concorrencia: varios clientes disputando o mesmo veiculo e horario, apenas um consegue")
    void concorrenciaMesmoHorario() throws Exception {
        List<Callable<Integer>> tarefas = new ArrayList<>();
        for (int i = 0; i < 6; i++) {
            Usuario cliente = criarUsuario(Perfil.CLIENT);
            tarefas.add(() -> agendar(cliente, pedido(carro.getId(), AMANHA_10H)).andReturn().getResponse().getStatus());
        }
        List<Integer> codigos = dispararEmParalelo(tarefas);
        assertThat(codigos.stream().filter(c -> c == 201)).hasSize(1);
        assertThat(codigos.stream().filter(c -> c == 409)).hasSize(5);
        assertThat(testDrives.count()).isEqualTo(1);
    }

    @Test
    @DisplayName("concorrencia: o mesmo cliente enviando varios pedidos ao mesmo tempo cria apenas um agendamento")
    void concorrenciaMesmoCliente() throws Exception {
        String[] horarios = {"10:00", "10:30", "11:00", "11:30", "14:00", "14:30"};
        List<Callable<Integer>> tarefas = new ArrayList<>();
        for (String h : horarios) {
            tarefas.add(() -> agendar(ana, pedido(carro.getId(), "2030-01-08T" + h + ":00")).andReturn().getResponse().getStatus());
        }
        List<Integer> codigos = dispararEmParalelo(tarefas);
        assertThat(codigos.stream().filter(c -> c == 201)).hasSize(1);
        assertThat(testDrives.count()).isEqualTo(1);
    }

    // ---------------- perfis ----------------

    @Test
    @DisplayName("vendedor agenda para um cliente informando clienteId; sem clienteId retorna 400")
    void funcionarioAgendaParaCliente() throws Exception {
        agendar(vendedor, pedido(carro.getId(), AMANHA_10H)).andExpect(status().isBadRequest());
        Map<String, Object> corpo = pedido(carro.getId(), AMANHA_10H);
        corpo.put("clienteId", ana.getId());
        agendar(vendedor, corpo).andExpect(status().isCreated()).andExpect(jsonPath("$.clienteId").value(ana.getId()));
    }

    @Test
    @DisplayName("agendamento so pode ser para usuario CLIENT")
    void somenteParaClientes() throws Exception {
        Map<String, Object> corpo = pedido(carro.getId(), AMANHA_10H);
        corpo.put("clienteId", admin.getId());
        agendar(vendedor, corpo).andExpect(status().isBadRequest());
        corpo.put("clienteId", 999999L);
        agendar(vendedor, corpo).andExpect(status().isBadRequest());
    }

    @Test
    @DisplayName("cliente nao consegue agendar em nome de outro cliente (403)")
    void clienteNaoAgendaPorOutro() throws Exception {
        Map<String, Object> corpo = pedido(carro.getId(), AMANHA_10H);
        corpo.put("clienteId", bruno.getId());
        agendar(ana, corpo).andExpect(status().isForbidden());
        assertThat(testDrives.count()).isZero();
    }

    @Test
    @DisplayName("funcionarios listam todos os agendamentos e podem filtrar")
    void funcionarioListaTodos() throws Exception {
        Carro outro = criarCarro("Honda", "Fit", 2020, 50000);
        agendar(ana, pedido(carro.getId(), AMANHA_10H)).andExpect(status().isCreated());
        agendar(bruno, pedido(outro.getId(), AMANHA_10H)).andExpect(status().isCreated());
        for (Usuario funcionario : new Usuario[]{vendedor, criarUsuario(Perfil.GERENTE), admin}) {
            mvc.perform(get("/test-drives").header("Authorization", bearer(funcionario)))
                    .andExpect(status().isOk()).andExpect(jsonPath("$.length()").value(2));
        }
        mvc.perform(get("/test-drives").header("Authorization", bearer(admin)).param("clienteId", String.valueOf(ana.getId())))
                .andExpect(jsonPath("$.length()").value(1));
        mvc.perform(get("/test-drives").header("Authorization", bearer(admin)).param("carroId", String.valueOf(outro.getId())))
                .andExpect(jsonPath("$.length()").value(1));
        mvc.perform(get("/test-drives").header("Authorization", bearer(admin)).param("data", "2030-01-08"))
                .andExpect(jsonPath("$.length()").value(2));
        mvc.perform(get("/test-drives").header("Authorization", bearer(admin)).param("status", "CANCELADO"))
                .andExpect(jsonPath("$.length()").value(0));
    }

    @Test
    @DisplayName("funcionario cancela o agendamento de qualquer cliente")
    void funcionarioCancela() throws Exception {
        long id = idDoAgendamento(ana, carro.getId(), AMANHA_10H);
        cancelar(vendedor, id).andExpect(status().isOk()).andExpect(jsonPath("$.status").value("CANCELADO"));
    }

    @Test
    @DisplayName("concluir: so funcionario, e so depois do horario do test drive")
    void concluir() throws Exception {
        long futuro = idDoAgendamento(ana, carro.getId(), AMANHA_10H);
        mvc.perform(patch("/test-drives/" + futuro + "/status").header("Authorization", bearer(vendedor))
                .contentType(MediaType.APPLICATION_JSON).content("{\"status\":\"CONCLUIDO\"}")).andExpect(status().isConflict());

        TestDrive passado = testDrives.save(new TestDrive(carro.getId(), ana.getId(), LocalDateTime.of(2030, 1, 5, 10, 0), LocalDateTime.of(2030, 1, 1, 9, 0)));
        mvc.perform(patch("/test-drives/" + passado.getId() + "/status").header("Authorization", bearer(ana))
                .contentType(MediaType.APPLICATION_JSON).content("{\"status\":\"CONCLUIDO\"}")).andExpect(status().isForbidden());
        mvc.perform(patch("/test-drives/" + passado.getId() + "/status").header("Authorization", bearer(vendedor))
                .contentType(MediaType.APPLICATION_JSON).content("{\"status\":\"CONCLUIDO\"}"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.status").value("CONCLUIDO"));
    }

    @Test
    @DisplayName("cliente nao cancela test drive cujo horario ja passou")
    void clienteNaoCancelaPassado() throws Exception {
        TestDrive passado = testDrives.save(new TestDrive(carro.getId(), ana.getId(), LocalDateTime.of(2030, 1, 5, 10, 0), LocalDateTime.of(2030, 1, 1, 9, 0)));
        cancelar(ana, passado.getId()).andExpect(status().isConflict());
    }

    // ---------------- RabbitMQ / logs ----------------

    @Test
    @DisplayName("agendar publica um evento de auditoria para o servico de logs")
    void publicaEvento() throws Exception {
        agendar(ana, pedido(carro.getId(), AMANHA_10H)).andExpect(status().isCreated());
        verify(rabbit, atLeastOnce()).convertAndSend(eq(""), eq("paulo.lojacarro.logs"), anyString(), any(MessagePostProcessor.class));
    }

    @Test
    @DisplayName("RabbitMQ fora do ar nao impede o agendamento (o dado ja foi salvo no banco)")
    void rabbitForaDoAr() throws Exception {
        doThrow(new AmqpConnectException(new RuntimeException("broker fora do ar")))
                .when(rabbit).convertAndSend(anyString(), anyString(), anyString(), any(MessagePostProcessor.class));
        agendar(ana, pedido(carro.getId(), AMANHA_10H)).andExpect(status().isCreated());
        assertThat(testDrives.count()).isEqualTo(1);
    }
}
