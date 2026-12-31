# NPS Feedback Backend — Survey Form Module (`FORM-BE-05` to `FORM-BE-08`)
## Complete Architecture & Postman API Testing Guide

This document explains the **Survey Form Backend (Part 2)** features (`FORM-BE-05` through `FORM-BE-08`), how they fit into the NPS Phase 2 architecture alongside `FORM-BE-01`–`04` and Question Bank, and provides a complete **Postman testing guide** with request/response payloads and negative test cases.

---

## 1. What Was Built (`FORM-BE-05` to `FORM-BE-08`)

| Task ID | Feature | Summary |
|---|---|---|
| `FORM-BE-05` | **Publish & Retire** | Transitions a `DRAFT` form to `ACTIVE` (requires `1+` question and `1` NPS `LINEAR_SCALE` question by default; auto-retires any prior `ACTIVE` version in the same scope) and `ACTIVE` to `RETIRED`. |
| `FORM-BE-06` | **Processing Spec (`processing_spec_json`)** | Validates and stores analytics/AI configuration (`nps`, `mean`, `count_gt`, `percent_per_row`, `distribution`, `ai: summarize`) against the form's mapped questions and question types. |
| `FORM-BE-07` | **Assign Form to Labs (Survey Admin)** | Assigns/replaces/unassigns labs on `ACTIVE` forms (`survey_assignment`), enforces scope match via `MasterDataClient` and one active form per lab per scope, and lists unassigned labs in scope. |
| `FORM-BE-08` | **Render Payload (Cached per Version)** | Returns learner-ready JSON (`questions`, `rewordedText` overrides, `scaleConfig`, `options`, `gridRows`, `gridColumns`, resolved scope labels), cached in-memory per `(formId, version)` for non-`DRAFT` versions and invalidated via `SurveyFormChangedEvent`. |

### Database Tables Used
All four tasks use the shared Survey Form schema defined in `src/main/resources/sql/03_survey_form_tables.sql`:
- `survey_form` (`form_id`, `name`, `description`, `coe_id`, `lab_type_id`, `academic_year_id`, `semester_id`, `version`, `status`, `processing_spec_json`, `created_by`, `created_at`)
- `form_question` (`form_question_id`, `form_id`, `question_id`, `parent_form_question_id`, `sort_order`, `is_required`, `reworded_text`)
- `survey_assignment` (`form_id`, `lab_id`, `assigned_by`, `assigned_at`)

Master data (`coe`, `lab_type`, `academic_year`, `semester`, `lab`) is served via `MasterDataClient` (defaulting to `MockMasterDataClient` backed by `src/main/resources/mock/master-data.json`).

---

## 2. Running Locally

Start the Spring Boot backend from `d:\NPS BL\nps-feedback-backend`:

```powershell
.\mvnw.cmd spring-boot:run
```

- **Base URL:** `http://localhost:8080`
- **Swagger UI:** `http://localhost:8080/swagger-ui.html`
- **Database:** Local MySQL (`nps_feedback_local` configured in `.env`). Tables can be created via `src/main/resources/sql/03_survey_form_tables.sql` or Hibernate `ddl-auto=update`.

---

## 3. Postman Environment Setup

Create or reuse your Postman environment **`NPS Local Environment`** with these variables:

| Variable | Example Value | Description |
|---|---|---|
| `baseUrl` | `http://localhost:8080` | Backend base URL |
| `accessToken` | *(set on login)* | JWT Bearer token for the active admin |
| `formId` | `1` | Target survey form ID |
| `labId` | `1001` | Target lab ID from master data |
| `coeId` | `104` | CoE ID (e.g., `104` = PCCOE, `101` = SRMIST) |
| `labTypeId` | `1` | Lab Type ID (`1` = CodingClub, `2` = Fellowship, `3` = Upskilling) |
| `academicYearId` | `3` | Academic Year ID (`3` = 2025-29) |
| `semesterId` | `3` | Semester ID (`3` = Semester 3) |

### Authentication in Postman (JWT Bearer)
All `/forms/**` and `/master-data/**` endpoints require a JWT Bearer token in the `Authorization` header:

```text
Authorization: Bearer {{accessToken}}
Content-Type: application/json
```

#### Step 0 — Login as Survey Admin (or CoE Admin for read-only)
- **Method & URL:** `POST {{baseUrl}}/auth/login`
- **Body:**
```json
{
  "email": "admin@nps.edu",
  "password": "YourAdminPassword"
}
```
- Copy `accessToken` from the JSON response into `{{accessToken}}` (or set a Postman post-response script: `pm.environment.set("accessToken", pm.response.json().accessToken);`).

> **Role Rules for `FORM-BE-05` to `FORM-BE-08`:**
> - **Survey Admin (`SURVEY_ADMIN`):** Global access across all CoEs for survey forms (create, update, questions, versioning, publish/retire, processing spec, lab assignments, and render) and Master Data.
> - **CoE Admin (`COE_ADMIN`):** Read-only access to survey forms, processing specs, assignments, unassigned labs, render payloads, and lab learners **only for their own `coeId`** (`403 Forbidden` on other CoEs or any survey mutation).
> - **Super Admin (`SUPER_ADMIN`):** Reserved strictly for `/admin/users` (`403 Forbidden` on Survey Forms, Question Banks, and Master Data).

---

## 4. Prerequisite Setup (Before Testing `FORM-BE-05`–`08`)

1. **Check Mock Master Data Scope & Labs:**
   - `GET {{baseUrl}}/master-data/coes`
   - `GET {{baseUrl}}/master-data/labs?coeId={{coeId}}&labTypeId={{labTypeId}}&academicYearId={{academicYearId}}&semesterId={{semesterId}}`
   - Default mock scope `coeId=104, labTypeId=1, academicYearId=3, semesterId=3` returns labs `1001` (`B1P1`), `1002` (`B1P2`), `1003` (`B1P3`), `1004` (`B1P4`).
2. **Create a Survey Form (`FORM-BE-02`):**
   - `POST {{baseUrl}}/forms`
   ```json
   {
     "name": "PCCOE CodingClub Sem 3 Feedback",
     "description": "Weekly post-session feedback survey",
     "coeId": 104,
     "labTypeId": 1,
     "academicYearId": 3,
     "semesterId": 3
   }
   ```
   - Save the returned `data.formId` into `{{formId}}`.
3. **Ensure `form_question` rows exist for `{{formId}}`:**
   - Once `FORM-BE-03` (`PUT /forms/{formId}/questions`) is merged, use that endpoint.
   - Until then, you can insert sample `form_question` mappings directly in MySQL Workbench using question IDs from `question` (e.g., an `is_nps = true` `LINEAR_SCALE` question, a `PARAGRAPH` question, and a `GRID` question):
   ```sql
   INSERT INTO form_question (form_id, question_id, sort_order, is_required, reworded_text)
   VALUES
     (1, 2, 1, TRUE, 'How likely are you to recommend this STEP session?'),
     (1, 3, 2, TRUE, NULL),
     (1, 5, 3, TRUE, NULL);
   ```

---

## 5. Complete Endpoint Reference (`FORM-BE-05` to `FORM-BE-08`)

| Task | Method | Endpoint | Access | Description |
|---|---|---|---|---|
| `FORM-BE-05` | `POST` | `/forms/{formId}/publish` | **Survey Admin only** | Publish `DRAFT` form to `ACTIVE` (`?requireNps=true` default) |
| `FORM-BE-05` | `POST` | `/forms/{formId}/retire` | **Survey Admin only** | Retire `ACTIVE` form to `RETIRED` |
| `FORM-BE-06` | `GET` | `/forms/{formId}/processing-spec` | Survey Admin / CoE Admin (own CoE) | Get `processing_spec_json` |
| `FORM-BE-06` | `PUT` | `/forms/{formId}/processing-spec` | **Survey Admin only** | Validate and save `processing_spec_json` |
| `FORM-BE-07` | `GET` | `/forms/{formId}/assignments` | Survey Admin / CoE Admin (own CoE) | List labs assigned to form |
| `FORM-BE-07` | `POST` | `/forms/{formId}/assignments` | **Survey Admin only** | Add lab assignments to `ACTIVE` form |
| `FORM-BE-07` | `PUT` | `/forms/{formId}/assignments` | **Survey Admin only** | Replace full lab assignment set on `ACTIVE` form |
| `FORM-BE-07` | `DELETE` | `/forms/{formId}/assignments/{labId}` | **Survey Admin only** | Unassign a single lab from form |
| `FORM-BE-07` | `GET` | `/forms/unassigned-labs` | Survey Admin / CoE Admin (own CoE) | List labs in scope without an `ACTIVE` form |
| `FORM-BE-08` | `GET` | `/forms/{formId}/render` | Survey Admin / CoE Admin (own CoE) | Get cached learner-ready render payload |
| `UC-02` | `GET` | `/master-data/labs/{labId}/learners` | Survey Admin / CoE Admin (own CoE) | List student roster (`learnerId`, `name`, `email`) for a lab |

---

## 6. Detailed Postman Requests & Test Cases

### 6.1 `FORM-BE-05` — Publish Survey Form
- **Request:** `POST {{baseUrl}}/forms/{{formId}}/publish`
- **Optional Query Param:** `requireNps` (`true` by default; pass `?requireNps=false` to publish a survey without an NPS scale question)
- **Headers:** `Authorization: Bearer {{accessToken}}`
- **Body:** None
- **Expected Response (`200 OK`):**
```json
{
  "success": true,
  "message": "Survey form published successfully",
  "data": {
    "formId": 1,
    "name": "PCCOE CodingClub Sem 3 Feedback",
    "description": "Weekly post-session feedback survey",
    "coeId": 104,
    "labTypeId": 1,
    "academicYearId": 3,
    "semesterId": 3,
    "version": 1,
    "status": "ACTIVE",
    "createdAt": "2026-12-16T06:30:00Z",
    "assignedLabCount": 0
  }
}
```
- **Negative Test Cases:**
  1. Empty form (0 `form_question` rows) → `400 Bad Request` (`"Survey form must contain at least one question before publishing"`).
  2. Missing NPS `LINEAR_SCALE` question when `requireNps=true` → `400 Bad Request` (`"Published survey form must include exactly one NPS LINEAR_SCALE question"`).
  3. Multiple NPS questions on the same form → `400 Bad Request`.
  4. Publishing an already `ACTIVE` or `RETIRED` form → `400 Bad Request` (`"Only DRAFT survey forms can be published"`).
  5. Cross-CoE `COE_ADMIN` → `403 Forbidden`.
  6. Publishing `v2` (`DRAFT`) while `v1` is `ACTIVE` in the same scope → `200 OK` (`v2` becomes `ACTIVE`, `v1` automatically transitions to `RETIRED`).

### 6.2 `FORM-BE-05` — Retire Survey Form
- **Request:** `POST {{baseUrl}}/forms/{{formId}}/retire`
- **Headers:** `Authorization: Bearer {{accessToken}}`
- **Expected Response (`200 OK`):** `data.status` is `"RETIRED"`.
- **Negative Test Cases:**
  1. Retiring a `DRAFT` or already `RETIRED` form → `400 Bad Request` (`"Only ACTIVE survey forms can be retired"`).

---

### 6.3 `FORM-BE-06` — Save & Retrieve Processing Spec
- **Save Request:** `PUT {{baseUrl}}/forms/{{formId}}/processing-spec`
- **Headers:** `Authorization: Bearer {{accessToken}}`, `Content-Type: application/json`
- **Body (supports both snake_case and camelCase keys):**
```json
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
      "process": [
        { "ai": "summarize" }
      ]
    },
    {
      "question_code": "Q5_COVERAGE",
      "process": [
        { "compute": "percent_per_row", "value": "Yes" }
      ]
    }
  ]
}
```
- **Expected Response (`200 OK`):**
```json
{
  "success": true,
  "message": "Processing spec saved successfully",
  "data": {
    "formCode": "STEP-POST-SESSION",
    "fields": [
      {
        "formQuestionId": 1,
        "questionId": 2,
        "questionCode": "Q2_RECOMMEND",
        "process": [
          { "compute": "nps", "promoterMin": 9, "detractorMax": 6 },
          { "compute": "mean" },
          { "compute": "count_gt", "x": 8 }
        ]
      },
      {
        "formQuestionId": 2,
        "questionId": 3,
        "questionCode": "Q3_LIKED",
        "process": [
          { "ai": "summarize" }
        ]
      },
      {
        "formQuestionId": 3,
        "questionId": 5,
        "questionCode": "Q5_COVERAGE",
        "process": [
          { "compute": "percent_per_row", "value": "Yes" }
        ]
      }
    ]
  }
}
```
- **Get Request:** `GET {{baseUrl}}/forms/{{formId}}/processing-spec` → returns saved spec (or `fields: []` if not set yet).
- **Allowed Rules by `QuestionType`:**
  - `LINEAR_SCALE`: `nps` (`promoterMin`, `detractorMax` within scale `[min, max]`), `mean`, `count_gt` (`x` within `[min, max]`)
  - `GRID`: `percent_per_row` (`value` matches a `GRID_COLUMN` option label/value)
  - `MCQ`, `CHECKBOX`, `DROPDOWN`: `distribution`
  - `PARAGRAPH`, `SHORT_TEXT`: `ai: "summarize"`
  - `EMAIL`: no analytics rules permitted
- **Negative Test Cases:**
  1. Empty `fields` array → `400 Bad Request`.
  2. `question_code` not mapped on this form → `400 Bad Request` (`fieldErrors`).
  3. `nps` or `mean` on `PARAGRAPH`, or `ai: "summarize"` on `EMAIL` → `400 Bad Request` (`fieldErrors`).
  4. `count_gt` with `x` outside scale min/max → `400 Bad Request`.
  5. Saving on a `RETIRED` form → `400 Bad Request`.

---

### 6.4 `FORM-BE-07` — Assign Form to Labs (Survey Admin Only)

#### A. Add Lab Assignments
- **Request:** `POST {{baseUrl}}/forms/{{formId}}/assignments`
- **Auth:** `SURVEY_ADMIN`
- **Body:**
```json
{
  "labIds": [1001, 1002]
}
```
- **Expected Response (`200 OK`):**
```json
{
  "success": true,
  "message": "Labs assigned to survey form successfully",
  "data": [
    {
      "formId": 1,
      "labId": 1001,
      "labCode": "B1P1",
      "learnerCount": 16,
      "assignedByUserId": 1,
      "assignedByName": "Survey Admin",
      "assignedAt": "2026-12-16T06:35:00Z"
    },
    {
      "formId": 1,
      "labId": 1002,
      "labCode": "B1P2",
      "learnerCount": 15,
      "assignedByUserId": 1,
      "assignedByName": "Survey Admin",
      "assignedAt": "2026-12-16T06:35:00Z"
    }
  ]
}
```

#### B. Replace Full Lab Assignment Set
- **Request:** `PUT {{baseUrl}}/forms/{{formId}}/assignments`
- **Auth:** `SURVEY_ADMIN`
- **Body:**
```json
{
  "labIds": [1001, 1003, 1004]
}
```

#### C. List Assigned Labs on a Form
- **Request:** `GET {{baseUrl}}/forms/{{formId}}/assignments`
- **Auth:** `SURVEY_ADMIN` or `COE_ADMIN` (own CoE)

#### D. Unassign a Single Lab
- **Request:** `DELETE {{baseUrl}}/forms/{{formId}}/assignments/{{labId}}`
- **Auth:** `SURVEY_ADMIN`
- **Expected Response (`200 OK`):**
```json
{
  "success": true,
  "message": "Lab unassigned from survey form successfully",
  "data": null
}
```

#### E. List Unassigned Labs in Scope
- **Request:** `GET {{baseUrl}}/forms/unassigned-labs?coeId={{coeId}}&labTypeId={{labTypeId}}&academicYearId={{academicYearId}}&semesterId={{semesterId}}`
- **Auth:** `SURVEY_ADMIN` or `COE_ADMIN` (own CoE)
- **Expected Response (`200 OK`):** Returns `LabDto[]` in that scope not currently assigned to an `ACTIVE` form.

- **Negative Test Cases (`FORM-BE-07`):**
  1. `COE_ADMIN` calling `POST`, `PUT`, or `DELETE /forms/{formId}/assignments` → `403 Forbidden`.
  2. Assigning labs to a `DRAFT` or `RETIRED` form → `400 Bad Request` (`"Only ACTIVE survey forms can be assigned to labs"`).
  3. Assigning an out-of-scope lab (e.g., lab `1005` from `coeId=101` onto a `coeId=104` form) → `400 Bad Request`.
  4. Assigning a lab already assigned to a different `ACTIVE` form in the same scope → `409 Conflict`.
  5. Unassigning a `labId` that isn't assigned → `404 Not Found`.

---

### 6.5 `FORM-BE-08` — Render Payload Endpoint
- **Request:** `GET {{baseUrl}}/forms/{{formId}}/render`
- **Auth:** `SURVEY_ADMIN` or `COE_ADMIN` (own CoE)
- **Expected Response (`200 OK`):**
```json
{
  "success": true,
  "message": "Survey form render payload fetched successfully",
  "data": {
    "formId": 1,
    "name": "PCCOE CodingClub Sem 3 Feedback",
    "description": "Weekly post-session feedback survey",
    "version": 1,
    "status": "ACTIVE",
    "coeId": 104,
    "coeName": "PCCOE",
    "labTypeId": 1,
    "labTypeName": "CodingClub",
    "academicYearId": 3,
    "academicYearLabel": "2025-29",
    "semesterId": 3,
    "semesterName": "Semester 3",
    "questions": [
      {
        "formQuestionId": 1,
        "questionId": 2,
        "code": "Q2_RECOMMEND",
        "text": "How likely are you to recommend this STEP session?",
        "type": "LINEAR_SCALE",
        "required": true,
        "nps": true,
        "sortOrder": 1,
        "scaleConfig": {
          "min": 0,
          "max": 10,
          "minLabel": "Definitely will not",
          "maxLabel": "Definitely will"
        }
      },
      {
        "formQuestionId": 2,
        "questionId": 3,
        "code": "Q3_LIKED",
        "text": "What did you like most about the STEP session?",
        "type": "PARAGRAPH",
        "required": true,
        "nps": false,
        "sortOrder": 2
      },
      {
        "formQuestionId": 3,
        "questionId": 5,
        "code": "Q5_COVERAGE",
        "text": "Session coverage checklist",
        "type": "GRID",
        "required": true,
        "nps": false,
        "sortOrder": 3,
        "gridRows": [
          { "optionId": 1, "label": "Practice test difficulty felt appropriate", "sortOrder": 1 }
        ],
        "gridColumns": [
          { "optionId": 8, "label": "Yes", "sortOrder": 1 },
          { "optionId": 9, "label": "No", "sortOrder": 2 }
        ]
      }
    ]
  }
}
```
- **Caching Note:** `ACTIVE` and `RETIRED` payloads are cached in-memory by `(formId, version)` and automatically evicted on publish/retire; `DRAFT` previews are always built fresh.

---

## 7. Quick Postman Verification Checklist

- [ ] `POST /auth/login` as `SURVEY_ADMIN` and save `accessToken`.
- [ ] `GET /forms/{{formId}}/render` on `DRAFT` form (live preview works, `rewordedText` overrides `question.text`).
- [ ] `PUT /forms/{{formId}}/processing-spec` with valid STEP spec (`200 OK`) and invalid type rule (`400 Bad Request`).
- [ ] `POST /forms/{{formId}}/publish` fails on empty/non-NPS form (`400`), succeeds with valid questions (`200 ACTIVE`).
- [ ] `POST /forms/{{formId}}/assignments` fails as `COE_ADMIN` or `SUPER_ADMIN` (`403`) and out-of-scope lab (`400`), succeeds as `SURVEY_ADMIN` (`200`).
- [ ] `GET /forms/unassigned-labs` excludes newly assigned labs.
- [ ] `PUT /forms/{{formId}}/assignments` and `DELETE /forms/{{formId}}/assignments/{{labId}}` update assignments cleanly.
- [ ] `GET /forms/{{formId}}/render` on `ACTIVE` form returns cached learner payload.
- [ ] `POST /forms/{{formId}}/retire` transitions `ACTIVE` to `RETIRED` (`200`).
