package com.carselling.oldcar.model;

import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;

import java.time.LocalDateTime;

@Entity
@Table(name = "car_co_listings", indexes = {
        @Index(name = "idx_car_colisting_car", columnList = "car_id"),
        @Index(name = "idx_car_colisting_group", columnList = "group_id"),
        @Index(name = "idx_car_colisting_dealer", columnList = "dealer_id")
}, uniqueConstraints = {
        @UniqueConstraint(name = "uk_car_colisting_car_group", columnNames = {"car_id", "group_id"}),
        @UniqueConstraint(name = "uk_car_colisting_car_dealer", columnNames = {"car_id", "dealer_id"})
})
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class CarCoListing {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "car_id", nullable = false)
    private Car car;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "group_id")
    private ChatRoom group;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "dealer_id")
    private User dealer;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "created_by_id", nullable = false)
    private User createdBy;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;
}
