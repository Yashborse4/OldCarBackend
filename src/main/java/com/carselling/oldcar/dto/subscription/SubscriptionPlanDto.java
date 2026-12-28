package com.carselling.oldcar.dto.subscription;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class SubscriptionPlanDto {
    private String id;
    private String name;
    private String description;
    private double priceMonthly;
    private String currency;
    private int maxActiveListings;
    private boolean featuredBadge;
    private boolean analyticsEnabled;
    private boolean prioritySupport;
    private List<String> features;
}
