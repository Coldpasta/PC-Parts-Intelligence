package dev.carhunter.api;

import dev.carhunter.domain.PcPartsInvestigationReport;
import dev.carhunter.domain.PcPartsInvestigationRequest;
import dev.carhunter.service.PcPartsIntelligenceService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/pc-parts")
public class PcPartsInvestigationController {
    private final PcPartsIntelligenceService service;
    public PcPartsInvestigationController(PcPartsIntelligenceService service) { this.service = service; }

    @PostMapping("/investigations")
    @ResponseStatus(HttpStatus.CREATED)
    public PcPartsInvestigationReport investigate(@Valid @RequestBody PcPartsInvestigationRequest request) {
        return service.investigate(request);
    }
}
