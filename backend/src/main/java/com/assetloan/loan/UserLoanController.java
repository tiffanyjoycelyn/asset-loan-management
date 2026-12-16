package com.assetloan.loan;

import com.assetloan.loan.dto.LoanRequest;
import com.assetloan.loan.dto.LoanResponse;
import com.assetloan.security.AuthUser;
import jakarta.validation.Valid;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Endpoint milik user. Tidak ada parameter ID user sama sekali: data selalu diambil dari
 * user yang sedang login, sehingga tidak mungkin melihat / membuat data milik orang lain (IDOR).
 */
@RestController
@RequestMapping("/api/user/loans")
@PreAuthorize("hasRole('USER')")
public class UserLoanController {

    private final LoanService loanService;

    public UserLoanController(LoanService loanService) {
        this.loanService = loanService;
    }

    @GetMapping
    public List<LoanResponse> myLoans(@AuthenticationPrincipal AuthUser user) {
        return loanService.listMine(user);
    }

    @PostMapping
    public ResponseEntity<LoanResponse> create(@Valid @RequestBody LoanRequest request,
                                               @AuthenticationPrincipal AuthUser user) {
        return ResponseEntity.status(HttpStatus.CREATED).body(loanService.create(user, request));
    }
}
