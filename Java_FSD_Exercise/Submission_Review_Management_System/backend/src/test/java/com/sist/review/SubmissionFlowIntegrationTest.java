package com.sist.review;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import de.bwaldvogel.mongo.MongoServer;
import de.bwaldvogel.mongo.backend.memory.MemoryBackend;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import java.net.InetSocketAddress;
import java.util.Map;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * End-to-end test against a real MongoDB wire-protocol server (in-memory), exercising JWT, role rules
 * and the "max two resubmissions" business rule through the real controllers.
 */
@SpringBootTest
@AutoConfigureMockMvc
class SubmissionFlowIntegrationTest {

    private static final MongoServer SERVER = new MongoServer(new MemoryBackend());
    private static final InetSocketAddress ADDRESS = SERVER.bind();

    @DynamicPropertySource
    static void props(DynamicPropertyRegistry r) {
        r.add("spring.data.mongodb.uri", () -> "mongodb://" + ADDRESS.getHostString() + ":" + ADDRESS.getPort() + "/test");
        r.add("app.jwt.secret", () -> "test-secret-test-secret-test-secret-123");
    }

    @AfterAll
    static void stop() {
        SERVER.shutdownNow();
    }

    @Autowired MockMvc mvc;
    @Autowired ObjectMapper json;

    private String register(String role) throws Exception {
        String email = role.toLowerCase() + "-" + UUID.randomUUID() + "@test.com";
        String body = json.writeValueAsString(Map.of("name", role + " User", "email", email, "password", "secret123", "role", role));
        String resp = mvc.perform(post("/api/auth/register").contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString();
        return json.readTree(resp).get("token").asText();
    }

    private ResultActions call(MockHttpServletRequestBuilder b, String token, Object body) throws Exception {
        if (token != null) b.header("Authorization", "Bearer " + token);
        if (body != null) b.contentType(MediaType.APPLICATION_JSON).content(json.writeValueAsString(body));
        return mvc.perform(b);
    }

    private String createEntry(String token) throws Exception {
        String r = call(post("/api/submissions"), token, Map.of("title", "T", "description", "D"))
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString();
        return json.readTree(r).get("id").asText();
    }

    private void review(String reviewer, String id, String decision) throws Exception {
        call(patch("/api/submissions/" + id + "/review"), reviewer, Map.of("decision", decision, "comment", "c"))
                .andExpect(status().isOk());
    }

    @Test
    void apisRequireJwt() throws Exception {
        mvc.perform(get("/api/submissions/my")).andExpect(status().isUnauthorized());
        mvc.perform(get("/api/submissions").header("Authorization", "Bearer garbage")).andExpect(status().isUnauthorized());
    }

    @Test
    void roleBasedAccessControl() throws Exception {
        String c = register("CONTRIBUTOR");
        String r = register("REVIEWER");
        // reviewer cannot submit, contributor cannot list-all or review
        call(post("/api/submissions"), r, Map.of("title", "T", "description", "D")).andExpect(status().isForbidden());
        call(get("/api/submissions"), c, null).andExpect(status().isForbidden());
        String id = createEntry(c);
        call(patch("/api/submissions/" + id + "/review"), c, Map.of("decision", "APPROVED")).andExpect(status().isForbidden());
        call(get("/api/submissions"), r, null).andExpect(status().isOk());
    }

    @Test
    void thirdResubmissionIsRejected() throws Exception {
        String c = register("CONTRIBUTOR");
        String r = register("REVIEWER");
        String id = createEntry(c);
        Map<String, String> edit = Map.of("title", "T2", "description", "D2");

        for (int i = 1; i <= 2; i++) {
            review(r, id, "REJECTED");
            call(put("/api/submissions/" + id + "/resubmit"), c, edit)
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.resubmissionCount").value(i))
                    .andExpect(jsonPath("$.status").value("PENDING"));
        }
        review(r, id, "REJECTED");
        call(put("/api/submissions/" + id + "/resubmit"), c, edit)
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message").value(org.hamcrest.Matchers.containsString("limit")));

        // state in the database is unchanged by the rejected attempt
        call(get("/api/submissions/" + id), c, null)
                .andExpect(jsonPath("$.resubmissionCount").value(2))
                .andExpect(jsonPath("$.status").value("REJECTED"));
    }

    @Test
    void limitHoldsUnderConcurrentResubmits() throws Exception {
        String c = register("CONTRIBUTOR");
        String id = createEntry(c);
        Map<String, String> edit = Map.of("title", "T2", "description", "D2");
        var pool = java.util.concurrent.Executors.newFixedThreadPool(8);
        java.util.List<java.util.concurrent.Future<Integer>> fs = new java.util.ArrayList<>();
        for (int i = 0; i < 8; i++) {
            fs.add(pool.submit(() -> call(put("/api/submissions/" + id + "/resubmit"), c, edit)
                    .andReturn().getResponse().getStatus()));
        }
        int ok = 0;
        for (var f : fs) if (f.get() == 200) ok++;
        pool.shutdown();
        assertEquals(2, ok, "exactly two resubmissions may succeed");
        call(get("/api/submissions/" + id), c, null).andExpect(jsonPath("$.resubmissionCount").value(2));
    }

    @Test
    void approvedEntriesAndForeignEntriesCannotBeResubmitted() throws Exception {
        String c1 = register("CONTRIBUTOR");
        String c2 = register("CONTRIBUTOR");
        String r = register("REVIEWER");
        String id = createEntry(c1);
        Map<String, String> edit = Map.of("title", "T2", "description", "D2");
        call(put("/api/submissions/" + id + "/resubmit"), c2, edit).andExpect(status().isForbidden());
        call(get("/api/submissions/" + id), c2, null).andExpect(status().isForbidden());
        review(r, id, "APPROVED");
        call(put("/api/submissions/" + id + "/resubmit"), c1, edit).andExpect(status().isConflict());
        // an already-reviewed entry cannot be reviewed again
        call(patch("/api/submissions/" + id + "/review"), r, Map.of("decision", "REJECTED")).andExpect(status().isConflict());
        // PENDING is not a valid decision
        String id2 = createEntry(c1);
        call(patch("/api/submissions/" + id2 + "/review"), r, Map.of("decision", "PENDING")).andExpect(status().isBadRequest());
    }

    @Test
    void registrationAndLogin() throws Exception {
        String email = "dup-" + UUID.randomUUID() + "@test.com";
        Map<String, String> reg = Map.of("name", "A", "email", email, "password", "secret123", "role", "CONTRIBUTOR");
        call(post("/api/auth/register"), null, reg).andExpect(status().isCreated());
        call(post("/api/auth/register"), null, reg).andExpect(status().isConflict());
        call(post("/api/auth/login"), null, Map.of("email", email, "password", "wrong")).andExpect(status().isUnauthorized());
        String resp = call(post("/api/auth/login"), null, Map.of("email", email, "password", "secret123"))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        JsonNode n = json.readTree(resp);
        call(get("/api/auth/me"), n.get("token").asText(), null).andExpect(status().isOk()).andExpect(jsonPath("$.role").value("CONTRIBUTOR"));
        // password hash is never exposed
        assertEquals(false, resp.contains("passwordHash"));
    }
}
