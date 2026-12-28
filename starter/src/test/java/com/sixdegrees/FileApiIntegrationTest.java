package com.sixdegrees;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.sixdegrees.repository.file.FileRepository;
import com.sixdegrees.sdk.service.AuthService;
import com.sixdegrees.sdk.service.FilePurchasePermission;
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
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import java.nio.file.NoSuchFileException;
import java.util.UUID;
import java.util.concurrent.RejectedExecutionException;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.when;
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
    @MockBean FilePurchasePermission purchases;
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

    private long media(String name, String price) throws Exception {
        byte[] bytes = {1, 2, 3, 4, 5, 6, 7, (byte) owner};
        return call(multipart("/api/file/uploadFile")
                .file(new MockMultipartFile("file", "ignored.bin", "application/octet-stream", bytes))
                .param("userId", String.valueOf(owner)).param("fileName", name)
                .param("permission", "0").param("filePrice", price), token, 200).get("fileId").asLong();
    }

    private String ticket(String mode, long id, String user, int expected) throws Exception {
        JsonNode data = call(post("/api/file/" + mode + "Ticket").contentType("application/json")
                .content("{\"fileId\":" + id + "}"), user, expected);
        if (expected != 200) return null;
        assertThat(data.get("fileId").asLong()).isEqualTo(id);
        assertThat(data.hasNonNull("expiresAt")).isTrue();
        assertThat(data.size()).isEqualTo(3);
        return data.get(mode + "Url").asText();
    }

    private MockHttpServletResponse stream(String url, String range, int expected) throws Exception {
        MockHttpServletRequestBuilder req = get(url);
        if (range != null) req.header("Range", range);
        return mvc.perform(req).andExpect(status().is(expected)).andReturn().getResponse();
    }

    @Test
    void inlineFinalizationStartsAfterTheRegistrationConnectionIsReleased() throws Exception {
        doAnswer(invocation -> {
            // Only the upload worker needs a new database connection.
            assertThat(TransactionSynchronizationManager.hasResource(db.getDataSource())).isFalse();
            invocation.getArgument(0, Runnable.class).run();
            return null;
        }).doNothing().when(pool).execute(any(Runnable.class));
        long id = media("inline.mp4", "0");
        assertThat(files.find(id).getFileStatus()).isEqualTo(1);
        stream(ticket("play", id, token, 200), null, 200);
        call(remove(id), token, 200);
    }

    @Test
    void rejectedDispatchCannotUndoCommittedUploadOrDelete() throws Exception {
        doThrow(new RejectedExecutionException("queue full")).when(pool).execute(any(Runnable.class));
        long id = media("queue.pdf", "0");
        String key = files.find(id).getFileUrl();
        stream(ticket("download", id, token, 200), null, 200);
        call(remove(id), token, 200);
        assertThat(files.find(id)).isNull();
        assertThatThrownBy(() -> storage.requireContent(key))
                .isInstanceOf(NoSuchFileException.class);
    }

    @Test
    void rangeAndIdentity() throws Exception {
        call(get("/api/file/play/invalid"), null, 400);
        call(post("/api/file/playTicket").contentType("application/json")
                .content("{\"fileId\":1,\"userId\":4}"), token, 400);
        long id = media("示例.MP4", "0");
        ticket("play", id, second, 409);
        finish(id);
        for (String mode : new String[]{"play", "download"}) {
            ticket(mode, id, null, 401);
            String url = ticket(mode, id, second, 200);
            String path = "/api/file/" + mode + "/" + id;
            assertThat(url).startsWith(path + "?ticket=");
            String key = url.substring(url.indexOf('=') + 1);
            call(search("{}"), "Bearer " + key, 401);
            stream(path, null, 401);
            stream(path + "?ticket=bad", null, 401);
            stream(path + "?ticket=" + token.substring(7), null, 401);
            stream(path + "0?ticket=" + key, null, 401);
            stream(url.replace("/" + mode + "/", mode.equals("play") ? "/download/" : "/play/"), null, 401);
            MockHttpServletResponse full = stream(url, null, 200);
            assertThat(full.getContentType()).isEqualTo(mode.equals("play") ? "video/mp4" : "application/octet-stream");
            assertThat(full.getHeader("Accept-Ranges")).isEqualTo("bytes");
            assertThat(full.getHeader("Content-Disposition")).startsWith(mode.equals("play") ? "inline" : "attachment")
                    .contains("filename*=UTF-8''%E7%A4%BA%E4%BE%8B.MP4");
            assertThat(full.getContentAsByteArray()).hasSize(8);
            MockHttpServletResponse partial = stream(url, "bytes=1-3", 206);
            assertThat(partial.getHeader("Content-Range")).isEqualTo("bytes 1-3/8");
            assertThat(partial.getContentAsByteArray()).containsExactly(2, 3, 4);
            for (String range : new String[]{"bytes=-2", "bytes=6-", "bytes=6-99"}) {
                assertThat(stream(url, range, 206).getContentAsByteArray()).containsExactly(7, (byte) owner);
            }
            for (String range : new String[]{"bytes=8-", "bytes=4-2", "bytes=-0"}) {
                assertThat(stream(url, range, 416).getHeader("Content-Range")).isEqualTo("bytes */8");
            }
            stream(url, "bytes=1-2,4-6", 200);
            stream(url, "bytes=xyz", 200);
        }
        String play = ticket("play", id, second, 200);
        String download = ticket("download", id, second, 200);
        db.update("UPDATE tb_user_login SET deleted=0 WHERE id=?", other);
        stream(play, null, 401);
        stream(download, null, 401);
    }

    @Test
    void recheckVisibilityPriceAndPurchaseOnEveryRequest() throws Exception {
        long id = media("movie.webm", "0");
        finish(id);
        String old = ticket("download", id, second, 200);
        db.update("UPDATE tb_file_info SET file_price=3 WHERE file_id=?", id);
        stream(old, "bytes=1-", 403);
        ticket("download", id, second, 403);
        stream(ticket("download", id, token, 200), null, 200);
        String play = ticket("play", id, second, 200);
        assertThat(stream(play, null, 200).getContentType()).isEqualTo("video/webm");
        db.update("UPDATE tb_file_info SET permission=2 WHERE file_id=?", id);
        stream(play, "bytes=1-", 403);
        ticket("play", id, second, 403);
        when(purchases.hasPurchased(other, id)).thenReturn(true);
        stream(play, "bytes=1-", 206);
        String download = ticket("download", id, second, 200);
        stream(download, null, 200);
        call(remove(id), token, 200);
        stream(download, null, 404);
        stream(play, null, 404);
    }

    @Test
    void friendRemovalRevokesBothStreams() throws Exception {
        long id = media("recording.m4v", "0");
        finish(id);
        db.update("UPDATE tb_file_info SET permission=1 WHERE file_id=?", id);
        ticket("play", id, second, 403);
        db.update("INSERT INTO tb_user_friend(user_id,friend_id) VALUES (?,?)", owner, other);
        String play = ticket("play", id, second, 200);
        String download = ticket("download", id, second, 200);
        db.update("DELETE FROM tb_user_friend WHERE user_id=? AND friend_id=?", owner, other);
        stream(play, null, 403);
        stream(download, null, 403);
    }

    @Test
    void downloadAnyFileButNeverTrustEditedExtension() throws Exception {
        long id = media("资料.pdf", "0");
        finish(id);
        db.update("UPDATE tb_file_info SET file_name='movie.mp4' WHERE file_id=?", id);
        ticket("play", id, second, 400);
        String download = ticket("download", id, second, 200);
        stream(download, null, 200);
        storage.remove(files.find(id).getFileUrl());
        stream(download, null, 404);
        ticket("download", id, token, 404);
    }
}
