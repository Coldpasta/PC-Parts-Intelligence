package dev.pcpartsagent.domain;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;

public record PcPartsInvestigationRequest(
    @NotNull @DecimalMin("500.00") BigDecimal budgetPln,
    @NotBlank @Size(max=100) String useCase,
    @NotBlank @Size(max=30) String targetResolution,
    @Size(max=500) String priorities
) {}
