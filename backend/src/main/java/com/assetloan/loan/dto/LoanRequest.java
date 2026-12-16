package com.assetloan.loan.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import java.time.LocalDate;

/**
 * Pengajuan peminjaman dari user. Peminjam TIDAK diambil dari body, melainkan dari user yang
 * sedang login (mencegah user mengajukan atas nama orang lain).
 * Validasi tanggal yang bergantung pada "hari ini" ada di LoanService.
 */
public record LoanRequest(
        @NotNull(message = "Aset wajib dipilih")
        @Positive(message = "Aset tidak valid")
        Long assetId,

        @NotNull(message = "Tanggal pinjam wajib diisi")
        LocalDate startDate,

        @NotNull(message = "Tanggal kembali wajib diisi")
        LocalDate endDate,

        @NotBlank(message = "Keperluan wajib diisi")
        @Size(max = 500, message = "Keperluan maksimal 500 karakter")
        String purpose) {
}
