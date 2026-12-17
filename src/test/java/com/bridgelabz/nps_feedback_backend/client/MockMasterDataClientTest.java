package com.bridgelabz.nps_feedback_backend.client;

import com.bridgelabz.nps_feedback_backend.dto.MasterDataDto.LabDto;
import tools.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class MockMasterDataClientTest {

    private final MockMasterDataClient client = new MockMasterDataClient(new ObjectMapper());

    @Test
    void loadsPrototypeMasterDataFromJson() {
        assertThat(client.getCoes()).hasSize(5);
        assertThat(client.getLabTypes()).hasSize(3);
        assertThat(client.getAcademicYears()).hasSize(4);
        assertThat(client.getSemesters()).hasSize(8);
        assertThat(client.getLabsByScope(null, null, null, null)).hasSize(156);
    }

    @Test
    void filtersLabsByScopeAndSupportsZeroLabScope() {
        List<LabDto> pccoeLabs = client.getLabsByScope(104L, 1L, 3L, 3L);
        assertThat(pccoeLabs).hasSize(80);
        assertThat(pccoeLabs).extracting(LabDto::code).contains("B1P1", "B1P40", "B2P1", "B2P40");
        for (LabDto lab : client.getLabsByScope(null, null, null, null)) {
            assertThat(client.getMentorsByLab(lab.labId())).hasSize(1);
            assertThat(client.getLearnersByLab(lab.labId())).hasSize(lab.learnerCount());
        }

        // Scope with 0 labs (for "No labs for this scope" validation)
        List<LabDto> emptyScopeLabs = client.getLabsByScope(105L, 3L, 4L, 2L);
        assertThat(emptyScopeLabs).isEmpty();
    }

    @Test
    void validatesScopeEntitiesExistence() {
        assertThat(client.existsScopeEntities(104L, 1L, 3L, 3L)).isTrue();
        assertThat(client.existsScopeEntities(999L, 1L, 3L, 3L)).isFalse();
        assertThat(client.getLabById(1001L)).isPresent();
        assertThat(client.getLabById(99999L)).isEmpty();
    }
}
