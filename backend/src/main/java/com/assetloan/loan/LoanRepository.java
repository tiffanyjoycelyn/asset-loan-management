package com.assetloan.loan;

import java.time.LocalDate;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface LoanRepository extends JpaRepository<Loan, Long> {

    @Query("""
            select l from Loan l
            join fetch l.asset
            join fetch l.borrower
            left join fetch l.decidedBy
            order by l.createdAt desc, l.id desc
            """)
    List<Loan> findAllWithDetails();

    @Query("""
            select l from Loan l
            join fetch l.asset
            join fetch l.borrower
            left join fetch l.decidedBy
            where l.borrower.id = :borrowerId
            order by l.createdAt desc, l.id desc
            """)
    List<Loan> findAllByBorrowerWithDetails(@Param("borrowerId") Long borrowerId);

    /** Peminjaman dengan status tertentu yang sudah dimulai (dipakai untuk "sedang dipinjam"). */
    @Query("""
            select l from Loan l
            join fetch l.asset
            join fetch l.borrower
            where l.status = :status and l.startDate <= :today
            """)
    List<Loan> findStartedByStatus(@Param("status") LoanStatus status, @Param("today") LocalDate today);

    @Query("""
            select l from Loan l
            join fetch l.asset
            where l.status = :status
            order by l.startDate asc
            """)
    List<Loan> findByStatusWithAsset(@Param("status") LoanStatus status);

    /**
     * Menghitung peminjaman (status = APPROVED) yang bentrok dengan rentang [startDate, endDate].
     *
     * <p>Dua rentang bentrok jika {@code existing.start <= requested.end && existing.end >= requested.start}.
     * Peminjaman yang terlambat (melewati tanggal kembali tapi belum dikembalikan) dianggap masih
     * berlangsung, karena asetnya memang belum kembali.
     */
    @Query("""
            select count(l) from Loan l
            where l.asset.id = :assetId
              and l.status = :status
              and l.startDate <= :endDate
              and (l.endDate >= :startDate or l.endDate < :today)
            """)
    long countConflictingLoans(@Param("assetId") Long assetId,
                               @Param("status") LoanStatus status,
                               @Param("startDate") LocalDate startDate,
                               @Param("endDate") LocalDate endDate,
                               @Param("today") LocalDate today);

    /** Pengajuan milik user yang sama untuk aset yang sama dan rentang yang bentrok (mencegah duplikat). */
    @Query("""
            select count(l) from Loan l
            where l.asset.id = :assetId
              and l.borrower.id = :borrowerId
              and l.status = :status
              and l.startDate <= :endDate
              and l.endDate >= :startDate
            """)
    long countBorrowerOverlaps(@Param("assetId") Long assetId,
                               @Param("borrowerId") Long borrowerId,
                               @Param("status") LoanStatus status,
                               @Param("startDate") LocalDate startDate,
                               @Param("endDate") LocalDate endDate);

    @Query("select count(l) from Loan l where l.asset.id = :assetId")
    long countByAssetId(@Param("assetId") Long assetId);

    /**
     * Pengajuan lain (selain {@code excludeLoanId}) untuk aset yang sama, dengan status tertentu,
     * yang rentang tanggalnya bentrok dengan [startDate, endDate]. Dipakai untuk menolak otomatis
     * pengajuan PENDING yang bentrok saat sebuah pengajuan disetujui.
     */
    @Query("""
            select l from Loan l
            join fetch l.borrower
            where l.asset.id = :assetId
              and l.status = :status
              and l.id <> :excludeLoanId
              and l.startDate <= :endDate
              and l.endDate >= :startDate
            order by l.createdAt asc
            """)
    List<Loan> findOverlapping(@Param("assetId") Long assetId,
                               @Param("status") LoanStatus status,
                               @Param("excludeLoanId") Long excludeLoanId,
                               @Param("startDate") LocalDate startDate,
                               @Param("endDate") LocalDate endDate);
}
