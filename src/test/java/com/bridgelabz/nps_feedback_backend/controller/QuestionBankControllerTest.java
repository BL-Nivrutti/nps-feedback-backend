package com.bridgelabz.nps_feedback_backend.controller;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.bridgelabz.nps_feedback_backend.config.CorsProperties;
import com.bridgelabz.nps_feedback_backend.dto.BankCreateRequest;
import com.bridgelabz.nps_feedback_backend.dto.BankResponse;
import com.bridgelabz.nps_feedback_backend.dto.BankUpdateRequest;
import com.bridgelabz.nps_feedback_backend.exception.DuplicateResourceException;
import com.bridgelabz.nps_feedback_backend.exception.ForbiddenActionException;
import com.bridgelabz.nps_feedback_backend.exception.GlobalExceptionHandler;
import com.bridgelabz.nps_feedback_backend.exception.ResourceNotFoundException;
import com.bridgelabz.nps_feedback_backend.security.JwtAuthenticationFilter;
import com.bridgelabz.nps_feedback_backend.service.QuestionBankService;
import java.time.Instant;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

@WebMvcTest(QuestionBankController.class)
@AutoConfigureMockMvc(addFilters = false)
@Import(GlobalExceptionHandler.class)
class QuestionBankControllerTest {

	@Autowired
	private MockMvc mockMvc;

	@MockitoBean
	private QuestionBankService bankService;

	@MockitoBean
	private JwtAuthenticationFilter jwtAuthenticationFilter;

	@MockitoBean
	private CorsProperties corsProperties;

	@Test
	void getBanksReturnsList() throws Exception {
		BankResponse bank = sampleBank(1L, "Semester 3 Common", null, 3L, 8L);
		when(bankService.getBanks(null, null, false)).thenReturn(List.of(bank));

		mockMvc.perform(get("/api/banks"))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$[0].bankId").value(1))
			.andExpect(jsonPath("$[0].name").value("Semester 3 Common"))
			.andExpect(jsonPath("$[0].questionCount").value(8))
			.andExpect(jsonPath("$[0].usedInSurveys").value(0));
	}

	@Test
	void createBankReturns201AndLocationHeader() throws Exception {
		BankResponse created = sampleBank(42L, "Semester 5 Common", null, 5L, 0L);
		when(bankService.createBank(any(BankCreateRequest.class))).thenReturn(created);

		mockMvc.perform(
				post("/api/banks")
					.contentType(MediaType.APPLICATION_JSON)
					.content("""
						{"name":"Semester 5 Common","coeId":null,"semesterId":5}
						""")
			)
			.andExpect(status().isCreated())
			.andExpect(header().string("Location", "http://localhost/api/banks/42"))
			.andExpect(jsonPath("$.bankId").value(42));
	}

	@Test
	void createBankValidationErrorReturns400WithFieldErrors() throws Exception {
		mockMvc.perform(
				post("/api/banks")
					.contentType(MediaType.APPLICATION_JSON)
					.content("""
						{"name":"   ","coeId":null,"semesterId":5}
						""")
			)
			.andExpect(status().isBadRequest())
			.andExpect(jsonPath("$.status").value(400))
			.andExpect(jsonPath("$.fieldErrors[0].field").value("name"));
	}

	@Test
	void createSharedBankForbiddenReturns403() throws Exception {
		when(bankService.createBank(any(BankCreateRequest.class)))
			.thenThrow(new ForbiddenActionException("Only Super Admin can create shared banks"));

		mockMvc.perform(
				post("/api/banks")
					.contentType(MediaType.APPLICATION_JSON)
					.content("""
						{"name":"Shared","coeId":null,"semesterId":3}
						""")
			)
			.andExpect(status().isForbidden())
			.andExpect(jsonPath("$.status").value(403));
	}

	@Test
	void duplicateBankReturns409() throws Exception {
		when(bankService.createBank(any(BankCreateRequest.class)))
			.thenThrow(new DuplicateResourceException("Duplicate bank"));

		mockMvc.perform(
				post("/api/banks")
					.contentType(MediaType.APPLICATION_JSON)
					.content("""
						{"name":"Shared","coeId":null,"semesterId":3}
						""")
			)
			.andExpect(status().isConflict())
			.andExpect(jsonPath("$.status").value(409));
	}

	@Test
	void getMissingBankReturns404() throws Exception {
		when(bankService.getBankById(999L)).thenThrow(new ResourceNotFoundException("Not found"));

		mockMvc.perform(get("/api/banks/999"))
			.andExpect(status().isNotFound())
			.andExpect(jsonPath("$.status").value(404));
	}

	@Test
	void patchBankUpdatesAndReturns200() throws Exception {
		BankResponse updated = sampleBank(1L, "Updated Bank", 10L, 3L, 4L);
		when(bankService.updateBank(eq(1L), any(BankUpdateRequest.class))).thenReturn(updated);

		mockMvc.perform(
				patch("/api/banks/1")
					.contentType(MediaType.APPLICATION_JSON)
					.content("""
						{"name":"Updated Bank"}
						""")
			)
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.name").value("Updated Bank"));
	}

	@Test
	void archiveAndRestoreBankReturn200() throws Exception {
		Instant now = Instant.parse("2026-12-05T00:00:00Z");
		BankResponse archived = new BankResponse(1L, "Bank", 10L, 3L, 1L, 1L, true, 0L, 0L, now, now);
		BankResponse restored = new BankResponse(1L, "Bank", 10L, 3L, 1L, 1L, false, 0L, 0L, now, now);
		when(bankService.archiveBank(1L)).thenReturn(archived);
		when(bankService.restoreBank(1L)).thenReturn(restored);

		mockMvc.perform(patch("/api/banks/1/archive"))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.archived").value(true));

		mockMvc.perform(patch("/api/banks/1/restore"))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.archived").value(false));
	}

	private BankResponse sampleBank(Long id, String name, Long coeId, Long semId, long count) {
		Instant now = Instant.parse("2026-12-05T00:00:00Z");
		return new BankResponse(id, name, coeId, semId, 1L, 1L, false, count, 0L, now, now);
	}
}
