package com.coworkhub;

import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.MethodOrderer;
import org.junit.jupiter.api.Order;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInstance;
import org.junit.jupiter.api.TestMethodOrder;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.core.env.Environment;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * The 14 acceptance scenarios of the requirements document, run against the real application and MySQL with
 * a fixed clock (2030-06-03T09:00). Every start of this context recreates the schema and reloads import.sql.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
        properties = "app.clock.fixed=2030-06-03T09:00:00")
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
@TestMethodOrder(MethodOrderer.OrderAnnotation.class)
class AcceptanceScenariosTest {

    record Resp(int status, String body) {
    }

    @Autowired
    Environment environment;

    private final HttpClient http = HttpClient.newHttpClient();
    private String adminToken;
    private String anaToken;
    private String carlosToken;
    private String carlosBookingId;

    @BeforeAll
    void login() throws Exception {
        adminToken = login("admin", "admin123");
        anaToken = login("ana", "ana123");
        carlosToken = login("carlos", "carlos123");
    }

    // ------------------------------------------------------------------ scenarios

    @Test
    @Order(1)
    void scenario01_bookFreeRoomWithTwoServices() throws Exception {
        Resp r = createBooking(adminToken, 2, 1, "2030-06-10T10:00:00", "2030-06-10T12:00:00", 6,
                ",\"services\":[{\"serviceId\":1,\"quantity\":2},{\"serviceId\":3,\"quantity\":1}]");
        assertThat(r.status()).isEqualTo(201);
        assertThat(r.body()).contains("\"servicesCost\":44000").contains("\"totalCost\":44000");
        carlosBookingId = field(r.body(), "id");
    }

    @Test
    @Order(2)
    void scenario02_overlappingBookingIsRejected() throws Exception {
        Resp r = createBooking(adminToken, 4, 1, "2030-06-10T11:00:00", "2030-06-10T13:00:00", 3, "");
        assertThat(r.status()).isEqualTo(409);
        assertThat(r.body()).contains("\"codigo\":\"RN-01\"");
    }

    @Test
    @Order(3)
    void scenario03_backToBackBookingsAreAllowed() throws Exception {
        assertThat(createBooking(adminToken, 3, 2, "2030-06-11T09:00:00", "2030-06-11T10:00:00", 3, "").status())
                .isEqualTo(201);
        assertThat(createBooking(adminToken, 4, 2, "2030-06-11T10:00:00", "2030-06-11T11:00:00", 3, "").status())
                .isEqualTo(201);
    }

    @Test
    @Order(4)
    void scenario04_invalidDurationOrOutsideOpeningHours() throws Exception {
        Resp fortyFive = createBooking(adminToken, 2, 3, "2030-06-12T10:00:00", "2030-06-12T10:45:00", 2, "");
        assertThat(fortyFive.status()).isEqualTo(409);
        assertThat(fortyFive.body()).contains("RN-02");
        Resp outside = createBooking(adminToken, 2, 3, "2030-06-12T21:00:00", "2030-06-12T22:00:00", 2, "");
        assertThat(outside.status()).isEqualTo(409);
        assertThat(outside.body()).contains("RN-03");
    }

    @Test
    @Order(5)
    void scenario05_cancelWith30HoursNoticeHasNoFee() throws Exception {
        Resp created = createBooking(adminToken, 3, 4, "2030-06-04T15:00:00", "2030-06-04T16:00:00", 1, "");
        assertThat(created.status()).isEqualTo(201);
        Resp cancelled = call("POST", "/api/reservas/" + field(created.body(), "id") + "/cancelar", adminToken, null);
        assertThat(cancelled.status()).isEqualTo(200);
        assertThat(cancelled.body()).contains("\"cancellationFee\":0").contains("CANCELLED");
    }

    @Test
    @Order(6)
    void scenario06_cancelWith5HoursNoticeChargesHalf() throws Exception {
        // Ana (plan Basico, 4 included hours) books 6 h: 2 extra hours = 2 x 50000 x 0.90 = 90000
        Resp created = createBooking(adminToken, 1, 1, "2030-06-03T14:00:00", "2030-06-03T20:00:00", 3, "");
        assertThat(created.status()).isEqualTo(201);
        assertThat(created.body()).contains("\"roomCost\":90000");
        Resp cancelled = call("POST", "/api/reservas/" + field(created.body(), "id") + "/cancelar", adminToken, null);
        assertThat(cancelled.status()).isEqualTo(200);
        assertThat(cancelled.body()).contains("\"cancellationFee\":45000");
    }

    @Test
    @Order(7)
    void scenario07_cancelWith1HourNoticeIsRejected() throws Exception {
        Resp created = createBooking(adminToken, 3, 2, "2030-06-03T10:00:00", "2030-06-03T11:00:00", 3, "");
        assertThat(created.status()).isEqualTo(201);
        Resp cancelled = call("POST", "/api/reservas/" + field(created.body(), "id") + "/cancelar", adminToken, null);
        assertThat(cancelled.status()).isEqualTo(409);
        assertThat(cancelled.body()).contains("RN-08");
    }

    @Test
    @Order(8)
    void scenario08_confirmCancelledBookingIsRejected() throws Exception {
        Resp created = createBooking(adminToken, 3, 3, "2030-06-05T10:00:00", "2030-06-05T11:00:00", 3, "");
        String id = field(created.body(), "id");
        assertThat(call("POST", "/api/reservas/" + id + "/cancelar", adminToken, null).status()).isEqualTo(200);
        Resp confirm = call("POST", "/api/reservas/" + id + "/confirmar", adminToken, null);
        assertThat(confirm.status()).isEqualTo(409);
        assertThat(confirm.body()).contains("RN-09");
    }

    @Test
    @Order(9)
    void scenario09_memberCannotReadAnotherMembersBooking() throws Exception {
        Resp r = call("GET", "/api/reservas/" + carlosBookingId, anaToken, null);
        assertThat(r.status()).isEqualTo(403);
        assertThat(call("GET", "/api/reservas/" + carlosBookingId, carlosToken, null).status()).isEqualTo(200);
    }

    @Test
    @Order(10)
    void scenario10_missingOrTamperedTokenIsRejected() throws Exception {
        assertThat(call("GET", "/api/sedes", null, null).status()).isEqualTo(401);
        Resp tampered = call("GET", "/api/sedes", adminToken + "x", null);
        assertThat(tampered.status()).isEqualTo(401);
        assertThat(tampered.body()).contains("\"codigo\":\"UNAUTHORIZED\"");
    }

    @Test
    @Order(11)
    void scenario11_deleteRoomWithBookingsIsRejected() throws Exception {
        Resp r = call("DELETE", "/api/salas/1", adminToken, null);
        assertThat(r.status()).isEqualTo(409);
        assertThat(r.body()).contains("RN-12");
    }

    @Test
    @Order(12)
    void scenario12_createLocationWithoutNameIsRejected() throws Exception {
        Resp r = call("POST", "/api/sedes", adminToken,
                "{\"city\":\"Cali\",\"address\":\"Calle 1\",\"openingTime\":\"08:00\",\"closingTime\":\"18:00\"}");
        assertThat(r.status()).isEqualTo(400);
        assertThat(r.body()).contains("\"codigo\":\"VALIDATION_ERROR\"");
    }

    @Test
    @Order(13)
    void scenario13_simultaneousBookingsOnlyOneSucceeds() throws Exception {
        ExecutorService pool = Executors.newFixedThreadPool(2);
        CountDownLatch go = new CountDownLatch(1);
        try {
            Future<Resp> first = pool.submit(() -> {
                go.await();
                return createBooking(adminToken, 3, 5, "2030-06-20T10:00:00", "2030-06-20T11:00:00", 4, "");
            });
            Future<Resp> second = pool.submit(() -> {
                go.await();
                return createBooking(adminToken, 4, 5, "2030-06-20T10:00:00", "2030-06-20T11:00:00", 4, "");
            });
            go.countDown();
            int a = first.get().status();
            int b = second.get().status();
            assertThat(java.util.List.of(a, b)).containsExactlyInAnyOrder(201, 409);
        } finally {
            pool.shutdownNow();
        }
    }

    @Test
    @Order(14)
    void scenario14_listSuspendedMembers() throws Exception {
        Resp r = call("GET", "/api/miembros?estado=SUSPENDED", adminToken, null);
        assertThat(r.status()).isEqualTo(200);
        assertThat(r.body()).contains("SUSPENDED").doesNotContain("\"status\":\"ACTIVE\"");
    }

    // ------------------------------------------------------------ extra checks

    @Test
    @Order(15)
    void suspendedMemberCannotBook() throws Exception {
        Resp r = createBooking(adminToken, 5, 2, "2030-06-15T10:00:00", "2030-06-15T11:00:00", 2, "");
        assertThat(r.status()).isEqualTo(409);
        assertThat(r.body()).contains("RN-05");
    }

    @Test
    @Order(16)
    void memberCannotCreateCatalogEntries() throws Exception {
        Resp r = call("POST", "/api/equipamientos", anaToken, "{\"name\":\"Impresora\"}");
        assertThat(r.status()).isEqualTo(403);
        assertThat(r.body()).contains("RN-13");
    }

    @Test
    @Order(17)
    void profileReturnsUserRoleAndMemberId() throws Exception {
        Resp r = call("GET", "/auth/perfil", anaToken, null);
        assertThat(r.status()).isEqualTo(200);
        assertThat(r.body()).contains("\"usuario\":\"ana\"").contains("\"rol\":\"MEMBER\"").contains("\"miembroId\":1");
    }

    @Test
    @Order(18)
    void healthIsPublic() throws Exception {
        Resp r = call("GET", "/actuator/health", null, null);
        assertThat(r.status()).isEqualTo(200);
        assertThat(r.body()).contains("\"status\":\"UP\"");
    }

    @Test
    @Order(19)
    void consumptionReportsHours() throws Exception {
        Resp r = call("GET", "/api/miembros/2/consumo?mes=2030-06", carlosToken, null);
        assertThat(r.status()).isEqualTo(200);
        assertThat(r.body()).contains("\"includedHours\":30");
        assertThat(call("GET", "/api/miembros/2/consumo?mes=2030-06", anaToken, null).status()).isEqualTo(403);
    }

    @Test
    @Order(99)
    void exportOpenApiDocument() throws Exception {
        Resp r = call("GET", "/v3/api-docs", null, null);
        if (r.status() != 200) {
            r = call("GET", "/v3/api-docs/0-completa", null, null);
        }
        assertThat(r.status()).isEqualTo(200);
        Path target = Path.of("docs", "openapi.json");
        Files.createDirectories(target.getParent());
        Files.writeString(target, r.body(), StandardCharsets.UTF_8);
    }

    // ------------------------------------------------------------------ helpers

    private String login(String username, String password) throws Exception {
        Resp r = call("POST", "/auth/login", null,
                "{\"username\":\"" + username + "\",\"password\":\"" + password + "\"}");
        assertThat(r.status()).isEqualTo(200);
        return field(r.body(), "token");
    }

    private Resp createBooking(String token, long memberId, long roomId, String start, String end, int attendees,
                               String extra) throws Exception {
        String body = "{\"memberId\":" + memberId + ",\"roomId\":" + roomId + ",\"startTime\":\"" + start
                + "\",\"endTime\":\"" + end + "\",\"attendees\":" + attendees + extra + "}";
        return call("POST", "/api/reservas", token, body);
    }

    private Resp call(String method, String path, String token, String body) throws IOException, InterruptedException {
        HttpRequest.Builder builder = HttpRequest.newBuilder(
                URI.create("http://localhost:" + environment.getProperty("local.server.port") + path));
        if (token != null) {
            builder.header("Authorization", "Bearer " + token);
        }
        if (body != null) {
            builder.header("Content-Type", "application/json");
            builder.method(method, HttpRequest.BodyPublishers.ofString(body, StandardCharsets.UTF_8));
        } else {
            builder.method(method, HttpRequest.BodyPublishers.noBody());
        }
        HttpResponse<String> response = http.send(builder.build(),
                HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
        return new Resp(response.statusCode(), response.body());
    }

    private static String field(String json, String name) {
        Matcher m = Pattern.compile("\"" + name + "\":\"?([^\",}]+)").matcher(json);
        if (!m.find()) {
            throw new IllegalStateException("Field " + name + " not found in " + json);
        }
        return m.group(1);
    }
}
