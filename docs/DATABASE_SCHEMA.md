# ResumeForge Database Schema

Managed via Flyway migrations:
- PostgreSQL: `backend/src/main/resources/db/migration/postgresql/V1__init_schema.sql`
- H2 (Local PostgreSQL compatibility mode): `backend/src/main/resources/db/migration/h2/V1__init_schema.sql`

## Entity-Relationship Diagram

```mermaid
erDiagram
    master_profiles ||--o{ source_documents : preserves
    master_profiles ||--o{ resume_versions : generates
    job_descriptions ||--o{ resume_versions : targets
    job_descriptions ||--o{ job_applications : tracks
    resume_versions ||--o{ job_applications : submitted_with

    master_profiles {
        bigint id PK
        varchar profile_name
        text profile_json
        boolean active
        timestamp created_at
        timestamp updated_at
    }

    source_documents {
        bigint id PK
        bigint profile_id FK
        varchar original_filename
        varchar content_type
        bigint file_size
        varchar sha256_checksum
        bytea raw_content
        text extracted_text
        timestamp uploaded_at
    }

    job_descriptions {
        bigint id PK
        varchar company_name
        varchar job_title
        text raw_text
        text analysis_json
        varchar content_hash
        timestamp created_at
    }

    resume_versions {
        bigint id PK
        bigint profile_id FK
        bigint job_description_id FK
        varchar version_label
        varchar target_track
        varchar company_name
        varchar job_title
        text optimized_profile_json
        text diff_json
        double before_score
        double after_score
        text latex_source
        varchar compiler_used
        int page_count
        boolean overflow_detected
        bytea pdf_bytes
        bytea cleaned_pdf_bytes
        text validation_report_json
        text cleaned_validation_report_json
        timestamp created_at
    }

    job_applications {
        bigint id PK
        varchar company
        varchar job_role
        bigint job_description_id FK
        text job_description_text
        date application_date
        bigint resume_version_id FK
        double internal_match_score
        varchar referral_status
        varchar application_status
        varchar interview_status
        text notes
        timestamp created_at
        timestamp updated_at
    }
```
