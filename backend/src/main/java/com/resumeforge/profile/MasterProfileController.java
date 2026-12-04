package com.resumeforge.profile;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;

@RestController
@RequestMapping("/api/profiles")
public class MasterProfileController {

    private final MasterProfileService profileService;

    public MasterProfileController(MasterProfileService profileService) {
        this.profileService = profileService;
    }

    @GetMapping("/current")
    public MasterProfileService.MasterProfileResponse getCurrentProfile() {
        return profileService.getCurrentProfile();
    }

    @PutMapping("/current")
    public MasterProfileService.MasterProfileResponse updateCurrentProfile(
            @Valid @RequestBody UpdateProfileRequest request
    ) {
        return profileService.updateCurrentProfile(request.profileName(), request.data());
    }

    @PostMapping("/seed-verified")
    public MasterProfileService.MasterProfileResponse seedVerified() {
        return profileService.seedVerifiedProfile();
    }

    @PostMapping(value = "/import", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public MasterProfileService.ImportResult importResume(
            @RequestPart("file") MultipartFile file,
            @RequestParam(defaultValue = "false") boolean replace
    ) {
        return profileService.importResumeFile(file, replace);
    }

    @GetMapping("/source-files")
    public List<MasterProfileService.SourceDocumentSummary> listSourceFiles() {
        return profileService.listSourceDocuments();
    }

    @GetMapping("/source-files/{id}/download")
    public ResponseEntity<byte[]> downloadSourceFile(@PathVariable Long id) {
        SourceDocument doc = profileService.getSourceDocument(id);
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.parseMediaType(doc.getContentType()));
        headers.setContentDisposition(ContentDisposition.attachment().filename(doc.getOriginalFilename()).build());
        return ResponseEntity.ok().headers(headers).body(doc.getRawContent());
    }

    public record UpdateProfileRequest(
            String profileName,
            @NotNull @Valid CandidateProfileData data
    ) {}
}
