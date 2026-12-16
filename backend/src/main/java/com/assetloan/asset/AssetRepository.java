package com.assetloan.asset;

import jakarta.persistence.LockModeType;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface AssetRepository extends JpaRepository<Asset, Long> {

    List<Asset> findAllByOrderByNameAsc();

    List<Asset> findByStatusOrderByNameAsc(AssetStatus status);

    boolean existsByAssetCode(String assetCode);

    boolean existsByAssetCodeAndIdNot(String assetCode, Long id);

    /**
     * SELECT ... FOR UPDATE pada baris aset. Dipakai untuk menserialkan pengajuan / persetujuan
     * pada aset yang sama sehingga dua peminjaman yang bentrok tidak bisa lolos bersamaan.
     */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select a from Asset a where a.id = :id")
    Optional<Asset> findByIdForUpdate(@Param("id") Long id);
}
