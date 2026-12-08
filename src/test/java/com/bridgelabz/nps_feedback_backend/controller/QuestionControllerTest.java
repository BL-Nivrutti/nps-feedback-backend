package com.bridgelabz.nps_feedback_backend.controller;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.bridgelabz.nps_feedback_backend.config.CorsProperties;
import com.bridgelabz.nps_feedback_backend.dto.QuestionBulkImportRequest;
import com.bridgelabz.nps_feedback_backend.dto.QuestionBulkImportResponse;
import com.bridgelabz.nps_feedback_backend.dto.QuestionCreateRequest;
import com.bridgelabz.nps_feedback_backend.dto.QuestionOptionDto;
import com.bridgelabz.nps_feedback_backend.dto.QuestionResponse;
import com.bridgelabz.nps_feedback_backend.dto.QuestionUpdateRequest;
import com.bridgelabz.nps_feedback_backend.dto.ScaleConfigDto;
import com.bridgelabz.nps_feedback_backend.enums.OptionRole;
import com.bridgelabz.nps_feedback_backend.enums.QuestionType;
import com.bridgelabz.nps_feedback_backend.exception.BusinessValidationException;
import com.bridgelabz.nps_feedback_backend.exception.GlobalExceptionHandler;
import com.bridgelabz.nps_feedback_backend.exception.QuestionLockedException;
import com.bridgelabz.nps_feedback_backend.security.JwtAuthenticationFilter;
import com.bridgelabz.nps_feedback_backend.service.QuestionService;
import java.io.InputStream;
import java.time.Instant;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

@WebMvcTest(QuestionController.class)
@AutoConfigureMockMvc(addFilters = false)
@Import(GlobalExceptionHandler.class)
class QuestionControllerTest {

	@Autowired
	private MockMvc mockMvc;

	@MockitoBean
	private QuestionService questionService;

	@MockitoBean
	private JwtAuthenticationFilter jwtAuthenticationFilter;

	@MockitoBean
	private CorsProperties corsProperties;

	@Test
	void getQuestionsByBankReturnsList() throws Exception {
		QuestionResponse q = sampleNpsQuestion(false);
		when(questionService.getQuestionsByBank(1L, null, null, null, false)).thenReturn(List.of(q));

		mockMvc.perform(get("/api/banks/1/questions"))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$[0].code").value("Q2_RECOMMEND"))
			.andExpect(jsonPath("$[0].nps").value(true));
	}

	@Test
	void searchQuestionsAcrossBanksReturnsFilteredList() throws Exception {
		QuestionResponse q = sampleNpsQuestion(false);
		when(questionService.searchQuestions(null, QuestionType.LINEAR_SCALE, true, "recommend", false))
			.thenReturn(List.of(q));

		mockMvc.perform(get("/api/questions?type=LINEAR_SCALE&nps=true&search=recommend"))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$[0].code").value("Q2_RECOMMEND"));
	}

	@Test
	void createQuestionReturns201AndLocationHeader() throws Exception {
		QuestionResponse created = sampleNpsQuestion(false);
		when(questionService.createQuestion(eq(1L), any(QuestionCreateRequest.class))).thenReturn(created);

		mockMvc.perform(
				post("/api/banks/1/questions")
					.contentType(MediaType.APPLICATION_JSON)
					.content("""
						{
						  "code": "Q2_RECOMMEND",
						  "text": "How likely are you to recommend the STEP session?",
						  "type": "LINEAR_SCALE",
						  "nps": true,
						  "config": {"min": 0, "max": 10, "minLabel": "Definitely will not", "maxLabel": "Definitely will"}
						}
						""")
			)
			.andExpect(status().isCreated())
			.andExpect(header().string("Location", "http://localhost/api/questions/10"))
			.andExpect(jsonPath("$.questionId").value(10));
	}

	@Test
	void createQuestionInvalidPerTypeReturns400() throws Exception {
		when(questionService.createQuestion(eq(1L), any(QuestionCreateRequest.class)))
			.thenThrow(new BusinessValidationException("MCQ requires at least 2 CHOICE options"));

		mockMvc.perform(
				post("/api/banks/1/questions")
					.contentType(MediaType.APPLICATION_JSON)
					.content("""
						{
						  "code": "Q_PACE",
						  "text": "Pace?",
						  "type": "MCQ",
						  "options": [{"label": "Only one", "optionRole": "CHOICE", "sortOrder": 1}]
						}
						""")
			)
			.andExpect(status().isBadRequest())
			.andExpect(jsonPath("$.status").value(400));
	}

	@Test
	void patchLockedQuestionReturns409() throws Exception {
		when(questionService.updateQuestion(eq(10L), any(QuestionUpdateRequest.class)))
			.thenThrow(new QuestionLockedException("Question is locked"));

		mockMvc.perform(
				patch("/api/questions/10")
					.contentType(MediaType.APPLICATION_JSON)
					.content("""
						{"type":"PARAGRAPH"}
						""")
			)
			.andExpect(status().isConflict())
			.andExpect(jsonPath("$.status").value(409));
	}

	@Test
	void archiveAndRestoreQuestionReturn200() throws Exception {
		when(questionService.archiveQuestion(10L)).thenReturn(sampleNpsQuestion(true));
		when(questionService.restoreQuestion(10L)).thenReturn(sampleNpsQuestion(false));

		mockMvc.perform(patch("/api/questions/10/archive"))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.archived").value(true));

		mockMvc.perform(patch("/api/questions/10/restore"))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.archived").value(false));
	}

	@Test
	void bulkImportJsonAndCsvReturnReport() throws Exception {
		QuestionBulkImportResponse report = new QuestionBulkImportResponse(
			1L,
			false,
			1,
			1,
			0,
			List.of(sampleNpsQuestion(false)),
			List.of()
		);
		when(questionService.importQuestionsJson(eq(1L), any(QuestionBulkImportRequest.class), eq(false)))
			.thenReturn(report);
		when(questionService.importQuestionsCsv(eq(1L), any(InputStream.class), eq(true)))
			.thenReturn(new QuestionBulkImportResponse(1L, true, 1, 1, 0, List.of(), List.of()));

		mockMvc.perform(
				post("/api/banks/1/questions/import")
					.contentType(MediaType.APPLICATION_JSON)
					.content("""
						{"questions":[{"code":"Q2_RECOMMEND","text":"Recommend?","type":"LINEAR_SCALE","nps":true}]}
						""")
			)
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.importedCount").value(1));

		MockMultipartFile csvFile = new MockMultipartFile(
			"file",
			"questions.csv",
			"text/csv",
			"code,text,type\nQ_EMAIL,Email,EMAIL\n".getBytes()
		);
		mockMvc.perform(multipart("/api/banks/1/questions/import/csv?dryRun=true").file(csvFile))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.dryRun").value(true))
			.andExpect(jsonPath("$.importedCount").value(1));

		MockMultipartFile emptyFile = new MockMultipartFile("file", "empty.csv", "text/csv", new byte[0]);
		mockMvc.perform(multipart("/api/banks/1/questions/import/csv").file(emptyFile))
			.andExpect(status().isBadRequest());
	}

	private QuestionResponse sampleNpsQuestion(boolean archived) {
		Instant now = Instant.parse("2026-12-07T00:00:00Z");
		return new QuestionResponse(
			10L,
			1L,
			"Q2_RECOMMEND",
			"How likely are you to recommend the STEP session?",
			QuestionType.LINEAR_SCALE,
			new ScaleConfigDto(0, 10, "Definitely will not", "Definitely will"),
			true,
			archived,
			false,
			0L,
			List.<QuestionOptionDto>of(),
			1L,
			1L,
			now,
			now
		);
	}
}
