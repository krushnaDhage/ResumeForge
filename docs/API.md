# ResumeForge REST API Reference

Base URL: `http://localhost:8080/api` (OpenAPI Swagger UI available at `/swagger-ui.html`).

## 1. Master Profile Manager (`/api/profiles`)

| Method | Endpoint | Description |
|---|---|---|
| `GET` | `/api/profiles/current` | Fetch active structured JSON profile & preserved source documents |
| `PUT` | `/api/profiles/current` | Save manual corrections to `profileName` and `CandidateProfileData` JSON |
| `POST` | `/api/profiles/seed-verified` | Restore strictly verified candidate baseline profile |
| `POST` | `/api/profiles/import?replace=false` | Multipart upload (`file`) of PDF/DOCX resume via Apache Tika/PDFBox/POI |
| `GET` | `/api/profiles/source-files` | List preserved original uploaded files with SHA-256 checksums |
| `GET` | `/api/profiles/source-files/{id}/download` | Download original uploaded PDF/DOCX file |

## 2. Job Description Analyzer (`/api/jobs`)

| Method | Endpoint | Description |
|---|---|---|
| `POST` | `/api/jobs/analyze` | Analyze `{ companyName, jobTitle, rawText }` for required/preferred skills, abbreviations, eligibility |
| `GET` | `/api/jobs` | List analyzed job descriptions |
| `GET` | `/api/jobs/{id}` | Fetch a specific analyzed job description |

## 3. Match & Optimization (`/api/match`, `/api/optimize`)

| Method | Endpoint | Description |
|---|---|---|
| `POST` | `/api/match/evaluate` | Evaluate `{ jobDescriptionId }` against active Master Profile; returns internal estimate breakdown |
| `POST` | `/api/optimize/preview` | Preview `{ jobDescriptionId, targetTrack, proposedNewClaims, approvedClaims }` with original vs optimized diff |

`targetTrack` values: `JAVA_BACKEND`, `SDE`, `FULL_STACK`, `INTERNSHIP`.

## 4. Resume Generator & PDF Validation (`/api/resumes`, `/api/validation`)

| Method | Endpoint | Description |
|---|---|---|
| `POST` | `/api/resumes/generate` | Generate single-page A4 resume (`.tex` + `.pdf`) and run 13-point PDF validation |
| `GET` | `/api/resumes` | List resume version history |
| `GET` | `/api/resumes/{id}` | Fetch full version details, LaTeX source, diffs, and validation reports |
| `POST` | `/api/resumes/{id}/clean-metadata` | Strip unnecessary PDF metadata while preserving links/content and re-validate |
| `GET` | `/api/resumes/{id}/pdf?cleaned=true&inline=false` | Download or inline-preview PDF |
| `GET` | `/api/resumes/{id}/tex` | Download editable `.tex` LaTeX source |
| `POST` | `/api/validation/inspect` | Upload any external PDF (`file`) for 13-point ATS technical validation |
| `POST` | `/api/validation/clean-metadata` | Upload any PDF (`file`) and download metadata-cleaned PDF |

## 5. Skill Gap Analyzer (`/api/skill-gaps`)

| Method | Endpoint | Description |
|---|---|---|
| `GET` | `/api/skill-gaps/{jobDescriptionId}` | Return prioritized missing skills and project improvement suggestions |

## 6. Application Tracker & Analytics (`/api/applications`)

| Method | Endpoint | Description |
|---|---|---|
| `GET` | `/api/applications` | List tracked job applications |
| `POST` | `/api/applications` | Create a tracked application |
| `PUT` | `/api/applications/{id}` | Update referral, application, or interview status & notes |
| `DELETE` | `/api/applications/{id}` | Delete an application record |
| `GET` | `/api/applications/analytics` | Pipeline counts, average internal match score, and top missing required skills |
