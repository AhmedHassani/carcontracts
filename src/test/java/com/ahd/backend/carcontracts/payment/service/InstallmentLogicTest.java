package com.ahd.backend.carcontracts.payment.service;

import com.ahd.backend.carcontracts.contract.repository.ContractsRepository;
import com.ahd.backend.carcontracts.exception.BadRequestException;
import com.ahd.backend.carcontracts.notification.service.MessageService;
import com.ahd.backend.carcontracts.notification.service.NotificationSender;
import com.ahd.backend.carcontracts.payment.dto.PaymentDateRequest;
import com.ahd.backend.carcontracts.payment.enums.InstallmentStatus;
import com.ahd.backend.carcontracts.payment.model.Installment;
import com.ahd.backend.carcontracts.payment.model.PaymentPlan;
import com.ahd.backend.carcontracts.payment.repository.InstallmentRepository;
import com.ahd.backend.carcontracts.payment.repository.PaymentPlanRepository;
import com.ahd.backend.carcontracts.util.Helper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

class InstallmentLogicTest {

    InstallmentRepository installments = mock(InstallmentRepository.class);
    PaymentPlanRepository plans = mock(PaymentPlanRepository.class);
    Helper helper = mock(Helper.class);
    PaymentPlanService service;
    PaymentPlan plan;
    Installment inst;

    @BeforeEach
    void setUp() {
        service = new PaymentPlanService(helper, mock(ContractsRepository.class),
                mock(NotificationSender.class), mock(MessageService.class));
        ReflectionTestUtils.setField(service, "installmentRepository", installments);
        ReflectionTestUtils.setField(service, "paymentPlanRepository", plans);
        when(helper.getCurrentCompanyId()).thenReturn(5L);

        plan = PaymentPlan.builder().id(1L).totalAmount(new BigDecimal("1500"))
                .remainingAmount(new BigDecimal("1000")).build();
        inst = Installment.builder().id(7L).installmentNumber(1).paymentPlan(plan)
                .amount(new BigDecimal("500")).status(InstallmentStatus.PENDING)
                .dueDate(LocalDate.now().minusDays(3)).build();
        when(installments.findByIdAndCompanyId(7L, 5L)).thenReturn(Optional.of(inst));
        when(plans.findById(1L)).thenReturn(Optional.of(plan));
        when(installments.findByPaymentPlanIdAndCompanyId(1L, 5L)).thenReturn(List.of(inst));
    }

    @Test
    void overpayingAFreshInstallmentIsRejected() {
        assertThrows(BadRequestException.class,
                () -> service.updateInstallmentStatus(7L, new BigDecimal("600")));
        assertEquals(InstallmentStatus.PENDING, inst.getStatus());
        verify(installments, never()).save(any());
    }

    @Test
    void exactPaymentMarksPaid() {
        service.updateInstallmentStatus(7L, new BigDecimal("500"));
        assertEquals(InstallmentStatus.PAID, inst.getStatus());
        assertEquals(0, inst.getRemainingAmount().compareTo(BigDecimal.ZERO));
    }

    @Test
    void partialThenOverpayRejected() {
        service.updateInstallmentStatus(7L, new BigDecimal("200"));
        assertEquals(InstallmentStatus.PARTIALLY_PAID, inst.getStatus());
        assertThrows(BadRequestException.class,
                () -> service.updateInstallmentStatus(7L, new BigDecimal("301")));
    }

    @Test
    void postponingToTheFutureIsNotOverdue() {
        service.updatePInstallmentDate(PaymentDateRequest.builder()
                .installmentId(7L).dueDate(LocalDate.now().plusDays(10)).note("n").build());
        assertEquals(InstallmentStatus.PENDING, inst.getStatus());
    }

    @Test
    void postponingToThePastIsOverdueAndPartialStaysPartial() {
        service.updatePInstallmentDate(PaymentDateRequest.builder()
                .installmentId(7L).dueDate(LocalDate.now().minusDays(1)).build());
        assertEquals(InstallmentStatus.OVERDUE, inst.getStatus());

        inst.setStatus(InstallmentStatus.PARTIALLY_PAID);
        service.updatePInstallmentDate(PaymentDateRequest.builder()
                .installmentId(7L).dueDate(LocalDate.now().plusDays(5)).build());
        assertEquals(InstallmentStatus.PARTIALLY_PAID, inst.getStatus());
    }
}
