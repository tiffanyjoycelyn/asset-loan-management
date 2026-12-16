package com.assetloan.asset.dto;

import com.assetloan.asset.Asset;
import com.assetloan.asset.AssetCategory;
import com.assetloan.asset.AssetStatus;
import com.assetloan.loan.Loan;
import java.time.LocalDate;
import java.time.LocalDateTime;

/** Data aset untuk halaman admin, termasuk siapa yang sedang meminjam. */
public record AssetResponse(
        Long id,
        String name,
        String assetCode,
        AssetCategory category,
        AssetStatus status,
        CurrentLoan currentLoan,
        LocalDateTime updatedAt) {

    public record CurrentLoan(Long loanId, String borrowerName, LocalDate startDate, LocalDate endDate,
                              boolean overdue) {
    }

    public static AssetResponse from(Asset asset, Loan currentLoan, LocalDate today) {
        CurrentLoan current = currentLoan == null ? null : new CurrentLoan(
                currentLoan.getId(),
                currentLoan.getBorrower().getFullName(),
                currentLoan.getStartDate(),
                currentLoan.getEndDate(),
                currentLoan.isOverdue(today));
        return new AssetResponse(asset.getId(), asset.getName(), asset.getAssetCode(), asset.getCategory(),
                asset.getStatus(), current, asset.getUpdatedAt());
    }
}
