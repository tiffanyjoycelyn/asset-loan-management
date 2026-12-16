package com.assetloan.loan.dto;

import com.assetloan.loan.Loan;
import com.assetloan.loan.LoanStatus;
import java.time.LocalDate;
import java.time.LocalDateTime;

public record LoanResponse(
        Long id,
        AssetInfo asset,
        BorrowerInfo borrower,
        LocalDate startDate,
        LocalDate endDate,
        String purpose,
        LoanStatus status,
        String adminNote,
        String decidedBy,
        LocalDateTime decidedAt,
        LocalDateTime returnedAt,
        LocalDateTime createdAt,
        boolean overdue) {

    public record AssetInfo(Long id, String name, String assetCode) {
    }

    public record BorrowerInfo(Long id, String username, String fullName) {
    }

    public static LoanResponse from(Loan loan, LocalDate today) {
        return new LoanResponse(
                loan.getId(),
                new AssetInfo(loan.getAsset().getId(), loan.getAsset().getName(), loan.getAsset().getAssetCode()),
                new BorrowerInfo(loan.getBorrower().getId(), loan.getBorrower().getUsername(),
                        loan.getBorrower().getFullName()),
                loan.getStartDate(),
                loan.getEndDate(),
                loan.getPurpose(),
                loan.getStatus(),
                loan.getAdminNote(),
                loan.getDecidedBy() == null ? null : loan.getDecidedBy().getFullName(),
                loan.getDecidedAt(),
                loan.getReturnedAt(),
                loan.getCreatedAt(),
                loan.isOverdue(today));
    }
}
