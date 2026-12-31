package com.bridgelabz.nps_feedback_backend.integration;

import static org.hamcrest.Matchers.hasSize;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.bridgelabz.nps_feedback_backend.enums.Role;
import com.bridgelabz.nps_feedback_backend.security.CustomUserDetails;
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

@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class QuestionBankIntegrationTest {

	@Autowired
	private MockMvc mockMvc;

	private final JsonMapper jsonMapper = JsonMapper.builder().build();

	private final CustomUserDetails superAdmin = new CustomUserDetails(
		100L,
		"superadmin@bridgelabz.com",
		"encoded",
		Role.SUPER_ADMIN,
		null,
		true
	);

	private final CustomUserDetails surveyAdmin = new CustomUserDetails(
		101L,
		"surveyadmin@bridgelabz.com",
		"encoded",
		Role.SURVEY_ADMIN,
		null,
		true
	);

	private final CustomUserDetails coe1Admin = new CustomUserDetails(
		201L,
		"coe1@bridgelabz.com",
		"encoded",
		Role.COE_ADMIN,
		1001L,
		true
	);

	@Test
	void fullQuestionBankLifecycleWorksAgainstMysql() throws Exception {
		String uniqueTag = String.valueOf(System.nanoTime());

		mockMvc.perform(get("/api/banks"))
			.andExpect(status().isUnauthorized());

		mockMvc.perform(get("/api/banks").with(user(superAdmin)))
			.andExpect(status().isForbidden());

		mockMvc.perform(
				post("/api/banks")
					.with(user(superAdmin))
					.contentType(MediaType.APPLICATION_JSON)
					.content("{\"name\":\"Shared " + uniqueTag + "\",\"coeId\":null,\"semesterId\":3}")
			)
			.andExpect(status().isForbidden());

		mockMvc.perform(
				post("/api/banks")
					.with(user(coe1Admin))
					.contentType(MediaType.APPLICATION_JSON)
					.content("{\"name\":\"Shared " + uniqueTag + "\",\"coeId\":null,\"semesterId\":3}")
			)
			.andExpect(status().isForbidden());

		MvcResult bankResult = mockMvc.perform(
				post("/api/banks")
					.with(user(surveyAdmin))
					.header("Origin", "http://localhost:5173")
					.contentType(MediaType.APPLICATION_JSON)
					.content("{\"name\":\"Shared " + uniqueTag + "\",\"coeId\":null,\"semesterId\":3}")
			)
			.andExpect(status().isCreated())
			.andExpect(header().string("Access-Control-Allow-Origin", "http://localhost:5173"))
			.andExpect(header().string("Access-Control-Expose-Headers", "Location"))
			.andExpect(jsonPath("$.questionCount").value(2))
			.andReturn();

		long bankId = extractId(bankResult, "bankId");

		mockMvc.perform(
				post("/api/banks")
					.with(user(surveyAdmin))
					.contentType(MediaType.APPLICATION_JSON)
					.content("{\"name\":\"Shared " + uniqueTag + "\",\"coeId\":null,\"semesterId\":3}")
			)
			.andExpect(status().isConflict());

		MvcResult scaleResult = mockMvc.perform(
				post("/api/banks/{bankId}/questions", bankId)
					.with(user(surveyAdmin))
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

		mockMvc.perform(
				patch("/api/questions/{id}", scaleQuestionId)
					.with(user(surveyAdmin))
					.contentType(MediaType.APPLICATION_JSON)
					.content("""
						{"type":"PARAGRAPH","text":"What did you like most?"}
						""")
			)
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.type").value("PARAGRAPH"))
			.andExpect(jsonPath("$.nps").value(false))
			.andExpect(jsonPath("$.config").doesNotExist());

		String csv = "code,text,type\nQ_EXTRA_EMAIL,Alternate email,EMAIL\nQ_BAD_MCQ,Bad,MCQ\n";
		MockMultipartFile file = new MockMultipartFile(
			"file",
			"seed.csv",
			"text/csv",
			csv.getBytes(StandardCharsets.UTF_8)
		);
		mockMvc.perform(multipart("/api/banks/{bankId}/questions/import/csv", bankId).file(file).with(user(surveyAdmin)))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.importedCount").value(1))
			.andExpect(jsonPath("$.failedCount").value(1));

		mockMvc.perform(
				get("/api/banks/{bankId}/questions", bankId)
					.with(user(surveyAdmin))
					.param("search", "Q_EXTRA_EMAIL")
			)
			.andExpect(status().isOk())
			.andExpect(jsonPath("$", hasSize(1)))
			.andExpect(jsonPath("$[0].code").value("Q_EXTRA_EMAIL"));

		mockMvc.perform(patch("/api/questions/{id}/archive", scaleQuestionId).with(user(surveyAdmin)))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.archived").value(true));

		mockMvc.perform(get("/api/banks/{bankId}/questions", bankId).with(user(surveyAdmin)))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$", hasSize(3)));

		mockMvc.perform(patch("/api/questions/{id}/restore", scaleQuestionId).with(user(surveyAdmin)))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.archived").value(false));
	}

	private long extractId(MvcResult result, String field) throws Exception {
		JsonNode node = jsonMapper.readTree(result.getResponse().getContentAsString());
		return node.get(field).asLong();
	}
}
