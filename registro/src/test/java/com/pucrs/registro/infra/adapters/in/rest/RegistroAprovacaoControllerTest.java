package com.pucrs.registro.infra.adapters.in.rest;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.pucrs.registro.domain.model.RegistroAprovacao;
import com.pucrs.registro.domain.ports.out.RegistroAprovacaoRepository;
import com.pucrs.registro.infra.adapters.in.rest.dto.RegistroResumoResponse;
import java.time.LocalDateTime;
import java.util.Arrays;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.RestClient;

// sobe o contexto web real (porta aleatória) e confere a consulta REST de docs/api/mensagens.md;
// o listener do RabbitMQ fica desligado porque aqui o que se testa é a consulta, não o consumo
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
        properties = {"spring.datasource.url=jdbc:h2:mem:registro-it;DB_CLOSE_DELAY=-1",
                "eureka.client.enabled=false", "spring.rabbitmq.listener.simple.auto-startup=false"})
class RegistroAprovacaoControllerTest {

    @LocalServerPort
    int porta;

    @Autowired
    RegistroAprovacaoRepository registros;

    RestClient http;

    @BeforeEach
    void montarCliente() {
        http = RestClient.create("http://localhost:" + porta);
    }

    @Test
    void buscarAprovacaoDePlanoSemRegistroDa404() {
        HttpClientErrorException.NotFound erro = assertThrows(HttpClientErrorException.NotFound.class,
                () -> http.get().uri("/aprovacoes/999999").retrieve().toBodilessEntity());

        assertEquals(404, erro.getStatusCode().value());
    }

    @Test
    void buscarAprovacaoRegistradaDevolveOConteudoExatamenteComoChegou() {
        String conteudoOriginal = "{\"eventoId\":\"evt-1\",\"plano\":{\"id\":1}}";
        registros.salvar(new RegistroAprovacao("evt-1", 1L, LocalDateTime.of(2026, 10, 19, 10, 0),
                LocalDateTime.now(), conteudoOriginal));

        String resposta = http.get().uri("/aprovacoes/1").retrieve().body(String.class);

        assertEquals(conteudoOriginal, resposta);
    }

    @Test
    void listarAprovacoesTrazOResumoDeTodasAsRegistradas() {
        registros.salvar(new RegistroAprovacao("evt-10", 10L, LocalDateTime.of(2026, 10, 19, 11, 0),
                LocalDateTime.now(), "{\"eventoId\":\"evt-10\"}"));
        registros.salvar(new RegistroAprovacao("evt-11", 11L, LocalDateTime.of(2026, 10, 19, 12, 0),
                LocalDateTime.now(), "{\"eventoId\":\"evt-11\"}"));

        RegistroResumoResponse[] resposta = http.get().uri("/aprovacoes").retrieve().body(RegistroResumoResponse[].class);

        List<Long> planos = Arrays.stream(resposta).map(RegistroResumoResponse::planoId).toList();
        assertTrue(planos.containsAll(List.of(10L, 11L)));
    }
}
