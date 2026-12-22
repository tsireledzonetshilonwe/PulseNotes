# PulseNotes 🫀📝

> **Turn messy notes, transcripts, and voice dumps into a clean, prioritised action board.**

PulseNotes is an AI-powered productivity application built with **Spring Boot** and **Google Gemini**. It transforms unstructured thoughts, meeting transcripts, voice-note dumps, and study discussions into structured action items—automatically assigning owners, due dates, categories, and priority levels.

---

## 📑 Table of Contents

- [Overview](#overview)
- [Key Features](#key-features)
- [Tech Stack](#tech-stack)
- [Architecture & Workflow](#architecture--workflow)
- [Prerequisites](#prerequisites)
- [Setup & How to Run](#setup--how-to-run)
- [Testing with Sample Notes](#testing-with-sample-notes)
- [REST API Reference](#rest-api-reference)
- [Project Structure](#project-structure)
- [License](#license)

---

## Overview

Taking notes during fast-paced standups, lectures, or on-the-go voice memos often results in chaotic walls of text. PulseNotes solves this by sending messy raw text to Google Gemini's `gemini-3.5-flash-lite` model, which analyses the content and extracts:

1. **A concise 3-to-6 word title**
2. **A 2-to-3 sentence executive summary**
3. **Structured action items**, each parsed with:
   - **Task**: Clear, actionable objective
   - **Owner**: Assigned person or `Unassigned`
   - **Due Date**: Explicit target date or `No due date`
   - **Priority**: `High`, `Medium`, or `Low`
   - **Category**: Contextual label (e.g., `Studies`, `Work`, `Project`, `Personal`)

Action items are immediately displayed on an interactive dashboard where you can filter, search, complete, and delete tasks. All data is persisted locally in an embedded H2 database.

---

## Key Features

- ⚡ **Zero-Friction Ingestion:** Paste raw text or voice transcript and hit `Ctrl` + `Enter` (or `Cmd` + `Enter`).
- 🤖 **Structured AI Extraction:** Powered by Google Gemini with strict JSON schema enforcement for reliable parsing.
- 🎯 **Priority & Category Tagging:** Instant visual badges for priority levels (`High`, `Medium`, `Low`) and categories.
- 🔍 **Real-Time Filtering & Search:** Search action items by keyword, owner, category, or note title, with status and priority dropdowns.
- ✅ **Interactive Action Board:** Toggle tasks between `Open` and `Done`, or remove completed items.
- 📊 **Live Metric Cards:** Track open tasks, high-priority blockers, completed items, and total notes processed.
- 💾 **Persistent Local Storage:** Uses H2 file-backed storage (`./data/pulsenotes.mv.db`) so your items survive restarts.
- 🎨 **Modern Responsive UI:** Dark-mode, distraction-free SPA served directly from Spring Boot.

---

## Tech Stack

| Layer | Technology | Details |
| :--- | :--- | :--- |
| **Backend** | Java 21 | Modern LTS Java |
| **Framework** | Spring Boot 3.4.1 | `spring-boot-starter-web`, `spring-boot-starter-data-jpa` |
| **AI / LLM** | Google Gemini API | `gemini-3.5-flash-lite` model via Java 11+ `HttpClient` |
| **Database** | H2 Database | Embedded file-based persistence (`./data/pulsenotes`) |
| **JSON Parser** | Jackson (`ObjectMapper`) | Structured payload building & response mapping |
| **Frontend** | Vanilla HTML5 / CSS3 / JavaScript | Modern responsive dark UI, no heavy JS frameworks required |
| **Build Tool** | Apache Maven | Project lifecycle management |

---

## Architecture & Workflow

```
┌────────────────────────────────┐
│   Web Dashboard (index.html)   │
└───────────────┬────────────────┘
                │ HTTP POST /api/notes {"text": "..."}
                ▼
┌────────────────────────────────┐
│ PulseNotesController (Spring)  │
└───────────────┬────────────────┘
                │ Ingest raw text
                ▼
┌────────────────────────────────┐       Prompt with structured JSON spec
│         GeminiService          │ ──────────────────────────────────────────► ┌─────────────────────────┐
└───────────────┬────────────────┘                                             │ Google Gemini API       │
                ▲                                                              │ (gemini-3.5-flash-lite) │
                │ ◄─────────────────────────────────────────────────────────── └─────────────────────────┘
                │ Returns { "title", "summary", "action_items": [...] }
                ▼
┌────────────────────────────────┐
│ Spring Data JPA (Repositories) │
└───────────────┬────────────────┘
                ▼
┌────────────────────────────────┐
│   H2 Database (Local Disk)     │
│       ./data/pulsenotes        │
└────────────────────────────────┘
```

---

## Prerequisites

Before running the application, make sure you have:

1. **Java 21 JDK** installed:
   ```bash
   java -version
   ```
2. **Apache Maven 3.8+** installed:
   ```bash
   mvn -version
   ```
3. A **Google Gemini API Key**:
   - Obtain a free API key from [Google AI Studio](https://aistudio.google.com/).

---

## Setup & How to Run

### 1. Clone or Navigate to the Project

```bash
cd /path/to/PulseNotes
```

### 2. Export the Gemini API Key

The application reads the API key from the `GEMINI_API_KEY` environment variable.

#### Linux / macOS:
```bash
export GEMINI_API_KEY="your-gemini-api-key-here"
```

#### Windows (Command Prompt):
```cmd
set GEMINI_API_KEY=your-gemini-api-key-here
```

#### Windows (PowerShell):
```powershell
$env:GEMINI_API_KEY="your-gemini-api-key-here"
```

> **Note:** Alternatively, you can configure `gemini.api.key` directly in `src/main/resources/application.properties`, but using an environment variable is recommended for security.

### 3. Build and Run

Run the application using the Spring Boot Maven plugin:

```bash
mvn spring-boot:run
```

The application will start on **port 8080**.

### 4. Access the Application

Open your browser and navigate to:

```
http://localhost:8080
```

---

## Testing with Sample Notes

Below are three realistic test transcripts covering different note-taking scenarios. You can test them either via the **Web UI** or using **cURL**.

### Sample 1: Study Group

*Academic catch-up regarding upcoming exams, assigned peer tasks, and open rubrics.*

> **Note Text:**
> *"Quick catch-up about our software engineering exam prep. Thabo will share the SOLID principles summary slides by Thursday evening. I need to finish the practice quiz on Spring Security before Friday 10am. Someone should also double-check whether the lecturer updated the rubric for the database views, no deadline on that yet."*

#### Testing via Web UI:
1. Open `http://localhost:8080`.
2. Copy the note text above into the **"Add Messy Note"** box.
3. Click **"Extract Summary & Action Items"** (or press `Ctrl+Enter` / `Cmd+Enter`).

#### Testing via cURL:
```bash
curl -X POST http://localhost:8080/api/notes \
  -H "Content-Type: application/json" \
  -d '{
    "text": "Quick catch-up about our software engineering exam prep. Thabo will share the SOLID principles summary slides by Thursday evening. I need to finish the practice quiz on Spring Security before Friday 10am. Someone should also double-check whether the lecturer updated the rubric for the database views, no deadline on that yet."
  }'
```

#### Expected Outcome:
- **Title:** e.g., `Software Engineering Exam Prep`
- **Summary:** Concise summary of upcoming study deadlines and review tasks.
- **Action Items:**
  - Share SOLID principles slides (`Owner: Thabo`, `Due: Thursday evening`, `Category: Studies`)
  - Finish practice quiz on Spring Security (`Owner: Unassigned / Me`, `Due: Friday 10am`, `Priority: High`)
  - Check updated rubric for database views (`Owner: Unassigned`, `Due: No due date`, `Priority: Medium/Low`)

---

### Sample 2: Messy Voice Note

*A casual commute voice memo mixing work tasks, career updates, and low-priority errands.*

> **Note Text:**
> *"uh okay quick reminder to myself after the commute... definitely need to update my CV PDF and push the latest SQL scripts to GitHub before the 8th of January. Oh also ask Lerato if she can review my README draft. And I should probably buy coffee beans at some point, not urgent though."*

#### Testing via Web UI:
1. Paste the note text above into the input box.
2. Click **"Extract Summary & Action Items"**.

#### Testing via cURL:
```bash
curl -X POST http://localhost:8080/api/notes \
  -H "Content-Type: application/json" \
  -d '{
    "text": "uh okay quick reminder to myself after the commute... definitely need to update my CV PDF and push the latest SQL scripts to GitHub before the 8th of January. Oh also ask Lerato if she can review my README draft. And I should probably buy coffee beans at some point, not urgent though."
  }'
```

#### Expected Outcome:
- **Title:** e.g., `Commute Reminders and Tasks`
- **Action Items:**
  - Update CV PDF and push SQL scripts to GitHub (`Due: 8th of January`, `Priority: High/Medium`)
  - Ask Lerato to review README draft (`Owner: Lerato / Me`, `Due: No due date`)
  - Buy coffee beans (`Priority: Low`, `Category: Personal`)

---

### Sample 3: Project Standup

*An agile team standup identifying blockers, a high-priority bug, and demo preparations.*

> **Note Text:**
> *"Monday standup notes: Backend API is mostly working but login throws a 500 error on empty emails. Nadia is fixing the validation bug today (high priority). We need to write unit tests for the payment endpoint sometime next week. Client demo is scheduled for next Wednesday so everyone needs their slides ready by Tuesday 4pm."*

#### Testing via Web UI:
1. Paste the note text above into the input box.
2. Click **"Extract Summary & Action Items"**.

#### Testing via cURL:
```bash
curl -X POST http://localhost:8080/api/notes \
  -H "Content-Type: application/json" \
  -d '{
    "text": "Monday standup notes: Backend API is mostly working but login throws a 500 error on empty emails. Nadia is fixing the validation bug today (high priority). We need to write unit tests for the payment endpoint sometime next week. Client demo is scheduled for next Wednesday so everyone needs their slides ready by Tuesday 4pm."
  }'
```

#### Expected Outcome:
- **Title:** e.g., `Monday Standup Notes`
- **Action Items:**
  - Fix login 500 validation bug on empty emails (`Owner: Nadia`, `Due: Today`, `Priority: High`)
  - Prepare slides for client demo (`Due: Tuesday 4pm`, `Priority: High/Medium`)
  - Write unit tests for payment endpoint (`Due: Next week`, `Priority: Medium`)

---

## REST API Reference

| Endpoint | Method | Description | Request / Query Params |
| :--- | :--- | :--- | :--- |
| `/api/notes` | `POST` | Ingests raw text, invokes Gemini AI, saves Note & ActionItems | Body: `{"text": "<string, min 10 chars>"}` |
| `/api/dashboard` | `GET` | Retrieves all notes and filtered action items | Query params: `status` (All/Open/Done), `priority` (All/High/Medium/Low), `q` (search term) |
| `/api/items/{id}/toggle` | `PATCH` | Toggles item status between `Open` and `Done` | Path param: `id` (item ID) |
| `/api/items/{id}` | `DELETE` | Permanently deletes an action item | Path param: `id` (item ID) |

### Example: Ingest Note

```bash
curl -X POST http://localhost:8080/api/notes \
  -H "Content-Type: application/json" \
  -d '{"text": "Call doctor on Friday 2pm to reschedule appointment."}'
```

**Response (`201 Created`):**
```json
{
  "id": 1
}
```

### Example: Fetch Dashboard Data

```bash
curl "http://localhost:8080/api/dashboard?status=Open&priority=High&q="
```

---

## Project Structure

```
PulseNotes/
├── pom.xml                               # Maven project dependencies & build config
├── README.md                             # Project documentation
├── data/                                 # Persistent H2 database storage
│   └── pulsenotes.mv.db
└── src/
    └── main/
        ├── java/org/example/
        │   ├── Main.java                 # Application entry point (@SpringBootApplication)
        │   └── PulseNotesApp.java        # Entities, Repositories, GeminiService & Controller
        └── resources/
            ├── application.properties    # Server & datasource configuration
            └── static/
                └── index.html            # Single-page dashboard interface
```

---

## Configuration Details

Configuration properties are located in `src/main/resources/application.properties`:

```properties
# Server port
server.port=8080

# H2 File-based Database
spring.datasource.url=jdbc:h2:file:./data/pulsenotes;AUTO_SERVER=TRUE
spring.datasource.driverClassName=org.h2.Driver
spring.datasource.username=sa
spring.datasource.password=

# Hibernate auto table update
spring.jpa.hibernate.ddl-auto=update
spring.jpa.show-sql=false

# Google Gemini API Key (reads from GEMINI_API_KEY environment variable)
gemini.api.key=${GEMINI_API_KEY:}
```

---

## License

This project is open-source and available under the [MIT License](LICENSE).
