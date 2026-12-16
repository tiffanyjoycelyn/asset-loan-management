package com.assetloan.loan.dto;

import java.util.List;

/**
 * Hasil persetujuan: pengajuan yang disetujui + pengajuan lain yang otomatis ditolak
 * karena tanggalnya bentrok untuk aset yang sama.
 */
public record ApprovalResponse(LoanResponse loan, List<LoanResponse> autoRejected) {

    public int autoRejectedCount() {
        return autoRejected.size();
    }
}
