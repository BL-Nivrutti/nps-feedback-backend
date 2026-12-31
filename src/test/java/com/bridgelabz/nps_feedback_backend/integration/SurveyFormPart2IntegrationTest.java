package com.bridgelabz.nps_feedback_backend.integration;

import com.bridgelabz.nps_feedback_backend.client.MasterDataClient;
import com.bridgelabz.nps_feedback_backend.entity.AppUser;
import com.bridgelabz.nps_feedback_backend.entity.FormQuestion;
import com.bridgelabz.nps_feedback_backend.entity.Question;
import com.bridgelabz.nps_feedback_backend.entity.QuestionBank;
import com.bridgelabz.nps_feedback_backend.entity.QuestionConfig;
import com.bridgelabz.nps_feedback_backend.entity.QuestionOption;
import com.bridgelabz.nps_feedback_backend.entity.SurveyForm;
import com.bridgelabz.nps_feedback_backend.enums.FormStatus;
import com.bridgelabz.nps_feedback_backend.enums.OptionRole;
import com.bridgelabz.nps_feedback_backend.enums.QuestionType;
import com.bridgelabz.nps_feedback_backend.enums.Role;
import com.bridgelabz.nps_feedback_backend.repository.AppUserRepository;
import com.bridgelabz.nps_feedback_backend.repository.FormQuestionRepository;
import com.bridgelabz.nps_feedback_backend.repository.QuestionBankRepository;
import com.bridgelabz.nps_feedback_backend.repository.QuestionRepository;
import com.bridgelabz.nps_feedback_backend.repository.SurveyFormRepository;
import com.bridgelabz.nps_feedback_backend.security.CustomUserDetails;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

import static org.hamcrest.Matchers.hasSize;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class SurveyFormPart2IntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private AppUserRepository appUserRepository;

    @Autowired
    private QuestionBankRepository questionBankRepository;

    @Autowired
    private QuestionRepository questionRepository;

    @Autowired
    private SurveyFormRepository surveyFormRepository;

    @Autowired
    private FormQuestionRepository formQuestionRepository;

    @Autowired
    private MasterDataClient masterDataClient;

    @Test
    void fullSurveyFormLifecycleProcessingSpecAssignmentAndRenderWorkAgainstMysql() throws Exception {
        String tag = String.valueOf(System.nanoTime());

        AppUser superUser = appUserRepository.save(AppUser.builder()
                .name("Test Super Admin")
                .email("super." + tag + "@nps.edu")
                .passwordHash("encoded")
                .role(Role.SUPER_ADMIN)
                .coeId(null)
                .isActive(true)
                .build());
        AppUser surveyAdminUser = appUserRepository.save(AppUser.builder()
                .name("Test Survey Admin")
                .email("survey." + tag + "@nps.edu")
                .passwordHash("encoded")
                .role(Role.SURVEY_ADMIN)
                .coeId(null)
                .isActive(true)
                .build());
        AppUser pccoeUser = appUserRepository.save(AppUser.builder()
                .name("Test PCCOE Admin")
                .email("pccoe." + tag + "@nps.edu")
                .passwordHash("encoded")
                .role(Role.COE_ADMIN)
                .coeId(104L)
                .isActive(true)
                .build());
        AppUser srmistUser = appUserRepository.save(AppUser.builder()
                .name("Test SRMIST Admin")
                .email("srmist." + tag + "@nps.edu")
                .passwordHash("encoded")
                .role(Role.COE_ADMIN)
                .coeId(101L)
                .isActive(true)
                .build());

        CustomUserDetails superPrincipal = toPrincipal(superUser);
        CustomUserDetails surveyAdminPrincipal = toPrincipal(surveyAdminUser);
        CustomUserDetails pccoePrincipal = toPrincipal(pccoeUser);
        CustomUserDetails srmistPrincipal = toPrincipal(srmistUser);

        QuestionBank bank = questionBankRepository.save(QuestionBank.builder()
                .name("Survey Test Bank " + tag)
                .coeId(null)
                .semesterId(3L)
                .createdBy(surveyAdminUser.getUserId())
                .updatedBy(surveyAdminUser.getUserId())
                .build());

        Question npsQuestion = questionRepository.save(Question.builder()
                .bank(bank)
                .code("Q2_RECOMMEND")
                .text("How likely are you to recommend?")
                .type(QuestionType.LINEAR_SCALE)
                .config(new QuestionConfig(0, 10, "Not likely", "Very likely"))
                .nps(true)
                .createdBy(surveyAdminUser.getUserId())
                .updatedBy(surveyAdminUser.getUserId())
                .build());

        Question textQuestion = questionRepository.save(Question.builder()
                .bank(bank)
                .code("Q3_LIKED")
                .text("What did you like most?")
                .type(QuestionType.PARAGRAPH)
                .nps(false)
                .createdBy(surveyAdminUser.getUserId())
                .updatedBy(surveyAdminUser.getUserId())
                .build());

        Question gridQuestion = Question.builder()
                .bank(bank)
                .code("Q5_COVERAGE")
                .text("Session checklist")
                .type(QuestionType.GRID)
                .nps(false)
                .createdBy(surveyAdminUser.getUserId())
                .updatedBy(surveyAdminUser.getUserId())
                .build();
        gridQuestion.replaceOptions(List.of(
                QuestionOption.builder().label("Practice review conducted").optionRole(OptionRole.GRID_ROW).sortOrder(1).build(),
                QuestionOption.builder().label("Yes").optionRole(OptionRole.GRID_COLUMN).sortOrder(1).build(),
                QuestionOption.builder().label("No").optionRole(OptionRole.GRID_COLUMN).sortOrder(2).build()
        ));
        gridQuestion = questionRepository.save(gridQuestion);

        // Use scope (101, 1, 3, 5) which has labs 1001..1080 in mock/master-data.json
        int nextVersion = surveyFormRepository.findMaxVersionByScope(101L, 1L, 3L, 5L) + 1;
        SurveyForm form = surveyFormRepository.save(SurveyForm.builder()
                .name("SRMIST CodingClub Form " + tag)
                .description("Share weekly feedback")
                .coeId(101L)
                .labTypeId(1L)
                .academicYearId(3L)
                .semesterId(5L)
                .version(nextVersion)
                .status(FormStatus.DRAFT)
                .createdBy(surveyAdminUser)
                .build());

        // 1. Publishing an empty DRAFT form as SURVEY_ADMIN must fail (400); SUPER_ADMIN gets 403
        mockMvc.perform(post("/forms/{id}/publish", form.getFormId()).with(user(superPrincipal)))
                .andExpect(status().isForbidden());
        mockMvc.perform(post("/forms/{id}/publish", form.getFormId()).with(user(surveyAdminPrincipal)))
                .andExpect(status().isBadRequest());

        formQuestionRepository.save(FormQuestion.builder()
                .form(form).questionId(npsQuestion.getQuestionId()).sortOrder(1).isRequired(true)
                .rewordedText("How likely are you to recommend this STEP lab?").build());
        formQuestionRepository.save(FormQuestion.builder()
                .form(form).questionId(textQuestion.getQuestionId()).sortOrder(2).isRequired(true).build());
        formQuestionRepository.save(FormQuestion.builder()
                .form(form).questionId(gridQuestion.getQuestionId()).sortOrder(3).isRequired(true).build());

        // 2. Unauthenticated -> 401; COE_ADMIN & SUPER_ADMIN cannot mutate/publish (403)
        mockMvc.perform(post("/forms/{id}/publish", form.getFormId()))
                .andExpect(status().isUnauthorized());
        mockMvc.perform(post("/forms/{id}/publish", form.getFormId()).with(user(pccoePrincipal)))
                .andExpect(status().isForbidden());
        mockMvc.perform(post("/forms/{id}/publish", form.getFormId()).with(user(srmistPrincipal)))
                .andExpect(status().isForbidden());

        // 3. Cannot assign labs before publishing (form is still DRAFT)
        mockMvc.perform(post("/forms/{id}/assignments", form.getFormId())
                        .with(user(surveyAdminPrincipal))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"labIds\":[1001]}"))
                .andExpect(status().isBadRequest());

        // 4. FORM-BE-06: Save valid processing spec on DRAFT (SURVEY_ADMIN only; COE_ADMIN & SUPER_ADMIN get 403)
        String specBody = """
                {
                  "form_code": "STEP-POST-SESSION",
                  "fields": [
                    {
                      "question_code": "Q2_RECOMMEND",
                      "process": [
                        { "compute": "nps", "promoter_min": 9, "detractor_max": 6 },
                        { "compute": "mean" },
                        { "compute": "count_gt", "x": 8 }
                      ]
                    },
                    {
                      "question_code": "Q3_LIKED",
                      "process": [ { "ai": "summarize" } ]
                    },
                    {
                      "question_code": "Q5_COVERAGE",
                      "process": [ { "compute": "percent_per_row", "value": "Yes" } ]
                    }
                  ]
                }
                """;
        mockMvc.perform(put("/forms/{id}/processing-spec", form.getFormId())
                        .with(user(srmistPrincipal))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(specBody))
                .andExpect(status().isForbidden());
        mockMvc.perform(put("/forms/{id}/processing-spec", form.getFormId())
                        .with(user(superPrincipal))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(specBody))
                .andExpect(status().isForbidden());
        mockMvc.perform(put("/forms/{id}/processing-spec", form.getFormId())
                        .with(user(surveyAdminPrincipal))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(specBody))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.formCode").value("STEP-POST-SESSION"))
                .andExpect(jsonPath("$.data.fields", hasSize(3)));

        // 5. FORM-BE-05: Publish form (DRAFT -> ACTIVE) by SURVEY_ADMIN
        mockMvc.perform(post("/forms/{id}/publish", form.getFormId()).with(user(surveyAdminPrincipal)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("ACTIVE"));

        // 6. FORM-BE-07: Only SURVEY_ADMIN can assign labs; CoE Admin & SUPER_ADMIN get 403
        mockMvc.perform(post("/forms/{id}/assignments", form.getFormId())
                        .with(user(srmistPrincipal))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"labIds\":[1001,1002]}"))
                .andExpect(status().isForbidden());
        mockMvc.perform(post("/forms/{id}/assignments", form.getFormId())
                        .with(user(superPrincipal))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"labIds\":[1001,1002]}"))
                .andExpect(status().isForbidden());

        // Non-existent / out-of-scope lab (99999) rejected
        mockMvc.perform(post("/forms/{id}/assignments", form.getFormId())
                        .with(user(surveyAdminPrincipal))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"labIds\":[99999]}"))
                .andExpect(status().isBadRequest());

        // Assign 1001 and 1002
        mockMvc.perform(post("/forms/{id}/assignments", form.getFormId())
                        .with(user(surveyAdminPrincipal))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"labIds\":[1001,1002]}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data", hasSize(2)))
                .andExpect(jsonPath("$.data[0].labCode").value("B1P1-601"));

        // Unassigned labs in scope should now exclude 1001 & 1002
        int expectedUnassigned = masterDataClient.getLabsByScope(101L, 1L, 3L, 5L).size() - 2;
        mockMvc.perform(get("/forms/unassigned-labs")
                        .with(user(surveyAdminPrincipal))
                        .param("coeId", "101")
                        .param("labTypeId", "1")
                        .param("academicYearId", "3")
                        .param("semesterId", "5"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data", hasSize(expectedUnassigned)));

        // Unassign 1002
        mockMvc.perform(delete("/forms/{id}/assignments/{labId}", form.getFormId(), 1002L)
                        .with(user(surveyAdminPrincipal)))
                .andExpect(status().isOk());

        // 7. FORM-BE-08: Render payload endpoint (own CoE & SURVEY_ADMIN allowed; cross-CoE & SUPER_ADMIN blocked)
        mockMvc.perform(get("/forms/{id}/render", form.getFormId()).with(user(pccoePrincipal)))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/forms/{id}/render", form.getFormId()).with(user(superPrincipal)))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/forms/{id}/render", form.getFormId()).with(user(srmistPrincipal)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.coeName").value("SRMIST"))
                .andExpect(jsonPath("$.data.questions", hasSize(3)))
                .andExpect(jsonPath("$.data.questions[0].text").value("How likely are you to recommend this STEP lab?"))
                .andExpect(jsonPath("$.data.questions[0].scaleConfig.max").value(10))
                .andExpect(jsonPath("$.data.questions[2].gridRows[0].label").value("Practice review conducted"))
                .andExpect(jsonPath("$.data.questions[2].gridColumns", hasSize(2)));

        // 8. UC-02 Master Data student roster endpoint RBAC check
        int expectedLearners = masterDataClient.getLearnersByLab(1001L).size();
        mockMvc.perform(get("/master-data/labs/{labId}/learners", 1001L).with(user(superPrincipal)))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/master-data/labs/{labId}/learners", 1001L).with(user(pccoePrincipal)))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/master-data/labs/{labId}/learners", 999999L).with(user(surveyAdminPrincipal)))
                .andExpect(status().isNotFound());
        mockMvc.perform(get("/master-data/labs/{labId}/learners", 1001L).with(user(srmistPrincipal)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data", hasSize(expectedLearners)));
        mockMvc.perform(get("/master-data/labs/{labId}/learners", 1001L).with(user(surveyAdminPrincipal)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data", hasSize(expectedLearners)));
        mockMvc.perform(get("/master-data/lab-types").with(user(superPrincipal)))
                .andExpect(status().isForbidden());

        // 9. FORM-BE-05: Retire form (ACTIVE -> RETIRED) by SURVEY_ADMIN
        mockMvc.perform(post("/forms/{id}/retire", form.getFormId()).with(user(surveyAdminPrincipal)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("RETIRED"));
    }

    private CustomUserDetails toPrincipal(AppUser user) {
        return new CustomUserDetails(
                user.getUserId(),
                user.getEmail(),
                user.getPasswordHash(),
                user.getRole(),
                user.getCoeId(),
                user.getIsActive());
    }
}
