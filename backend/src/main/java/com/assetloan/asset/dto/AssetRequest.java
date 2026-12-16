package com.assetloan.asset.dto;

import com.assetloan.asset.AssetCategory;
import com.assetloan.asset.AssetStatus;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record AssetRequest(
        @NotBlank(message = "Nama aset wajib diisi")
        @Size(max = 100, message = "Nama aset maksimal 100 karakter")
        String name,

        @NotBlank(message = "Kode aset wajib diisi")
        @Pattern(regexp = "^[A-Za-z0-9][A-Za-z0-9-]{2,29}$",
                message = "Kode aset 3-30 karakter, hanya huruf, angka, dan tanda hubung (-)")
        String assetCode,

        @NotNull(message = "Kategori wajib dipilih")
        AssetCategory category,

        @NotNull(message = "Status ketersediaan wajib dipilih")
        AssetStatus status) {
}
