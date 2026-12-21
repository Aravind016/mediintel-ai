package com.mediintel.service;

import com.lowagie.text.*;
import com.lowagie.text.pdf.PdfPCell;
import com.lowagie.text.pdf.PdfPTable;
import com.lowagie.text.pdf.PdfWriter;
import com.mediintel.dto.PagedResponse;
import com.mediintel.dto.billing.*;
import com.mediintel.entity.*;
import com.mediintel.exception.BadRequestException;
import com.mediintel.exception.ResourceNotFoundException;
import com.mediintel.repository.*;
import com.mediintel.security.CustomUserDetails;
import com.mediintel.util.RequestUtils;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.awt.Color;
import java.io.ByteArrayOutputStream;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.Year;
import java.util.ArrayList;
import java.util.List;

@Service
public class BillingService {

    private final BillRepository billRepository;
    private final BillItemRepository billItemRepository;
    private final PaymentRepository paymentRepository;
    private final PatientRepository patientRepository;
    private final AdmissionRepository admissionRepository;
    private final AppointmentRepository appointmentRepository;
    private final UserRepository userRepository;
    private final AuditService auditService;

    public BillingService(
            BillRepository billRepository,
            BillItemRepository billItemRepository,
            PaymentRepository paymentRepository,
            PatientRepository patientRepository,
            AdmissionRepository admissionRepository,
            AppointmentRepository appointmentRepository,
            UserRepository userRepository,
            AuditService auditService
    ) {
        this.billRepository = billRepository;
        this.billItemRepository = billItemRepository;
        this.paymentRepository = paymentRepository;
        this.patientRepository = patientRepository;
        this.admissionRepository = admissionRepository;
        this.appointmentRepository = appointmentRepository;
        this.userRepository = userRepository;
        this.auditService = auditService;
    }

    @Transactional
    public BillDto createBill(CreateBillRequest request, CustomUserDetails actor, String ipAddress) {
        Patient patient = patientRepository.findWithUserById(request.patientId())
                .orElseThrow(() -> new ResourceNotFoundException("Patient not found with id: " + request.patientId()));
        Admission admission = request.admissionId() != null
                ? admissionRepository.findById(request.admissionId())
                        .orElseThrow(() -> new ResourceNotFoundException("Admission not found with id: " + request.admissionId()))
                : null;
        Appointment appointment = request.appointmentId() != null
                ? appointmentRepository.findById(request.appointmentId())
                        .orElseThrow(() -> new ResourceNotFoundException("Appointment not found with id: " + request.appointmentId()))
                : null;
        User generator = userRepository.findById(actor.getUserId()).orElse(null);

        BigDecimal tax = request.taxAmount() != null ? request.taxAmount() : BigDecimal.ZERO;
        BigDecimal discount = request.discountAmount() != null ? request.discountAmount() : BigDecimal.ZERO;

        Bill bill = new Bill();
        bill.setBillNumber(generateUniqueBillNumber());
        bill.setPatient(patient);
        bill.setAdmission(admission);
        bill.setAppointment(appointment);
        bill.setGeneratedByUser(generator);
        bill.setBillDate(LocalDate.now());
        bill.setDueDate(request.dueDate() != null ? request.dueDate() : LocalDate.now().plusDays(7));
        bill.setTaxAmount(tax);
        bill.setDiscountAmount(discount);
        bill.setPaidAmount(BigDecimal.ZERO);
        bill.setPaymentStatus(BillPaymentStatus.PENDING);
        bill.setNotes(RequestUtils.trimToNull(request.notes()));
        Bill savedBill = billRepository.save(bill);

        BigDecimal subtotal = BigDecimal.ZERO;
        List<BillItemDto> itemDtos = new ArrayList<>();
        for (CreateBillItemRequest itemReq : request.items()) {
            BigDecimal lineTotal = itemReq.unitPrice().multiply(BigDecimal.valueOf(itemReq.quantity()));
            subtotal = subtotal.add(lineTotal);

            BillItem item = new BillItem();
            item.setBill(savedBill);
            item.setItemType(itemReq.itemType());
            item.setDescription(itemReq.description().trim());
            item.setQuantity(itemReq.quantity());
            item.setUnitPrice(itemReq.unitPrice());
            item.setLineTotal(lineTotal);
            itemDtos.add(BillItemDto.from(billItemRepository.save(item)));
        }

        BigDecimal total = subtotal.add(tax).subtract(discount);
        if (total.compareTo(BigDecimal.ZERO) < 0) {
            throw new BadRequestException("Discount cannot exceed subtotal plus tax");
        }
        savedBill.setSubtotal(subtotal);
        savedBill.setTotalAmount(total);
        savedBill = billRepository.save(savedBill);

        auditService.log(
                actor.getUserId(),
                actor.getUsername(),
                actor.getRole().name(),
                "CREATE_BILL",
                "BILL",
                String.valueOf(savedBill.getId()),
                "Generated bill " + savedBill.getBillNumber() + " total=" + savedBill.getTotalAmount(),
                ipAddress
        );
        return BillDto.from(savedBill, itemDtos);
    }

    @Transactional
    public BillDto addBillItem(Long billId, CreateBillItemRequest request, CustomUserDetails actor, String ipAddress) {
        Bill bill = billRepository.findByIdForUpdate(billId)
                .orElseThrow(() -> new ResourceNotFoundException("Bill not found with id: " + billId));
        if (bill.getPaymentStatus() == BillPaymentStatus.CANCELLED) {
            throw new BadRequestException("Cannot add items to a cancelled bill");
        }

        BigDecimal lineTotal = request.unitPrice().multiply(BigDecimal.valueOf(request.quantity()));
        BillItem item = new BillItem();
        item.setBill(bill);
        item.setItemType(request.itemType());
        item.setDescription(request.description().trim());
        item.setQuantity(request.quantity());
        item.setUnitPrice(request.unitPrice());
        item.setLineTotal(lineTotal);
        billItemRepository.save(item);

        BigDecimal newSubtotal = bill.getSubtotal().add(lineTotal);
        BigDecimal newTotal = newSubtotal.add(bill.getTaxAmount()).subtract(bill.getDiscountAmount()).max(BigDecimal.ZERO);
        bill.setSubtotal(newSubtotal);
        bill.setTotalAmount(newTotal);
        refreshBillPaymentStatus(bill);
        Bill saved = billRepository.save(bill);

        auditService.log(
                actor.getUserId(),
                actor.getUsername(),
                actor.getRole().name(),
                "ADD_BILL_ITEM",
                "BILL",
                String.valueOf(saved.getId()),
                "Added item to " + saved.getBillNumber() + ", new total=" + saved.getTotalAmount(),
                ipAddress
        );
        return getBillWithItems(saved);
    }

    @Transactional(readOnly = true)
    public PagedResponse<BillDto> listBills(
            Long patientId,
            BillPaymentStatus status,
            CustomUserDetails actor,
            Pageable pageable
    ) {
        Long scopedPatientId = patientId;
        if (actor.getRole() == Role.PATIENT) {
            Patient own = patientRepository.findByUserId(actor.getUserId())
                    .orElseThrow(() -> new ResourceNotFoundException("Patient profile not found"));
            scopedPatientId = own.getId();
        }
        Page<BillDto> page = billRepository.searchBills(scopedPatientId, status, pageable)
                .map(this::getBillWithItems);
        return PagedResponse.from(page);
    }

    @Transactional(readOnly = true)
    public BillDto getBillById(Long billId, CustomUserDetails actor) {
        Bill bill = billRepository.findWithDetailsById(billId)
                .orElseThrow(() -> new ResourceNotFoundException("Bill not found with id: " + billId));
        enforceBillReadAccess(bill, actor);
        return getBillWithItems(bill);
    }

    @Transactional
    public PaymentDto recordPayment(RecordPaymentRequest request, CustomUserDetails actor, String ipAddress) {
        Bill bill = billRepository.findByIdForUpdate(request.billId())
                .orElseThrow(() -> new ResourceNotFoundException("Bill not found with id: " + request.billId()));
        if (bill.getPaymentStatus() == BillPaymentStatus.CANCELLED) {
            throw new BadRequestException("Cannot record payment for a cancelled bill");
        }

        PaymentStatus payStatus = request.status() != null ? request.status() : PaymentStatus.PAID;
        if (payStatus == PaymentStatus.PAID) {
            BigDecimal remaining = bill.getTotalAmount().subtract(bill.getPaidAmount());
            if (request.amount().compareTo(remaining) > 0) {
                throw new BadRequestException("Payment amount (" + request.amount()
                        + ") exceeds remaining bill balance (" + remaining + ")");
            }
            bill.setPaidAmount(bill.getPaidAmount().add(request.amount()));
            refreshBillPaymentStatus(bill);
            billRepository.save(bill);
        } else if (payStatus == PaymentStatus.FAILED && bill.getPaidAmount().compareTo(BigDecimal.ZERO) == 0) {
            bill.setPaymentStatus(BillPaymentStatus.FAILED);
            billRepository.save(bill);
        }

        User receiver = userRepository.findById(actor.getUserId()).orElse(null);

        Payment payment = new Payment();
        payment.setPaymentReference(generateUniquePaymentReference());
        payment.setBill(bill);
        payment.setPatient(bill.getPatient());
        payment.setReceivedByUser(receiver);
        payment.setAmount(request.amount());
        payment.setPaymentMethod(request.paymentMethod());
        payment.setStatus(payStatus);
        payment.setPaymentDate(LocalDateTime.now());
        payment.setTransactionNotes(RequestUtils.trimToNull(request.transactionNotes()));
        Payment saved = paymentRepository.save(payment);

        auditService.log(
                actor.getUserId(),
                actor.getUsername(),
                actor.getRole().name(),
                "RECORD_PAYMENT",
                "PAYMENT",
                String.valueOf(saved.getId()),
                "Payment " + saved.getPaymentReference() + " (" + payStatus + ") amount=" + saved.getAmount() + " for " + bill.getBillNumber(),
                ipAddress
        );
        return PaymentDto.from(saved);
    }

    @Transactional(readOnly = true)
    public List<PaymentDto> getPaymentsForBill(Long billId, CustomUserDetails actor) {
        Bill bill = billRepository.findWithDetailsById(billId)
                .orElseThrow(() -> new ResourceNotFoundException("Bill not found with id: " + billId));
        enforceBillReadAccess(bill, actor);
        return paymentRepository.findByBillIdOrderByPaymentDateDesc(billId).stream()
                .map(PaymentDto::from)
                .toList();
    }

    @Transactional(readOnly = true)
    public byte[] generateInvoicePdf(Long billId, CustomUserDetails actor) {
        Bill bill = billRepository.findWithDetailsById(billId)
                .orElseThrow(() -> new ResourceNotFoundException("Bill not found with id: " + billId));
        enforceBillReadAccess(bill, actor);
        List<BillItem> items = billItemRepository.findByBillIdOrderByIdAsc(bill.getId());

        try (ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            Document doc = new Document(PageSize.A4, 36, 36, 36, 36);
            PdfWriter.getInstance(doc, out);
            doc.open();

            Font titleFont = new Font(Font.HELVETICA, 18, Font.BOLD, new Color(15, 23, 42));
            Font subFont = new Font(Font.HELVETICA, 10, Font.NORMAL, new Color(71, 85, 105));
            Font boldFont = new Font(Font.HELVETICA, 10, Font.BOLD, Color.BLACK);

            Paragraph header = new Paragraph("MediIntel Multispecialty Hospital — Official Invoice", titleFont);
            header.setSpacingAfter(6);
            doc.add(header);

            doc.add(new Paragraph("Bill Number: " + bill.getBillNumber()
                    + "   |   Bill Date: " + bill.getBillDate()
                    + "   |   Status: " + bill.getPaymentStatus(), subFont));
            doc.add(new Paragraph("Patient: " + bill.getPatient().getUser().getFullName()
                    + " (" + bill.getPatient().getPatientCode() + ")", subFont));
            doc.add(Chunk.NEWLINE);

            PdfPTable table = new PdfPTable(5);
            table.setWidthPercentage(100);
            table.setWidths(new float[]{2f, 4f, 1.2f, 1.8f, 2f});

            for (String col : new String[]{"Type", "Description", "Qty", "Unit Price", "Line Total"}) {
                PdfPCell cell = new PdfPCell(new Phrase(col, boldFont));
                cell.setBackgroundColor(new Color(241, 245, 249));
                cell.setPadding(6);
                table.addCell(cell);
            }

            for (BillItem item : items) {
                table.addCell(new PdfPCell(new Phrase(item.getItemType().name(), subFont)));
                table.addCell(new PdfPCell(new Phrase(item.getDescription(), subFont)));
                table.addCell(new PdfPCell(new Phrase(String.valueOf(item.getQuantity()), subFont)));
                table.addCell(new PdfPCell(new Phrase(item.getUnitPrice().toPlainString(), subFont)));
                table.addCell(new PdfPCell(new Phrase(item.getLineTotal().toPlainString(), subFont)));
            }
            doc.add(table);
            doc.add(Chunk.NEWLINE);

            BigDecimal balance = bill.getTotalAmount().subtract(bill.getPaidAmount()).max(BigDecimal.ZERO);
            doc.add(new Paragraph("Subtotal: " + bill.getSubtotal().toPlainString(), subFont));
            doc.add(new Paragraph("Tax: " + bill.getTaxAmount().toPlainString()
                    + "   |   Discount: " + bill.getDiscountAmount().toPlainString(), subFont));
            doc.add(new Paragraph("Total Amount: " + bill.getTotalAmount().toPlainString(), boldFont));
            doc.add(new Paragraph("Paid Amount: " + bill.getPaidAmount().toPlainString()
                    + "   |   Balance Due: " + balance.toPlainString(), boldFont));

            doc.close();
            return out.toByteArray();
        } catch (Exception ex) {
            throw new IllegalStateException("Failed to generate invoice PDF", ex);
        }
    }

    private BillDto getBillWithItems(Bill bill) {
        List<BillItemDto> items = billItemRepository.findByBillIdOrderByIdAsc(bill.getId())
                .stream().map(BillItemDto::from).toList();
        return BillDto.from(bill, items);
    }

    private void refreshBillPaymentStatus(Bill bill) {
        if (bill.getPaidAmount().compareTo(bill.getTotalAmount()) >= 0 && bill.getTotalAmount().compareTo(BigDecimal.ZERO) > 0) {
            bill.setPaymentStatus(BillPaymentStatus.PAID);
        } else if (bill.getPaidAmount().compareTo(BigDecimal.ZERO) > 0) {
            bill.setPaymentStatus(BillPaymentStatus.PARTIAL);
        } else {
            bill.setPaymentStatus(BillPaymentStatus.PENDING);
        }
    }

    private void enforceBillReadAccess(Bill bill, CustomUserDetails actor) {
        if (actor.getRole() == Role.PATIENT
                && !bill.getPatient().getUser().getId().equals(actor.getUserId())) {
            throw new AccessDeniedException("Patients can only view their own bills and invoices");
        }
    }

    private String generateUniqueBillNumber() {
        long seq = billRepository.count() + 1;
        String year = String.valueOf(Year.now().getValue());
        String candidate;
        do {
            candidate = String.format("BILL-%s-%04d", year, seq);
            seq++;
        } while (billRepository.existsByBillNumber(candidate));
        return candidate;
    }

    private String generateUniquePaymentReference() {
        long seq = paymentRepository.count() + 1;
        String year = String.valueOf(Year.now().getValue());
        String candidate;
        do {
            candidate = String.format("PAY-%s-%04d", year, seq);
            seq++;
        } while (paymentRepository.existsByPaymentReference(candidate));
        return candidate;
    }
}
