package com.assetloan.asset;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.LocalDateTime;

@Entity
@Table(name = "assets")
public class Asset {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, length = 100)
    private String name;

    @Column(name = "asset_code", nullable = false, unique = true, length = 30)
    private String assetCode;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private AssetCategory category;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private AssetStatus status;

    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt;

    protected Asset() {
        // untuk JPA
    }

    public Asset(String name, String assetCode, AssetCategory category, AssetStatus status, LocalDateTime now) {
        this.name = name;
        this.assetCode = assetCode;
        this.category = category;
        this.status = status;
        this.createdAt = now;
        this.updatedAt = now;
    }

    public void update(String name, String assetCode, AssetCategory category, AssetStatus status, LocalDateTime now) {
        this.name = name;
        this.assetCode = assetCode;
        this.category = category;
        this.status = status;
        this.updatedAt = now;
    }

    public boolean isAvailable() {
        return status == AssetStatus.AVAILABLE;
    }

    public Long getId() {
        return id;
    }

    public String getName() {
        return name;
    }

    public String getAssetCode() {
        return assetCode;
    }

    public AssetCategory getCategory() {
        return category;
    }

    public AssetStatus getStatus() {
        return status;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }

    public LocalDateTime getUpdatedAt() {
        return updatedAt;
    }
}
