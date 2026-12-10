package com.carselling.oldcar.service.car;

import com.carselling.oldcar.dto.car.CarRequest;
import com.carselling.oldcar.exception.BusinessException;
import com.carselling.oldcar.model.CarStatus;

import java.time.LocalDateTime;
import java.util.EnumSet;
import java.util.Map;
import java.util.Set;

/**
 * Pure validation and parsing helpers for vehicle operations.
 */
final class CarValidationHelper {

    static final int MAX_VIDEO_COUNT = 1;
    static final int MAX_IMAGE_COUNT = 8;

    private static final Map<CarStatus, Set<CarStatus>> ALLOWED_STATUS_TRANSITIONS = Map.of(
            CarStatus.PROCESSING,
            EnumSet.of(CarStatus.PUBLISHED, CarStatus.PENDING_VERIFICATION, CarStatus.ARCHIVED, CarStatus.DELETED),
            CarStatus.PENDING_VERIFICATION, EnumSet.of(CarStatus.PUBLISHED, CarStatus.ARCHIVED, CarStatus.DELETED),
            CarStatus.PUBLISHED, EnumSet.of(CarStatus.SOLD, CarStatus.RESERVED, CarStatus.ARCHIVED, CarStatus.DELETED),
            CarStatus.SOLD, EnumSet.of(CarStatus.ARCHIVED, CarStatus.DELETED),
            CarStatus.RESERVED, EnumSet.of(CarStatus.PUBLISHED, CarStatus.SOLD, CarStatus.DELETED),
            CarStatus.ARCHIVED, EnumSet.of(CarStatus.PUBLISHED, CarStatus.DELETED),
            CarStatus.DRAFT, EnumSet.of(CarStatus.PROCESSING, CarStatus.PUBLISHED, CarStatus.DELETED),
            CarStatus.DELETED, EnumSet.noneOf(CarStatus.class)
    );

    private CarValidationHelper() {
    }

    static Long parseCarId(String id) {
        if (id == null || id.isBlank()) {
            throw new BusinessException("Vehicle ID is required");
        }
        try {
            return Long.parseLong(id.trim());
        } catch (NumberFormatException e) {
            throw new BusinessException("Invalid vehicle ID format: " + id);
        }
    }

    static void validateCarRequest(CarRequest request) {
        if (request == null) {
            throw new BusinessException("Vehicle data is required");
        }

        int currentYear = LocalDateTime.now().getYear();
        if (request.getYear() != null && (request.getYear() < 1900 || request.getYear() > currentYear + 1)) {
            throw new BusinessException("Invalid year. Must be between 1900 and " + (currentYear + 1));
        }

        if (request.getMileage() != null && (request.getMileage() < 0 || request.getMileage() > 9999999)) {
            throw new BusinessException("Invalid mileage. Must be between 0 and 9,999,999 km");
        }
    }

    static void validateMandatoryFields(CarRequest request) {
        if (request == null) {
            throw new BusinessException("Vehicle data is required");
        }
        if (request.getMake() == null || request.getMake().isBlank()) {
            throw new BusinessException("Vehicle make is required");
        }
        if (request.getModel() == null || request.getModel().isBlank()) {
            throw new BusinessException("Vehicle model is required");
        }
    }

    static void validateStatusTransition(CarStatus currentStatus, CarStatus newStatus) {
        if (currentStatus == newStatus) {
            return;
        }
        Set<CarStatus> allowed = ALLOWED_STATUS_TRANSITIONS.get(currentStatus);
        if (allowed == null || !allowed.contains(newStatus)) {
            throw new BusinessException(
                    String.format("Cannot transition from %s to %s. Allowed transitions: %s",
                            currentStatus, newStatus, allowed != null ? allowed : "none"));
        }
    }

    static void validateMediaLimits(long newVideos, long newImages, boolean hasExistingVideo, int currentImageCount) {
        long totalVideos = newVideos + (hasExistingVideo ? 1 : 0);
        if (totalVideos > MAX_VIDEO_COUNT) {
            throw new BusinessException("Maximum " + MAX_VIDEO_COUNT + " video allowed per vehicle"
                    + (hasExistingVideo ? ". Please delete the existing video first." : ""));
        }

        if (currentImageCount + newImages > MAX_IMAGE_COUNT) {
            throw new BusinessException(
                    String.format("Maximum %d images allowed. Existing: %d, New: %d",
                            MAX_IMAGE_COUNT, currentImageCount, newImages));
        }
    }
}
