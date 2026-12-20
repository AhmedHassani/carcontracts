package com.ahd.backend.carcontracts.template.service;


import com.ahd.backend.carcontracts.r2.R2FileStorageService;
import com.ahd.backend.carcontracts.audit.Auditable;
import com.ahd.backend.carcontracts.company.model.Company;
import com.ahd.backend.carcontracts.company.repository.CompanyRepository;
import com.ahd.backend.carcontracts.exception.BadRequestException;
import com.ahd.backend.carcontracts.exception.ResourceNotFoundException;
import com.ahd.backend.carcontracts.template.model.TemplateField;
import com.ahd.backend.carcontracts.template.dto.TemplateDTO;
import com.ahd.backend.carcontracts.template.dto.TemplateListDTO;
import com.ahd.backend.carcontracts.template.mapper.TemplateFieldMapper;
import com.ahd.backend.carcontracts.template.mapper.TemplateMapper;
import com.ahd.backend.carcontracts.template.model.Template;
import com.ahd.backend.carcontracts.template.repository.TemplateRepository;
import com.ahd.backend.carcontracts.util.Helper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.time.Instant;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;
@Service
@RequiredArgsConstructor
public class TemplateService {

    private final TemplateRepository templateRepository;
    private final CompanyRepository companyRepository;
    private final Helper helper;
    private final R2FileStorageService r2FileStorageService;
    private final com.ahd.backend.carcontracts.r2.R2UrlService r2UrlService;

//    @Transactional
//    public TemplateDTO saveTemplate(TemplateDTO dto) {
//        long companyId = helper.getCurrentCompanyId();
//        Company company = companyRepository.findById(companyId)
//                .orElseThrow(() -> new RuntimeException("Company not found"));
//
//        Template entity = TemplateMapper.toEntity(dto, company);
//        Template saved = templateRepository.save(entity);
//        return TemplateMapper.toDTO(saved);
//    }

    @Transactional(readOnly = true)
    public TemplateDTO getTemplate(Long id) {
        // a super admin can open any company's template (their own company scope is 0)
        if (isSuperAdmin()) {
            return TemplateMapper.toDTO(templateRepository.findById(id)
                    .orElseThrow(() -> new ResourceNotFoundException("Template not found: " + id)));
        }
        long companyId = helper.getCurrentCompanyId();
        Template template = templateRepository.findByIdAndCompanyId(id, companyId)
                .orElseThrow(() -> new ResourceNotFoundException("Template not found: " + id));
        return TemplateMapper.toDTO(template);
    }

    /** Super admin: every template in the system, grouped by company by the query's ordering. */
    @Transactional(readOnly = true)
    public List<com.ahd.backend.carcontracts.template.dto.TemplateAdminListDTO> getAllTemplates() {
        requireSuperAdmin();
        return templateRepository.findAllForAdmin();
    }

    /**
     * Super admin only: the templates of any company, so a design can be picked and copied.
     * The normal listing is scoped to the caller's own company, which for a super admin is 0.
     */
    @Transactional(readOnly = true)
    public List<TemplateListDTO> getTemplatesOfCompany(Long companyId) {
        requireSuperAdmin();
        companyRepository.findById(companyId)
                .orElseThrow(() -> new ResourceNotFoundException("Company not found: " + companyId));
        return templateRepository.findSummariesByCompanyId(companyId);
    }

    /**
     * Super admin only: copies a template, with all of its fields, to another company. The source
     * is left untouched and the copy is a new template owned by the target company.
     */
    @Transactional
    @Auditable(operation = "نسخ قالب الى شركة اخرى", captureArgs = true, captureResult = true)
    public TemplateDTO copyTemplateToCompany(Long templateId, Long targetCompanyId, String newName) {
        requireSuperAdmin();
        Template source = templateRepository.findById(templateId)
                .orElseThrow(() -> new ResourceNotFoundException("Template not found: " + templateId));
        Company target = companyRepository.findById(targetCompanyId)
                .orElseThrow(() -> new ResourceNotFoundException("Company not found: " + targetCompanyId));

        if (source.getCompany() != null && source.getCompany().getId().equals(targetCompanyId)) {
            throw new BadRequestException("القالب موجود في نفس الشركة");
        }

        Template copy = Template.builder()
                .name(newName != null && !newName.isBlank() ? newName.trim() : source.getName())
                .company(target)
                .fields(new ArrayList<>())
                .build();

        if (source.getFields() != null) {
            for (TemplateField f : source.getFields()) {
                TemplateField c = new TemplateField();
                c.setLabel(f.getLabel());
                c.setFieldId(f.getFieldId());
                c.setX(f.getX());
                c.setY(f.getY());
                c.setWidth(f.getWidth());
                c.setHeight(f.getHeight());
                c.setValue(f.getValue());
                c.setKind(f.getKind());
                // give the copy its own picture file, so changing or removing one company's
                // image can never affect the other's
                String copiedSrc = copyStoredImage(f.getSrc());
                c.setSrc(copiedSrc != null ? copiedSrc : f.getSrc());
                if (copiedSrc != null && copiedSrc.equals(f.getValue())) {
                    c.setValue(copiedSrc);
                } else if (isStoredImage(f.getValue())) {
                    String copiedValue = copyStoredImage(f.getValue());
                    if (copiedValue != null) c.setValue(copiedValue);
                }
                c.setStyleFontSize(f.getStyleFontSize());
                c.setStyleColor(f.getStyleColor());
                c.setZIndex(f.getZIndex());
                c.setShapeType(f.getShapeType());
                c.setFillColor(f.getFillColor());
                c.setStrokeColor(f.getStrokeColor());
                c.setStrokeWidth(f.getStrokeWidth());
                c.setFontFamily(f.getFontFamily());
                c.setFillOpacity(f.getFillOpacity());
                c.setTemplate(copy); // new row; the id is left unset so nothing is overwritten
                copy.getFields().add(c);
            }
        }
        return TemplateMapper.toDTO(templateRepository.save(copy));
    }

    /** True when the text is a link to a file we store (rather than text or a data URI). */
    private boolean isStoredImage(String value) {
        return value != null && value.startsWith("http");
    }

    /**
     * Duplicates a template picture and returns the new public URL, or null when there is nothing
     * to copy or the copy failed (the caller then keeps the original link, which still works).
     */
    private String copyStoredImage(String url) {
        if (!isStoredImage(url)) return null;
        String newKey = r2FileStorageService.copy(url);
        return newKey == null ? null : r2UrlService.getImageUrl(newKey);
    }

    private boolean isSuperAdmin() {
        var auth = org.springframework.security.core.context.SecurityContextHolder
                .getContext().getAuthentication();
        return auth != null && auth.getAuthorities().stream()
                .anyMatch(a -> "ROLE_SUPER_ADMIN".equals(a.getAuthority()));
    }

    /** Seeing or copying across companies is a platform-level action. */
    private void requireSuperAdmin() {
        if (!isSuperAdmin()) {
            throw new org.springframework.security.access.AccessDeniedException("SUPER_ADMIN only");
        }
    }

    @Transactional(readOnly = true)
    public List<TemplateListDTO> getTemplatesByCompany() {
        long companyId = helper.getCurrentCompanyId();
        return templateRepository.findSummariesByCompanyId(companyId);
    }


    // TemplateService.java (مقتطفات مهمة)
    @Transactional
    @Auditable(operation = "تحديث قالب", captureArgs = true, captureResult = true)
    public TemplateDTO updateTemplate(Long id, TemplateDTO dto) {
        System.out.println("start");
        long companyId = helper.getCurrentCompanyId();
        Template template = templateRepository.findByIdAndCompanyId(id, companyId)
                .orElseThrow(() -> new RuntimeException("Template not found"));

        Company company = companyRepository.findById(companyId)
                .orElseThrow(() -> new RuntimeException("Company not found"));
        //template.setUpdatedAt(LocalDateTime.now());
        template.setName(dto.getName());
     //   template.setImageKey(dto.getImageKey());
        template.setCompany(company);

        if (template.getFields() == null) {
            template.setFields(new ArrayList<>()); // <= مهم
        } else {
            template.getFields().clear();
        }

        if (dto.getFields() != null) {
            var fields = dto.getFields().stream()
                    .map(TemplateFieldMapper::toEntity)
                    .peek(f -> f.setTemplate(template))
                    .toList();
            template.getFields().addAll(fields);
        }
        System.out.println("start2");

        return TemplateMapper.toDTO(templateRepository.save(template));
    }

    @Transactional
    @Auditable(operation = "حفظ قالب", captureArgs = true, captureResult = true)
    public TemplateDTO saveTemplate(TemplateDTO dto) {
        long companyId = helper.getCurrentCompanyId();
        Company company = companyRepository.findById(companyId)
                .orElseThrow(() -> new RuntimeException("Company not found"));

        Template entity = TemplateMapper.toEntity(dto, company);
        if (entity.getFields() == null) {
            entity.setFields(new ArrayList<>());
        } else {
            entity.getFields().forEach(f -> f.setTemplate(entity));
        }
        Template saved = templateRepository.save(entity);
        return TemplateMapper.toDTO(saved);
    }

    @Transactional
    @Auditable(operation = "حذف قالب", captureArgs = true, captureResult = true)
    public void deleteTemplate(Long id) {
        long companyId = helper.getCurrentCompanyId();
        Template template = templateRepository.findByIdAndCompanyId(id, companyId)
                .orElseThrow(() -> new RuntimeException("Template not found"));

        // optionally delete background image from S3
       // String key = template.getImageKey();
        templateRepository.delete(template);
//        if (key != null && !key.isBlank()) {
//            try { s3FileStorageService.delete(key); } catch (Exception ignored) {}
//        }
    }

    @Transactional
    public TemplateDTO saveTemplateWithImage(TemplateDTO dto, MultipartFile image) {
        long companyId = helper.getCurrentCompanyId();
        Company company = companyRepository.findById(companyId)
                .orElseThrow(() -> new RuntimeException("Company not found"));

        String imageKey = r2FileStorageService.upload(image);
      //  dto.setImageKey(imageKey);

        Template entity = TemplateMapper.toEntity(dto, company);
        Template saved = templateRepository.save(entity);
        return TemplateMapper.toDTO(saved);
    }

    @Transactional
    public TemplateDTO updateTemplateWithImage(Long id, TemplateDTO dto, MultipartFile image) {
        long companyId = helper.getCurrentCompanyId();
        Template template = templateRepository.findByIdAndCompanyId(id, companyId)
                .orElseThrow(() -> new RuntimeException("Template not found"));

        Company company = companyRepository.findById(companyId)
                .orElseThrow(() -> new RuntimeException("Company not found"));

        // upload new first
        String newKey = r2FileStorageService.upload(image);
       // String oldKey = template.getImageKey();

        template.setName(dto.getName());
      //  template.setImageKey(newKey);
        template.setCompany(company);

        template.getFields().clear();
        if (dto.getFields() != null) {
            var fields = dto.getFields().stream()
                    .map(TemplateFieldMapper::toEntity)
                    .peek(f -> f.setTemplate(template))
                    .toList();
            template.getFields().addAll(fields);
        }

        TemplateDTO out = TemplateMapper.toDTO(templateRepository.save(template));

//        if (oldKey != null && !oldKey.isBlank()) {
//            try { s3FileStorageService.delete(oldKey); } catch (Exception ignored) {}
//        }
        return out;
    }
}
