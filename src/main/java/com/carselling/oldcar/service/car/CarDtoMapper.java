package com.carselling.oldcar.service.car;

import com.carselling.oldcar.dto.car.CarResponse;
import com.carselling.oldcar.dto.car.PrivateCarDTO;
import com.carselling.oldcar.dto.car.PublicCarDTO;
import com.carselling.oldcar.dto.user.UserSummary;
import com.carselling.oldcar.model.Car;
import com.carselling.oldcar.model.User;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/**
 * Pure DTO mapping helpers for {@link Car} entities.
 */
final class CarDtoMapper {

    private CarDtoMapper() {
    }

    static PublicCarDTO toPublicDTO(Car car) {
        return PublicCarDTO.builder()
                .id(car.getId())
                .make(car.getMake())
                .model(car.getModel())
                .year(car.getYear())
                .price(car.getPrice())
                .imageUrl(car.getImageUrl())
                .city(car.getOwner().getLocation())
                .fuelType(car.getFuelType())
                .transmission(car.getTransmission())
                .mileage(car.getMileage())
                .createdAt(car.getCreatedAt())
                .build();
    }

    static PrivateCarDTO toPrivateDTO(Car car) {
        PublicCarDTO publicDTO = toPublicDTO(car);
        User owner = car.getOwner();

        return PrivateCarDTO.builder()
                .id(publicDTO.getId())
                .make(publicDTO.getMake())
                .model(publicDTO.getModel())
                .year(publicDTO.getYear())
                .price(publicDTO.getPrice())
                .imageUrl(publicDTO.getImageUrl())
                .city(publicDTO.getCity())
                .fuelType(publicDTO.getFuelType())
                .transmission(publicDTO.getTransmission())
                .mileage(publicDTO.getMileage())
                .createdAt(publicDTO.getCreatedAt())
                .description(car.getDescription())
                .images(car.getImages())
                .numberOfOwners(car.getNumberOfOwners())
                .color(car.getColor())
                .owner(UserSummary.builder()
                        .id(owner.getId())
                        .username(owner.getUsername())
                        .role(owner.getRole().name())
                        .location(owner.getLocation())
                        .build())
                .sellerPhone(owner.getPhoneNumber())
                .isFeatured(car.getIsFeatured())
                .status(car.getStatus() != null ? car.getStatus().name() : null)
                .mediaStatus(car.getMediaStatus() != null ? car.getMediaStatus().name() : null)
                .isSold(car.getIsSold())
                .isAvailable(car.getIsAvailable())
                .isApproved(car.getIsApproved())
                .viewCount(car.getViewCount())
                .location(car.getLocation())
                .updatedAt(car.getUpdatedAt())
                .build();
    }

    static CarResponse toCarResponse(Car car, int dealerActiveListings) {
        User owner = car.getOwner();
        return CarResponse.builder()
                .id(String.valueOf(car.getId()))
                .make(car.getMake())
                .model(car.getModel())
                .year(car.getYear())
                .price(car.getPrice() != null ? car.getPrice().longValue() : 0L)
                .mileage(car.getMileage() != null ? car.getMileage().longValue() : 0L)
                .location(owner.getLocation())
                .condition("Good")
                .description(car.getDescription())
                .images(car.getImages() != null ? new ArrayList<>(car.getImages()) : new ArrayList<>())
                .videoUrl(car.getVideoUrl())
                .specifications(CarResponse.CarSpecifications.builder()
                        .fuelType(car.getFuelType())
                        .transmission(car.getTransmission())
                        .color(car.getColor())
                        .build())
                .dealerId(owner.getId().toString())
                .dealerName(owner.getUsername())
                .coOwnerId(car.getCoOwner() != null ? car.getCoOwner().getId().toString() : null)
                .coOwnerName(car.getCoOwner() != null ? car.getCoOwner().getUsername() : null)
                .isCoListed(car.getCoOwner() != null)
                .coListedIn(List.of())
                .views(car.getViewCount() != null ? (long) car.getViewCount() : 0L)
                .inquiries(car.getInquiryCount() != null ? (long) car.getInquiryCount() : 0L)
                .shares(car.getShareCount() != null ? (long) car.getShareCount() : 0L)
                .status(resolveCarStatus(car))
                .mediaStatus(car.getMediaStatus() != null ? car.getMediaStatus().name() : "NONE")
                .isFeatured(Boolean.TRUE.equals(car.getIsFeatured()) &&
                        (car.getFeaturedUntil() == null || car.getFeaturedUntil().isAfter(LocalDateTime.now())))
                .isInspected(car.getIsInspected())
                .verifiedDealer(owner.isDealerVerified())
                .uploaderRole(owner.getRole().name())
                .dealerRating(owner.getDealerRating())
                .dealerReviewCount(owner.getDealerReviewCount())
                .dealerActiveListings(dealerActiveListings)
                .createdAt(car.getCreatedAt())
                .updatedAt(car.getUpdatedAt())
                .build();
    }

    static String resolveCarStatus(Car car) {
        if (Boolean.TRUE.equals(car.getIsSold())) {
            return "Sold";
        }
        if (!Boolean.TRUE.equals(car.getIsAvailable()) && !Boolean.TRUE.equals(car.getIsActive())) {
            return "Processing";
        }
        if (!Boolean.TRUE.equals(car.getIsAvailable()) && Boolean.TRUE.equals(car.getIsActive())) {
            return "Reserved";
        }
        if (Boolean.TRUE.equals(car.getIsActive())) {
            return "Available";
        }
        return "Archived";
    }
}
