package br.org.edu.ifrn.carros.demo;

import br.org.edu.ifrn.carros.config.UsuariosDemoInicializador;
import br.org.edu.ifrn.carros.config.VeiculosDemoInicializador;
import br.org.edu.ifrn.carros.support.BaseIntegrationTest;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.ApplicationContext;

import static org.assertj.core.api.Assertions.assertThat;

/** Sem DEMO_USERS_ENABLED / DEMO_CARS_ENABLED os inicializadores de demonstracao nem existem. */
class DadosDemoDesabilitadosIT extends BaseIntegrationTest {
    @Autowired ApplicationContext contexto;

    @Test
    @DisplayName("por padrao (desabilitado) nenhum inicializador de demonstracao e criado")
    void desabilitadoPorPadrao() {
        assertThat(contexto.getBeanNamesForType(UsuariosDemoInicializador.class)).isEmpty();
        assertThat(contexto.getBeanNamesForType(VeiculosDemoInicializador.class)).isEmpty();
    }
}
