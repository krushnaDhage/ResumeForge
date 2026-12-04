package com.resumeforge.profile;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.resumeforge.exception.InvalidResumeFileException;
import com.resumeforge.exception.ResourceNotFoundException;
import jakarta.annotation.PostConstruct;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Instant;
import java.util.HexFormat;
import java.util.List;

@Service
public class MasterProfileService {

    private final MasterProfileRepository profileRepository;
    private final SourceDocumentRepository sourceDocumentRepository;
    private final ResumeDocumentParser documentParser;
    private final VerifiedProfileSeeder profileSeeder;
    private final ObjectMapper objectMapper;

    public MasterProfileService(
            MasterProfileRepository profileRepository,
            SourceDocumentRepository sourceDocumentRepository,
            ResumeDocumentParser documentParser,
            VerifiedProfileSeeder profileSeeder,
            ObjectMapper objectMapper
    ) {
        this.profileRepository = profileRepository;
        this.sourceDocumentRepository = sourceDocumentRepository;
        this.documentParser = documentParser;
        this.profileSeeder = profileSeeder;
        this.objectMapper = objectMapper;
    }

    @PostConstruct
    public void ensureInitialProfileExists() {
        if (profileRepository.count() == 0) {
            seedVerifiedProfile();
        }
    }

    @Transactional
    public MasterProfileResponse seedVerifiedProfile() {
        CandidateProfileData data = profileSeeder.buildVerifiedBaseline();
        MasterProfile entity = profileRepository.findFirstByActiveTrueOrderByUpdatedAtDesc()
                .orElseGet(MasterProfile::new);
        entity.setProfileName("Verified Master Profile");
        entity.setActive(true);
        entity.setProfileJson(writeJson(data));
        MasterProfile saved = profileRepository.save(entity);
        return toResponse(saved, data);
    }

    @Transactional(readOnly = true)
    public MasterProfileResponse getCurrentProfile() {
        MasterProfile entity = getActiveProfileEntity();
        CandidateProfileData data = readJson(entity.getProfileJson());
        return toResponse(entity, data);
    }

    @Transactional(readOnly = true)
    public MasterProfile getActiveProfileEntity() {
        return profileRepository.findFirstByActiveTrueOrderByUpdatedAtDesc()
                .orElseThrow(() -> new ResourceNotFoundException("No active master profile found."));
    }

    @Transactional(readOnly = true)
    public CandidateProfileData getActiveProfileData() {
        return readJson(getActiveProfileEntity().getProfileJson());
    }

    @Transactional
    public MasterProfileResponse updateCurrentProfile(String profileName, CandidateProfileData data) {
        MasterProfile entity = getActiveProfileEntity();
        if (profileName != null && !profileName.isBlank()) {
            entity.setProfileName(profileName.trim());
        }
        entity.setProfileJson(writeJson(data));
        MasterProfile saved = profileRepository.save(entity);
        return toResponse(saved, data);
    }

    @Transactional
    public ImportResult importResumeFile(MultipartFile file, boolean replaceProfile) {
        if (file == null || file.isEmpty()) {
            throw new InvalidResumeFileException("Please select a PDF or DOCX file to upload.");
        }
        byte[] bytes;
        try {
            bytes = file.getBytes();
        } catch (IOException ex) {
            throw new InvalidResumeFileException("Unable to read uploaded file bytes.", ex);
        }

        String originalFilename = file.getOriginalFilename() != null ? file.getOriginalFilename() : "resume";
        ResumeDocumentParser.ParsedResumeResult parsed = documentParser.parse(bytes, originalFilename);

        MasterProfile profile = profileRepository.findFirstByActiveTrueOrderByUpdatedAtDesc()
                .orElseGet(() -> {
                    MasterProfile p = new MasterProfile();
                    p.setProfileName("Master Profile");
                    p.setActive(true);
                    p.setProfileJson(writeJson(profileSeeder.buildVerifiedBaseline()));
                    return profileRepository.save(p);
                });

        SourceDocument doc = new SourceDocument();
        doc.setProfileId(profile.getId());
        doc.setOriginalFilename(originalFilename);
        doc.setContentType(parsed.mimeType());
        doc.setFileSize(bytes.length);
        doc.setSha256Checksum(sha256(bytes));
        doc.setRawContent(bytes);
        doc.setExtractedText(parsed.extractedText());
        SourceDocument savedDoc = sourceDocumentRepository.save(doc);

        CandidateProfileData currentData = readJson(profile.getProfileJson());
        CandidateProfileData updatedData = replaceProfile
                ? parsed.profileData()
                : mergeProfiles(currentData, parsed.profileData());

        profile.setProfileJson(writeJson(updatedData));
        MasterProfile savedProfile = profileRepository.save(profile);

        return new ImportResult(
                toResponse(savedProfile, updatedData),
                toSourceDocSummary(savedDoc),
                parsed.extractedText()
        );
    }

    @Transactional(readOnly = true)
    public List<SourceDocumentSummary> listSourceDocuments() {
        MasterProfile profile = getActiveProfileEntity();
        return sourceDocumentRepository.findByProfileIdOrderByUploadedAtDesc(profile.getId())
                .stream()
                .map(this::toSourceDocSummary)
                .toList();
    }

    @Transactional(readOnly = true)
    public SourceDocument getSourceDocument(Long id) {
        return sourceDocumentRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Source document not found: " + id));
    }

    private CandidateProfileData mergeProfiles(CandidateProfileData base, CandidateProfileData imported) {
        CandidateProfileData.PersonalInfo pBase = base.personalInfo();
        CandidateProfileData.PersonalInfo pImp = imported.personalInfo();
        CandidateProfileData.PersonalInfo mergedInfo = new CandidateProfileData.PersonalInfo(
                preferNonBlank(pImp.fullName(), pBase.fullName()),
                preferNonBlank(pImp.headline(), pBase.headline()),
                preferNonBlank(pImp.email(), pBase.email()),
                preferNonBlank(pImp.phone(), pBase.phone()),
                preferNonBlank(pImp.location(), pBase.location()),
                preferNonBlank(pImp.linkedinUrl(), pBase.linkedinUrl()),
                preferNonBlank(pImp.githubUrl(), pBase.githubUrl()),
                preferNonBlank(pImp.portfolioUrl(), pBase.portfolioUrl()),
                preferNonBlank(pImp.leetcodeUrl(), pBase.leetcodeUrl())
        );

        var skills = mergeListsByName(base.skills(), imported.skills(), s -> s.name().toLowerCase());
        var projects = mergeListsByName(base.projects(), imported.projects(), p -> p.name().toLowerCase());
        var education = mergeListsByName(base.education(), imported.education(), e -> (e.institution() + "|" + e.degree()).toLowerCase());
        var experience = mergeListsByName(base.experience(), imported.experience(), e -> (e.company() + "|" + e.role()).toLowerCase());
        var achievements = mergeListsByName(base.achievements(), imported.achievements(), a -> a.title().toLowerCase());
        var positions = mergeListsByName(base.positionsOfResponsibility(), imported.positionsOfResponsibility(), p -> p.title().toLowerCase());
        var certs = mergeListsByName(base.certifications(), imported.certifications(), c -> c.name().toLowerCase());

        return new CandidateProfileData(
                mergedInfo, education, experience, projects, skills, achievements, positions, certs,
                "Merged imported resume with verified master profile."
        );
    }

    private <T> List<T> mergeListsByName(List<T> existing, List<T> incoming, java.util.function.Function<T, String> keyFn) {
        java.util.LinkedHashMap<String, T> map = new java.util.LinkedHashMap<>();
        existing.forEach(item -> map.put(keyFn.apply(item), item));
        incoming.forEach(item -> map.putIfAbsent(keyFn.apply(item), item));
        return List.copyOf(map.values());
    }

    private String preferNonBlank(String primary, String fallback) {
        if (primary != null && !primary.isBlank() && !primary.startsWith("Candidate (")) {
            return primary;
        }
        return fallback != null ? fallback : "";
    }

    private String writeJson(CandidateProfileData data) {
        try {
            return objectMapper.writeValueAsString(data);
        } catch (JsonProcessingException ex) {
            throw new IllegalStateException("Failed to serialize profile JSON", ex);
        }
    }

    private CandidateProfileData readJson(String json) {
        try {
            return objectMapper.readValue(json, CandidateProfileData.class);
        } catch (JsonProcessingException ex) {
            throw new IllegalStateException("Failed to parse stored profile JSON", ex);
        }
    }

    private String sha256(byte[] bytes) {
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256").digest(bytes);
            return HexFormat.of().formatHex(digest);
        } catch (NoSuchAlgorithmException ex) {
            return Integer.toHexString(new String(bytes, StandardCharsets.UTF_8).hashCode());
        }
    }

    private MasterProfileResponse toResponse(MasterProfile entity, CandidateProfileData data) {
        List<SourceDocumentSummary> docs = entity.getId() != null
                ? sourceDocumentRepository.findByProfileIdOrderByUploadedAtDesc(entity.getId())
                        .stream().map(this::toSourceDocSummary).toList()
                : List.of();
        return new MasterProfileResponse(
                entity.getId(),
                entity.getProfileName(),
                data,
                docs,
                entity.getCreatedAt(),
                entity.getUpdatedAt()
        );
    }

    private SourceDocumentSummary toSourceDocSummary(SourceDocument doc) {
        return new SourceDocumentSummary(
                doc.getId(),
                doc.getOriginalFilename(),
                doc.getContentType(),
                doc.getFileSize(),
                doc.getSha256Checksum(),
                doc.getExtractedText(),
                doc.getUploadedAt()
        );
    }

    public record MasterProfileResponse(
            Long id,
            String profileName,
            CandidateProfileData data,
            List<SourceDocumentSummary> sourceDocuments,
            Instant createdAt,
            Instant updatedAt
    ) {}

    public record SourceDocumentSummary(
            Long id,
            String originalFilename,
            String contentType,
            long fileSize,
            String sha256Checksum,
            String extractedText,
            Instant uploadedAt
    ) {}

    public record ImportResult(
            MasterProfileResponse profile,
            SourceDocumentSummary sourceDocument,
            String extractedText
    ) {}
}
