package com.ahd.backend.carcontracts.branch;



import com.ahd.backend.carcontracts.company.model.Company;
import com.ahd.backend.carcontracts.company.repository.CompanyRepository;
import com.ahd.backend.carcontracts.exception.ResourceNotFoundException;
import com.ahd.backend.carcontracts.util.Helper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import java.util.List;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class BranchService {

    private final BranchRepository branchRepository;
    private final CompanyRepository companyRepository;
    private final Helper helper;

    public BranchResponseDTO createBranch(BranchRequestDTO dto) {
        // company users can only create branches for their own company (super admin -> 0 = any)
        long current = helper.getCurrentCompanyId();
        Long targetCompanyId = current == 0 ? dto.getCompanyId() : Long.valueOf(current);
        Company company = companyRepository.findById(targetCompanyId)
                .orElseThrow(() -> new ResourceNotFoundException("Company not found"));
        Branch branch = Branch.builder()
                .name(dto.getName())
                .address(dto.getAddress())
                .company(company)
                .build();
        branch = branchRepository.save(branch);
        return BranchResponseDTO.builder()
                .id(branch.getId())
                .name(branch.getName())
                .address(branch.getAddress())
                .companyId(company.getId())
                .build();
    }

    public List<BranchResponseDTO> getAllBranches() {
        long current = helper.getCurrentCompanyId();
        return branchRepository.findAll()
                .stream()
                .filter(b -> current == 0 || (b.getCompany() != null && b.getCompany().getId() == current))
                .map(branch -> BranchResponseDTO.builder()
                        .id(branch.getId())
                        .name(branch.getName())
                        .address(branch.getAddress())
                        .companyId(branch.getCompany().getId())
                        .build())
                .collect(Collectors.toList());
    }


}

