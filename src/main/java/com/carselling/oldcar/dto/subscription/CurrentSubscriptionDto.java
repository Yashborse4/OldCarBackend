package com.carselling.oldcar.dto.subscription;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CurrentSubscriptionDto {
    private String planId;
    private String planName;
    private String status;
    private int activeListings;
    private int maxActiveListings;
    private boolean canAddMoreListings;
}
