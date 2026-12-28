package com.carselling.oldcar.dto.subscription;

import jakarta.validation.constraints.NotBlank;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class SelectSubscriptionRequest {
    @NotBlank(message = "Plan ID is required")
    private String planId;
}
