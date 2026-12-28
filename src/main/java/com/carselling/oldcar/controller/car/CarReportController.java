package com.carselling.oldcar.controller.car;

import com.carselling.oldcar.dto.car.CarReportRequest;
import com.carselling.oldcar.dto.common.ApiResponse;
import com.carselling.oldcar.model.Car;
import com.carselling.oldcar.model.CarReport;
import com.carselling.oldcar.model.ReportStatus;
import com.carselling.oldcar.model.User;
import com.carselling.oldcar.repository.CarReportRepository;
import com.carselling.oldcar.repository.CarRepository;
import com.carselling.oldcar.repository.UserRepository;
import com.carselling.oldcar.util.SecurityUtils;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

/**
 * Controller for reporting suspicious or inaccurate car listings.
 * Matches frontend CarApi.reportVehicle: POST /api/v1/cars/reports/{carId}
 */
@RestController
@RequestMapping("/api/v1/cars/reports")
@RequiredArgsConstructor
@Slf4j
public class CarReportController {

    private final CarReportRepository carReportRepository;
    private final CarRepository carRepository;
    private final UserRepository userRepository;

    @PostMapping("/{carId}")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<Map<String, Object>>> reportCar(
            @PathVariable Long carId,
            @Valid @RequestBody CarReportRequest request) {

        Long reporterId = SecurityUtils.getCurrentUserId();
        Car car = carRepository.findById(carId)
                .orElseThrow(() -> new IllegalArgumentException("Car not found: " + carId));
        User reporter = userRepository.findById(reporterId)
                .orElseThrow(() -> new IllegalArgumentException("User not found: " + reporterId));

        if (carReportRepository.findByCarIdAndReporterId(String.valueOf(carId), reporterId).isPresent()) {
            return ResponseEntity.status(HttpStatus.CONFLICT)
                    .body(ApiResponse.error("Duplicate report", "You have already reported this listing."));
        }

        CarReport.CarReportReason reason = request.getReason() != null
                ? request.getReason()
                : CarReport.CarReportReason.OTHER;

        CarReport report = CarReport.builder()
                .reportedCar(car)
                .reporter(reporter)
                .reason(reason)
                .additionalComments(request.getComments())
                .status(ReportStatus.PENDING)
                .carSnapshot(car.getFullName())
                .build();

        CarReport saved = carReportRepository.save(report);
        log.info("Car {} reported by user {} (reason={}, reportId={})", carId, reporterId, reason, saved.getId());

        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.success(
                        "Report submitted",
                        "Thank you for reporting this listing. Our team will review it shortly.",
                        Map.of("id", saved.getId(), "status", saved.getStatus().name())));
    }
}
