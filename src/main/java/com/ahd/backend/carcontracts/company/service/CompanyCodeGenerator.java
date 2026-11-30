package com.ahd.backend.carcontracts.company.service;

import com.ahd.backend.carcontracts.company.repository.CompanyRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.concurrent.locks.Lock;
import java.util.concurrent.locks.ReentrantLock;

@Service
@RequiredArgsConstructor
public class CompanyCodeGenerator {
    
    private final CompanyRepository companyRepository;
    private final Lock lock = new ReentrantLock();
    
    /**
     * Next free 3-digit company code. The old version took MAX(code) as a string and skipped deleted
     * companies, so it could hand out a code that already exists, and after "999" it returned "1000"
     * forever. Contract numbers are built from exactly 3 digits, so codes stay in 001..999: the next
     * number after the highest, otherwise the first unused one.
     */
    public String generateNextCode() {
        lock.lock();
        try {
            java.util.Set<Integer> used = new java.util.HashSet<>();
            for (String c : companyRepository.findAllCodesIncludingDeleted()) {
                if (c != null && c.trim().matches("\\d{1,3}")) used.add(Integer.parseInt(c.trim()));
            }
            int max = used.stream().mapToInt(Integer::intValue).max().orElse(0);
            int next = max + 1;
            if (next > 999) {
                next = 0;
                for (int i = 1; i <= 999; i++) {
                    if (!used.contains(i)) { next = i; break; }
                }
                if (next == 0) {
                    throw new com.ahd.backend.carcontracts.exception.BadRequestException(
                            "لا توجد رموز شركات متاحة (001-999)");
                }
            }
            return String.format("%03d", next);
        } finally {
            lock.unlock();
        }
    }
}