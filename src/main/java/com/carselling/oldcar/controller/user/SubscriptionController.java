package com.carselling.oldcar.controller.user;

import com.carselling.oldcar.dto.common.ApiResponse;
import com.carselling.oldcar.dto.subscription.CurrentSubscriptionDto;
import com.carselling.oldcar.dto.subscription.SelectSubscriptionRequest;
import com.carselling.oldcar.dto.subscription.SubscriptionPlanDto;
import com.carselling.oldcar.exception.InvalidInputException;
import com.carselling.oldcar.exception.ResourceNotFoundException;
import com.carselling.oldcar.model.User;
import com.carselling.oldcar.repository.CarRepository;
import com.carselling.oldcar.repository.UserRepository;
import com.carselling.oldcar.util.SecurityUtils;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/subscriptions")
@RequiredArgsConstructor
@Slf4j
@Tag(name = "Subscriptions", description = "Dealer subscription plans and usage")
public class SubscriptionController {

    private final UserRepository userRepository;
    private final CarRepository carRepository;

    private static final List<SubscriptionPlanDto> PLANS = List.of(
            SubscriptionPlanDto.builder()
                    .id("FREE")
                    .name("Starter")
                    .description("Get started listing vehicles on WheelDeal.")
                    .priceMonthly(0)
                    .currency("INR")
                    .maxActiveListings(5)
                    .featuredBadge(false)
                    .analyticsEnabled(false)
                    .prioritySupport(false)
                    .features(List.of(
                            "Up to 5 active listings",
                            "Direct buyer chat inquiries",
                            "Standard search placement"
                    ))
                    .build(),
            SubscriptionPlanDto.builder()
                    .id("PRO")
                    .name("Dealer Pro")
                    .description("Grow your dealership with more listings and insights.")
                    .priceMonthly(1499)
                    .currency("INR")
                    .maxActiveListings(50)
                    .featuredBadge(true)
                    .analyticsEnabled(true)
                    .prioritySupport(false)
                    .features(List.of(
                            "Up to 50 active listings",
                            "Dealer network co-listing",
                            "Detailed vehicle analytics",
                            "Featured listing badge"
                    ))
                    .build(),
            SubscriptionPlanDto.builder()
                    .id("ENTERPRISE")
                    .name("Enterprise")
                    .description("Unlimited scale for large dealerships and groups.")
                    .priceMonthly(3999)
                    .currency("INR")
                    .maxActiveListings(500)
                    .featuredBadge(true)
                    .analyticsEnabled(true)
                    .prioritySupport(true)
                    .features(List.of(
                            "Up to 500 active listings",
                            "Unlimited dealer group co-listing",
                            "Advanced lead & conversion analytics",
                            "Priority support & verification"
                    ))
                    .build()
    );

    @GetMapping("/plans")
    @Operation(summary = "Get subscription plans", description = "Retrieve available dealer subscription plans")
    public ResponseEntity<ApiResponse<List<SubscriptionPlanDto>>> getPlans() {
        return ResponseEntity.ok(ApiResponse.success("Subscription plans retrieved", PLANS));
    }

    @GetMapping("/current")
    @PreAuthorize("isAuthenticated()")
    @Operation(summary = "Get current subscription", description = "Retrieve the current user's active plan and listing usage")
    public ResponseEntity<ApiResponse<CurrentSubscriptionDto>> getCurrentSubscription() {
        Long userId = SecurityUtils.getCurrentUserId();
        if (userId == null) {
            throw new ResourceNotFoundException("User not found");
        }
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));

        String planId = user.getSubscriptionPlan() != null ? user.getSubscriptionPlan().toUpperCase() : "FREE";
        SubscriptionPlanDto plan = findPlan(planId);
        int activeListings = (int) carRepository.countActiveCarsByOwnerId(userId);
        String status = user.getSubscriptionStatus() != null ? user.getSubscriptionStatus() : "ACTIVE";

        CurrentSubscriptionDto dto = CurrentSubscriptionDto.builder()
                .planId(plan.getId())
                .planName(plan.getName())
                .status(status)
                .activeListings(activeListings)
                .maxActiveListings(plan.getMaxActiveListings())
                .canAddMoreListings(activeListings < plan.getMaxActiveListings())
                .build();

        return ResponseEntity.ok(ApiResponse.success("Current subscription retrieved", dto));
    }

    @PostMapping("/select")
    @PreAuthorize("hasAnyRole('USER', 'DEALER', 'ADMIN')")
    @Operation(summary = "Select subscription plan", description = "Switch to free plan or request upgrade to a paid plan")
    public ResponseEntity<ApiResponse<CurrentSubscriptionDto>> selectPlan(
            @Valid @RequestBody SelectSubscriptionRequest request) {
        Long userId = SecurityUtils.getCurrentUserId();
        if (userId == null) {
            throw new ResourceNotFoundException("User not found");
        }
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));

        if (request.getPlanId() == null || request.getPlanId().isBlank()) {
            throw new InvalidInputException("Subscription plan ID is required");
        }
        String requestedId = request.getPlanId().trim().toUpperCase();
        SubscriptionPlanDto plan = PLANS.stream()
                .filter(p -> p.getId().equals(requestedId))
                .findFirst()
                .orElseThrow(() -> new InvalidInputException("Unknown subscription plan: " + request.getPlanId()));

        if (plan.getPriceMonthly() == 0) {
            user.setSubscriptionPlan(plan.getId());
            user.setSubscriptionStatus("ACTIVE");
        } else {
            // Paid plan upgrade requires payment/billing approval (no payment gateway configured yet).
            user.setSubscriptionStatus("PENDING_PAYMENT");
            log.info("User {} requested upgrade to paid plan {}", userId, plan.getId());
        }
        userRepository.save(user);

        int activeListings = (int) carRepository.countActiveCarsByOwnerId(userId);
        String currentPlanId = user.getSubscriptionPlan() != null ? user.getSubscriptionPlan().toUpperCase() : "FREE";
        SubscriptionPlanDto activePlan = findPlan(currentPlanId);

        CurrentSubscriptionDto dto = CurrentSubscriptionDto.builder()
                .planId(activePlan.getId())
                .planName(activePlan.getName())
                .status(user.getSubscriptionStatus())
                .activeListings(activeListings)
                .maxActiveListings(activePlan.getMaxActiveListings())
                .canAddMoreListings(activeListings < activePlan.getMaxActiveListings())
                .build();

        String message = plan.getPriceMonthly() == 0
                ? "Switched to " + plan.getName() + " plan."
                : "Upgrade request for " + plan.getName() + " recorded. Our team will activate it after payment confirmation.";

        return ResponseEntity.ok(ApiResponse.success(message, dto));
    }

    private SubscriptionPlanDto findPlan(String planId) {
        return PLANS.stream()
                .filter(p -> p.getId().equalsIgnoreCase(planId))
                .findFirst()
                .orElse(PLANS.get(0));
    }
}
