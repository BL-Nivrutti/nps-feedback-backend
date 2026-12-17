package com.bridgelabz.nps_feedback_backend.client;

import com.bridgelabz.nps_feedback_backend.dto.MasterDataDto.*;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.core.env.Environment;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClient;

import java.net.URI;
import java.net.http.HttpClient;
import java.time.Duration;
import java.util.List;

/** Read-only GET endpoints returning JSON arrays matching the master DTOs. */
@Service
@ConditionalOnProperty(name = "app.master-data.mode", havingValue = "real")
public class RealMasterDataClient extends AbstractMasterDataClient {
    private final RestClient client;
    private final Environment config;

    public RealMasterDataClient(Environment config) {
        this.config = config;
        URI base = URI.create(config.getRequiredProperty("app.master-data.base-url"));
        if (base.getHost() == null || base.getUserInfo() != null || base.getQuery() != null
                || base.getFragment() != null || !("https".equals(base.getScheme())
                || ("http".equals(base.getScheme()) && List.of("localhost", "127.0.0.1").contains(base.getHost())))) {
            throw new IllegalArgumentException("Configure an HTTPS master data URL or a local test server");
        }
        var http = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(3)).build();
        var factory = new JdkClientHttpRequestFactory(http);
        factory.setReadTimeout(Duration.ofSeconds(10));
        var builder = RestClient.builder().requestFactory(factory).baseUrl(base.toString());
        String token = config.getProperty("app.master-data.token", "");
        if (!token.isBlank()) {
            builder.defaultHeaders(headers -> headers.setBearerAuth(token));
        }
        client = builder.build();
    }

    private <T> List<T> fetch(String resource, Class<T[]> type) {
        String path = config.getProperty("app.master-data.paths." + resource, resource);
        if (!path.matches("[a-zA-Z0-9_/-]+")) {
            throw new IllegalArgumentException("Invalid master data path for " + resource);
        }
        T[] rows = client.get().uri(uri -> uri.path("/" + path.replaceFirst("^/+", "")).build())
                .retrieve().body(type);
        if (rows == null) throw new IllegalStateException("Missing master data response for " + resource);
        return List.of(rows);
    }

    @Override public List<CoeDto> getCoes() { return fetch("coes", CoeDto[].class); }
    @Override public List<LabTypeDto> getLabTypes() { return fetch("lab-types", LabTypeDto[].class); }
    @Override public List<AcademicYearDto> getAcademicYears() { return fetch("academic-years", AcademicYearDto[].class); }
    @Override public List<SemesterDto> getSemesters() { return fetch("semesters", SemesterDto[].class); }
    @Override protected List<LabDto> labs() { return fetch("labs", LabDto[].class); }
    @Override protected List<MentorDto> mentors() { return fetch("mentors", MentorDto[].class); }
    @Override protected List<LearnerDto> learners() { return fetch("learners", LearnerDto[].class); }
}
