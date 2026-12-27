package com.ahd.backend.carcontracts.contract.mapper;

import com.ahd.backend.carcontracts.car.model.Car;
import com.ahd.backend.carcontracts.contract.dto.ContractPaymentsResponse;
import com.ahd.backend.carcontracts.contract.dto.ContractRequest;
import com.ahd.backend.carcontracts.contract.dto.ContractResponse;
import com.ahd.backend.carcontracts.contract.model.Contracts;
import com.ahd.backend.carcontracts.payment.model.PaymentPlan;
import com.ahd.backend.carcontracts.util.MoneyWords;
import com.ahd.backend.carcontracts.person.model.Person;
import java.time.LocalDate;
import java.math.BigDecimal;
import java.util.Optional;

public final class ContractMapper {

    private ContractMapper() { }

    public static ContractResponse toDetails(Contracts c) {
        return toDetails(c, null);
    }

    /** @param currency the owning company's currency, used for the printable amounts */
    public static ContractResponse toDetails(
            Contracts c,
            com.ahd.backend.carcontracts.company.enums.PaymentCompanyType currency) {
        if (c == null) return null;

        ContractResponse dto = new ContractResponse();
        dto.setId(c.getId());
        dto.setContractDate(c.getContractDate());
        dto.setSeller(toPersonDTO(c.getSeller()));
        dto.setBuyer(toPersonDTO(c.getBuyer()));
        dto.setGuarantor(toPersonDTO(c.getGuarantor()));
        dto.setPossessor(toPersonDTO(c.getPossessor()));  // ADD THIS LINE
        dto.setCar(toCarDTO(c.getCar()));
        dto.setPaymentPlan(toPaymentPlanDTO(c.getPaymentPlan(), currency));
        dto.setTemplateId(c.getTemplateId());
        dto.setContractNumber(c.getContractNumber());  // ADD THIS LINE
        dto.setOnus(c.isOnus());
        dto.setDescription(c.getDescription());
        return dto;
    }

    public static Contracts fromRequest(ContractRequest req,
                                        Person seller,
                                        Person buyer,
                                        Person guarantor,
                                        String description,
                                        Person possessor,  // ADD THIS PARAMETER
                                        Car car,
                                        PaymentPlan plan) {

        Contracts c = new Contracts();
        c.setContractDate(req.getContractDate());
        c.setSeller(seller);
        c.setBuyer(buyer);
        c.setGuarantor(guarantor);
        c.setPossessor(possessor);  // ADD THIS LINE
        c.setCar(car);
        c.setPaymentPlan(plan);
        c.setDescription(description);
        return c;
    }

    private static ContractResponse.PersonDTO toPersonDTO(Person p) {
        if (p == null) return null;

        ContractResponse.PersonDTO dto = new ContractResponse.PersonDTO();
        
        dto.setId(p.getId());
        dto.setCompanyId(p.getCompanyId());
        
        dto.setFirstName(p.getFirstName());
        dto.setFatherName(p.getFatherName());
        dto.setGrandfatherName(p.getGrandfatherName());
        dto.setFourthName(p.getFourthName());
        dto.setSurname(p.getSurname());
        
        // CORRECTED: Fixed the duplicate first name issue
        dto.setFullName(p.getFirstName() + " " + p.getFatherName() + " " + p.getGrandfatherName());
        // the whole name, skipping any part that was left empty
        dto.setFullNameComplete(java.util.stream.Stream
                .of(p.getFirstName(), p.getFatherName(), p.getGrandfatherName(),
                        p.getFourthName(), p.getSurname())
                .filter(part -> part != null && !part.isBlank())
                .map(String::trim)
                .collect(java.util.stream.Collectors.joining(" ")));
        
        dto.setPhone(p.getPhoneNumber());
        
        dto.setNationalId(p.getNationalId());
        dto.setResidenceCardNo(p.getResidenceCardNo());
        
        dto.setResidence(p.getResidence());
        dto.setDistrict(p.getDistrict());
        dto.setAlley(p.getAlley());
        dto.setHouseNo(p.getHouseNo());
        
        dto.setIssuingAuthority(p.getIssuingAuthority());
        dto.setInfoOffice(p.getInfoOffice());
        
        return dto;
    }

    private static ContractResponse.CarDTO toCarDTO(Car car) {
        if (car == null) return null;

        ContractResponse.CarDTO dto = new ContractResponse.CarDTO();
        
        dto.setId(car.getId());
        dto.setName(car.getName());
        dto.setModel(car.getModel());
        dto.setPlateNumber(car.getPlateNumber());
        dto.setColor(car.getColor());
        dto.setInitPrice(car.getInitPrice());
        dto.setChassisNumber(car.getChassisNumber());
        dto.setType(car.getType());
        dto.setKilometers(car.getKilometers());
        dto.setCylinderCount(car.getCylinderCount());
        dto.setPassengerCount(car.getPassengerCount());
        dto.setEngineType(car.getEngineType());
        dto.setOrigin(car.getOrigin());
        dto.setWalletNumber(car.getWalletNumber());
        dto.setTypeOfCarPlate(car.getTypeOfCarPlate());
        dto.setStatus(car.getStatus());
        dto.setDescription(car.getDescription());
        dto.setCreatedAt(car.getCreatedAt());
        dto.setInspectionDate(car.getInspectionDate());
        dto.setAnnualContractDate(car.getAnnualContractDate());
        dto.setAnnualContractNumber(car.getAnnualContractNumber());
        
        return dto;
    }

    private static ContractResponse.PaymentPlanDTO toPaymentPlanDTO(PaymentPlan paymentPlan) {
        return toPaymentPlanDTO(paymentPlan, null);
    }

    private static ContractResponse.PaymentPlanDTO toPaymentPlanDTO(
            PaymentPlan paymentPlan,
            com.ahd.backend.carcontracts.company.enums.PaymentCompanyType currency) {
        if (paymentPlan == null) return null;

        ContractResponse.PaymentPlanDTO dto = new ContractResponse.PaymentPlanDTO();
        dto.setId(paymentPlan.getId());
        dto.setStatus(paymentPlan.getStatus());
        dto.setPaymentType(paymentPlan.getPaymentType());
        
        BigDecimal total = paymentPlan.getTotalAmount() != null ? paymentPlan.getTotalAmount() : BigDecimal.ZERO;
        BigDecimal remaining = paymentPlan.getRemainingAmount() != null ? paymentPlan.getRemainingAmount() : BigDecimal.ZERO;
        BigDecimal paid = total.subtract(remaining);
        
        if (paid.compareTo(BigDecimal.ZERO) < 0) {
            paid = paid.multiply(BigDecimal.valueOf(-1L));
        }
        
        dto.setRemainingAmount(paymentPlan.getRemainingAmount());
        dto.setTotalAmount(paymentPlan.getTotalAmount());
        dto.setPaidAmount(paid);

        // printable forms: "15,000,000 د.ع" and "خمسة عشر مليون دينار عراقي فقط"
        dto.setCurrencySymbol(MoneyWords.symbol(currency));
        dto.setTotalAmountFormatted(MoneyWords.formatted(total, currency));
        dto.setPaidAmountFormatted(MoneyWords.formatted(paid, currency));
        dto.setRemainingAmountFormatted(MoneyWords.formatted(remaining, currency));
        dto.setTotalAmountWords(MoneyWords.inWords(total, currency));
        dto.setPaidAmountWords(MoneyWords.inWords(paid, currency));
        dto.setRemainingAmountWords(MoneyWords.inWords(remaining, currency));
        
        return dto;
    }

    public static ContractPaymentsResponse toPayments(Contracts contract) {
        ContractPaymentsResponse dto = new ContractPaymentsResponse();
        dto.setContractId(contract.getId());
        
        String customerName = Optional.ofNullable(contract.getBuyer())
                .map(buyer -> 
                    Optional.ofNullable(buyer.getFirstName()).orElse("") + " " +
                    Optional.ofNullable(buyer.getFatherName()).orElse("") + " " +
                    Optional.ofNullable(buyer.getGrandfatherName()).orElse("") + " " +
                    Optional.ofNullable(buyer.getFourthName()).orElse("")
                ).orElse("").trim();

        dto.setContractNumber(contract.getContractNumber());  
        dto.setCustomerName(customerName);
        dto.setCarName(Optional.ofNullable(contract.getCar())
                .map(Car::getName)
                .orElse(null));
        
        Optional.ofNullable(contract.getPaymentPlan()).ifPresent(plan -> {
            dto.setTotalAmount(plan.getTotalAmount());
            dto.setPaymentPlanCreationDate(plan.getCreatedAt().toLocalDate());
            dto.setDownPayment(plan.getDownPayment());
            dto.setRemainingAmount(plan.getRemainingAmount());
            dto.setStatus(Optional.ofNullable(plan.getStatus()).map(Enum::name).orElse(null));
            dto.setPaymentType(Optional.ofNullable(plan.getPaymentType()).map(Enum::name).orElse(null));
            dto.setInstallments(plan.getInstallments());
        });
        
        return dto;
    }
}