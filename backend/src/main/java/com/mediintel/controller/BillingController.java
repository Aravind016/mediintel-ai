package com.mediintel.controller;

import com.mediintel.dto.ApiResponse;
import com.mediintel.dto.PagedResponse;
import com.mediintel.dto.billing.*;
import com.mediintel.entity.BillPaymentStatus;
import com.mediintel.security.CustomUserDetails;
import com.mediintel.service.BillingService;
import com.mediintel.util.RequestUtils;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
public class BillingController {

    private final BillingService billingService;

    public BillingController(BillingService billingService) {
        this.billingService = billingService;
    }

    @GetMapping("/api/billing")
    @PreAuthorize("hasAnyRole('ADMIN','BILLING','PATIENT')")
    public ResponseEntity<ApiResponse<PagedResponse<BillDto>>> listBills(
            @RequestParam(required = false) Long patientId,
            @RequestParam(required = false) BillPaymentStatus status,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size,
            @AuthenticationPrincipal CustomUserDetails currentUser
    ) {
        Pageable pageable = PageRequest.of(Math.max(page, 0), Math.min(Math.max(size, 1), 100), Sort.by("id").descending());
        return ResponseEntity.ok(ApiResponse.ok(billingService.listBills(patientId, status, currentUser, pageable)));
    }

    @GetMapping("/api/billing/{id:\\d+}")
    @PreAuthorize("hasAnyRole('ADMIN','BILLING','PATIENT')")
    public ResponseEntity<ApiResponse<BillDto>> getBillById(
            @PathVariable Long id,
            @AuthenticationPrincipal CustomUserDetails currentUser
    ) {
        return ResponseEntity.ok(ApiResponse.ok(billingService.getBillById(id, currentUser)));
    }

    @PostMapping("/api/billing")
    @PreAuthorize("hasAnyRole('ADMIN','BILLING')")
    public ResponseEntity<ApiResponse<BillDto>> createBill(
            @Valid @RequestBody CreateBillRequest request,
            @AuthenticationPrincipal CustomUserDetails actor,
            HttpServletRequest httpRequest
    ) {
        BillDto created = billingService.createBill(request, actor, RequestUtils.extractClientIp(httpRequest));
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.ok("Bill generated successfully", created));
    }

    @PostMapping("/api/billing/{id:\\d+}/items")
    @PreAuthorize("hasAnyRole('ADMIN','BILLING')")
    public ResponseEntity<ApiResponse<BillDto>> addBillItem(
            @PathVariable Long id,
            @Valid @RequestBody CreateBillItemRequest request,
            @AuthenticationPrincipal CustomUserDetails actor,
            HttpServletRequest httpRequest
    ) {
        BillDto updated = billingService.addBillItem(id, request, actor, RequestUtils.extractClientIp(httpRequest));
        return ResponseEntity.ok(ApiResponse.ok("Bill item added successfully", updated));
    }

    @GetMapping("/api/billing/{id:\\d+}/invoice")
    @PreAuthorize("hasAnyRole('ADMIN','BILLING','PATIENT')")
    public ResponseEntity<byte[]> downloadInvoice(
            @PathVariable Long id,
            @AuthenticationPrincipal CustomUserDetails currentUser
    ) {
        BillDto bill = billingService.getBillById(id, currentUser);
        byte[] pdf = billingService.generateInvoicePdf(id, currentUser);
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"invoice-" + bill.billNumber() + ".pdf\"")
                .contentType(MediaType.APPLICATION_PDF)
                .body(pdf);
    }

    @PostMapping("/api/payments")
    @PreAuthorize("hasAnyRole('ADMIN','BILLING')")
    public ResponseEntity<ApiResponse<PaymentDto>> recordPayment(
            @Valid @RequestBody RecordPaymentRequest request,
            @AuthenticationPrincipal CustomUserDetails actor,
            HttpServletRequest httpRequest
    ) {
        PaymentDto payment = billingService.recordPayment(request, actor, RequestUtils.extractClientIp(httpRequest));
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.ok("Payment recorded successfully", payment));
    }

    @GetMapping("/api/payments/bill/{billId:\\d+}")
    @PreAuthorize("hasAnyRole('ADMIN','BILLING','PATIENT')")
    public ResponseEntity<ApiResponse<List<PaymentDto>>> getPaymentsForBill(
            @PathVariable Long billId,
            @AuthenticationPrincipal CustomUserDetails currentUser
    ) {
        return ResponseEntity.ok(ApiResponse.ok(billingService.getPaymentsForBill(billId, currentUser)));
    }
}
