package com.carselling.oldcar.service.car;

import com.carselling.oldcar.dto.car.CarResponse;
import com.carselling.oldcar.dto.car.CoListingRequest;
import com.carselling.oldcar.exception.ResourceNotFoundException;
import com.carselling.oldcar.exception.UnauthorizedActionException;
import com.carselling.oldcar.model.*;
import com.carselling.oldcar.repository.*;
import com.carselling.oldcar.service.notification.NotificationService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * Service handling vehicle co-listing across dealer groups and individual dealers.
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class CarCoListingService {

    private final CarRepository carRepository;
    private final CarCoListingRepository coListingRepository;
    private final ChatRoomRepository chatRoomRepository;
    private final UserRepository userRepository;
    private final CarService carService;
    private final NotificationService notificationService;

    @Transactional
    public CarResponse coListVehicle(String carIdStr, CoListingRequest request, Long currentUserId) {
        Long carId = parseCarId(carIdStr);
        Car car = carRepository.findWithDetailsById(carId)
                .orElseThrow(() -> new ResourceNotFoundException("Vehicle not found: " + carId));
        User currentUser = userRepository.findById(currentUserId)
                .orElseThrow(() -> new ResourceNotFoundException("User not found: " + currentUserId));

        if (!car.isOwnedBy(currentUserId) && !currentUser.hasRole(Role.ADMIN)) {
            throw new UnauthorizedActionException("You can only co-list your own vehicles");
        }

        List<Long> groupIds = request != null && request.getGroupIds() != null
                ? request.getGroupIds().stream().filter(java.util.Objects::nonNull).distinct().collect(Collectors.toList())
                : Collections.emptyList();
        List<Long> dealerIds = request != null && request.getDealerIds() != null
                ? request.getDealerIds().stream()
                        .filter(id -> id != null && !id.equals(currentUserId))
                        .distinct()
                        .collect(Collectors.toList())
                : Collections.emptyList();

        List<CarCoListing> toSave = new java.util.ArrayList<>();

        if (!groupIds.isEmpty()) {
            Map<Long, ChatRoom> groupsById = chatRoomRepository.findAllById(groupIds).stream()
                    .collect(Collectors.toMap(ChatRoom::getId, g -> g));
            for (Long groupId : groupIds) {
                if (coListingRepository.existsByCarIdAndGroupId(carId, groupId)) {
                    continue;
                }
                ChatRoom group = groupsById.get(groupId);
                if (group == null) {
                    throw new ResourceNotFoundException("Group not found: " + groupId);
                }
                toSave.add(CarCoListing.builder()
                        .car(car)
                        .group(group)
                        .createdBy(currentUser)
                        .build());
                log.info("Co-listed car {} with group {} by user {}", carId, groupId, currentUserId);
            }
        }

        if (!dealerIds.isEmpty()) {
            Map<Long, User> dealersById = userRepository.findAllById(dealerIds).stream()
                    .collect(Collectors.toMap(User::getId, d -> d));
            for (Long dealerId : dealerIds) {
                if (coListingRepository.existsByCarIdAndDealerId(carId, dealerId)) {
                    continue;
                }
                User dealer = dealersById.get(dealerId);
                if (dealer == null) {
                    throw new ResourceNotFoundException("Dealer not found: " + dealerId);
                }
                toSave.add(CarCoListing.builder()
                        .car(car)
                        .dealer(dealer)
                        .createdBy(currentUser)
                        .build());

                if (car.getCoOwner() == null) {
                    car.setCoOwner(dealer);
                    carRepository.save(car);
                }

                try {
                    notificationService.queuePush(
                            dealer.getId(),
                            "New Co-Listing Invitation",
                            currentUser.getDisplayName() + " co-listed " + car.getFullName() + " with you.",
                            Map.of(
                                    "type", "co_listing",
                                    "vehicleId", String.valueOf(car.getId()),
                                    "dealerId", String.valueOf(currentUser.getId())
                            ),
                            null
                    );
                } catch (Exception e) {
                    log.warn("Failed to queue co-listing notification for dealer {}: {}", dealerId, e.getMessage());
                }
                log.info("Co-listed car {} with dealer {} by user {}", carId, dealerId, currentUserId);
            }
        }

        if (!toSave.isEmpty()) {
            coListingRepository.saveAll(toSave);
        }

        return carService.getVehicleById(carIdStr);
    }

    @Transactional
    public CarResponse removeCoListing(String carIdStr, CoListingRequest request, Long currentUserId) {
        Long carId = parseCarId(carIdStr);
        Car car = carRepository.findWithDetailsById(carId)
                .orElseThrow(() -> new ResourceNotFoundException("Vehicle not found: " + carId));
        User currentUser = userRepository.findById(currentUserId)
                .orElseThrow(() -> new ResourceNotFoundException("User not found: " + currentUserId));

        if (!car.isOwnedBy(currentUserId) && !currentUser.hasRole(Role.ADMIN)) {
            throw new UnauthorizedActionException("You can only remove co-listings from your own vehicles");
        }

        if (request != null) {
            if (request.getGroupIds() != null && !request.getGroupIds().isEmpty()) {
                coListingRepository.deleteByCarIdAndGroupIdIn(carId, request.getGroupIds());
            }
            if (request.getDealerIds() != null && !request.getDealerIds().isEmpty()) {
                coListingRepository.deleteByCarIdAndDealerIdIn(carId, request.getDealerIds());
                if (car.getCoOwner() != null && request.getDealerIds().contains(car.getCoOwner().getId())) {
                    car.setCoOwner(null);
                    carRepository.save(car);
                }
            }
        }

        return carService.getVehicleById(carIdStr);
    }

    @Transactional(readOnly = true)
    public List<CarResponse> getCoListedVehicles(Long currentUserId) {
        if (currentUserId == null) {
            return Collections.emptyList();
        }
        List<Long> carIds = coListingRepository.findCoListedCarIdsForUser(currentUserId);
        if (carIds.isEmpty()) {
            return Collections.emptyList();
        }
        List<String> idStrings = carIds.stream().map(String::valueOf).collect(Collectors.toList());
        return carService.getVehiclesByIds(idStrings);
    }

    private Long parseCarId(String carIdStr) {
        if (carIdStr == null || carIdStr.isBlank() || !carIdStr.matches("\\d+")) {
            throw new com.carselling.oldcar.exception.InvalidInputException("Invalid vehicle ID format: " + carIdStr);
        }
        return Long.parseLong(carIdStr);
    }
}
