package com.bridgelabz.nps_feedback_backend.client;

import com.sun.net.httpserver.HttpServer;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.web.client.RestClientException;
import tools.jackson.databind.ObjectMapper;

import static org.assertj.core.api.Assertions.*;

class MasterDataModeTest {
    private final ApplicationContextRunner context = new ApplicationContextRunner()
            .withBean(ObjectMapper.class, () -> new ObjectMapper())
            .withUserConfiguration(MockMasterDataClient.class, RealMasterDataClient.class);

    @Test
    void defaultsToMock() {
        context.run(ctx -> assertThat(ctx.getBean(MasterDataClient.class)).isInstanceOf(MockMasterDataClient.class));
    }

    @Test
    void realModeReadsConfiguredEndpointsAndDoesNotFallback() throws Exception {
        var server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/api/rooms", exchange -> {
            try (exchange) {
                if (!"Bearer test".equals(exchange.getRequestHeaders().getFirst("Authorization"))) {
                    exchange.sendResponseHeaders(401, -1);
                    return;
                }
                byte[] data = """
                        [{"labId":20,"code":"A","coeId":8,"labTypeId":1,"academicYearId":3,"semesterId":2,"learnerCount":5},
                         {"labId":21,"code":"B","coeId":9,"labTypeId":1,"academicYearId":3,"semesterId":2,"learnerCount":3}]
                        """.getBytes(StandardCharsets.UTF_8);
                exchange.getResponseHeaders().add("Content-Type", "application/json");
                exchange.sendResponseHeaders(200, data.length);
                exchange.getResponseBody().write(data);
            }
        });
        server.start();
        try {
            context.withPropertyValues("app.master-data.mode=real", "app.master-data.token=test",
                    "app.master-data.paths.labs=rooms",
                    "app.master-data.base-url=http://127.0.0.1:" + server.getAddress().getPort() + "/api")
                    .run(ctx -> {
                        var client = ctx.getBean(MasterDataClient.class);
                        assertThat(client).isInstanceOf(RealMasterDataClient.class);
                        assertThat(client.getLabsByScope(8L, 1L, 3L, 2L)).singleElement()
                                .satisfies(lab -> assertThat(lab.labId()).isEqualTo(20L));
                        assertThatThrownBy(client::getCoes).isInstanceOf(RestClientException.class);
                    });
        } finally {
            server.stop(0);
        }
    }
}
