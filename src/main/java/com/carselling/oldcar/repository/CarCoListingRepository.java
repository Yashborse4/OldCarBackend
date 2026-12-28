package com.carselling.oldcar.repository;

import com.carselling.oldcar.model.CarCoListing;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface CarCoListingRepository extends JpaRepository<CarCoListing, Long> {

    List<CarCoListing> findByCarId(Long carId);

    boolean existsByCarIdAndGroupId(Long carId, Long groupId);

    boolean existsByCarIdAndDealerId(Long carId, Long dealerId);

    void deleteByCarIdAndGroupIdIn(Long carId, List<Long> groupIds);

    void deleteByCarIdAndDealerIdIn(Long carId, List<Long> dealerIds);

    @Query("SELECT DISTINCT cl.car.id FROM CarCoListing cl " +
            "WHERE cl.dealer.id = :userId " +
            "OR cl.group.id IN (SELECT cp.chatRoom.id FROM ChatParticipant cp WHERE cp.user.id = :userId AND cp.isActive = true)")
    List<Long> findCoListedCarIdsForUser(@Param("userId") Long userId);
}
