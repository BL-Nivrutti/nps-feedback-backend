package com.bridgelabz.nps_feedback_backend.integration;

import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.bridgelabz.nps_feedback_backend.constant.QuestionBankConstants;
import java.nio.charset.StandardCharsets;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/**
 * End-to-end Spring Boot + MySQL integration test covering the Question Bank REST lifecycle.
 */
@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class QuestionBankIntegrationTest {

	@Autowired
	private MockMvc mockMvc;

	private final JsonMapper jsonMapper = JsonMapper.builder().build();

	@Test
	void fullQuestionBankLifecycleWorksAgainstMysql() throws Exception {
		String uniqueTag = String.valueOf(System.nanoTime());

		// 1. CoE Admin cannot create a shared bank (403)
		mockMvc.perform(
				post("/api/banks")
					.header(QuestionBankConstants.HEADER_DEV_ROLE, "COE_ADMIN")
					.header(QuestionBankConstants.HEADER_DEV_COE_ID, "1001")
					.contentType(MediaType.APPLICATION_JSON)
					.content("{\"name\":\"Shared " + uniqueTag + "\",\"coeId\":null,\"semesterId\":3}")
			)
			.andExpect(status().isForbidden());

		// 2. Super Admin creates a shared bank (201), duplicate returns 409
		MvcResult bankResult = mockMvc.perform(
				post("/api/banks")
					.contentType(MediaType.APPLICATION_JSON)
					.content("{\"name\":\"Shared " + uniqueTag + "\",\"coeId\":null,\"semesterId\":3}")
			)
			.andExpect(status().isCreated())
			.andExpect(jsonPath("$.questionCount").value(0))
			.andReturn();

		long bankId = extractId(bankResult, "bankId");

		mockMvc.perform(
				post("/api/banks")
					.contentType(MediaType.APPLICATION_JSON)
					.content("{\"name\":\"Shared " + uniqueTag + "\",\"coeId\":null,\"semesterId\":3}")
			)
			.andExpect(status().isConflict());

		// 3. Add NPS linear scale question (defaults to 0-10)
		MvcResult scaleResult = mockMvc.perform(
				post("/api/banks/{bankId}/questions", bankId)
					.contentType(MediaType.APPLICATION_JSON)
					.content("""
						{"code":"Q2_RECOMMEND","text":"Recommend STEP?","type":"LINEAR_SCALE","nps":true}
						""")
			)
			.andExpect(status().isCreated())
			.andExpect(jsonPath("$.config.min").value(0))
			.andExpect(jsonPath("$.config.max").value(10))
			.andReturn();

		long scaleQuestionId = extractId(scaleResult, "questionId");

		// 4. Switch unlocked LINEAR_SCALE -> PARAGRAPH via PATCH
		mockMvc.perform(
				patch("/api/questions/{id}", scaleQuestionId)
					.contentType(MediaType.APPLICATION_JSON)
					.content("""
						{"type":"PARAGRAPH","text":"What did you like most?"}
						""")
			)
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.type").value("PARAGRAPH"))
			.andExpect(jsonPath("$.nps").value(false))
			.andExpect(jsonPath("$.config").doesNotExist());

		// 5. Bulk CSV upload with 1 valid row and 1 invalid row
		String csv = "code,text,type\nQ_EMAIL,Your email,EMAIL\nQ_BAD_MCQ,Bad,MCQ\n";
		MockMultipartFile file = new MockMultipartFile(
			"file",
			"seed.csv",
			"text/csv",
			csv.getBytes(StandardCharsets.UTF_8)
		);
		mockMvc.perform(multipart("/api/banks/{bankId}/questions/import/csv", bankId).file(file))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.importedCount").value(1))
			.andExpect(jsonPath("$.failedCount").value(1));

		// 6. Search by code literal underscore (wildcard escaped)
		mockMvc.perform(get("/api/banks/{bankId}/questions", bankId).param("search", "Q_EMAIL"))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$", hasSize(1)))
			.andExpect(jsonPath("$[0].code").value("Q_EMAIL"));

		// 7. Archive and restore question
		mockMvc.perform(patch("/api/questions/{id}/archive", scaleQuestionId))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.archived").value(true));

		mockMvc.perform(get("/api/banks/{bankId}/questions", bankId))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$", hasSize(1)));

		mockMvc.perform(patch("/api/questions/{id}/restore", scaleQuestionId))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.archived").value(false));
	}

	private long extractId(MvcResult result, String field) throws Exception {
		JsonNode node = jsonMapper.readTree(result.getResponse().getContentAsString());
		return node.get(field).asLong();
	}
}
