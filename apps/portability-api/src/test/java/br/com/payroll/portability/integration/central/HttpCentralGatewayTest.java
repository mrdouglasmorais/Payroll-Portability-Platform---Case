package br.com.payroll.portability.integration.central;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.method;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withStatus;

import br.com.payroll.portability.integration.integrity.HmacCanonical;
import br.com.payroll.portability.integration.integrity.HmacSigner;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;
import tools.jackson.databind.ObjectMapper;

class HttpCentralGatewayTest {

    private static final Instant FIXED = Instant.parse("2026-01-01T00:00:00Z");

    private MockRestServiceServer server;
    private HttpCentralGateway gateway;
    private HmacSigner signer;

    @BeforeEach
    void setUp() {
        CentralProperties properties = new CentralProperties();
        properties.setBaseUrl("http://central.test");
        properties.setHmacSecret("gateway-secret");
        properties.setHmacKeyId("gateway-key");
        signer = new HmacSigner(properties);
        RestClient.Builder builder = RestClient.builder();
        server = MockRestServiceServer.bindTo(builder).build();
        gateway =
                new HttpCentralGateway(
                        builder,
                        properties,
                        signer,
                        new ObjectMapper(),
                        Clock.fixed(FIXED, ZoneOffset.UTC));
    }

    @Test
    void createAuthorizationReturnsId() {
        byte[] body = "{\"autorizacaoId\":\"auth-9\"}".getBytes(StandardCharsets.UTF_8);
        expectSigned("POST", "http://central.test/autorizacoes", body, HttpStatus.OK);
        assertEquals("auth-9", gateway.createAuthorization("ben-1", "conv-1", "corr-1"));
        server.verify();
    }

    @Test
    void createAuthorizationRejectsMissingId() {
        byte[] body = "{\"autorizacaoId\":\"\"}".getBytes(StandardCharsets.UTF_8);
        expectSigned("POST", "http://central.test/autorizacoes", body, HttpStatus.OK);
        CentralException ex =
                assertThrows(
                        CentralException.class,
                        () -> gateway.createAuthorization("ben-1", "conv-1", "corr-1"));
        assertEquals(502, ex.statusCode());
    }

    @Test
    void fetchAgendaParsesArray() {
        byte[] body =
                ("[{\"parcelaId\":\"p1\",\"convenioId\":\"c1\",\"valor\":10.00,"
                                + "\"dataDesconto\":\"2026-12-01\",\"status\":\"OPEN\"}]")
                        .getBytes(StandardCharsets.UTF_8);
        expectSigned("GET", "http://central.test/beneficiarios/ben-1/agenda", body, HttpStatus.OK);
        List<CentralAgendaItem> items = gateway.fetchAgenda("ben-1", "corr-1");
        assertEquals(1, items.size());
        assertEquals("p1", items.get(0).parcelaId());
        assertEquals(0, new BigDecimal("10.00").compareTo(items.get(0).valor()));
        assertEquals(LocalDate.of(2026, 12, 1), items.get(0).dataDesconto());
    }

    @Test
    void fetchAgendaRejectsNonArray() {
        byte[] body = "{\"not\":\"array\"}".getBytes(StandardCharsets.UTF_8);
        expectSigned("GET", "http://central.test/beneficiarios/ben-1/agenda", body, HttpStatus.OK);
        assertThrows(CentralException.class, () -> gateway.fetchAgenda("ben-1", "corr-1"));
    }

    @Test
    void submitPortabilityReturnsProtocol() {
        byte[] body = "{\"protocolo\":\"prot-1\"}".getBytes(StandardCharsets.UTF_8);
        expectSigned("POST", "http://central.test/operacoes-portabilidade", body, HttpStatus.OK);
        String protocol =
                gateway.submitPortability(
                        new CentralPortabilityRequest(
                                "ben-1", List.of("p1"), "credor", "001", "1234", "56789-0"),
                        "idem-1",
                        "corr-1");
        assertEquals("prot-1", protocol);
    }

    @Test
    void pollStatusHandlesPending() {
        byte[] pending = "{\"status\":\"PENDENTE\"}".getBytes(StandardCharsets.UTF_8);
        expectSigned(
                "GET",
                "http://central.test/operacoes-portabilidade/prot-1",
                pending,
                HttpStatus.OK);
        assertTrue(gateway.pollStatus("prot-1", "corr-1").awaiting());
    }

    @Test
    void pollStatusHandlesTerminal() {
        byte[] confirmed = "{\"status\":\"CONFIRMADA\"}".getBytes(StandardCharsets.UTF_8);
        expectSigned(
                "GET",
                "http://central.test/operacoes-portabilidade/prot-1",
                confirmed,
                HttpStatus.OK);
        assertEquals("CONFIRMADA", gateway.pollStatus("prot-1", "corr-1").status());
    }

    @Test
    void pollStatusHandles204() {
        expectSigned(
                "GET",
                "http://central.test/operacoes-portabilidade/prot-1",
                new byte[0],
                HttpStatus.NO_CONTENT);
        assertTrue(gateway.pollStatus("prot-1", "corr-1").awaiting());
    }

    @Test
    void pollStatusRejectsMissingStatus() {
        byte[] body = "{\"motivoRejeicao\":\"x\"}".getBytes(StandardCharsets.UTF_8);
        expectSigned(
                "GET", "http://central.test/operacoes-portabilidade/prot-1", body, HttpStatus.OK);
        assertThrows(CentralException.class, () -> gateway.pollStatus("prot-1", "corr-1"));
    }

    @Test
    void http500BecomesTransientCentralException() {
        byte[] body = "{\"error\":\"down\"}".getBytes(StandardCharsets.UTF_8);
        expectSigned(
                "GET",
                "http://central.test/beneficiarios/ben-1/agenda",
                body,
                HttpStatus.INTERNAL_SERVER_ERROR);
        CentralException ex =
                assertThrows(CentralException.class, () -> gateway.fetchAgenda("ben-1", "corr-1"));
        assertTrue(ex.isTransientFailure());
        assertEquals(500, ex.statusCode());
    }

    @Test
    void missingHmacHeadersFailClosed() {
        server.expect(requestTo("http://central.test/beneficiarios/ben-1/agenda"))
                .andExpect(method(HttpMethod.GET))
                .andRespond(
                        withStatus(HttpStatus.OK)
                                .contentType(MediaType.APPLICATION_JSON)
                                .body("[]"));
        CentralException ex =
                assertThrows(CentralException.class, () -> gateway.fetchAgenda("ben-1", "corr-1"));
        assertEquals(502, ex.statusCode());
    }

    private void expectSigned(String httpMethod, String url, byte[] body, HttpStatus status) {
        server.expect(requestTo(url))
                .andExpect(method(HttpMethod.valueOf(httpMethod)))
                .andRespond(
                        request -> {
                            String requestNonce = request.getHeaders().getFirst("X-Nonce");
                            String correlationId =
                                    request.getHeaders().getFirst("X-Correlation-Id");
                            String path = url.substring("http://central.test".length());
                            String timestamp = Long.toString(FIXED.toEpochMilli());
                            String nonce = "resp-nonce";
                            String keyId = signer.keyId();
                            String canonical =
                                    HmacCanonical.responseString(
                                            httpMethod,
                                            path,
                                            "",
                                            body,
                                            timestamp,
                                            nonce,
                                            keyId,
                                            correlationId,
                                            requestNonce,
                                            status.value());
                            String signature = signer.sign(canonical);
                            return withStatus(status)
                                    .contentType(MediaType.APPLICATION_JSON)
                                    .header("X-Signature", signature)
                                    .header("X-Timestamp", timestamp)
                                    .header("X-Nonce", nonce)
                                    .header("X-Key-Id", keyId)
                                    .body(body)
                                    .createResponse(request);
                        });
    }
}
