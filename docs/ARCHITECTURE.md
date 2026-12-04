# ResumeForge Architecture

## High-Level System Architecture

```mermaid
flowchart LR
    UI["React + Tailwind Dashboard (Dark/Light)"] -->|REST/JSON & Multipart| API["Spring Boot 3.4 REST Controllers"]

    subgraph CoreModules["Core Domain Services (Java 21)"]
        PM["Master Profile Manager (Tika, PDFBox, POI)"]
        JD["Job Description Analyzer & Skill Taxonomy"]
        ME["Match Engine (Deterministic + Optional AI)"]
        OE["Resume Optimization Engine (Anti-Fabrication Gate)"]
        RG["Resume Generator (LaTeX + PDFBox A4 Fallback)"]
        PV["13-Point PDF Validator & Metadata Cleaner"]
        SG["Skill Gap Analyzer"]
        AT["Application Tracker & Analytics"]
    end

    API --> CoreModules
    CoreModules --> PG[("PostgreSQL 17 / H2 Local")]
    JD --> REDIS[("Redis 7 Cache (Optional)")]
    RG -->|pdflatex (Docker/TeX) or PDFBox| PDF["Single-Page A4 ATS PDF + .tex"]
    PDF --> PV
```

## Design Principles

1. **Controller-Service-Repository Layering**: Clean separation between HTTP DTO validation, domain logic, and JPA persistence.
2. **Offline-First Deterministic Mode**: Runs 100% locally without external paid AI APIs (`RESUMEFORGE_AI_ENABLED=false`). Optional OpenAI-compatible semantic embedding alignment can be enabled via environment variables.
3. **Anti-Fabrication Guarantee**:
   - All optimization operates strictly over verified `MasterProfile` items.
   - Project deployment statuses (e.g., `NOT_DEPLOYED` for `InternEval`) are preserved verbatim.
   - Any newly proposed claim outside the verified profile triggers an explicit `UnverifiedClaimException` (HTTP 422) unless approved by the user.
   - Zero hidden keywords, invisible text (`RenderingMode.NEITHER`), or white-on-white text are ever inserted.
4. **Dual-Engine Single-Page A4 PDF Rendering**:
   - Uses native `pdflatex` with `\pdfgentounicode=1` when TeX Live is available (including inside the Docker runtime).
   - Automatically falls back to a deterministic Apache PDFBox A4 renderer embedding TrueType fonts with `ToUnicode` CMap and clickable `PDAnnotationLink` URIs when `pdflatex` is not installed on the local host.
