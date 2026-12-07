# NPS Feedback Backend

Backend APIs for the NPS Feedback application, built using Spring Boot.

This documentation covers Question Bank and Question management APIs, including creation, retrieval, updating, searching, validation, and role-based access testing.

---

# Step 0: Start the Server

Make sure you restart the Spring Boot application before testign the APIs.

### Run the application

Open PowerShell in the project root directory and execute:

```powershell
.\mvnw.cmd spring-boot:run
```

### Application URLs

| Description | URL |
|---|---|
| Base URL | http://localhost:8080 |
| Swagger UI | http://localhost:8080/swagger-ui.html |

### Local Authentication Headers (Optional)

For local development and API testing, the backend supports simulated authentication headers.

**Default Authentication: SUPER_ADMIN**

When no development headers are provided:

| Field | Value |
|---|---|
| Role | SUPER_ADMIN |
| User ID | 1 |
| CoE ID | null |

**Simulate COE_ADMIN**

Add the following headers to your request:

```http
X-Dev-Role: COE_ADMIN
X-Dev-Coe-Id: 1001
X-Dev-User-Id: 2
```

> **Note:** These development authentication headers are intended only for local testing. They should not be used as a production authentication mechanism.

---

# Part 1: Question Bank Endpoints (QB-BE-02)

## 1. Create a Shared Bank

Creates a shared question bank that can be accessed across CoEs.

**Method:** `POST`

**Endpoint:**

```http
POST http://localhost:8080/api/banks
```

**Expected Response:** `201 Created`

**Headers:**

```http
Content-Type: application/json
```

No development headers are required. The default role is SUPER_ADMIN.

**Request Body:**

```json
{
  "name": "Semester 3 Common Bank",
  "coeId": null,
  "semesterId": 3
}
```

**Important:**

- `coeId: null` indicates a shared question bank.
- Shared banks are managed by the Super Admin.
- Note the returned `bankId` (for example, `17`).
- Use this `bankId` for the question creation requests in Part 2.

---

## 2. Create a CoE-Specific Bank

Creates a question bank specifically for a particular Centre of Excellence.

**Method:** `POST`

**Endpoint:**

```http
POST http://localhost:8080/api/banks
```

**Expected Response:** `201 Created`

**Headers:**

```http
Content-Type: application/json
X-Dev-Role: COE_ADMIN
X-Dev-Coe-Id: 1001
X-Dev-User-Id: 2
```

**Request Body:**

```json
{
  "name": "PCCOE Custom Bank",
  "coeId": 1001,
  "semesterId": 3
}
```

**Important:**

- `coeId: 1001` associates the bank with CoE 1001.
- The CoE Admin can create banks only within their own CoE.

---

## 3. Negative Tests for Banks

These test cases verify duplicate validation and role-based access restrictions.

| Test Case | Expected Response |
|---|---|
| Create a duplicate bank with the same name, coeId and semesterId | `409 Conflict` |
| CoE Admin attempts to create a shared bank (`coeId: null`) | `403 Forbidden` |
| CoE Admin attempts to access another CoE's banks | `403 Forbidden` |

### Test 1: Duplicate Bank Check

Send Request #1 again with exactly the same:

- `name`
- `coeId`
- `semesterId`

**Expected Response:** `409 Conflict`

### Test 2: Role Permission Check

Try creating a shared bank using CoE Admin credentials.

**Method:** `POST`

**Endpoint:**

```http
POST http://localhost:8080/api/banks
```

**Headers:**

```http
Content-Type: application/json
X-Dev-Role: COE_ADMIN
X-Dev-Coe-Id: 1001
X-Dev-User-Id: 2
```

**Request Body:**

```json
{
  "name": "Unauthorized Shared Bank",
  "coeId": null,
  "semesterId": 3
}
```

**Expected Response:** `403 Forbidden`

### Test 3: Cross-CoE Access Check

Try accessing banks belonging to another CoE.

**Method:** `GET`

**Endpoint:**

```http
GET http://localhost:8080/api/banks?coeId=1002
```

**Headers:**

```http
X-Dev-Role: COE_ADMIN
X-Dev-Coe-Id: 1001
X-Dev-User-Id: 2
```

**Expected Response:** `403 Forbidden`

---

## 4. List Visible Banks

Retrieves question banks based on the logged-in user's role and permissions.

### Super Admin: List All Banks

**Method:** `GET`

```http
GET http://localhost:8080/api/banks
```

**Expected Response:** `200 OK`

Returns all accessible question banks across CoEs.

### CoE Admin: List Visible Banks

**Method:** `GET`

```http
GET http://localhost:8080/api/banks
```

**Headers:**

```http
X-Dev-Role: COE_ADMIN
X-Dev-Coe-Id: 1001
X-Dev-User-Id: 2
```

**Expected Response:** `200 OK`

Returns:

- Shared question banks (`coeId = null`).
- Question banks belonging to the admin's own CoE (`coeId = 1001`).

### Filter Banks by Semester

**Method:** `GET`

```http
GET http://localhost:8080/api/banks?semesterId=3
```

**Expected Response:** `200 OK`

Returns question banks associated with Semester 3, subject to the user's permissions.

---

## 5. Get Single Bank and Update Bank

### Get a Single Bank

Retrieves the details of a specific question bank.

**Method:** `GET`

**Endpoint:**

```http
GET http://localhost:8080/api/banks/{bankId}
```

**Expected Response:** `200 OK`

Replace `{bankId}` with the actual bank ID.

Example:

```http
GET http://localhost:8080/api/banks/17
```

### Update a Bank

Updates the name or semester associated with an existing question bank.

**Method:** `PATCH`

**Endpoint:**

```http
PATCH http://localhost:8080/api/banks/{bankId}
```

**Expected Response:** `200 OK`

**Headers:**

```http
Content-Type: application/json
```

**Request Body:**

```json
{
  "name": "Semester 3 Common Bank v2",
  "semesterId": 3
}
```

---

# Part 2: Question Endpoints – All 8 Types (QB-BE-03 & QB-BE-04)

The NPS application supports eight different question types.

Before creating questions, make sure you have created a shared question bank in Part 1.

**Important:**

- Replace `{bankId}` with the shared bank ID returned when creating the bank.
- Adding questions to a shared bank requires SUPER_ADMIN access.
- No development authentication headers are required because the default role is SUPER_ADMIN.
- All eight question creation requests use the same endpoint.

### Common API Details

**Method:** `POST`

**Endpoint:**

```http
POST http://localhost:8080/api/banks/{bankId}/questions
```

**Headers:**

```http
Content-Type: application/json
```

---

## 1. EMAIL

Creates an email-type question.

**Request Body:**

```json
{
  "code": "Q_EMAIL",
  "text": "Email",
  "type": "EMAIL",
  "nps": false
}
```

---

## 2. SHORT_TEXT

Creates a short-answer text question.

**Request Body:**

```json
{
  "code": "Q_TOPIC_BEST",
  "text": "Which topic from today's session was clearest?",
  "type": "SHORT_TEXT",
  "nps": false
}
```

---

## 3. PARAGRAPH

Creates a paragraph-type question for longer responses.

**Request Body:**

```json
{
  "code": "Q_LIKED",
  "text": "What did you like most about the STEP session?",
  "type": "PARAGRAPH",
  "nps": false
}
```

---

## 4. LINEAR_SCALE (NPS 0–10)

Creates a linear-scale question for collecting NPS feedback.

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

**Important:**

- Minimum scale value: `0`
- Maximum scale value: `10`
- `nps: true` identifies this as an NPS question.
- `config` stores the scale configuration and labels.

---

## 5. MCQ (Multiple Choice Question)

Creates a multiple-choice question where the learner selects one option.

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

---

## 6. CHECKBOX

Creates a checkbox question where learners can select multiple options.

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
    }
  ]
}
```

---

## 7. DROPDOWN

Creates a dropdown question where learners select one option from a list.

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

---

## 8. GRID

Creates a grid question with rows and columns.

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
      "value": null,
      "optionRole": "GRID_ROW",
      "sortOrder": 1
    },
    {
      "label": "Practice review was conducted by the mentor",
      "value": null,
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

**Important:**

- `GRID_ROW` represents the rows of the grid.
- `GRID_COLUMN` represents the available column choices.
- In this example, learners select Yes or No for each row.

---

# Part 3: List, Search, Get & Update Questions

These APIs allow admins to retrieve, filter, search and update questions within a question bank.

## 1. List All Questions in a Bank

Retrieves all questions associated with a particular question bank.

**Method:** `GET`

```http
GET http://localhost:8080/api/banks/{bankId}/questions
```

**Expected Response:** `200 OK`

---

## 2. Filter Questions by Type

Retrieves questions belonging to a particular question type.

**Method:** `GET`

```http
GET http://localhost:8080/api/banks/{bankId}/questions?type=LINEAR_SCALE
```

**Expected Response:** `200 OK`

---

## 3. Filter Questions by NPS Flag

Retrieves questions based on whether the NPS flag is enabled.

**Method:** `GET`

```http
GET http://localhost:8080/api/banks/{bankId}/questions?nps=true
```

**Expected Response:** `200 OK`

---

## 4. Search Questions by Text or Code

Searches questions using their text or question code.

**Method:** `GET`

```http
GET http://localhost:8080/api/banks/{bankId}/questions?search=recommend
```

**Expected Response:** `200 OK`

---

## 5. Get a Single Question

Retrieves an individual question using its question ID.

**Method:** `GET`

```http
GET http://localhost:8080/api/questions/{questionId}
```

**Expected Response:** `200 OK`

Replace `{questionId}` with the actual question ID.

Example:

```http
GET http://localhost:8080/api/questions/25
```

---

## 6. Update/Reword a Question

Updates the text of an existing question.

**Method:** `PATCH`

**Endpoint:**

```http
PATCH http://localhost:8080/api/questions/{questionId}
```

**Headers:**

```http
Content-Type: application/json
```

**Request Body:**

```json
{
  "text": "What did you enjoy most about the STEP session?"
}
```

**Expected Response:** `200 OK`

---

# Part 4: Validation & Permission Negative Tests (400 / 403 / 409)

This section covers negative testing to verify that the backend correctly handles invalid requests, duplicate records and unauthorized access.

## 1. Lowercase Question Code (400 Bad Request)

**Test:** Try creating a question with a lowercase question code.

**Example Request Body:**

```json
{
  "code": "q_lowercase",
  "text": "Test question",
  "type": "SHORT_TEXT",
  "nps": false
}
```

**Expected Response:** `400 Bad Request`

**Reason:** Question codes must follow the required uppercase format.

---

## 2. MCQ with Only One Option (400 Bad Request)

**Test:** Try creating an MCQ question with only one CHOICE option.

**Example Request Body:**

```json
{
  "code": "Q_INVALID_MCQ",
  "text": "Select your preference",
  "type": "MCQ",
  "nps": false,
  "options": [
    {
      "label": "Option 1",
      "value": "OPTION_1",
      "optionRole": "CHOICE",
      "sortOrder": 1
    }
  ]
}
```

**Expected Response:** `400 Bad Request`

**Reason:** MCQ questions must have at least two choices.

---

## 3. EMAIL Question with Options (400 Bad Request)

**Test:** Try creating an EMAIL question with an option.

**Example Request Body:**

```json
{
  "code": "Q_INVALID_EMAIL",
  "text": "Email",
  "type": "EMAIL",
  "nps": false,
  "options": [
    {
      "label": "Option 1",
      "value": "OPTION_1",
      "optionRole": "CHOICE",
      "sortOrder": 1
    }
  ]
}
```

**Expected Response:** `400 Bad Request`

**Reason:** EMAIL questions should not contain options.

---

## 4. GRID with Only One Column (400 Bad Request)

**Test:** Try creating a GRID question with one GRID_ROW and one GRID_COLUMN.

**Example Request Body:**

```json
{
  "code": "Q_INVALID_GRID",
  "text": "Session coverage checklist",
  "type": "GRID",
  "nps": false,
  "options": [
    {
      "label": "Practice test difficulty felt appropriate",
      "value": null,
      "optionRole": "GRID_ROW",
      "sortOrder": 1
    },
    {
      "label": "Yes",
      "value": "YES",
      "optionRole": "GRID_COLUMN",
      "sortOrder": 1
    }
  ]
}
```

**Expected Response:** `400 Bad Request`

**Reason:** GRID questions must have at least two columns.

---

## 5. Duplicate Question Code in the Same Bank (409 Conflict)

**Test:** Try creating the same question code twice within the same question bank.

**Example:**

Create the EMAIL question using:

```json
{
  "code": "Q_EMAIL",
  "text": "Email",
  "type": "EMAIL",
  "nps": false
}
```

Send the same request again to the same bank.

**Expected Response:** `409 Conflict`

**Reason:** Duplicate question codes are not allowed within the same question bank.

---

## 6. CoE Admin Adding a Question to a Shared Bank (403 Forbidden)

**Test:** Try adding a question to a shared question bank using CoE Admin credentials.

**Method:** `POST`

**Endpoint:**

```http
POST http://localhost:8080/api/banks/{bankId}/questions
```

**Headers:**

```http
Content-Type: application/json
X-Dev-Role: COE_ADMIN
X-Dev-Coe-Id: 1001
X-Dev-User-Id: 2
```

**Request Body:**

```json
{
  "code": "Q_UNAUTHORIZED",
  "text": "Unauthorized question",
  "type": "SHORT_TEXT",
  "nps": false
}
```

Replace `{bankId}` with the shared question bank ID created in Part 1.

**Expected Response:** `403 Forbidden`

**Reason:** CoE Admins cannot add questions to shared question banks managed by the Super Admin.

---

# Summary: API Testing Checklist

Use this checklist to track the completion of your API testing.

## Question Bank APIs (QB-BE-02)

- [ ] Create a shared question bank.
- [ ] Create a CoE-specific question bank.
- [ ] Verify duplicate bank validation.
- [ ] Verify Super Admin and CoE Admin permissions.
- [ ] Verify cross-CoE access restrictions.
- [ ] List all banks as Super Admin.
- [ ] List visible banks as CoE Admin.
- [ ] Filter banks by semester.
- [ ] Get a single question bank.
- [ ] Update a question bank.

## Question APIs (QB-BE-03 & QB-BE-04)

- [ ] Create EMAIL question.
- [ ] Create SHORT_TEXT question.
- [ ] Create PARAGRAPH question.
- [ ] Create LINEAR_SCALE question.
- [ ] Create MCQ question.
- [ ] Create CHECKBOX question.
- [ ] Create DROPDOWN question.
- [ ] Create GRID question.
- [ ] List all questions.
- [ ] Filter questions by type.
- [ ] Filter questions by NPS flag.
- [ ] Search questions by text/code.
- [ ] Get a single question.
- [ ] Update/reword a question.

## Validation & Permission Tests

- [ ] Verify lowercase question code validation.
- [ ] Verify MCQ minimum option validation.
- [ ] Verify EMAIL option validation.
- [ ] Verify GRID minimum column validation.
- [ ] Verify duplicate question code validation.
- [ ] Verify CoE Admin cannot add questions to a shared bank.

---

# HTTP Response Codes Reference

| Status Code | Meaning | Usage in This Project |
|---|---|---|
| `200 OK` | Request successful | GET and PATCH operations |
| `201 Created` | Resource successfully created | Bank and question creation |
| `400 Bad Request` | Invalid request data | Validation failures |
| `403 Forbidden` | Access denied | Role and permission violations |
| `404 Not Found` | Resource not found | Invalid bank or question ID |
| `409 Conflict` | Resource conflict | Duplicate bank or question code |

---

**End of NPS Feedback Backend API Testing Documentation.**