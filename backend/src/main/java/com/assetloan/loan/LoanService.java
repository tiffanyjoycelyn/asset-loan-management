package com.assetloan.loan;

import com.assetloan.asset.Asset;
import com.assetloan.asset.AssetRepository;
import com.assetloan.common.ConflictException;
import com.assetloan.common.NotFoundException;
import com.assetloan.common.RequestValidationException;
import com.assetloan.loan.dto.ApprovalResponse;
import com.assetloan.loan.dto.LoanRequest;
import com.assetloan.loan.dto.LoanResponse;
import com.assetloan.security.AuthUser;
import com.assetloan.user.User;
import com.assetloan.user.UserRepository;
import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

/**
 * Aturan bisnis peminjaman.
 *
 * <p>Pencegahan double booking: setiap pengajuan / persetujuan mengunci baris aset
 * ({@code SELECT ... FOR UPDATE}) lalu mengecek bentrok dengan isolation READ_COMMITTED,
 * sehingga request yang berjalan bersamaan pada aset yang sama diproses bergantian dan
 * selalu melihat data terbaru.
 */
@Service
public class LoanService {

    static final int MAX_ADVANCE_DAYS = 365;
    static final int MAX_DURATION_DAYS = 90;
    static final int MIN_PURPOSE_LENGTH = 10;

    private static final Logger log = LoggerFactory.getLogger(LoanService.class);
    private static final DateTimeFormatter NOTE_DATE_FORMAT =
            DateTimeFormatter.ofPattern("d MMM yyyy", Locale.forLanguageTag("id-ID"));

    private final LoanRepository loanRepository;
    private final AssetRepository assetRepository;
    private final UserRepository userRepository;
    private final Clock clock;

    public LoanService(LoanRepository loanRepository,
                       AssetRepository assetRepository,
                       UserRepository userRepository,
                       Clock clock) {
        this.loanRepository = loanRepository;
        this.assetRepository = assetRepository;
        this.userRepository = userRepository;
        this.clock = clock;
    }

    // ---------------------------------------------------------------- user

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public LoanResponse create(AuthUser requester, LoanRequest request) {
        LocalDate today = LocalDate.now(clock);
        String purpose = request.purpose().strip();
        validateNewLoan(request.startDate(), request.endDate(), purpose, today);

        Asset asset = assetRepository.findByIdForUpdate(request.assetId())
                .orElseThrow(() -> new NotFoundException("Aset tidak ditemukan."));
        if (!asset.isAvailable()) {
            throw new ConflictException("Aset sedang tidak tersedia untuk dipinjam.");
        }
        if (loanRepository.countConflictingLoans(asset.getId(), LoanStatus.APPROVED,
                request.startDate(), request.endDate(), today) > 0) {
            throw new ConflictException(
                    "Aset sudah dipinjam pada rentang tanggal tersebut. Silakan pilih tanggal lain.");
        }
        if (loanRepository.countBorrowerOverlaps(asset.getId(), requester.id(), LoanStatus.PENDING,
                request.startDate(), request.endDate()) > 0) {
            throw new ConflictException(
                    "Anda sudah memiliki pengajuan yang masih menunggu untuk aset ini pada tanggal yang bentrok.");
        }

        User borrower = userRepository.getReferenceById(requester.id());
        Loan loan = loanRepository.save(new Loan(asset, borrower, request.startDate(), request.endDate(), purpose,
                LocalDateTime.now(clock)));
        log.info("Pengajuan dibuat: loanId={} assetId={} userId={}", loan.getId(), asset.getId(), requester.id());
        return LoanResponse.from(loan, today);
    }

    @Transactional(readOnly = true)
    public List<LoanResponse> listMine(AuthUser requester) {
        LocalDate today = LocalDate.now(clock);
        return loanRepository.findAllByBorrowerWithDetails(requester.id()).stream()
                .map(loan -> LoanResponse.from(loan, today))
                .toList();
    }

    // ---------------------------------------------------------------- admin

    @Transactional(readOnly = true)
    public List<LoanResponse> listAll() {
        LocalDate today = LocalDate.now(clock);
        return loanRepository.findAllWithDetails().stream()
                .map(loan -> LoanResponse.from(loan, today))
                .toList();
    }

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public ApprovalResponse approve(Long loanId, AuthUser admin, String note) {
        LocalDate today = LocalDate.now(clock);
        Loan loan = findLoan(loanId);
        Asset asset = assetRepository.findByIdForUpdate(loan.getAsset().getId())
                .orElseThrow(() -> new NotFoundException("Aset tidak ditemukan."));

        if (loan.getStatus() != LoanStatus.PENDING) {
            throw new ConflictException("Hanya pengajuan berstatus Menunggu yang dapat disetujui.");
        }
        if (!asset.isAvailable()) {
            throw new ConflictException("Aset sedang tidak tersedia (perbaikan / tidak aktif), pengajuan tidak dapat disetujui.");
        }
        if (loan.getEndDate().isBefore(today)) {
            throw new ConflictException("Tanggal peminjaman pada pengajuan ini sudah lewat. Silakan tolak pengajuan.");
        }
        if (loanRepository.countConflictingLoans(asset.getId(), LoanStatus.APPROVED,
                loan.getStartDate(), loan.getEndDate(), today) > 0) {
            throw new ConflictException(
                    "Tidak dapat disetujui: aset sudah dipinjam pada rentang tanggal yang bentrok.");
        }

        User approver = userRepository.getReferenceById(admin.id());
        LocalDateTime now = LocalDateTime.now(clock);
        loan.approve(approver, normalizeNote(note), now);
        log.info("Pengajuan disetujui: loanId={} adminId={}", loanId, admin.id());

        // Pengajuan lain yang masih menunggu untuk aset & tanggal yang bentrok tidak mungkin lagi
        // disetujui, jadi langsung ditolak otomatis (masih di dalam transaksi + kunci aset yang sama).
        String autoNote = "Ditolak otomatis: aset sudah disetujui untuk peminjam lain pada tanggal "
                + NOTE_DATE_FORMAT.format(loan.getStartDate()) + " – " + NOTE_DATE_FORMAT.format(loan.getEndDate())
                + ". Silakan ajukan tanggal lain.";
        List<LoanResponse> autoRejected = new ArrayList<>();
        for (Loan other : loanRepository.findOverlapping(asset.getId(), LoanStatus.PENDING, loan.getId(),
                loan.getStartDate(), loan.getEndDate())) {
            other.reject(approver, autoNote, now);
            autoRejected.add(LoanResponse.from(other, today));
            log.info("Pengajuan ditolak otomatis: loanId={} karena bentrok dengan loanId={}", other.getId(), loanId);
        }

        return new ApprovalResponse(LoanResponse.from(loan, today), autoRejected);
    }

    @Transactional
    public LoanResponse reject(Long loanId, AuthUser admin, String note) {
        String normalizedNote = normalizeNote(note);
        if (normalizedNote == null) {
            throw RequestValidationException.of("note", "Catatan wajib diisi saat menolak pengajuan.");
        }
        Loan loan = findLoan(loanId);
        loan.reject(userRepository.getReferenceById(admin.id()), normalizedNote, LocalDateTime.now(clock));
        log.info("Pengajuan ditolak: loanId={} adminId={}", loanId, admin.id());
        return LoanResponse.from(loan, LocalDate.now(clock));
    }

    @Transactional
    public LoanResponse markReturned(Long loanId, AuthUser admin) {
        Loan loan = findLoan(loanId);
        loan.markReturned(LocalDateTime.now(clock));
        log.info("Aset dikembalikan: loanId={} adminId={}", loanId, admin.id());
        return LoanResponse.from(loan, LocalDate.now(clock));
    }

    // ---------------------------------------------------------------- helpers

    private Loan findLoan(Long loanId) {
        return loanRepository.findById(loanId)
                .orElseThrow(() -> new NotFoundException("Pengajuan peminjaman tidak ditemukan."));
    }

    private static void validateNewLoan(LocalDate start, LocalDate end, String purpose, LocalDate today) {
        Map<String, String> errors = new LinkedHashMap<>();

        if (start.isBefore(today)) {
            errors.put("startDate", "Tanggal pinjam tidak boleh sebelum hari ini.");
        } else if (start.isAfter(today.plusDays(MAX_ADVANCE_DAYS))) {
            errors.put("startDate", "Tanggal pinjam maksimal " + MAX_ADVANCE_DAYS + " hari dari hari ini.");
        }

        if (end.isBefore(start)) {
            errors.put("endDate", "Tanggal kembali tidak boleh lebih awal dari tanggal pinjam.");
        } else if (ChronoUnit.DAYS.between(start, end) + 1 > MAX_DURATION_DAYS) {
            errors.put("endDate", "Lama peminjaman maksimal " + MAX_DURATION_DAYS + " hari.");
        }

        if (purpose.length() < MIN_PURPOSE_LENGTH) {
            errors.put("purpose", "Keperluan minimal " + MIN_PURPOSE_LENGTH + " karakter.");
        }

        if (!errors.isEmpty()) {
            throw new RequestValidationException(errors);
        }
    }

    private static String normalizeNote(String note) {
        if (note == null) {
            return null;
        }
        String trimmed = note.strip();
        return trimmed.isEmpty() ? null : trimmed;
    }
}
