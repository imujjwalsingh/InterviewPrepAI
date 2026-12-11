package com.interviewprep.interview.realtime;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.awaitility.Awaitility.await;

import com.interviewprep.interview.support.FakeWorkerConfiguration;
import com.interviewprep.interview.support.TestcontainersConfiguration;
import java.lang.reflect.Type;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.context.annotation.Import;
import org.springframework.messaging.simp.stomp.StompFrameHandler;
import org.springframework.messaging.simp.stomp.StompHeaders;
import org.springframework.messaging.simp.stomp.StompSession;
import org.springframework.messaging.simp.stomp.StompSessionHandlerAdapter;
import org.springframework.scheduling.concurrent.ThreadPoolTaskScheduler;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.web.socket.WebSocketHttpHeaders;
import org.springframework.web.socket.client.standard.StandardWebSocketClient;
import org.springframework.web.socket.messaging.WebSocketStompClient;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/**
 * STOMP over a real WebSocket: JWT on CONNECT, per-session authorisation on SUBSCRIBE, and streamed AI replies.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@ActiveProfiles("test")
@Import({TestcontainersConfiguration.class, FakeWorkerConfiguration.class})
class RealtimeIT {

    @LocalServerPort
    int port;

    @Autowired
    JsonMapper jsonMapper;

    private final HttpClient http = HttpClient.newHttpClient();

    @Test
    void ownerReceivesStreamedInterviewerReplies() throws Exception {
        String token = register();
        String sessionId = startSession(token);
        StompSession stomp = connect(token);
        BlockingQueue<JsonNode> frames = new LinkedBlockingQueue<>();
        subscribe(stomp, "/topic/session/" + sessionId, frames);

        post(token, "/api/coding-sessions/" + sessionId + "/messages", Map.of("content", "Can the input be empty?"));

        boolean sawChunk = false;
        JsonNode done = null;
        long deadline = System.currentTimeMillis() + 15_000;
        while (done == null && System.currentTimeMillis() < deadline) {
            JsonNode frame = frames.poll(1, TimeUnit.SECONDS);
            if (frame == null) {
                continue;
            }
            String type = frame.get("type").asString();
            sawChunk |= type.equals("AI_MESSAGE_CHUNK");
            if (type.equals("AI_MESSAGE_DONE") && sawChunk) {
                done = frame;
            }
        }
        assertThat(done).as("an AI reply streamed and completed").isNotNull();
        assertThat(done.get("payload").get("content").asString()).isNotBlank();
        stomp.disconnect();
    }

    @Test
    void cannotSubscribeToSomeoneElsesSession() throws Exception {
        String victimSession = startSession(register());
        StompSession attacker = connect(register());
        assertThat(attacker.isConnected()).isTrue();
        attacker.subscribe("/topic/session/" + victimSession, new IgnoringHandler());

        // The interceptor rejects the SUBSCRIBE: the server answers with an ERROR frame and closes the connection.
        await().atMost(Duration.ofSeconds(5)).until(() -> !attacker.isConnected());
    }

    @Test
    void connectWithoutATokenIsRejected() {
        WebSocketStompClient client = new WebSocketStompClient(new StandardWebSocketClient());
        assertThatThrownBy(() -> {
            StompSession session = client.connectAsync(url(), new WebSocketHttpHeaders(), new StompHeaders(),
                    new StompSessionHandlerAdapter() { }).get(5, TimeUnit.SECONDS);
            // Some versions complete the future before the ERROR frame arrives: then the session must die.
            await().atMost(Duration.ofSeconds(5)).until(() -> !session.isConnected());
            throw new IllegalStateException("rejected");
        }).isNotNull();
    }

    // ---- helpers -------------------------------------------------------------------------------------------

    private StompSession connect(String token) throws Exception {
        WebSocketStompClient client = new WebSocketStompClient(new StandardWebSocketClient());
        ThreadPoolTaskScheduler scheduler = new ThreadPoolTaskScheduler();
        scheduler.initialize();
        client.setTaskScheduler(scheduler); // needed for receipts and heartbeats
        StompHeaders headers = new StompHeaders();
        headers.add("Authorization", "Bearer " + token);
        return client.connectAsync(url(), new WebSocketHttpHeaders(), headers, new StompSessionHandlerAdapter() { })
                .get(10, TimeUnit.SECONDS);
    }

    /** The simple broker sends no RECEIPT frames, so wait briefly and check the session survived the SUBSCRIBE. */
    private void subscribe(StompSession stomp, String destination, BlockingQueue<JsonNode> frames) throws Exception {
        stomp.subscribe(destination, new StompFrameHandler() {
            @Override
            public Type getPayloadType(StompHeaders headers) {
                return byte[].class;
            }

            @Override
            public void handleFrame(StompHeaders headers, Object payload) {
                frames.add(jsonMapper.readTree(new String((byte[]) payload, StandardCharsets.UTF_8)));
            }
        });
        Thread.sleep(700);
        assertThat(stomp.isConnected()).as("own session subscription accepted").isTrue();
    }

    private String url() {
        return "ws://localhost:" + port + "/ws";
    }

    private String register() throws Exception {
        JsonNode body = post(null, "/api/auth/register", Map.of("email", "rt-" + UUID.randomUUID() + "@example.com",
                "password", "correct-horse-battery", "name", "Realtime"));
        return body.get("accessToken").asString();
    }

    private String startSession(String token) throws Exception {
        return post(token, "/api/coding-sessions", Map.of("difficulty", "EASY", "language", "JAVA"))
                .get("id").asString();
    }

    private JsonNode post(String token, String path, Object body) throws Exception {
        HttpRequest.Builder request = HttpRequest.newBuilder(URI.create("http://localhost:" + port + path))
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(jsonMapper.writeValueAsString(body)));
        if (token != null) {
            request.header("Authorization", "Bearer " + token);
        }
        HttpResponse<String> response = http.send(request.build(), HttpResponse.BodyHandlers.ofString());
        assertThat(response.statusCode()).as(response.body()).isBetween(200, 299);
        return response.body().isBlank() ? jsonMapper.createObjectNode() : jsonMapper.readTree(response.body());
    }

    private static final class IgnoringHandler implements StompFrameHandler {
        @Override
        public Type getPayloadType(StompHeaders headers) {
            return byte[].class;
        }

        @Override
        public void handleFrame(StompHeaders headers, Object payload) {
        }
    }
}
