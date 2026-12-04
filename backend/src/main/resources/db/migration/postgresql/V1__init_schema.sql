CREATE TABLE master_profiles (
    id BIGSERIAL PRIMARY KEY,
    profile_name VARCHAR(150) NOT NULL,
    profile_json TEXT NOT NULL,
    active BOOLEAN NOT NULL DEFAULT TRUE,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE TABLE source_documents (
    id BIGSERIAL PRIMARY KEY,
    profile_id BIGINT NOT NULL REFERENCES master_profiles(id) ON DELETE CASCADE,
    original_filename VARCHAR(255) NOT NULL,
    content_type VARCHAR(150) NOT NULL,
    file_size BIGINT NOT NULL,
    sha256_checksum VARCHAR(64) NOT NULL,
    raw_content BYTEA NOT NULL,
    extracted_text TEXT NOT NULL,
    uploaded_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE TABLE job_descriptions (
    id BIGSERIAL PRIMARY KEY,
    company_name VARCHAR(150) NOT NULL,
    job_title VARCHAR(180) NOT NULL,
    raw_text TEXT NOT NULL,
    analysis_json TEXT NOT NULL,
    content_hash VARCHAR(64) NOT NULL,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE TABLE resume_versions (
    id BIGSERIAL PRIMARY KEY,
    profile_id BIGINT NOT NULL REFERENCES master_profiles(id) ON DELETE CASCADE,
    job_description_id BIGINT REFERENCES job_descriptions(id) ON DELETE SET NULL,
    version_label VARCHAR(120) NOT NULL,
    target_track VARCHAR(40) NOT NULL,
    company_name VARCHAR(150),
    job_title VARCHAR(180),
    optimized_profile_json TEXT NOT NULL,
    diff_json TEXT NOT NULL,
    before_score DOUBLE PRECISION NOT NULL,
    after_score DOUBLE PRECISION NOT NULL,
    latex_source TEXT NOT NULL,
    compiler_used VARCHAR(40) NOT NULL,
    page_count INTEGER NOT NULL,
    overflow_detected BOOLEAN NOT NULL DEFAULT FALSE,
    pdf_bytes BYTEA NOT NULL,
    cleaned_pdf_bytes BYTEA,
    validation_report_json TEXT NOT NULL,
    cleaned_validation_report_json TEXT,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE TABLE job_applications (
    id BIGSERIAL PRIMARY KEY,
    company VARCHAR(150) NOT NULL,
    job_role VARCHAR(180) NOT NULL,
    job_description_id BIGINT REFERENCES job_descriptions(id) ON DELETE SET NULL,
    job_description_text TEXT,
    application_date DATE NOT NULL,
    resume_version_id BIGINT REFERENCES resume_versions(id) ON DELETE SET NULL,
    internal_match_score DOUBLE PRECISION,
    referral_status VARCHAR(40) NOT NULL DEFAULT 'NONE',
    application_status VARCHAR(40) NOT NULL DEFAULT 'DRAFT',
    interview_status VARCHAR(40) NOT NULL DEFAULT 'NOT_STARTED',
    notes TEXT,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX idx_source_docs_profile ON source_documents(profile_id);
CREATE INDEX idx_jd_hash ON job_descriptions(content_hash);
CREATE INDEX idx_resume_versions_profile ON resume_versions(profile_id);
CREATE INDEX idx_job_apps_status ON job_applications(application_status);
