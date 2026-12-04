# ResumeForge — Intelligent Resume Optimization Engine

ResumeForge is a personal, ATS-friendly resume optimization platform built with **Java 21, Spring Boot 3.4, PostgreSQL, Redis, React, Tailwind CSS, Apache Tika, Apache POI, Apache PDFBox, and LaTeX**.

It generates single-page A4, single-column resumes strictly from your verified Master Profile, analyzes job descriptions deterministically (with optional AI semantic alignment), validates every generated PDF across 13 technical ATS checks, cleans metadata without breaking links or accessibility, tracks off-campus applications, and highlights skill gaps without ever fabricating claims.

---

## Core Integrity Guarantees

- **Zero Fabrication**: ResumeForge never invents metrics, certifications, deployment statuses, or unverified skills. Projects marked `NOT_DEPLOYED` (such as `InternEval`) remain explicitly non-deployed.
- **Approval Gate**: Any newly proposed skill or claim outside the verified Master Profile is blocked from resume generation until explicitly approved by the user.
- **No Hidden Keywords**: Never inserts invisible text (`RenderingMode.NEITHER`), white-on-white text, or duplicate hidden text layers.
- **Transparent Scoring**: All match scores are explicitly labeled as **internal heuristic/semantic estimates only** — ResumeForge does not claim access to proprietary company ATS algorithms and does not guarantee shortlisting.
- **Offline Mode**: Runs completely offline with deterministic keyword + lexical semantic matching (`RESUMEFORGE_AI_ENABLED=false`).

---

## Key Features (9 Modules)

1. **Master Profile Manager**: Import PDF and DOCX resumes (Apache Tika + PDFBox + POI), preserve original files with SHA-256 checksums, inspect extracted raw text, and edit the structured JSON profile. Includes a one-click verified candidate baseline seeder.
2. **Job Description Analyzer**: Extracts required vs. preferred skills, normalizes technical abbreviations (`k8s` → `Kubernetes`, `Postgres` → `PostgreSQL`, `DSA`, `OOP`, etc.), detects education/CGPA/batch/experience eligibility criteria, and caches analyses in Redis (optional).
3. **Resume Match Engine**: Weighted deterministic scoring breakdown across required skills, preferred skills, project evidence, and eligibility + semantic alignment.
4. **Resume Optimization Engine**: Ranks verified skills and projects for `JAVA_BACKEND`, `SDE`, `FULL_STACK`, and `INTERNSHIP` tracks, refines phrasing without inventing facts, shows side-by-side Original vs. Optimized diffs, and enforces the claim approval gate.
5. **Resume Generator**: Generates clean single-column A4 LaTeX `.tex` source (`\pdfgentounicode=1`, `hyperref`, standard headings, zero tables/photos) and compiles via `pdflatex` (Docker/TeX Live) or deterministic Apache PDFBox ATS renderer fallback when `pdflatex` is unavailable locally, with automatic single-page overflow detection.
6. **Advanced 13-Point PDF Validator & Metadata Cleaner**: Inspects page count/A4 geometry, text extractability, reading order, embedded fonts, `ToUnicode` CMap, garbled/CID characters, clickable hyperlink annotations, invisible text, white-on-white text, keyword stuffing, duplicate text layers, encryption permissions, and metadata hygiene. Cleans metadata and re-validates automatically.
7. **Skill Gap Analyzer**: Prioritizes missing required/preferred skills and recommends concrete improvements to existing verified projects.
8. **Application Tracker & Analytics**: Tracks company, role, JD, date, linked resume version, internal match score, referral status, application status, interview stage, and notes, with pipeline analytics.
9. **Developer Dashboard**: React + TypeScript + Tailwind CSS UI with Dark/Light themes, live PDF preview, `.tex` source viewer, diff view, validation report cards, and analytics.

---

## Technology Stack

- **Backend**: Java 21, Spring Boot 3.4.3, Spring Data JPA, Flyway, PostgreSQL 17, Redis 7 (optional), H2 (PostgreSQL compatibility mode for local dev/testing)
- **Document & PDF Processing**: Apache Tika 3.0.0, Apache PDFBox 3.0.3, Apache POI 5.3.0, LaTeX (`pdflatex`)
- **Frontend**: React 18, TypeScript, Vite, Tailwind CSS 3.4, Lucide Icons
- **Testing & CI**: JUnit 5, Mockito, Spring Boot MockMvc, GitHub Actions, Docker & Docker Compose

---

## Setup & Running Locally

### Option 1: Docker Compose (Recommended — includes PostgreSQL, Redis, TeX Live `pdflatex`, Nginx)

1. Copy the sample environment file:
   ```bash
   cp .env.example .env
   ```
2. Build and start the full stack:
   ```bash
   docker compose up --build
   ```
3. Access:
   - **Dashboard**: `http://localhost`
   - **Backend API**: `http://localhost:8080/api`
   - **Swagger / OpenAPI UI**: `http://localhost:8080/swagger-ui.html`

### Option 2: Local Development (Java 21 + Maven + Node.js, zero external DB required)

The backend defaults to the `local` profile (H2 file DB in PostgreSQL compatibility mode, offline deterministic mode, PDFBox ATS fallback if `pdflatex` is not installed).

1. **Run Backend Tests**:
   ```bash
   cd backend
   mvn test
   ```
2. **Start Backend**:
   ```bash
   cd backend
   mvn spring-boot:run
   ```
   Backend starts on `http://localhost:8080`.
3. **Start Frontend**:
   ```bash
   cd frontend
   npm install
   npm run dev
   ```
   Dashboard starts on `http://localhost:5173` (proxies `/api` to `:8080`).

---

## Documentation & Deliverables

- Architecture Diagram & Design: [docs/ARCHITECTURE.md](docs/ARCHITECTURE.md)
- REST API Reference: [docs/API.md](docs/API.md)
- Database Schema & ER Diagram: [docs/DATABASE_SCHEMA.md](docs/DATABASE_SCHEMA.md)
- Sample Job Description: [docs/samples/sample-job-description.txt](docs/samples/sample-job-description.txt)
- Sample Optimized Resume (`.tex` & `.pdf`): [docs/samples/sample-optimized-resume.tex](docs/samples/sample-optimized-resume.tex), [docs/samples/sample-optimized-resume.pdf](docs/samples/sample-optimized-resume.pdf)
- Sample Technical Validation Report: [docs/samples/sample-technical-validation-report.json](docs/samples/sample-technical-validation-report.json)
- Sample Environment Configuration: [.env.example](.env.example)
- CI Pipeline: [.github/workflows/ci.yml](.github/workflows/ci.yml)
