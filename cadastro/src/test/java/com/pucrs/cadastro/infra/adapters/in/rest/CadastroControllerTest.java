package com.pucrs.cadastro.infra.adapters.in.rest;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.pucrs.cadastro.infra.adapters.in.rest.dto.AeroportoRequest;
import com.pucrs.cadastro.infra.adapters.in.rest.dto.AeroportoResponse;
import com.pucrs.cadastro.infra.adapters.in.rest.dto.AeroviaRequest;
import com.pucrs.cadastro.infra.adapters.in.rest.dto.AeroviaResponse;
import com.pucrs.cadastro.infra.adapters.in.rest.dto.VagasResponse;
import java.util.Arrays;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.ResponseEntity;
import org.springframework.web.client.HttpStatusCodeException;
import org.springframework.web.client.RestClient;

// sobe o contexto web real (porta aleatória) e confere os contratos de docs/api/cadastro.md
// fim a fim: 201/404/409, Location e a carga inicial, sem tocar no arquivo H2 de verdade
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
        properties = {"spring.datasource.url=jdbc:h2:mem:cadastro-it;DB_CLOSE_DELAY=-1",
                "eureka.client.enabled=false"})
class CadastroControllerTest {

    @LocalServerPort
    int porta;

    RestClient http;

    @BeforeEach
    void montarCliente() {
        http = RestClient.create("http://localhost:" + porta);
    }

    private HttpStatusCode status(Runnable chamada) {
        try {
            chamada.run();
            throw new AssertionError("esperava uma resposta de erro");
        } catch (HttpStatusCodeException e) {
            return e.getStatusCode();
        }
    }

    @Test
    void listarAeroportosTrazAsQuatroDaCargaInicial() {
        AeroportoResponse[] resposta = http.get().uri("/aeroportos").retrieve().body(AeroportoResponse[].class);

        List<String> codigos = Arrays.stream(resposta).map(AeroportoResponse::codigo).toList();
        assertTrue(codigos.containsAll(List.of("POA", "FLN", "CWB", "GRU")));
    }

    @Test
    void buscarVagasDeAeroportoExistente() {
        VagasResponse resposta = http.get().uri("/aeroportos/FLN/vagas").retrieve().body(VagasResponse.class);

        assertEquals("FLN", resposta.aeroporto());
        assertEquals(16, resposta.vagas().size());
    }

    @Test
    void buscarAeroportoInexistenteDa404() {
        HttpStatusCode codigo = status(() -> http.get().uri("/aeroportos/ZZZ").retrieve().toBodilessEntity());

        assertEquals(404, codigo.value());
    }

    @Test
    void cadastrarAeroportoNovoDa201ComLocationEVagasNumeradas() {
        ResponseEntity<AeroportoResponse> resposta = http.post().uri("/aeroportos")
                .body(new AeroportoRequest("SDU", "Santos Dumont", 5))
                .retrieve().toEntity(AeroportoResponse.class);

        assertEquals(201, resposta.getStatusCode().value());
        assertTrue(resposta.getHeaders().getLocation().toString().endsWith("/aeroportos/SDU"));
        assertEquals(5, resposta.getBody().quantidadeVagas());

        VagasResponse vagas = http.get().uri("/aeroportos/SDU/vagas").retrieve().body(VagasResponse.class);
        assertEquals(List.of(1, 2, 3, 4, 5), vagas.vagas());
    }

    @Test
    void cadastrarAeroportoComCodigoRepetidoDa409() {
        HttpStatusCode codigo = status(() -> http.post().uri("/aeroportos")
                .body(new AeroportoRequest("POA", "Outro nome", 1)).retrieve().toBodilessEntity());

        assertEquals(409, codigo.value());
    }

    @Test
    void buscarAeroviaExistenteDaOrigemEDestino() {
        AeroviaResponse resposta = http.get().uri("/aerovias/R1").retrieve().body(AeroviaResponse.class);

        assertEquals("POA", resposta.origem());
        assertEquals("FLN", resposta.destino());
    }

    @Test
    void listarAeroviasFiltradasPorOrigemTrazSoAsQueSaemDali() {
        AeroviaResponse[] resposta = http.get().uri("/aerovias?origem=POA").retrieve().body(AeroviaResponse[].class);

        assertTrue(Arrays.stream(resposta).allMatch(a -> a.origem().equals("POA")));
    }

    @Test
    void cadastrarAeroviaComAeroportoInexistenteDa404() {
        HttpStatusCode codigo = status(() -> http.post().uri("/aerovias")
                .body(new AeroviaRequest("R100", "ZZZ", "FLN", 100.0)).retrieve().toBodilessEntity());

        assertEquals(404, codigo.value());
    }

    @Test
    void cadastrarAeroviaComIdRepetidoDa409() {
        HttpStatusCode codigo = status(() -> http.post().uri("/aerovias")
                .body(new AeroviaRequest("R1", "POA", "CWB", 999.0)).retrieve().toBodilessEntity());

        assertEquals(409, codigo.value());
    }

    @Test
    void cadastrarAeroviaNovaDa201() {
        ResponseEntity<AeroviaResponse> resposta = http.post().uri("/aerovias")
                .body(new AeroviaRequest("R9", "POA", "GRU", 1000.0))
                .retrieve().toEntity(AeroviaResponse.class);

        assertEquals(201, resposta.getStatusCode().value());
        assertTrue(resposta.getHeaders().getLocation().toString().endsWith("/aerovias/R9"));
    }
}
