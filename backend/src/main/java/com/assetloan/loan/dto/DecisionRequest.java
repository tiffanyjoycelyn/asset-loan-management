package com.assetloan.loan.dto;

import jakarta.validation.constraints.Size;

/** Catatan admin saat menyetujui / menolak. Wajib diisi untuk penolakan (dicek di service). */
public record DecisionRequest(
        @Size(max = 500, message = "Catatan maksimal 500 karakter")
        String note) {
}
