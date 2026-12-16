package com.assetloan.asset.dto;

import com.assetloan.asset.Asset;
import com.assetloan.asset.AssetCategory;
import java.time.LocalDate;
import java.util.List;

/**
 * Data aset untuk halaman user. Hanya memuat rentang tanggal yang sudah terpakai,
 * tanpa identitas peminjam lain (prinsip need-to-know).
 */
public record AvailableAssetResponse(
        Long id,
        String name,
        String assetCode,
        AssetCategory category,
        boolean currentlyBorrowed,
        List<BookedRange> bookedRanges) {

    /** {@code overdue = true}: belum dikembalikan padahal sudah lewat tanggal kembali (aset masih di luar). */
    public record BookedRange(LocalDate startDate, LocalDate endDate, boolean overdue) {
    }

    public static AvailableAssetResponse from(Asset asset, List<BookedRange> bookedRanges, LocalDate today) {
        boolean borrowedNow = bookedRanges.stream().anyMatch(range -> !range.startDate().isAfter(today));
        return new AvailableAssetResponse(asset.getId(), asset.getName(), asset.getAssetCode(), asset.getCategory(),
                borrowedNow, List.copyOf(bookedRanges));
    }
}
