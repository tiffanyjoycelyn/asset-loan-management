package com.assetloan.asset;

import com.assetloan.asset.dto.AssetRequest;
import com.assetloan.asset.dto.AssetResponse;
import com.assetloan.asset.dto.AvailableAssetResponse;
import com.assetloan.asset.dto.AvailableAssetResponse.BookedRange;
import com.assetloan.common.ConflictException;
import com.assetloan.common.NotFoundException;
import com.assetloan.common.RequestValidationException;
import com.assetloan.loan.Loan;
import com.assetloan.loan.LoanRepository;
import com.assetloan.loan.LoanStatus;
import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AssetService {

    private static final Logger log = LoggerFactory.getLogger(AssetService.class);

    private final AssetRepository assetRepository;
    private final LoanRepository loanRepository;
    private final Clock clock;

    public AssetService(AssetRepository assetRepository, LoanRepository loanRepository, Clock clock) {
        this.assetRepository = assetRepository;
        this.loanRepository = loanRepository;
        this.clock = clock;
    }

    /** Semua aset + info peminjaman yang sedang berjalan (halaman admin). */
    @Transactional(readOnly = true)
    public List<AssetResponse> listForAdmin() {
        LocalDate today = LocalDate.now(clock);
        Map<Long, Loan> currentLoans = new HashMap<>();
        for (Loan loan : loanRepository.findStartedByStatus(LoanStatus.APPROVED, today)) {
            // Jika (secara teori) ada lebih dari satu, tampilkan yang paling awal dimulai
            currentLoans.merge(loan.getAsset().getId(), loan,
                    (a, b) -> a.getStartDate().isAfter(b.getStartDate()) ? b : a);
        }
        return assetRepository.findAllByOrderByNameAsc().stream()
                .map(asset -> AssetResponse.from(asset, currentLoans.get(asset.getId()), today))
                .toList();
    }

    /** Aset berstatus Tersedia + jadwal yang sudah terpakai (halaman user). */
    @Transactional(readOnly = true)
    public List<AvailableAssetResponse> listAvailableForUser() {
        LocalDate today = LocalDate.now(clock);
        Map<Long, List<BookedRange>> bookings = new HashMap<>();
        for (Loan loan : loanRepository.findByStatusWithAsset(LoanStatus.APPROVED)) {
            bookings.computeIfAbsent(loan.getAsset().getId(), id -> new ArrayList<>())
                    .add(new BookedRange(loan.getStartDate(), loan.getEndDate(), loan.isOverdue(today)));
        }
        return assetRepository.findByStatusOrderByNameAsc(AssetStatus.AVAILABLE).stream()
                .map(asset -> AvailableAssetResponse.from(asset, bookings.getOrDefault(asset.getId(), List.of()), today))
                .toList();
    }

    @Transactional
    public AssetResponse create(AssetRequest request) {
        String code = normalizeCode(request.assetCode());
        if (assetRepository.existsByAssetCode(code)) {
            throw duplicateCode();
        }
        Asset asset = assetRepository.save(new Asset(request.name().strip(), code, request.category(),
                request.status(), LocalDateTime.now(clock)));
        log.info("Aset dibuat: id={} code={}", asset.getId(), asset.getAssetCode());
        return AssetResponse.from(asset, null, LocalDate.now(clock));
    }

    @Transactional
    public AssetResponse update(Long id, AssetRequest request) {
        Asset asset = assetRepository.findById(id)
                .orElseThrow(() -> new NotFoundException("Aset tidak ditemukan."));
        String code = normalizeCode(request.assetCode());
        if (assetRepository.existsByAssetCodeAndIdNot(code, id)) {
            throw duplicateCode();
        }
        asset.update(request.name().strip(), code, request.category(), request.status(), LocalDateTime.now(clock));
        log.info("Aset diubah: id={}", id);
        LocalDate today = LocalDate.now(clock);
        Loan current = loanRepository.findStartedByStatus(LoanStatus.APPROVED, today).stream()
                .filter(loan -> loan.getAsset().getId().equals(id))
                .findFirst()
                .orElse(null);
        return AssetResponse.from(asset, current, today);
    }

    /**
     * Aset yang sudah punya riwayat peminjaman tidak dihapus permanen agar riwayat tetap utuh;
     * admin diarahkan mengubah statusnya menjadi "Tidak Aktif".
     */
    @Transactional(isolation = Isolation.READ_COMMITTED)
    public void delete(Long id) {
        Asset asset = assetRepository.findByIdForUpdate(id)
                .orElseThrow(() -> new NotFoundException("Aset tidak ditemukan."));
        if (loanRepository.countByAssetId(id) > 0) {
            throw new ConflictException("Aset tidak dapat dihapus karena sudah memiliki riwayat peminjaman. "
                    + "Ubah statusnya menjadi \"Tidak Aktif\" untuk menonaktifkan aset ini.");
        }
        assetRepository.delete(asset);
        log.info("Aset dihapus: id={}", id);
    }

    private static String normalizeCode(String code) {
        String normalized = code.strip().toUpperCase(Locale.ROOT);
        if (normalized.isEmpty()) {
            throw RequestValidationException.of("assetCode", "Kode aset wajib diisi");
        }
        return normalized;
    }

    private static RequestValidationException duplicateCode() {
        return RequestValidationException.of("assetCode", "Kode aset sudah digunakan oleh aset lain.");
    }
}
