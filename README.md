# NPS Feedback Backend
## Postman API Testing Documentation

This document contains the Postman testing guide for the NPS Feedback Backend Question Bank module.

It covers:

- Question Bank CRUD APIs
- Question CRUD APIs
- Question filtering and searching
- Question archiving and restoring
- Role-based access testing
- Question type validation
- Bulk question import using JSON
- Bulk question import using CSV
- Error handling and negative test cases

---

# 1. Project Configuration

## 1.1 Base URL

Run the Spring Boot application locally.

```text
http://localhost:8080
```

All API endpoints in this document use this base URL.

## 1.2 Postman Environment Variables

Create a Postman environment named:

```text
NPS Local Environment
```

Add the following variables:

| Variable | Initial Value | Description |
|---|---|---|
| `baseUrl` | `http://localhost:8080` | Backend base URL |
| `bankId` | `1` | Existing question bank ID |
| `questionId` | `1` | Existing question ID |

Use these variables in request URLs:

```text
{{baseUrl}}/api/banks
{{baseUrl}}/api/banks/{{bankId}}
{{baseUrl}}/api/questions/{{questionId}}
```

**Important:** Replace `bankId` and `questionId` with IDs that actually exist in your local database.

---

# 2. Starting the Backend

Open the project in any editor.

Run the following command in the terminal.

### Windows

```powershell
.\mvnw.cmd spring-boot:run
```

### macOS / Linux

```bash
./mvnw spring-boot:run
```

Once the application starts successfully, the backend should be accessible at:

```text
http://localhost:8080
```

Swagger UI is available in the local profile:

```text
http://localhost:8080/swagger-ui.html
```

---

# 3. Postman Headers and Authentication

## 3.1 Local Authentication Simulation

The local development profile supports simulated users through request headers.

These headers allow testing the APIs as different roles without requiring a real login flow.

### Survey Admin

By default, requests without development-role headers are treated as:

| Property | Value |
|---|---|
| Role | `SURVEY_ADMIN` |
| User ID | `1` |
| CoE ID | `null` |

For Survey Admin testing, you can simply use:

```text
No additional authentication headers required
```

If you want to explicitly provide the headers:

| Key | Value |
|---|---|
| `X-Dev-Role` | `SURVEY_ADMIN` |
| `X-Dev-User-Id` | `1` |

### CoE Admin

Use the following headers to simulate a CoE Admin:

| Key | Value |
|---|---|
| `X-Dev-Role` | `COE_ADMIN` |
| `X-Dev-Coe-Id` | `1001` |
| `X-Dev-User-Id` | `2` |

This simulates a CoE Admin belonging to CoE ID `1001`.

### Important Authentication Notes

1. `X-Dev-Role` supports `SURVEY_ADMIN`, `COE_ADMIN`, and `SUPER_ADMIN` (`SUPER_ADMIN` is reserved strictly for `/admin/users` and returns `403` on Question Banks, Survey Forms, and Master Data).
2. `X-Dev-Coe-Id` is required when using `COE_ADMIN`.
3. `X-Dev-User-Id` is optional and defaults to `1`.
4. Without development headers, the local profile uses the default Survey Admin.
5. These headers are intended only for local development.
6. Production authentication is expected to use Spring Security and JWT through the authentication integration.

## 3.2 Common Headers

For JSON requests, use:

| Key | Value |
|---|---|
| `Content-Type` | `application/json` |
| `Accept` | `application/json` |

For CSV file uploads, use:

```text
Content-Type: multipart/form-data
```

Let Postman automatically generate the multipart boundary. Do not manually set the boundary.

---

# 4. Question Bank APIs

Base endpoint:

```text
/api/banks
```

These APIs manage question banks.

A question bank can be:

- Shared Bank: `coeId = null`
- CoE-specific Bank: `coeId` contains the relevant CoE ID

### Access Rules

| Operation | Survey Admin | CoE Admin | Super Admin |
|---|---|---|---|
| View shared banks | Yes | Yes | No (`403`) |
| View own CoE banks | Yes | Yes | No (`403`) |
| View another CoE's bank | Yes | No | No (`403`) |
| Create shared bank | Yes | No | No (`403`) |
| Create own CoE bank | Yes | Yes | No (`403`) |
| Create another CoE's bank | Yes | No | No (`403`) |
| Edit shared bank | Yes | No | No (`403`) |
| Edit own CoE bank | Yes | Yes | No (`403`) |
| Archive shared bank | Yes | No | No (`403`) |
| Archive own CoE bank | Yes | Yes | No (`403`) |

---

## 4.1 Create Shared Question Bank

**Method:** `POST`

**URL:**

```http
{{baseUrl}}/api/banks
```

**Role:** Survey Admin only.

### Headers

| Key | Value |
|---|---|
| `Content-Type` | `application/json` |
| `Accept` | `application/json` |

No development-role headers are required when using the default local Survey Admin.

### Request Body

```json
{
  "name": "Semester 3 Common Bank",
  "coeId": null,
  "semesterId": 3
}
```

### Expected Response

**Status:** `201 Created`

Illustrative response:

```json
{
  "bankId": 1,
  "name": "Semester 3 Common Bank",
  "coeId": null,
  "semesterId": 3,
  "createdBy": 1,
  "updatedBy": 1,
  "archived": false,
  "questionCount": 0,
  "usedInSurveys": false,
  "createdAt": "2026-12-07T10:30:00",
  "updatedAt": "2026-12-07T10:30:00"
}
```

The generated `bankId` may be different in your database.

### Expected Validation

- Bank name must not be blank.
- Shared bank creation is restricted to Survey Admin.
- Shared bank uses `coeId: null`.
- Duplicate bank names within the same CoE and semester are not allowed.

---

## 4.2 Create CoE-specific Question Bank

**Method:** `POST`

**URL:**

```http
{{baseUrl}}/api/banks
```

**Role:** Survey Admin or matching CoE Admin.

### Headers

| Key | Value |
|---|---|
| `Content-Type` | `application/json` |
| `Accept` | `application/json` |
| `X-Dev-Role` | `COE_ADMIN` |
| `X-Dev-Coe-Id` | `1001` |
| `X-Dev-User-Id` | `2` |

### Request Body

```json
{
  "name": "PCCOE Semester 3 Bank",
  "coeId": 1001,
  "semesterId": 3
}
```

### Expected Response

**Status:** `201 Created`

Illustrative response:

```json
{
  "bankId": 2,
  "name": "PCCOE Semester 3 Bank",
  "coeId": 1001,
  "semesterId": 3,
  "createdBy": 2,
  "updatedBy": 2,
  "archived": false,
  "questionCount": 0,
  "usedInSurveys": false,
  "createdAt": "2026-12-07T10:35:00",
  "updatedAt": "2026-12-07T10:35:00"
}
```

---

## 4.3 Get All Question Banks

**Method:** `GET`

**URL:**

```http
{{baseUrl}}/api/banks
```

**Role:** Survey Admin or CoE Admin.

### Query Parameters

All query parameters are optional.

| Parameter | Example | Description |
|---|---|---|
| `coeId` | `1001` | Filter by CoE ID |
| `semesterId` | `3` | Filter by semester ID |
| `includeArchived` | `true` | Include archived banks |

### Example 1: Get All Visible Banks

```http
GET {{baseUrl}}/api/banks
```

### Example 2: Filter by CoE

```http
GET {{baseUrl}}/api/banks?coeId=1001
```

### Example 3: Filter by Semester

```http
GET {{baseUrl}}/api/banks?semesterId=3
```

### Example 4: Filter by CoE and Semester

```http
GET {{baseUrl}}/api/banks?coeId=1001&semesterId=3
```

### Example 5: Include Archived Banks

```http
GET {{baseUrl}}/api/banks?includeArchived=true
```

### Expected Response

**Status:** `200 OK`

Illustrative response:

```json
[
  {
    "bankId": 1,
    "name": "Semester 3 Common Bank",
    "coeId": null,
    "semesterId": 3,
    "createdBy": 1,
    "updatedBy": 1,
    "archived": false,
    "questionCount": 8,
    "usedInSurveys": false,
    "createdAt": "2026-12-07T10:30:00",
    "updatedAt": "2026-12-07T10:30:00"
  },
  {
    "bankId": 2,
    "name": "PCCOE Semester 3 Bank",
    "coeId": 1001,
    "semesterId": 3,
    "createdBy": 2,
    "updatedBy": 2,
    "archived": false,
    "questionCount": 5,
    "usedInSurveys": false,
    "createdAt": "2026-12-07T10:35:00",
    "updatedAt": "2026-12-07T10:35:00"
  }
]
```

### Expected Behaviour

- Survey Admin can view all banks.
- CoE Admin can view shared banks and banks belonging to their own CoE.
- CoE Admin cannot access another CoE's banks.
- Archived banks are excluded by default.
- `includeArchived=true` includes archived banks.

---

## 4.4 Get Question Bank by ID

**Method:** `GET`

**URL:**

```http
{{baseUrl}}/api/banks/{{bankId}}
```

### Example

```http
GET {{baseUrl}}/api/banks/1
```

### Expected Response

**Status:** `200 OK`

Illustrative response:

```json
{
  "bankId": 1,
  "name": "Semester 3 Common Bank",
  "coeId": null,
  "semesterId": 3,
  "createdBy": 1,
  "updatedBy": 1,
  "archived": false,
  "questionCount": 8,
  "usedInSurveys": false,
  "createdAt": "2026-12-07T10:30:00",
  "updatedAt": "2026-12-07T10:30:00"
}
```

### Negative Test

Try an ID that does not exist:

```http
GET {{baseUrl}}/api/banks/99999
```

Expected status:

```text
404 Not Found
```

---

## 4.5 Update Question Bank

**Method:** `PATCH`

**URL:**

```http
{{baseUrl}}/api/banks/{{bankId}}
```

### Request Body

PATCH supports partial updates.

```json
{
  "name": "Semester 3 Common Bank Updated",
  "semesterId": 3
}
```

You can also update only the name:

```json
{
  "name": "Updated Bank Name"
}
```

### Expected Response

**Status:** `200 OK`

Illustrative response:

```json
{
  "bankId": 1,
  "name": "Semester 3 Common Bank Updated",
  "coeId": null,
  "semesterId": 3,
  "createdBy": 1,
  "updatedBy": 1,
  "archived": false,
  "questionCount": 8,
  "usedInSurveys": false,
  "createdAt": "2026-12-07T10:30:00",
  "updatedAt": "2026-12-07T11:00:00"
}
```

### Negative Tests

**Blank bank name:**

```json
{
  "name": ""
}
```

Expected status:

```text
400 Bad Request
```

**Duplicate bank name in the same CoE and semester:**

```json
{
  "name": "PCCOE Semester 3 Bank",
  "semesterId": 3
}
```

Expected status:

```text
409 Conflict
```

**Attempt to edit an archived bank:**

Expected status:

```text
400 Bad Request
```

---

## 4.6 Archive Question Bank

**Method:** `PATCH`

**URL:**

```http
{{baseUrl}}/api/banks/{{bankId}}/archive
```

### Example

```http
PATCH {{baseUrl}}/api/banks/1/archive
```

### Headers

| Key | Value |
|---|---|
| `Accept` | `application/json` |

No request body is specified.

### Expected Response

The README specifies the archive operation but does not prescribe its exact response body.

Expected successful status:

```text
200 OK
```

Verify the result by calling:

```http
GET {{baseUrl}}/api/banks?includeArchived=true
```

The bank should now have:

```json
{
  "archived": true
}
```

---

## 4.7 Restore Question Bank

**Method:** `PATCH`

**URL:**

```http
{{baseUrl}}/api/banks/{{bankId}}/restore
```

### Example

```http
PATCH {{baseUrl}}/api/banks/1/restore
```

### Expected Response

The exact response body is not prescribed in the README.

Expected successful status:

```text
200 OK
```

Verify by calling:

```http
GET {{baseUrl}}/api/banks
```

The restored bank should appear in the normal bank list with:

```json
{
  "archived": false
}
```

---

# 5. Question APIs

Base endpoints:

```text
/api/banks/{bankId}/questions
/api/questions
/api/questions/{questionId}
```

Supported question types:

| Question Type | Description |
|---|---|
| `EMAIL` | Email input |
| `SHORT_TEXT` | Short text input |
| `PARAGRAPH` | Long text input |
| `MCQ` | Multiple choice |
| `CHECKBOX` | Multiple selections |
| `DROPDOWN` | Dropdown selection |
| `LINEAR_SCALE` | Numeric scale |
| `GRID` | Grid with rows and columns |

---

# 6. Create Questions

**Method:** `POST`

**URL:**

```http
{{baseUrl}}/api/banks/{{bankId}}/questions
```

**Role:** Survey Admin or matching CoE Admin, depending on bank ownership.

### Common Headers

| Key | Value |
|---|---|
| `Content-Type` | `application/json` |
| `Accept` | `application/json` |

For a CoE Admin, additionally use:

| Key | Value |
|---|---|
| `X-Dev-Role` | `COE_ADMIN` |
| `X-Dev-Coe-Id` | `1001` |
| `X-Dev-User-Id` | `2` |

The following requests demonstrate all eight supported question types.

---

## 6.1 Create EMAIL Question

**Request Body:**

```json
{
  "code": "Q_EMAIL",
  "text": "Enter your email address",
  "type": "EMAIL",
  "nps": false
}
```

### Expected Response

**Status:** `201 Created`

Illustrative response:

```json
{
  "questionId": 1,
  "bankId": 1,
  "code": "Q_EMAIL",
  "text": "Enter your email address",
  "type": "EMAIL",
  "nps": false,
  "config": null,
  "options": [],
  "archived": false,
  "locked": false
}
```

### Validation Rules

- Options are not allowed.
- Config is not allowed.
- NPS must be false.

---

## 6.2 Create SHORT_TEXT Question

**Request Body:**

```json
{
  "code": "Q_TOPIC_BEST",
  "text": "Which topic did you find most useful?",
  "type": "SHORT_TEXT",
  "nps": false
}
```

### Expected Response

**Status:** `201 Created`

Illustrative response:

```json
{
  "questionId": 2,
  "bankId": 1,
  "code": "Q_TOPIC_BEST",
  "text": "Which topic did you find most useful?",
  "type": "SHORT_TEXT",
  "nps": false,
  "config": null,
  "options": [],
  "archived": false,
  "locked": false
}
```

### Validation Rules

- Options are not allowed.
- Config is not allowed.
- NPS must be false.

---

## 6.3 Create PARAGRAPH Question

**Request Body:**

```json
{
  "code": "Q_LIKED",
  "text": "What did you like most about the session?",
  "type": "PARAGRAPH",
  "nps": false
}
```

### Expected Response

**Status:** `201 Created`

Illustrative response:

```json
{
  "questionId": 3,
  "bankId": 1,
  "code": "Q_LIKED",
  "text": "What did you like most about the session?",
  "type": "PARAGRAPH",
  "nps": false,
  "config": null,
  "options": [],
  "archived": false,
  "locked": false
}
```

### Validation Rules

- Options are not allowed.
- Config is not allowed.
- NPS must be false.

---

## 6.4 Create LINEAR_SCALE Question

**Request Body:**

```json
{
  "code": "Q2_RECOMMEND",
  "text": "How likely are you to recommend the STEP session to a fellow student?",
  "type": "LINEAR_SCALE",
  "nps": true,
  "config": {
    "min": 0,
    "max": 10,
    "minLabel": "Definitely will not",
    "maxLabel": "Definitely will"
  }
}
```

### Expected Response

**Status:** `201 Created`

Illustrative response:

```json
{
  "questionId": 4,
  "bankId": 1,
  "code": "Q2_RECOMMEND",
  "text": "How likely are you to recommend the STEP session to a fellow student?",
  "type": "LINEAR_SCALE",
  "nps": true,
  "config": {
    "min": 0,
    "max": 10,
    "minLabel": "Definitely will not",
    "maxLabel": "Definitely will"
  },
  "options": [],
  "archived": false,
  "locked": false
}
```

### Validation Rules

- Options are not allowed.
- `min` must be less than `max`.
- `min` must be greater than or equal to `0`.
- `max` must be less than or equal to `10`.
- Both end labels must be nonblank.
- If `nps=true` and config is omitted, the default scale is 0 to 10 with the default NPS labels.

### Invalid Scale Example

```json
{
  "code": "Q_BAD_SCALE",
  "text": "Invalid scale question",
  "type": "LINEAR_SCALE",
  "nps": false,
  "config": {
    "min": 10,
    "max": 5,
    "minLabel": "Low",
    "maxLabel": "High"
  }
}
```

Expected status:

```text
400 Bad Request
```

---

## 6.5 Create MCQ Question

**Request Body:**

```json
{
  "code": "Q_PACE",
  "text": "How was the pace of this week's sessions?",
  "type": "MCQ",
  "nps": false,
  "options": [
    {
      "label": "Too slow",
      "value": "SLOW",
      "optionRole": "CHOICE",
      "sortOrder": 1
    },
    {
      "label": "Just right",
      "value": "OK",
      "optionRole": "CHOICE",
      "sortOrder": 2
    },
    {
      "label": "Too fast",
      "value": "FAST",
      "optionRole": "CHOICE",
      "sortOrder": 3
    }
  ]
}
```

### Expected Response

**Status:** `201 Created`

Illustrative response:

```json
{
  "questionId": 5,
  "bankId": 1,
  "code": "Q_PACE",
  "text": "How was the pace of this week's sessions?",
  "type": "MCQ",
  "nps": false,
  "config": null,
  "options": [
    {
      "label": "Too slow",
      "value": "SLOW",
      "optionRole": "CHOICE",
      "sortOrder": 1
    },
    {
      "label": "Just right",
      "value": "OK",
      "optionRole": "CHOICE",
      "sortOrder": 2
    },
    {
      "label": "Too fast",
      "value": "FAST",
      "optionRole": "CHOICE",
      "sortOrder": 3
    }
  ],
  "archived": false,
  "locked": false
}
```

### Validation Rules

- At least two `CHOICE` options are required.
- Config is not allowed.
- Duplicate option labels are not allowed within the same option role.
- Duplicate sort orders are not allowed within the same option role.

---

## 6.6 Create CHECKBOX Question

**Request Body:**

```json
{
  "code": "Q_DE_TOPICS",
  "text": "Which topics need another session?",
  "type": "CHECKBOX",
  "nps": false,
  "options": [
    {
      "label": "Data structures",
      "value": "DSA",
      "optionRole": "CHOICE",
      "sortOrder": 1
    },
    {
      "label": "Spring Boot",
      "value": "SPRING_BOOT",
      "optionRole": "CHOICE",
      "sortOrder": 2
    },
    {
      "label": "React",
      "value": "REACT",
      "optionRole": "CHOICE",
      "sortOrder": 3
    },
    {
      "label": "SQL joins",
      "value": "SQL_JOINS",
      "optionRole": "CHOICE",
      "sortOrder": 4
    }
  ]
}
```

### Expected Response

**Status:** `201 Created`

Illustrative response:

```json
{
  "questionId": 6,
  "bankId": 1,
  "code": "Q_DE_TOPICS",
  "text": "Which topics need another session?",
  "type": "CHECKBOX",
  "nps": false,
  "config": null,
  "options": [
    {
      "label": "Data structures",
      "value": "DSA",
      "optionRole": "CHOICE",
      "sortOrder": 1
    },
    {
      "label": "Spring Boot",
      "value": "SPRING_BOOT",
      "optionRole": "CHOICE",
      "sortOrder": 2
    },
    {
      "label": "React",
      "value": "REACT",
      "optionRole": "CHOICE",
      "sortOrder": 3
    },
    {
      "label": "SQL joins",
      "value": "SQL_JOINS",
      "optionRole": "CHOICE",
      "sortOrder": 4
    }
  ],
  "archived": false,
  "locked": false
}
```

### Validation Rules

- At least two `CHOICE` options are required.
- Config is not allowed.
- Duplicate labels and duplicate sort orders within the same option role are not allowed.

---

## 6.7 Create DROPDOWN Question

**Request Body:**

```json
{
  "code": "Q_INFRA",
  "text": "How did the lab systems work this week?",
  "type": "DROPDOWN",
  "nps": false,
  "options": [
    {
      "label": "Worked well",
      "value": "GOOD",
      "optionRole": "CHOICE",
      "sortOrder": 1
    },
    {
      "label": "Minor issues",
      "value": "MINOR",
      "optionRole": "CHOICE",
      "sortOrder": 2
    },
    {
      "label": "Major issues",
      "value": "MAJOR",
      "optionRole": "CHOICE",
      "sortOrder": 3
    }
  ]
}
```

### Expected Response

**Status:** `201 Created`

Illustrative response:

```json
{
  "questionId": 7,
  "bankId": 1,
  "code": "Q_INFRA",
  "text": "How did the lab systems work this week?",
  "type": "DROPDOWN",
  "nps": false,
  "config": null,
  "options": [
    {
      "label": "Worked well",
      "value": "GOOD",
      "optionRole": "CHOICE",
      "sortOrder": 1
    },
    {
      "label": "Minor issues",
      "value": "MINOR",
      "optionRole": "CHOICE",
      "sortOrder": 2
    },
    {
      "label": "Major issues",
      "value": "MAJOR",
      "optionRole": "CHOICE",
      "sortOrder": 3
    }
  ],
  "archived": false,
  "locked": false
}
```

### Validation Rules

- At least two `CHOICE` options are required.
- Config is not allowed.
- Duplicate labels and duplicate sort orders within the same option role are not allowed.

---

## 6.8 Create GRID Question

**Request Body:**

```json
{
  "code": "Q_COVERAGE",
  "text": "Session coverage checklist",
  "type": "GRID",
  "nps": false,
  "options": [
    {
      "label": "Practice test difficulty felt appropriate",
      "value": "PRACTICE_DIFFICULTY",
      "optionRole": "GRID_ROW",
      "sortOrder": 1
    },
    {
      "label": "Practice review was conducted by mentor",
      "value": "MENTOR_REVIEW",
      "optionRole": "GRID_ROW",
      "sortOrder": 2
    },
    {
      "label": "Yes",
      "value": "YES",
      "optionRole": "GRID_COLUMN",
      "sortOrder": 1
    },
    {
      "label": "No",
      "value": "NO",
      "optionRole": "GRID_COLUMN",
      "sortOrder": 2
    }
  ]
}
```

### Expected Response

**Status:** `201 Created`

Illustrative response:

```json
{
  "questionId": 8,
  "bankId": 1,
  "code": "Q_COVERAGE",
  "text": "Session coverage checklist",
  "type": "GRID",
  "nps": false,
  "config": null,
  "options": [
    {
      "label": "Practice test difficulty felt appropriate",
      "value": "PRACTICE_DIFFICULTY",
      "optionRole": "GRID_ROW",
      "sortOrder": 1
    },
    {
      "label": "Practice review was conducted by mentor",
      "value": "MENTOR_REVIEW",
      "optionRole": "GRID_ROW",
      "sortOrder": 2
    },
    {
      "label": "Yes",
      "value": "YES",
      "optionRole": "GRID_COLUMN",
      "sortOrder": 1
    },
    {
      "label": "No",
      "value": "NO",
      "optionRole": "GRID_COLUMN",
      "sortOrder": 2
    }
  ],
  "archived": false,
  "locked": false
}
```

### Validation Rules

- At least one `GRID_ROW` option is required.
- At least two `GRID_COLUMN` options are required.
- `CHOICE` options are not allowed.
- Config is not allowed.
- Duplicate labels and sort orders within the same option role are not allowed.

---

# 7. Retrieve Questions

## 7.1 Get Questions by Bank ID

**Method:** `GET`

**URL:**

```http
{{baseUrl}}/api/banks/{{bankId}}/questions
```

### Query Parameters

| Parameter | Example | Description |
|---|---|---|
| `type` | `MCQ` | Filter by question type |
| `nps` | `true` | Filter NPS questions |
| `search` | `recommend` | Search question code and text |
| `includeArchived` | `true` | Include archived questions |

### Example 1: Get All Questions in a Bank

```http
GET {{baseUrl}}/api/banks/1/questions
```

### Example 2: Filter by Type

```http
GET {{baseUrl}}/api/banks/1/questions?type=MCQ
```

### Example 3: Filter NPS Questions

```http
GET {{baseUrl}}/api/banks/1/questions?nps=true
```

### Example 4: Search Questions

```http
GET {{baseUrl}}/api/banks/1/questions?search=recommend
```

### Example 5: Combine Filters

```http
GET {{baseUrl}}/api/banks/1/questions?type=LINEAR_SCALE&nps=true
```

### Example 6: Include Archived Questions

```http
GET {{baseUrl}}/api/banks/1/questions?includeArchived=true
```

### Expected Response

**Status:** `200 OK`

Illustrative response:

```json
[
  {
    "questionId": 1,
    "bankId": 1,
    "code": "Q_EMAIL",
    "text": "Enter your email address",
    "type": "EMAIL",
    "nps": false,
    "config": null,
    "options": [],
    "archived": false,
    "locked": false
  },
  {
    "questionId": 4,
    "bankId": 1,
    "code": "Q2_RECOMMEND",
    "text": "How likely are you to recommend the STEP session to a fellow student?",
    "type": "LINEAR_SCALE",
    "nps": true,
    "config": {
      "min": 0,
      "max": 10,
      "minLabel": "Definitely will not",
      "maxLabel": "Definitely will"
    },
    "options": [],
    "archived": false,
    "locked": false
  }
]
```

---

## 7.2 Search Questions Across Banks

**Method:** `GET`

**URL:**

```http
{{baseUrl}}/api/questions
```

This endpoint searches questions across all banks visible to the current user.

### Query Parameters

| Parameter | Example | Description |
|---|---|---|
| `bankId` | `1` | Filter by bank |
| `type` | `MCQ` | Filter by question type |
| `nps` | `true` | Filter NPS questions |
| `search` | `email` | Search by code or text |
| `includeArchived` | `true` | Include archived questions |

### Example 1: Get All Visible Questions

```http
GET {{baseUrl}}/api/questions
```

### Example 2: Search by Question Type

```http
GET {{baseUrl}}/api/questions?type=MCQ
```

### Example 3: Search NPS Questions

```http
GET {{baseUrl}}/api/questions?nps=true
```

### Example 4: Search by Text

```http
GET {{baseUrl}}/api/questions?search=session
```

### Example 5: Search Within a Bank

```http
GET {{baseUrl}}/api/questions?bankId=1
```

### Example 6: Combine Filters

```http
GET {{baseUrl}}/api/questions?bankId=1&type=LINEAR_SCALE&nps=true
```

### Expected Response

**Status:** `200 OK`

Illustrative response:

```json
[
  {
    "questionId": 4,
    "bankId": 1,
    "code": "Q2_RECOMMEND",
    "text": "How likely are you to recommend the STEP session to a fellow student?",
    "type": "LINEAR_SCALE",
    "nps": true,
    "config": {
      "min": 0,
      "max": 10,
      "minLabel": "Definitely will not",
      "maxLabel": "Definitely will"
    },
    "options": [],
    "archived": false,
    "locked": false
  }
]
```

### Expected Behaviour

- Only questions from banks visible to the current user should be returned.
- CoE Admin should not receive questions from another CoE's private bank.
- Shared bank questions should be visible to CoE Admin.
- Archived questions are excluded by default.

---

## 7.3 Get Question by ID

**Method:** `GET`

**URL:**

```http
{{baseUrl}}/api/questions/{{questionId}}
```

### Example

```http
GET {{baseUrl}}/api/questions/4
```

### Expected Response

**Status:** `200 OK`

Illustrative response:

```json
{
  "questionId": 4,
  "bankId": 1,
  "code": "Q2_RECOMMEND",
  "text": "How likely are you to recommend the STEP session to a fellow student?",
  "type": "LINEAR_SCALE",
  "nps": true,
  "config": {
    "min": 0,
    "max": 10,
    "minLabel": "Definitely will not",
    "maxLabel": "Definitely will"
  },
  "options": [],
  "archived": false,
  "locked": false
}
```

### Negative Test

```http
GET {{baseUrl}}/api/questions/99999
```

Expected status:

```text
404 Not Found
```

---

# 8. Update Questions

## 8.1 Update Question Text

**Method:** `PATCH`

**URL:**

```http
{{baseUrl}}/api/questions/{{questionId}}
```

### Request Body

```json
{
  "text": "How likely are you to recommend this training session?"
}
```

### Expected Response

**Status:** `200 OK`

Illustrative response:

```json
{
  "questionId": 4,
  "bankId": 1,
  "code": "Q2_RECOMMEND",
  "text": "How likely are you to recommend this training session?",
  "type": "LINEAR_SCALE",
  "nps": true,
  "config": {
    "min": 0,
    "max": 10,
    "minLabel": "Definitely will not",
    "maxLabel": "Definitely will"
  },
  "options": [],
  "archived": false,
  "locked": false
}
```

---

## 8.2 Update Question Code

**Request Body:**

```json
{
  "code": "Q2_RECOMMEND_UPDATED"
}
```

Expected status:

```text
200 OK
```

The code must remain unique within the bank.

---

## 8.3 Update MCQ Options

**Request Body:**

```json
{
  "text": "How was the session pace?",
  "options": [
    {
      "label": "Slow",
      "value": "SLOW",
      "optionRole": "CHOICE",
      "sortOrder": 1
    },
    {
      "label": "Moderate",
      "value": "MODERATE",
      "optionRole": "CHOICE",
      "sortOrder": 2
    },
    {
      "label": "Fast",
      "value": "FAST",
      "optionRole": "CHOICE",
      "sortOrder": 3
    }
  ]
}
```

Expected status:

```text
200 OK
```

---

## 8.4 Change Question Type

The backend supports changing the question type when the question is not locked.

### Example: LINEAR_SCALE to PARAGRAPH

**Request Body:**

```json
{
  "type": "PARAGRAPH",
  "text": "Explain your experience with the session."
}
```

Expected behaviour:

- The old NPS flag is cleared.
- The old scale configuration is cleared.
- Old options are removed when changing to a question type that does not support options.

Expected status:

```text
200 OK
```

### Example: MCQ to CHECKBOX

**Request Body:**

```json
{
  "type": "CHECKBOX"
}
```

Expected behaviour:

- Existing `CHOICE` options are retained.
- The question type changes to `CHECKBOX`.

Expected status:

```text
200 OK
```

### Type Switching Rules

| From | To | Expected Behaviour |
|---|---|---|
| LINEAR_SCALE | PARAGRAPH | Clear NPS and scale config |
| MCQ | EMAIL | Clear old options |
| MCQ | SHORT_TEXT | Clear old options |
| MCQ | PARAGRAPH | Clear old options |
| MCQ | CHECKBOX | Keep CHOICE options |
| CHECKBOX | MCQ | Keep CHOICE options |
| DROPDOWN | MCQ | Keep CHOICE options |

---

## 8.5 Update a Locked Question

A question becomes locked when it is used in a form with a released wave.

### Allowed Update

Changing question text is allowed.

```json
{
  "text": "Updated question wording for the next version."
}
```

Expected status:

```text
200 OK
```

### Disallowed Update

Changing the question type:

```json
{
  "type": "PARAGRAPH"
}
```

Expected status:

```text
409 Conflict
```

Changing the question code:

```json
{
  "code": "Q_NEW_CODE"
}
```

Expected status:

```text
409 Conflict
```

Changing NPS, configuration, or options is also blocked for locked questions.

---

# 9. Archive and Restore Questions

## 9.1 Archive Question

**Method:** `PATCH`

**URL:**

```http
{{baseUrl}}/api/questions/{{questionId}}/archive
```

### Example

```http
PATCH {{baseUrl}}/api/questions/4/archive
```

### Expected Response

The exact response body is not specified in the README.

Expected successful status:

```text
200 OK
```

Verify by calling:

```http
GET {{baseUrl}}/api/banks/1/questions?includeArchived=true
```

The archived question should have:

```json
{
  "archived": true
}
```

### Important Behaviour

- Archiving is allowed even when a question is locked.
- Archived questions cannot be edited.
- There is no hard DELETE endpoint.

---

## 9.2 Restore Question

**Method:** `PATCH`

**URL:**

```http
{{baseUrl}}/api/questions/{{questionId}}/restore
```

### Example

```http
PATCH {{baseUrl}}/api/questions/4/restore
```

### Expected Response

The exact response body is not specified in the README.

Expected successful status:

```text
200 OK
```

Verify by calling:

```http
GET {{baseUrl}}/api/questions/{{questionId}}
```

The restored question should have:

```json
{
  "archived": false
}
```

---

# 10. Bulk Question Import APIs

The backend supports importing multiple questions into a question bank using:

1. JSON import
2. CSV file import

Maximum supported rows:

```text
500 questions
```

Maximum CSV file size:

```text
2 MB
```

---

## 10.1 Bulk Import Using JSON

**Method:** `POST`

**URL:**

```http
{{baseUrl}}/api/banks/{{bankId}}/questions/import?dryRun=false
```

### Headers

| Key | Value |
|---|---|
| `Content-Type` | `application/json` |
| `Accept` | `application/json` |

### Request Body

```json
{
  "questions": [
    {
      "code": "Q_BULK_EMAIL",
      "text": "Enter your email",
      "type": "EMAIL",
      "nps": false
    },
    {
      "code": "Q_BULK_RECOMMEND",
      "text": "How likely are you to recommend this session?",
      "type": "LINEAR_SCALE",
      "nps": true,
      "config": {
        "min": 0,
        "max": 10,
        "minLabel": "Definitely will not",
        "maxLabel": "Definitely will"
      }
    },
    {
      "code": "Q_BULK_PACE",
      "text": "How was the session pace?",
      "type": "MCQ",
      "nps": false,
      "options": [
        {
          "label": "Too slow",
          "value": "SLOW",
          "optionRole": "CHOICE"
        },
        {
          "label": "Just right",
          "value": "OK",
          "optionRole": "CHOICE"
        },
        {
          "label": "Too fast",
          "value": "FAST",
          "optionRole": "CHOICE"
        }
      ]
    }
  ]
}
```

### Expected Response

**Status:** `200 OK`

Illustrative response:

```json
{
  "bankId": 1,
  "dryRun": false,
  "totalRows": 3,
  "importedCount": 3,
  "failedCount": 0,
  "importedQuestions": [
    {
      "questionId": 10,
      "code": "Q_BULK_EMAIL",
      "text": "Enter your email",
      "type": "EMAIL"
    },
    {
      "questionId": 11,
      "code": "Q_BULK_RECOMMEND",
      "text": "How likely are you to recommend this session?",
      "type": "LINEAR_SCALE"
    },
    {
      "questionId": 12,
      "code": "Q_BULK_PACE",
      "text": "How was the session pace?",
      "type": "MCQ"
    }
  ],
  "errors": []
}
```

---

## 10.2 JSON Import with Dry Run

A dry run validates the questions without saving them.

**Method:** `POST`

**URL:**

```http
{{baseUrl}}/api/banks/{{bankId}}/questions/import?dryRun=true
```

### Request Body

```json
{
  "questions": [
    {
      "code": "Q_DRY_EMAIL",
      "text": "Enter your email",
      "type": "EMAIL"
    },
    {
      "code": "Q_DRY_INVALID",
      "text": "Invalid MCQ question",
      "type": "MCQ",
      "options": [
        {
          "label": "Only one option",
          "optionRole": "CHOICE"
        }
      ]
    }
  ]
}
```

### Expected Response

**Status:** `200 OK`

Illustrative response:

```json
{
  "bankId": 1,
  "dryRun": true,
  "totalRows": 2,
  "importedCount": 1,
  "failedCount": 1,
  "importedQuestions": [],
  "errors": [
    {
      "rowNumber": 2,
      "code": "Q_DRY_INVALID",
      "message": "Question validation failed for type MCQ",
      "fieldErrors": [
        {
          "field": "options",
          "message": "MCQ requires at least 2 CHOICE options"
        }
      ]
    }
  ]
}
```

### Important Behaviour

- `dryRun=true` validates only.
- No questions are saved during dry run.
- `dryRun=false` imports valid questions.
- Invalid rows are reported separately.
- Duplicate question codes are reported as errors.

---

## 10.3 Bulk Import Using CSV

**Method:** `POST`

**URL:**

```http
{{baseUrl}}/api/banks/{{bankId}}/questions/import/csv?dryRun=false
```

### Postman Body Configuration

Select:

```text
Body → form-data
```

Add the following field:

| Key | Type | Value |
|---|---|---|
| `file` | File | Select your CSV file |

Do not manually set the multipart Content-Type header.

### Sample CSV File

Create a file named:

```text
questions.csv
```

Add the following content:

```csv
code,text,type,nps,min,max,minLabel,maxLabel,options,gridRows,gridColumns
Q_EMAIL,Email,EMAIL,,,,,,,,
Q2_RECOMMEND,"How likely, overall, are you to recommend?",LINEAR_SCALE,true,0,10,Definitely will not,Definitely will,,,
Q_PACE,How was the session pace?,MCQ,,,,,,Too slow|Just right|Too fast,,
Q_COVERAGE,Session coverage checklist,GRID,,,,,,,Practice review conducted|Concept session covered,Yes|No
```

### Supported CSV Columns

| Column | Required | Description |
|---|---|---|
| `code` | Yes | Unique question code |
| `text` | Yes | Question text |
| `type` | Yes | Question type |
| `nps` | No | NPS flag |
| `min` | No | Linear scale minimum |
| `max` | No | Linear scale maximum |
| `minLabel` | No | Minimum scale label |
| `maxLabel` | No | Maximum scale label |
| `options` | No | Choice options separated by `\|` |
| `gridRows` | No | Grid rows separated by `\|` |
| `gridColumns` | No | Grid columns separated by `\|` |

### Example CSV Import URL

```http
POST {{baseUrl}}/api/banks/1/questions/import/csv?dryRun=false
```

### Expected Response

**Status:** `200 OK`

Illustrative response:

```json
{
  "bankId": 1,
  "dryRun": false,
  "totalRows": 4,
  "importedCount": 4,
  "failedCount": 0,
  "importedQuestions": [],
  "errors": []
}
```

The `importedQuestions` entries are expected to contain the imported question response details. The exact response object shape should be checked against the implementation.

---

## 10.4 CSV Import with Dry Run

**Method:** `POST`

**URL:**

```http
{{baseUrl}}/api/banks/{{bankId}}/questions/import/csv?dryRun=true
```

### Postman Body

Select:

```text
Body → form-data
```

| Key | Type | Value |
|---|---|---|
| `file` | File | `questions.csv` |

### Expected Behaviour

- CSV is parsed.
- Each row is validated.
- No questions are saved.
- Invalid rows are returned in the error report.

Expected status:

```text
200 OK
```

---

# 11. Question Validation Rules

The following validation rules should be tested.

## 11.1 Question Code Validation

Every question must have a code.

Valid format:

```regex
^[A-Z][A-Z0-9_]{1,49}$
```

### Valid Examples

```text
Q_EMAIL
Q2_RECOMMEND
Q_COVERAGE
Q_MENTOR_01
```

### Invalid Examples

```text
email
1QUESTION
Q-EMAIL
Q EMAIL
```

Expected status for invalid codes:

```text
400 Bad Request
```

Question codes must be unique within the same bank, case-insensitively.

Duplicate code expected status:

```text
409 Conflict
```

## 11.2 EMAIL Validation

- No options allowed.
- No config allowed.
- `nps` must be false.

## 11.3 SHORT_TEXT Validation

- No options allowed.
- No config allowed.
- `nps` must be false.

## 11.4 PARAGRAPH Validation

- No options allowed.
- No config allowed.
- `nps` must be false.

## 11.5 LINEAR_SCALE Validation

- No options allowed.
- Minimum must be less than maximum.
- Minimum must be at least `0`.
- Maximum must be at most `10`.
- Minimum and maximum labels must not be blank.

## 11.6 MCQ Validation

- At least two `CHOICE` options.
- No config.
- Duplicate labels are not allowed.
- Duplicate sort orders are not allowed within the same option role.

## 11.7 CHECKBOX Validation

- At least two `CHOICE` options.
- No config.
- Duplicate labels are not allowed.
- Duplicate sort orders are not allowed within the same option role.

## 11.8 DROPDOWN Validation

- At least two `CHOICE` options.
- No config.
- Duplicate labels are not allowed.
- Duplicate sort orders are not allowed within the same option role.

## 11.9 GRID Validation

- At least one `GRID_ROW`.
- At least two `GRID_COLUMN`.
- No `CHOICE` options.
- No config.
- Duplicate labels and sort orders are not allowed within the same option role.

---

# 12. Negative Testing Scenarios

Use these test cases to verify validation and error handling.

| Test Case | Request | Expected Status |
|---|---|---|
| Create bank with blank name | POST `/api/banks` | 400 |
| Create duplicate bank | POST `/api/banks` | 409 |
| CoE Admin creates shared bank | POST `/api/banks` | 403 |
| CoE Admin accesses another CoE bank | GET `/api/banks/{id}` | 403 |
| Get nonexistent bank | GET `/api/banks/99999` | 404 |
| Update archived bank | PATCH `/api/banks/{id}` | 400 |
| Create question with blank code | POST `/api/banks/{id}/questions` | 400 |
| Create question with invalid code format | POST `/api/banks/{id}/questions` | 400 |
| Create duplicate question code | POST `/api/banks/{id}/questions` | 409 |
| Create MCQ with one option | POST `/api/banks/{id}/questions` | 400 |
| Create EMAIL with options | POST `/api/banks/{id}/questions` | 400 |
| Create GRID with one column | POST `/api/banks/{id}/questions` | 400 |
| Create LINEAR_SCALE with invalid range | POST `/api/banks/{id}/questions` | 400 |
| Create question with duplicate option labels | POST `/api/banks/{id}/questions` | 400 |
| Create question with duplicate sort order | POST `/api/banks/{id}/questions` | 400 |
| Update locked question type | PATCH `/api/questions/{id}` | 409 |
| Update locked question code | PATCH `/api/questions/{id}` | 409 |
| Edit archived question | PATCH `/api/questions/{id}` | 400 |
| Get nonexistent question | GET `/api/questions/99999` | 404 |

---

# 13. Standard Error Response

The backend uses a common `ApiErrorResponse` structure for error responses.

### Example: 400 Bad Request

```json
{
  "timestamp": "2026-12-07T11:30:00Z",
  "status": 400,
  "error": "Bad Request",
  "message": "Question validation failed for type MCQ",
  "path": "/api/banks/1/questions",
  "fieldErrors": [
    {
      "field": "options",
      "message": "MCQ requires at least 2 CHOICE options"
    }
  ]
}
```

### HTTP Status Codes

| Status | Meaning | Example |
|---|---|---|
| `200 OK` | Request successful | GET, PATCH |
| `201 Created` | Resource created | POST |
| `400 Bad Request` | Invalid request or validation failure | Invalid question configuration |
| `403 Forbidden` | User does not have permission | CoE Admin accesses another CoE |
| `404 Not Found` | Resource does not exist | Invalid bank ID |
| `409 Conflict` | Duplicate or locked resource conflict | Duplicate question code |
| `500 Internal Server Error` | Unexpected server error | Unhandled server exception |

### Common 400 Scenarios

- Invalid question type.
- Blank required fields.
- Invalid question code.
- Invalid option configuration.
- Invalid linear scale configuration.
- Malformed JSON.
- Malformed CSV.
- Attempt to edit an archived resource.

### Common 403 Scenarios

- CoE Admin tries to create a shared bank.
- CoE Admin tries to edit a shared bank.
- CoE Admin tries to access another CoE's bank.
- CoE Admin tries to filter for another CoE.

### Common 404 Scenarios

- Bank ID does not exist.
- Question ID does not exist.

### Common 409 Scenarios

- Duplicate bank name in the same CoE and semester.
- Duplicate question code within the same bank.
- Locked question modification.
- Optimistic locking conflict.

---

# 14. Recommended Postman Testing Order

Follow this order when testing the complete Question Bank module.

## Phase 1: Question Bank

- [ ] Create a shared bank as Survey Admin.
- [ ] Create a CoE-specific bank as Survey Admin.
- [ ] Create a CoE-specific bank as matching CoE Admin.
- [ ] Get all banks.
- [ ] Filter banks by CoE.
- [ ] Filter banks by semester.
- [ ] Get a bank by ID.
- [ ] Update a bank.
- [ ] Test duplicate bank creation.
- [ ] Test unauthorized shared bank creation.
- [ ] Archive a bank.
- [ ] Verify archived bank.
- [ ] Restore a bank.
- [ ] Verify restored bank.

## Phase 2: Create Questions

- [ ] Create EMAIL question.
- [ ] Create SHORT_TEXT question.
- [ ] Create PARAGRAPH question.
- [ ] Create LINEAR_SCALE question.
- [ ] Create MCQ question.
- [ ] Create CHECKBOX question.
- [ ] Create DROPDOWN question.
- [ ] Create GRID question.

## Phase 3: Retrieve Questions

- [ ] Get all questions in a bank.
- [ ] Filter questions by type.
- [ ] Filter NPS questions.
- [ ] Search questions by text.
- [ ] Search questions by code.
- [ ] Combine multiple filters.
- [ ] Search questions across banks.
- [ ] Get a question by ID.
- [ ] Test nonexistent question ID.
- [ ] Verify CoE Admin visibility restrictions.

## Phase 4: Update Questions

- [ ] Update question text.
- [ ] Update question code.
- [ ] Update MCQ options.
- [ ] Change LINEAR_SCALE to PARAGRAPH.
- [ ] Change MCQ to CHECKBOX.
- [ ] Test invalid type changes.
- [ ] Test duplicate question code.
- [ ] Test locked question text update.
- [ ] Test locked question type update.
- [ ] Test locked question option update.

## Phase 5: Archive and Restore

- [ ] Archive a question.
- [ ] Verify archived question is excluded by default.
- [ ] Retrieve archived questions using `includeArchived=true`.
- [ ] Attempt to edit an archived question.
- [ ] Restore an archived question.
- [ ] Verify restored question.

## Phase 6: Bulk Import

- [ ] Import valid JSON questions.
- [ ] Import JSON using `dryRun=true`.
- [ ] Verify dry run does not save questions.
- [ ] Import JSON with invalid questions.
- [ ] Verify row-level error reporting.
- [ ] Import valid CSV.
- [ ] Import CSV using `dryRun=true`.
- [ ] Import CSV with invalid rows.
- [ ] Verify imported and failed row counts.
- [ ] Test duplicate question codes during import.
- [ ] Test the 500-row limit.
- [ ] Test the 2 MB CSV file-size limit.

---

# 15. Important Testing Notes

1. Always create a question bank before creating questions.
2. Use the actual `bankId` returned by the create-bank API.
3. Use the actual `questionId` returned by the create-question API.
4. Use the same CoE ID in the CoE Admin header and the CoE-specific bank.
5. Use Survey Admin when testing shared banks (`SUPER_ADMIN` receives `403`).
6. Use `includeArchived=true` to retrieve archived banks or questions.
7. Use `dryRun=true` before performing a real bulk import.
8. Do not expect a hard DELETE endpoint. The module uses archive and restore operations.
9. A locked question can have its text updated, but its code, type, NPS flag, configuration, and options cannot be changed.
10. The local development headers must not be used as production authentication.
11. The response examples marked illustrative show the expected data and fields. Confirm exact response DTO fields and timestamp formatting against the running application.
12. The README does not define login/JWT endpoints or Survey Form, Wave, Response, Analysis, and Reporting API contracts. Those are outside this Question Bank API testing guide.

---

# 16. Complete Question Bank API Endpoint Reference

| No. | Method | Endpoint | Description |
|---:|---|---|---|
| 1 | POST | `/api/banks` | Create shared or CoE-specific bank |
| 2 | GET | `/api/banks` | Get all visible banks |
| 3 | GET | `/api/banks/{bankId}` | Get bank by ID |
| 4 | PATCH | `/api/banks/{bankId}` | Update bank |
| 5 | PATCH | `/api/banks/{bankId}/archive` | Archive bank |
| 6 | PATCH | `/api/banks/{bankId}/restore` | Restore bank |
| 7 | POST | `/api/banks/{bankId}/questions` | Create question |
| 8 | GET | `/api/banks/{bankId}/questions` | Get questions in a bank |
| 9 | GET | `/api/questions` | Search questions across visible banks |
| 10 | GET | `/api/questions/{questionId}` | Get question by ID |
| 11 | PATCH | `/api/questions/{questionId}` | Update question |
| 12 | PATCH | `/api/questions/{questionId}/archive` | Archive question |
| 13 | PATCH | `/api/questions/{questionId}/restore` | Restore question |
| 14 | POST | `/api/banks/{bankId}/questions/import` | Bulk import questions using JSON |
| 15 | POST | `/api/banks/{bankId}/questions/import/csv` | Bulk import questions using CSV |

**Total: 15 documented endpoint patterns.**

---

# 17. API Testing Completion

The Question Bank module can be considered tested when:

- All 15 endpoint patterns have been exercised.
- All eight question types can be created and retrieved.
- Bank and question updates work correctly.
- Archive and restore operations work correctly.
- Role-based access restrictions work correctly.
- Question validation rules are enforced.
- Locked question restrictions work correctly.
- JSON and CSV bulk imports work correctly.
- Dry-run imports do not persist data.
- Error responses contain the expected status and error information.

---

# 18. Survey Form Module (`FORM-BE-05` to `FORM-BE-08`)

For complete **Survey Form Module (Part 2)** architecture, role rules, and Postman API testing documentation (Publish/Retire, Processing Spec, Super Admin Lab Assignments, and Cached Render Payload), see [SURVEY_FORM_API_README.md](SURVEY_FORM_API_README.md).