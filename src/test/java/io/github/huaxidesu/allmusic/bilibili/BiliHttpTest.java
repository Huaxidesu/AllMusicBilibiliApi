package io.github.huaxidesu.allmusic.bilibili;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpHandler;
import com.sun.net.httpserver.HttpServer;
import org.junit.After;
import org.junit.Test;

import java.io.IOException;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.Collections;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;

public class BiliHttpTest {

    private HttpServer server;

    @After
    public void tearDown() {
        if (server != null) {
            server.stop(0);
        }
    }

    @Test
    public void readsLargeViewPayloadAboveLegacy64KiBLimit() throws Exception {
        byte[] filler = new byte[256 * 1024];
        Arrays.fill(filler, (byte) 'a');
        String expected = "{\"code\":0,\"pad\":\"" + new String(filler, StandardCharsets.US_ASCII) + "\"}";
        String url = startServer(expected.getBytes(StandardCharsets.UTF_8));

        BiliHttp http = new BiliHttp(3000, 3000);
        String body = http.getJson(url, Collections.<String, String>emptyMap());
        assertNotNull(body);
        assertEquals(expected.length(), body.length());
    }

    @Test
    public void rejectsPayloadExceedingBodyLimit() throws Exception {
        byte[] oversized = new byte[BiliHttp.MAX_BODY_BYTES + 1];
        Arrays.fill(oversized, (byte) 'b');
        String url = startServer(oversized);

        BiliHttp http = new BiliHttp(3000, 3000);
        assertNull(http.getJson(url, Collections.<String, String>emptyMap()));
    }

    private String startServer(final byte[] payload) throws IOException {
        server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/view", new HttpHandler() {
            @Override
            public void handle(HttpExchange exchange) throws IOException {
                exchange.sendResponseHeaders(200, payload.length);
                try (OutputStream out = exchange.getResponseBody()) {
                    out.write(payload);
                }
            }
        });
        server.start();
        return "http://127.0.0.1:" + server.getAddress().getPort() + "/view";
    }
}
