package com.assetloan.loan;

import com.assetloan.asset.Asset;
import com.assetloan.common.ConflictException;
import com.assetloan.user.User;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * Pengajuan peminjaman. Perubahan status hanya bisa lewat method domain di bawah sehingga
 * transisi yang tidak sah (misal menyetujui pengajuan yang sudah ditolak) selalu ditolak.
 */
@Entity
@Table(name = "loans")
public class Loan {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "asset_id", nullable = false)
    private Asset asset;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "borrower_id", nullable = false)
    private User borrower;

    @Column(name = "start_date", nullable = false)
    private LocalDate startDate;

    @Column(name = "end_date", nullable = false)
    private LocalDate endDate;

    @Column(nullable = false, length = 500)
    private String purpose;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private LoanStatus status;

    @Column(name = "admin_note", length = 500)
    private String adminNote;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "decided_by")
    private User decidedBy;

    @Column(name = "decided_at")
    private LocalDateTime decidedAt;

    @Column(name = "returned_at")
    private LocalDateTime returnedAt;

    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    /** Optimistic locking: dua admin yang memproses pengajuan yang sama tidak bisa saling timpa. */
    @Version
    private Long version;

    protected Loan() {
        // untuk JPA
    }

    public Loan(Asset asset, User borrower, LocalDate startDate, LocalDate endDate, String purpose,
                LocalDateTime createdAt) {
        this.asset = asset;
        this.borrower = borrower;
        this.startDate = startDate;
        this.endDate = endDate;
        this.purpose = purpose;
        this.status = LoanStatus.PENDING;
        this.createdAt = createdAt;
    }

    public void approve(User admin, String note, LocalDateTime now) {
        requireStatus(LoanStatus.PENDING, "Hanya pengajuan berstatus Menunggu yang dapat disetujui.");
        this.status = LoanStatus.APPROVED;
        this.adminNote = note;
        this.decidedBy = admin;
        this.decidedAt = now;
    }

    public void reject(User admin, String note, LocalDateTime now) {
        requireStatus(LoanStatus.PENDING, "Hanya pengajuan berstatus Menunggu yang dapat ditolak.");
        this.status = LoanStatus.REJECTED;
        this.adminNote = note;
        this.decidedBy = admin;
        this.decidedAt = now;
    }

    public void markReturned(LocalDateTime now) {
        requireStatus(LoanStatus.APPROVED, "Hanya peminjaman berstatus Disetujui yang dapat ditandai dikembalikan.");
        this.status = LoanStatus.RETURNED;
        this.returnedAt = now;
    }

    /** Disetujui, belum dikembalikan, dan sudah melewati tanggal kembali. */
    public boolean isOverdue(LocalDate today) {
        return status == LoanStatus.APPROVED && endDate.isBefore(today);
    }

    private void requireStatus(LoanStatus expected, String message) {
        if (status != expected) {
            throw new ConflictException(message);
        }
    }

    public Long getId() {
        return id;
    }

    public Asset getAsset() {
        return asset;
    }

    public User getBorrower() {
        return borrower;
    }

    public LocalDate getStartDate() {
        return startDate;
    }

    public LocalDate getEndDate() {
        return endDate;
    }

    public String getPurpose() {
        return purpose;
    }

    public LoanStatus getStatus() {
        return status;
    }

    public String getAdminNote() {
        return adminNote;
    }

    public User getDecidedBy() {
        return decidedBy;
    }

    public LocalDateTime getDecidedAt() {
        return decidedAt;
    }

    public LocalDateTime getReturnedAt() {
        return returnedAt;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }
}
