package br.org.edu.ifrn.logs.messaging;

import br.org.edu.ifrn.logs.model.LogOperacao;
import br.org.edu.ifrn.logs.repository.LogOperacaoRepository;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.core.MessageProperties;
import org.springframework.amqp.rabbit.core.RabbitTemplate;

import java.nio.charset.StandardCharsets;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** Teste unitario do consumidor de logs: o RabbitMQ e o banco sao simulados com Mockito. */
class LogConsumerTest {
    private final LogOperacaoRepository repository = mock(LogOperacaoRepository.class);
    private final RabbitTemplate rabbit = mock(RabbitTemplate.class);
    private final LogConsumer consumer = new LogConsumer(new ObjectMapper(), repository, rabbit);

    private static Message mensagem(String json, String replyTo) {
        MessageProperties props = new MessageProperties();
        props.setReplyTo(replyTo);
        return new Message(json.getBytes(StandardCharsets.UTF_8), props);
    }

    private static String evento(String id, String modulo) {
        return "{\"eventoId\":\"" + id + "\",\"modulo\":\"" + modulo + "\",\"acao\":\"LOGIN\",\"entidadeId\":3,"
                + "\"descricao\":\"Login de Ana\",\"ocorridoEm\":\"2030-01-07T13:00:00Z\",\"usuario\":\"ana@teste.local\"}";
    }

    @Test
    @DisplayName("evento novo e gravado com horario, usuario, acao e detalhes")
    void gravaEventoNovo() throws Exception {
        when(repository.existsById("e1")).thenReturn(false);

        consumer.receber(mensagem(evento("e1", "USUARIOS"), null));

        ArgumentCaptor<LogOperacao> salvo = ArgumentCaptor.forClass(LogOperacao.class);
        verify(repository).saveAndFlush(salvo.capture());
        assertThat(salvo.getValue().getAcao()).isEqualTo("LOGIN");
        assertThat(salvo.getValue().getUsuario()).isEqualTo("ana@teste.local");
        assertThat(salvo.getValue().getDescricao()).isEqualTo("Login de Ana");
        assertThat(salvo.getValue().getModulo()).isEqualTo("USUARIOS");
        assertThat(salvo.getValue().getOcorridoEm()).isNotNull();
    }

    @Test
    @DisplayName("mensagem repetida (mesmo eventoId) nao e gravada duas vezes")
    void ignoraDuplicada() throws Exception {
        when(repository.existsById("e1")).thenReturn(true);

        consumer.receber(mensagem(evento("e1", "USUARIOS"), null));

        verify(repository, never()).saveAndFlush(any());
    }

    @Test
    @DisplayName("mensagem sem eventoId e rejeitada")
    void rejeitaSemEventoId() {
        assertThatThrownBy(() -> consumer.receber(mensagem(evento("", "USUARIOS"), null)))
                .isInstanceOf(IllegalArgumentException.class);
        verify(repository, never()).saveAndFlush(any());
    }

    @Test
    @DisplayName("somente o modulo ADM recebe a mensagem de retorno")
    void respondeSoParaAdm() throws Exception {
        consumer.receber(mensagem(evento("e2", "USUARIOS"), "fila.resposta"));
        verify(rabbit, never()).convertAndSend(anyString(), anyString(), any(Object.class));

        consumer.receber(mensagem(evento("e3", "ADM"), "fila.resposta"));
        verify(rabbit).convertAndSend(eq(""), eq("fila.resposta"), any(Object.class));
    }

    @Test
    @DisplayName("formato antigo de evento de carro continua sendo aceito")
    void aceitaFormatoAntigo() throws Exception {
        String antigo = "{\"eventoId\":\"c1\",\"acao\":\"CARRO_CRIADO\",\"carroId\":8,\"modelo\":\"Fiat Uno\","
                + "\"ano\":2020,\"preco\":30000,\"ocorridoEm\":\"2030-01-07T13:00:00Z\",\"usuario\":\"admin@teste.local\"}";

        consumer.receber(mensagem(antigo, null));

        ArgumentCaptor<LogOperacao> salvo = ArgumentCaptor.forClass(LogOperacao.class);
        verify(repository).saveAndFlush(salvo.capture());
        assertThat(salvo.getValue().getModulo()).isEqualTo("CARROS");
        assertThat(salvo.getValue().getEntidadeId()).isEqualTo(8L);
    }
}
