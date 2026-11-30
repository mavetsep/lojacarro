package br.org.edu.ifrn.selenium.testes;

import br.org.edu.ifrn.selenium.suporte.BaseSeleniumTest;
import br.org.edu.ifrn.selenium.suporte.Configuracao;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.openqa.selenium.WebElement;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Cada teste cria os proprios clientes e veiculos, entao nenhum depende de outro nem da ordem de execucao. */
class TestDriveTest extends BaseSeleniumTest {
    private static final String SENHA = Configuracao.SENHA_PADRAO;

    private String tokenAdmin;
    private String emailAna;
    private String emailBruno;
    private long idAna;
    private long idBruno;
    private String tokenAna;
    private String tokenBruno;
    private String modelo;
    private long carroId;
    private LocalDate dia;

    @BeforeEach
    void montarDados() {
        tokenAdmin = api.tokenAdmin();
        emailAna = novoEmail();
        emailBruno = novoEmail();
        idAna = api.registrarCliente("Ana Cliente", emailAna, SENHA);
        idBruno = api.registrarCliente("Bruno Cliente", emailBruno, SENHA);
        tokenAna = api.login(emailAna, SENHA);
        tokenBruno = api.login(emailBruno, SENHA);
        modelo = "Drive" + unico();
        carroId = api.criarCarro(tokenAdmin, "Mazda", modelo, 2022, 90000);
        dia = diaUtil(5);
    }

    private List<WebElement> linhas() { return todos("td-linha"); }

    private WebElement linhaDo(String nomeDoModelo) {
        return espera.until(d -> linhas().stream().filter(l -> l.getText().contains(nomeDoModelo)).findFirst().orElse(null));
    }

    private void abrirMeusAgendamentos(String email) {
        entrarComToken(email, SENHA, "testes");
        esperarVisivel("tabela-test-drives");
    }

    private void agendarPelaTela(long carro, String dataHoraLocal) {
        clicar("btn-agendar-td");
        escolher("td-carro", String.valueOf(carro));
        preencherDataHora("td-data", dataHoraLocal);
        clicar("td-agendar");
    }

    // ---------------- visitante ----------------

    @Test
    @DisplayName("visitante nao ve agendamentos nem opcoes privadas de agendamento")
    void visitanteNaoVisualizaAgendamentos() {
        abrir("inicio");
        esperarVisivel("btn-entrar");
        assertFalse(existe("nav-testes"));
        assertFalse(existe("nav-usuarios"));
        assertFalse(existe("nav-vendas"));
        assertFalse(existe("nav-financeiro"));
        String pagina = textoDaPagina();
        assertFalse(pagina.contains("Meus agendamentos"));
        assertFalse(pagina.contains("Test-drives agendados"));
        assertFalse(existe("tabela-test-drives"));
    }

    @Test
    @DisplayName("visitante que abre o endereco da pagina de agendamentos e levado ao login e, depois de entrar, volta para ela")
    void visitanteNaoAcessaPaginaProtegidaDiretamente() {
        abrir("testes");
        esperarVisivel("auth-email");
        assertFalse(existe("tabela-test-drives"));
        assertEquals("#/login", hashAtual());

        preencher("auth-email", emailAna);
        preencher("auth-senha", SENHA);
        clicar("auth-enviar");
        esperarVisivel("tabela-test-drives");
        assertEquals("#/testes", hashAtual());
    }

    @Test
    @DisplayName("visitante que tenta agendar pelo veiculo e levado ao login")
    void visitanteNaoConsegueAgendar() {
        abrir("carros");
        buscarVeiculo(modelo);
        clicar(cartaoDoVeiculo(modelo).findElement(id("car-agendar")));
        esperarVisivel("auth-email");
        assertFalse(existe("td-data"));
        assertFalse(existe("td-agendar"));
    }

    @Test
    @DisplayName("a API recusa visitante nas rotas de agendamento: 401")
    void apiRecusaVisitante() {
        assertEquals(401, api.enviar("GET", "/test-drives", null, null).status());
        assertEquals(401, api.enviar("GET", "/test-drives/meus", null, null).status());
        assertEquals(401, api.agendar(null, carroId, horario(dia, "10:00"), null).status());
        long id = api.agendarOk(tokenAna, carroId, horario(dia, "10:00"));
        assertEquals(401, api.enviar("GET", "/test-drives/" + id, null, null).status());
        assertEquals(401, api.enviar("PATCH", "/test-drives/" + id + "/cancelar", null, null).status());
    }

    // ---------------- cliente ----------------

    @Test
    @DisplayName("cliente agenda test-drive pelo veiculo e ve o agendamento na lista")
    void clienteAgendaTestDrive() {
        entrarComToken(emailAna, SENHA, "carros");
        buscarVeiculo(modelo);
        clicar(cartaoDoVeiculo(modelo).findElement(id("car-agendar")));
        preencherDataHora("td-data", dia + "T10:00");
        clicar("td-agendar");
        esperarToastContendo("Test-drive agendado");

        abrirPagina("testes");
        WebElement linha = linhaDo(modelo);
        assertEquals("AGENDADO", linha.getAttribute("data-status"));
        assertTrue(linha.getText().contains("Agendado"));
        // gravado no servidor para a Ana
        List<Map<String, Object>> meus = api.meusTestDrives(tokenAna);
        assertEquals(1, meus.size());
        assertEquals(horario(dia, "10:00"), meus.get(0).get("dataHora"));
    }

    @Test
    @DisplayName("cliente ve os proprios agendamentos e a lista atualiza depois de agendar")
    void clienteVeSeusAgendamentosEListaAtualiza() {
        abrirMeusAgendamentos(emailAna);
        espera.until(d -> existe("vazio"));
        assertEquals(0, linhas().size());

        agendarPelaTela(carroId, dia + "T11:00");
        esperarToastContendo("Test-drive agendado");
        espera.until(d -> linhas().stream().anyMatch(l -> l.getText().contains(modelo)));
        assertFalse(existe("vazio"));
    }

    @Test
    @DisplayName("cliente nao ve agendamentos de outros clientes")
    void clienteNaoVeAgendamentosDeOutros() {
        String modeloDoBruno = "DoBruno" + unico();
        long carroDoBruno = api.criarCarro(tokenAdmin, "Subaru", modeloDoBruno, 2021, 80000);
        api.agendarOk(tokenBruno, carroDoBruno, horario(dia, "09:00"));
        api.agendarOk(tokenAna, carroId, horario(dia, "10:00"));

        abrirMeusAgendamentos(emailAna);
        linhaDo(modelo);
        assertEquals(1, linhas().size());
        assertFalse(textoDaPagina().contains(modeloDoBruno));
        assertFalse(textoDaPagina().contains("Bruno Cliente"));
    }

    @Test
    @DisplayName("data no passado e recusada com mensagem")
    void tentativaDeAgendamentoEmDataPassada() {
        abrirMeusAgendamentos(emailAna);
        agendarPelaTela(carroId, LocalDate.now().minusDays(3) + "T10:00");
        esperarToastContendo("devem ser futuros");
        assertTrue(existe("td-agendar"), "o formulario continua aberto para corrigir");
        assertEquals(0, api.meusTestDrives(tokenAna).size());
    }

    @Test
    @DisplayName("horario fora do expediente e recusado com mensagem")
    void tentativaDeAgendamentoForaDoExpediente() {
        abrirMeusAgendamentos(emailAna);
        agendarPelaTela(carroId, dia + "T22:00");
        esperarToastContendo("fora do expediente");
        assertEquals(0, api.meusTestDrives(tokenAna).size());
    }

    @Test
    @DisplayName("horario ja ocupado por outro cliente e recusado")
    void tentativaDeAgendamentoEmHorarioOcupado() {
        api.agendarOk(tokenBruno, carroId, horario(dia, "10:00"));
        abrirMeusAgendamentos(emailAna);
        agendarPelaTela(carroId, dia + "T10:00");
        esperarToastContendo("ja possui um test drive agendado neste horario");
        assertEquals(0, api.meusTestDrives(tokenAna).size());
    }

    @Test
    @DisplayName("agendar sem preencher a data e bloqueado pelo formulario")
    void tentativaDeAgendamentoComCamposVazios() {
        abrirMeusAgendamentos(emailAna);
        clicar("btn-agendar-td");
        esperarVisivel("td-data");
        assertFalse(campoValido("td-data"));
        clicar("td-agendar");
        assertTrue(existe("td-data"), "o formulario deve continuar aberto");
        assertFalse(existe("toast"));
        assertEquals(0, api.meusTestDrives(tokenAna).size());
    }

    @Test
    @DisplayName("agendamento duplicado do mesmo cliente para o mesmo veiculo e recusado")
    void tentativaDeAgendamentoDuplicado() {
        api.agendarOk(tokenAna, carroId, horario(dia, "10:00"));
        abrirMeusAgendamentos(emailAna);
        agendarPelaTela(carroId, dia + "T15:00");
        esperarToastContendo("ja tem um test drive agendado para este veiculo");
        assertEquals(1, api.meusTestDrives(tokenAna).size());
    }

    @Test
    @DisplayName("cliente cancela o agendamento, a lista atualiza e o horario fica livre")
    void cancelamentoDeAgendamento() {
        api.agendarOk(tokenAna, carroId, horario(dia, "10:00"));
        abrirMeusAgendamentos(emailAna);
        WebElement linha = linhaDo(modelo);
        clicar(linha.findElement(id("td-cancelar")));
        esperarToastContendo("Agendamento cancelado");
        espera.until(d -> "CANCELADO".equals(linhaDo(modelo).getAttribute("data-status")));
        assertTrue(linhaDo(modelo).findElements(id("td-cancelar")).isEmpty());
        // o horario voltou a ficar disponivel para outro cliente
        assertEquals(201, api.agendar(tokenBruno, carroId, horario(dia, "10:00"), null).status());
    }

    @Test
    @DisplayName("reagendar: cancelar e marcar um novo horario atualiza a lista")
    void reagendamentoPorCancelamentoENovoAgendamento() {
        api.agendarOk(tokenAna, carroId, horario(dia, "10:00"));
        abrirMeusAgendamentos(emailAna);
        clicar(linhaDo(modelo).findElement(id("td-cancelar")));
        esperarToastContendo("Agendamento cancelado");
        espera.until(d -> linhas().stream().anyMatch(l -> "CANCELADO".equals(l.getAttribute("data-status"))));

        agendarPelaTela(carroId, dia + "T14:00");
        esperarToastContendo("Test-drive agendado");
        espera.until(d -> linhas().size() == 2);
        assertEquals(1, linhas().stream().filter(l -> "AGENDADO".equals(l.getAttribute("data-status"))).count());
    }

    @Test
    @DisplayName("veiculo vendido deixa de aceitar agendamento e os futuros sao cancelados")
    void veiculoVendidoCancelaAgendamento() {
        api.agendarOk(tokenAna, carroId, horario(dia, "10:00"));
        assertEquals(200, api.alterarStatusCarro(tokenAdmin, carroId, "VENDIDO").status());
        abrirMeusAgendamentos(emailAna);
        espera.until(d -> "CANCELADO".equals(linhaDo(modelo).getAttribute("data-status")));
    }

    // ---------------- perfis ----------------

    @Test
    @DisplayName("vendedor e administrador veem os agendamentos de todos os clientes")
    void perfisAutorizadosVisualizamTodosOsAgendamentos() {
        String modeloDoBruno = "Bruno" + unico();
        long carroDoBruno = api.criarCarro(tokenAdmin, "Subaru", modeloDoBruno, 2021, 80000);
        api.agendarOk(tokenAna, carroId, horario(dia, "10:00"));
        api.agendarOk(tokenBruno, carroDoBruno, horario(dia, "11:00"));
        String emailVendedor = "vendedor-" + unico() + "@teste.local";
        api.criarUsuario(tokenAdmin, "Vera Vendedora", emailVendedor, SENHA, "VENDEDOR");

        abrirMeusAgendamentos(emailVendedor);
        assertTrue(linhaDo(modelo).getText().contains("Ana Cliente"));
        assertTrue(linhaDo(modeloDoBruno).getText().contains("Bruno Cliente"));
        assertTrue(textoDaPagina().contains("Todos os agendamentos"));

        sair();
        abrirMeusAgendamentos(Configuracao.ADMIN_EMAIL, Configuracao.ADMIN_SENHA);
        linhaDo(modelo);
        linhaDo(modeloDoBruno);
    }

    private void abrirMeusAgendamentos(String email, String senha) {
        entrarComToken(email, senha, "testes");
        esperarVisivel("tabela-test-drives");
    }

    @Test
    @DisplayName("vendedor agenda test-drive em nome de um cliente")
    void vendedorAgendaParaCliente() {
        String emailVendedor = "vendedor-" + unico() + "@teste.local";
        api.criarUsuario(tokenAdmin, "Vera Vendedora", emailVendedor, SENHA, "VENDEDOR");
        abrirMeusAgendamentos(emailVendedor);
        clicar("btn-agendar-td");
        escolher("td-carro", String.valueOf(carroId));
        escolher("td-cliente", String.valueOf(idAna));
        preencherDataHora("td-data", dia + "T16:00");
        clicar("td-agendar");
        esperarToastContendo("Test-drive agendado");
        assertEquals(1, api.meusTestDrives(tokenAna).size());
        assertTrue(linhaDo(modelo).getText().contains("Ana Cliente"));
    }

    @Test
    @DisplayName("funcionario nao conclui test-drive que ainda nao aconteceu")
    void concluirTestDriveFuturoEhRecusado() {
        api.agendarOk(tokenAna, carroId, horario(dia, "10:00"));
        String emailVendedor = "vendedor-" + unico() + "@teste.local";
        api.criarUsuario(tokenAdmin, "Vera Vendedora", emailVendedor, SENHA, "VENDEDOR");
        abrirMeusAgendamentos(emailVendedor);
        clicar(linhaDo(modelo).findElement(id("td-concluir")));
        esperarToastContendo("ainda nao comecou");
        assertEquals("AGENDADO", linhaDo(modelo).getAttribute("data-status"));
    }

    @Test
    @DisplayName("cliente nao tem as operacoes de funcionario na tela nem na API")
    void bloqueioDeOperacoesNaoPermitidasParaCliente() {
        long idDoBruno = api.agendarOk(tokenBruno, carroId, horario(dia, "10:00"));
        String modeloB = "Outro" + unico();
        long carroDaAna = api.criarCarro(tokenAdmin, "Audi", modeloB, 2022, 150000);
        long idDaAna = api.agendarOk(tokenAna, carroDaAna, horario(dia, "10:00"));

        abrirMeusAgendamentos(emailAna);
        WebElement linha = linhaDo(modeloB);
        assertTrue(linha.findElements(id("td-concluir")).isEmpty(), "cliente nao conclui test-drive");
        assertFalse(textoDaPagina().contains("Todos os agendamentos"));
        clicar("btn-agendar-td");
        esperarVisivel("td-data");
        assertFalse(existe("td-cliente"), "cliente nao escolhe outro cliente");

        // direto na API: sem passar pela tela
        assertEquals(403, api.enviar("GET", "/test-drives", tokenAna, null).status());
        assertEquals(403, api.enviar("PATCH", "/test-drives/" + idDaAna + "/status", tokenAna, "{\"status\":\"CONCLUIDO\"}").status());
        assertEquals(404, api.enviar("GET", "/test-drives/" + idDoBruno, tokenAna, null).status());
        assertEquals(404, api.enviar("PATCH", "/test-drives/" + idDoBruno + "/cancelar", tokenAna, null).status());
        assertEquals(403, api.agendar(tokenAna, carroId, horario(dia, "15:00"), idBruno).status());
    }

    // ---------------- logout ----------------

    @Test
    @DisplayName("depois do logout os agendamentos nao aparecem mais nem por endereco direto")
    void bloqueioDeAcessoAosAgendamentosAposLogout() {
        api.agendarOk(tokenAna, carroId, horario(dia, "10:00"));
        abrirMeusAgendamentos(emailAna);
        linhaDo(modelo);

        sair();
        // o veiculo continua aparecendo no catalogo publico; o que nao pode sobrar e o agendamento
        assertFalse(existe("td-linha"), "os agendamentos do usuario anterior nao podem ficar na tela");
        assertFalse(textoDaPagina().contains("Ana Cliente"));
        assertFalse(textoDaPagina().contains("Meus agendamentos"));
        assertFalse(existe("nav-testes"));

        abrir("testes");
        esperarVisivel("auth-email");
        assertFalse(existe("td-linha"));
        assertEquals("#/login", hashAtual());

        // tambem depois de recarregar a pagina
        driver.navigate().refresh();
        esperarVisivel("auth-email");
        assertFalse(existe("tabela-test-drives"));
    }
}
