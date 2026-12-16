package com.assetloan.loan;

/**
 * PENDING (Menunggu) -> APPROVED (Disetujui) -> RETURNED (Dikembalikan)
 * PENDING (Menunggu) -> REJECTED (Ditolak)
 */
public enum LoanStatus {
    PENDING,
    APPROVED,
    REJECTED,
    RETURNED
}
