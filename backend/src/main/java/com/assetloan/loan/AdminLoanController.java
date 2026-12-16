package com.assetloan.loan;

import com.assetloan.loan.dto.ApprovalResponse;
import com.assetloan.loan.dto.DecisionRequest;
import com.assetloan.loan.dto.LoanResponse;
import com.assetloan.security.AuthUser;
import jakarta.validation.Valid;
import java.util.List;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/admin/loans")
@PreAuthorize("hasRole('ADMIN')")
public class AdminLoanController {

    private final LoanService loanService;

    public AdminLoanController(LoanService loanService) {
        this.loanService = loanService;
    }

    @GetMapping
    public List<LoanResponse> list() {
        return loanService.listAll();
    }

    @PostMapping("/{id}/approve")
    public ApprovalResponse approve(@PathVariable("id") Long id,
                                @Valid @RequestBody(required = false) DecisionRequest body,
                                @AuthenticationPrincipal AuthUser admin) {
        return loanService.approve(id, admin, body == null ? null : body.note());
    }

    @PostMapping("/{id}/reject")
    public LoanResponse reject(@PathVariable("id") Long id,
                               @Valid @RequestBody DecisionRequest body,
                               @AuthenticationPrincipal AuthUser admin) {
        return loanService.reject(id, admin, body.note());
    }

    @PostMapping("/{id}/return")
    public LoanResponse markReturned(@PathVariable("id") Long id, @AuthenticationPrincipal AuthUser admin) {
        return loanService.markReturned(id, admin);
    }
}
