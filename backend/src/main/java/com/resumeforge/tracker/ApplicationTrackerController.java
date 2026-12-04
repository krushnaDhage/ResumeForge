package com.resumeforge.tracker;

import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/applications")
public class ApplicationTrackerController {

    private final ApplicationTrackerService trackerService;

    public ApplicationTrackerController(ApplicationTrackerService trackerService) {
        this.trackerService = trackerService;
    }

    @GetMapping
    public List<ApplicationTrackerService.ApplicationResponse> listAll() {
        return trackerService.listAll();
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public ApplicationTrackerService.ApplicationResponse create(
            @Valid @RequestBody ApplicationTrackerService.ApplicationUpsertRequest request
    ) {
        return trackerService.create(request);
    }

    @PutMapping("/{id}")
    public ApplicationTrackerService.ApplicationResponse update(
            @PathVariable Long id,
            @Valid @RequestBody ApplicationTrackerService.ApplicationUpsertRequest request
    ) {
        return trackerService.update(id, request);
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable Long id) {
        trackerService.delete(id);
    }

    @GetMapping("/analytics")
    public ApplicationTrackerService.AnalyticsSummary analytics() {
        return trackerService.getAnalytics();
    }
}
