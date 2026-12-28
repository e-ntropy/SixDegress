package com.sixdegrees;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.sixdegrees.repository.file.FileRepository;
import com.sixdegrees.sdk.service.AuthService;
import com.sixdegrees.sdk.service.UserLoginService;
import com.sixdegrees.service.file.FileFinalizeService;
import com.sixdegrees.service.file.FileStorageService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@ActiveProfiles("test")
@SpringBootTest(properties = {"app.file.max-size=8B",
        "spring.datasource.url=jdbc:h2:mem:file_mvp;DB_CLOSE_DELAY=-1;DB_CLOSE_ON_EXIT=FALSE",
        "app.security.jwt.secret=local-only-test-file-operations-jwt-32-bytes"})
@AutoConfigureMockMvc
class FileApiIntegrationTest {
    @Autowired MockMvc mvc;
    @Autowired ObjectMapper json;
    @Autowired UserLoginService accounts;
    @Autowired AuthService auth;
    @Autowired FileRepository files;
    @Autowired FileFinalizeService worker;
    @Autowired FileStorageService storage;
    @Autowired JdbcTemplate db;

    // Hold queued tasks to exercise races deterministically, without sleeping.
    @MockBean(name = "fileExecutor") ThreadPoolTaskExecutor pool;
    private long owner;
    private long other;
    private String token;
    private String second;

    @BeforeEach
    void users() {
        String name = UUID.randomUUID().toString().substring(0, 12);
        owner = accounts.register(name, "Example123").getId();
        other = accounts.register(name + "b", "Example123").getId();
        token = "Bearer " + auth.login(name, "Example123").getToken();
        second = "Bearer " + auth.login(name + "b", "Example123").getToken();
    }

    private JsonNode call(MockHttpServletRequestBuilder request, String session, int expected) throws Exception {
        if (session != null) request.header("Authorization", session);
        byte[] response = mvc.perform(request).andExpect(status().is(expected))
                .andReturn().getResponse().getContentAsByteArray();
        JsonNode result = json.readTree(response);
        assertThat(result.path("code").asInt()).isEqualTo(expected);
        return result.get("data");
    }

    private MockHttpServletRequestBuilder upload(String name, int length) {
        return multipart("/api/file/uploadFile")
                .file(new MockMultipartFile("file", "ignored.txt", "text/plain", new byte[length]))
                .param("userId", String.valueOf(owner)).param("fileName", name)
                .param("permission", "2").param("filePrice", "1.20");
    }

    private MockHttpServletRequestBuilder search(String query) {
        return post("/api/file/searchFile").contentType("application/json").content(query);
    }

    private MockHttpServletRequestBuilder remove(long id) {
        return delete("/api/file/deleteFile").contentType("application/json").content("{\"fileId\":" + id + "}");
    }

    private MockHttpServletRequestBuilder edit(long id) {
        return post("/api/file/editFileInfo").contentType("application/json").content(
                "{\"fileId\":" + id + ",\"fileName\":\"a%_b.txt\",\"permission\":1,\"filePrice\":0}");
    }

    private void finish(long id) {
        worker.finish(id, files.find(id).getFileUrl());
    }

    @Test
    void validateIdentityLimitsAndFilters() throws Exception {
        call(search("{}"), null, 401);
        call(upload("a", 1), second, 403);
        call(upload("../a", 1), token, 400);
        call(upload("a", 0), token, 400);
        call(upload("a", 9), token, 400);
        call(search("{\"fileStatus\":1}"), token, 400);
        call(search("{\"minPrice\":3,\"maxPrice\":2}"), token, 400);
        call(search("{\"pageSize\":51}"), token, 400);
        call(search("{"), token, 400);
        call(search("{\"permission\":1.5}"), token, 400);
        call(delete("/api/file/deleteFile").contentType("application/json")
                .content("{\"fileId\":1.5}"), token, 400);
        call(post("/api/file/editFileInfo").contentType("text/plain").content("bad"), token, 415);
        call(multipart("/api/user-info/editUserProfile")
                .file(new MockMultipartFile("image", new byte[5242881]))
                .param("userId", String.valueOf(owner)), token, 400);
    }

    @Test
    void visibilitySnapshotAndReuse() throws Exception {
        JsonNode accepted = call(upload("  a.txt  ", 8), token, 200);
        long id = accepted.path("fileId").asLong();
        assertThat(accepted.path("fileStatus").asInt()).isZero();
        assertThat(accepted.path("fileName").asText()).isEqualTo("a.txt");
        String mine = "{\"ownerId\":" + owner + "}";
        assertThat(call(search(mine), token, 200).size()).isOne();
        assertThat(call(search(mine), second, 200).size()).isZero();
        call(edit(id), token, 409);
        finish(id);
        finish(id);
        call(upload("other.txt", 8), token, 409);
        call(edit(id), second, 403);
        call(remove(id), second, 403);
        assertThat(call(search(mine), second, 200).size()).isZero();
        call(edit(id), token, 200);
        assertThat(call(search(mine), second, 200).size()).isZero();
        db.update("INSERT INTO tb_user_friend(user_id,friend_id) VALUES (?,?)", other, owner);
        JsonNode rows = call(search("{\"keyword\":\"%_\",\"maxPrice\":0}"), second, 200);
        assertThat(rows.size()).isOne();
        assertThat(rows.toString()).doesNotContain("fileHash", "fileUrl");
        String key = files.find(id).getFileUrl();
        call(remove(id), token, 200);
        worker.finish(id, key);
        assertThat(files.find(id)).isNull();
        assertThat(db.queryForObject("SELECT file_url FROM tb_file_delete WHERE file_id=?", String.class, id))
                .isEqualTo(key);
        call(remove(id), token, 404);
        long newId = call(upload("retry", 8), token, 200).get("fileId").asLong();
        assertThat(newId).isNotEqualTo(id);
        cancel(newId);
    }

    @Test
    void failedUploadIsReplacedAndDeleteWinsOverLateWorker() throws Exception {
        long id = call(upload("missing", 6), token, 200).path("fileId").asLong();
        storage.remove(files.find(id).getFileUrl());
        finish(id);
        assertThat(files.find(id).getFileStatus()).isEqualTo(2);
        call(edit(id), token, 409);
        long retry = call(upload("new", 6), token, 200).path("fileId").asLong();
        assertThat(files.find(id)).isNull();
        cancel(retry);
    }

    @Test
    void referenceBlocksDeletionWithoutLeavingSnapshot() throws Exception {
        long id = call(upload("linked", 4), token, 200).path("fileId").asLong();
        db.execute("CREATE TABLE tb_file_tag (file_id BIGINT)");
        try {
            db.update("INSERT INTO tb_file_tag(file_id) VALUES (?)", id);
            call(remove(id), token, 409);
            assertThat(files.find(id)).isNotNull();
            assertThat(db.queryForObject("SELECT COUNT(*) FROM tb_file_delete WHERE file_id=?", Integer.class, id))
                    .isZero();
        } finally {
            db.execute("DROP TABLE tb_file_tag");
        }
        cancel(id);
    }

    @Test
    void stalePendingUploadFailsBeforeRetry() throws Exception {
        long id = call(upload("stale", 7), token, 200).path("fileId").asLong();
        db.update("UPDATE tb_file_basic SET update_time=? WHERE file_id=?",
                java.sql.Timestamp.from(java.time.Instant.now().minusSeconds(700)), id);
        worker.recover();
        assertThat(files.find(id).getFileStatus()).isEqualTo(2);
        finish(id);
        assertThat(files.find(id).getFileStatus()).isEqualTo(2);
        cancel(id);
    }

    private void cancel(long id) throws Exception {
        String key = files.find(id).getFileUrl();
        call(remove(id), token, 200);
        worker.finish(id, key);
        assertThat(files.find(id)).isNull();
    }
}
