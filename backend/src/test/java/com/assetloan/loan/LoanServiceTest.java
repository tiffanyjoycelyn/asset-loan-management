package com.assetloan.loan;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.assetloan.asset.Asset;
import com.assetloan.asset.AssetCategory;
import com.assetloan.asset.AssetRepository;
import com.assetloan.asset.AssetStatus;
import com.assetloan.common.ConflictException;
import com.assetloan.common.RequestValidationException;
import com.assetloan.loan.dto.ApprovalResponse;
import com.assetloan.loan.dto.LoanRequest;
import com.assetloan.loan.dto.LoanResponse;
import com.assetloan.security.AuthUser;
import com.assetloan.user.Role;
import com.assetloan.user.User;
import com.assetloan.user.UserRepository;
import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;
import org.springframework.test.util.ReflectionTestUtils;

@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class LoanServiceTest {

    private static final ZoneId ZONE = ZoneId.of("Asia/Jakarta");
    private static final LocalDate TODAY = LocalDate.of(2026, 12, 16);
    private static final String PURPOSE = "Presentasi produk ke klien";

    @Mock
    private LoanRepository loanRepository;
    @Mock
    private AssetRepository assetRepository;
    @Mock
    private UserRepository userRepository;

    private LoanService service;
    private Asset asset;
    private User borrower;
    private User adminUser;
    private final AuthUser requester = new AuthUser(10L, "budi", "Budi Santoso", Role.USER);
    private final AuthUser admin = new AuthUser(1L, "admin", "Administrator", Role.ADMIN);

    @BeforeEach
    void setUp() {
        Clock clock = Clock.fixed(TODAY.atTime(9, 0).atZone(ZONE).toInstant(), ZONE);
        service = new LoanService(loanRepository, assetRepository, userRepository, clock);

        LocalDateTime now = LocalDateTime.now(clock);
        asset = new Asset("Laptop ThinkPad", "LPT-001", AssetCategory.LAPTOP, AssetStatus.AVAILABLE, now);
        ReflectionTestUtils.setField(asset, "id", 1L);
        borrower = new User("budi", "hash", "Budi Santoso", Role.USER, now);
        ReflectionTestUtils.setField(borrower, "id", 10L);
        adminUser = new User("admin", "hash", "Administrator", Role.ADMIN, now);
        ReflectionTestUtils.setField(adminUser, "id", 1L);

        when(assetRepository.findByIdForUpdate(1L)).thenReturn(Optional.of(asset));
        when(userRepository.getReferenceById(10L)).thenReturn(borrower);
        when(userRepository.getReferenceById(1L)).thenReturn(adminUser);
        when(loanRepository.save(any(Loan.class))).thenAnswer(invocation -> invocation.getArgument(0));
    }

    @Test
    void createsPendingLoanForLoggedInUser() {
        LoanRequest request = new LoanRequest(1L, TODAY, TODAY.plusDays(2), "  " + PURPOSE + "  ");

        LoanResponse response = service.create(requester, request);

        assertEquals(LoanStatus.PENDING, response.status());
        assertEquals(10L, response.borrower().id());
        assertEquals(PURPOSE, response.purpose());
        verify(loanRepository).save(any(Loan.class));
    }

    @Test
    void rejectsReturnDateBeforeBorrowDate() {
        LoanRequest request = new LoanRequest(1L, TODAY.plusDays(3), TODAY.plusDays(1), PURPOSE);

        RequestValidationException ex = assertThrows(RequestValidationException.class,
                () -> service.create(requester, request));

        assertTrue(ex.getFieldErrors().containsKey("endDate"));
        verify(loanRepository, never()).save(any(Loan.class));
    }

    @Test
    void rejectsBorrowDateInThePast() {
        LoanRequest request = new LoanRequest(1L, TODAY.minusDays(1), TODAY.plusDays(1), PURPOSE);

        RequestValidationException ex = assertThrows(RequestValidationException.class,
                () -> service.create(requester, request));

        assertTrue(ex.getFieldErrors().containsKey("startDate"));
    }

    @Test
    void rejectsTooShortPurposeAfterTrimming() {
        LoanRequest request = new LoanRequest(1L, TODAY, TODAY, "   rapat   ");

        RequestValidationException ex = assertThrows(RequestValidationException.class,
                () -> service.create(requester, request));

        assertTrue(ex.getFieldErrors().containsKey("purpose"));
    }

    @Test
    void rejectsRequestThatClashesWithApprovedLoan() {
        when(loanRepository.countConflictingLoans(eq(1L), eq(LoanStatus.APPROVED), any(), any(), any()))
                .thenReturn(1L);
        LoanRequest request = new LoanRequest(1L, TODAY.plusDays(1), TODAY.plusDays(3), PURPOSE);

        assertThrows(ConflictException.class, () -> service.create(requester, request));
        verify(loanRepository, never()).save(any(Loan.class));
    }

    @Test
    void rejectsAssetThatIsNotAvailable() {
        asset.update("Laptop ThinkPad", "LPT-001", AssetCategory.LAPTOP, AssetStatus.MAINTENANCE,
                LocalDateTime.of(2026, 12, 16, 9, 0));
        LoanRequest request = new LoanRequest(1L, TODAY, TODAY.plusDays(1), PURPOSE);

        assertThrows(ConflictException.class, () -> service.create(requester, request));
    }

    @Test
    void approvesPendingLoanWithNote() {
        Loan loan = pendingLoan(TODAY.plusDays(1), TODAY.plusDays(2));

        ApprovalResponse result = service.approve(5L, admin, "  Ambil di ruang IT  ");

        assertEquals(LoanStatus.APPROVED, result.loan().status());
        assertEquals("Ambil di ruang IT", result.loan().adminNote());
        assertEquals("Administrator", result.loan().decidedBy());
        assertEquals(LoanStatus.APPROVED, loan.getStatus());
        assertTrue(result.autoRejected().isEmpty());
    }

    @Test
    void approvingAutoRejectsOtherPendingRequestsForSameDates() {
        Loan approvedOne = pendingLoan(TODAY.plusDays(1), TODAY.plusDays(3));
        User siti = new User("siti", "hash", "Siti Rahmawati", Role.USER, TODAY.atStartOfDay());
        ReflectionTestUtils.setField(siti, "id", 11L);
        Loan clashing = new Loan(asset, siti, TODAY.plusDays(2), TODAY.plusDays(4), PURPOSE, TODAY.atStartOfDay());
        ReflectionTestUtils.setField(clashing, "id", 6L);
        when(loanRepository.findOverlapping(1L, LoanStatus.PENDING, 5L, TODAY.plusDays(1), TODAY.plusDays(3)))
                .thenReturn(List.of(clashing));

        ApprovalResponse result = service.approve(5L, admin, null);

        assertEquals(LoanStatus.APPROVED, approvedOne.getStatus());
        assertEquals(LoanStatus.REJECTED, clashing.getStatus());
        assertTrue(clashing.getAdminNote().startsWith("Ditolak otomatis"));
        assertEquals("Administrator", clashing.getDecidedBy().getFullName());
        assertEquals(1, result.autoRejectedCount());
        assertEquals(6L, result.autoRejected().get(0).id());
    }

    @Test
    void nothingIsAutoRejectedWhenApprovalFails() {
        pendingLoan(TODAY.plusDays(1), TODAY.plusDays(2));
        when(loanRepository.countConflictingLoans(eq(1L), eq(LoanStatus.APPROVED), any(), any(), any()))
                .thenReturn(1L);

        assertThrows(ConflictException.class, () -> service.approve(5L, admin, null));
        verify(loanRepository, never()).findOverlapping(any(), any(), any(), any(), any());
    }

    @Test
    void refusesToApproveWhenDatesClash() {
        Loan loan = pendingLoan(TODAY.plusDays(1), TODAY.plusDays(2));
        when(loanRepository.countConflictingLoans(eq(1L), eq(LoanStatus.APPROVED), any(), any(), any()))
                .thenReturn(1L);

        assertThrows(ConflictException.class, () -> service.approve(5L, admin, null));
        assertEquals(LoanStatus.PENDING, loan.getStatus());
    }

    @Test
    void rejectionRequiresNote() {
        pendingLoan(TODAY, TODAY);

        RequestValidationException ex = assertThrows(RequestValidationException.class,
                () -> service.reject(5L, admin, "   "));

        assertTrue(ex.getFieldErrors().containsKey("note"));
    }

    @Test
    void onlyApprovedLoanCanBeMarkedReturned() {
        Loan loan = pendingLoan(TODAY, TODAY);

        assertThrows(ConflictException.class, () -> service.markReturned(5L, admin));

        service.approve(5L, admin, null);
        LoanResponse response = service.markReturned(5L, admin);
        assertEquals(LoanStatus.RETURNED, response.status());
        assertEquals(LoanStatus.RETURNED, loan.getStatus());
        assertNull(response.adminNote());
    }

    private Loan pendingLoan(LocalDate start, LocalDate end) {
        Loan loan = new Loan(asset, borrower, start, end, PURPOSE, TODAY.atStartOfDay());
        ReflectionTestUtils.setField(loan, "id", 5L);
        when(loanRepository.findById(5L)).thenReturn(Optional.of(loan));
        return loan;
    }
}
