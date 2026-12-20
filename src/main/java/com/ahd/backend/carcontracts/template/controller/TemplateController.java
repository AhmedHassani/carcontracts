package com.ahd.backend.carcontracts.template.controller;



import com.ahd.backend.carcontracts.template.dto.TemplateDTO;
import com.ahd.backend.carcontracts.template.dto.TemplateListDTO;
import com.ahd.backend.carcontracts.template.service.TemplateService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;

@RestController
@RequestMapping("${application.api.base-path}/templates")
@RequiredArgsConstructor
public class TemplateController {

    private final TemplateService templateService;
    private final com.ahd.backend.carcontracts.r2.R2FileStorageService r2FileStorageService;
    private final com.ahd.backend.carcontracts.r2.R2UrlService r2UrlService;

    /**
     * Upload an image used in a template (logo, stamp, background) to R2 and return its public URL.
     * Templates store the URL instead of a base64 copy of the image.
     */
    @PostMapping(value = "/images", consumes = org.springframework.http.MediaType.MULTIPART_FORM_DATA_VALUE)
    @org.springframework.security.access.prepost.PreAuthorize("hasRole('SUPER_ADMIN') or hasRole('COMPANY')")
    public java.util.Map<String, String> uploadImage(@RequestPart("file") MultipartFile file) {
        String key = r2FileStorageService.upload(file);
        return java.util.Map.of("url", r2UrlService.getImageUrl(key));
    }

    @PostMapping
    public TemplateDTO create(@RequestBody TemplateDTO dto) {
        return templateService.saveTemplate(dto);
    }

    @GetMapping("/{id}")
    public TemplateDTO getById(@PathVariable Long id) {
        return templateService.getTemplate(id);
    }

    @GetMapping("/company")
    public List<TemplateListDTO> getByCompany() {
        return templateService.getTemplatesByCompany();
    }

    /** Super admin: every template in the system, with the company that owns it. */
    @GetMapping("/all")
    @org.springframework.security.access.prepost.PreAuthorize("hasRole('SUPER_ADMIN')")
    public List<com.ahd.backend.carcontracts.template.dto.TemplateAdminListDTO> getAll() {
        return templateService.getAllTemplates();
    }

    /** Super admin: the templates of any company, to pick a design to copy. */
    @GetMapping("/company/{companyId}")
    @org.springframework.security.access.prepost.PreAuthorize("hasRole('SUPER_ADMIN')")
    public List<TemplateListDTO> getByCompanyId(@PathVariable Long companyId) {
        return templateService.getTemplatesOfCompany(companyId);
    }

    /** Super admin: copy a template design to another company. */
    @PostMapping("/{templateId}/copy-to-company/{companyId}")
    @org.springframework.security.access.prepost.PreAuthorize("hasRole('SUPER_ADMIN')")
    public TemplateDTO copyToCompany(@PathVariable Long templateId,
                                     @PathVariable Long companyId,
                                     @RequestParam(required = false) String name) {
        return templateService.copyTemplateToCompany(templateId, companyId, name);
    }

    @PutMapping("/{id}")
    public TemplateDTO update(@PathVariable Long id, @RequestBody TemplateDTO dto) {
        return templateService.updateTemplate(id, dto);
    }

    @DeleteMapping("/{id}")
    public void delete(@PathVariable Long id) {
        templateService.deleteTemplate(id);
    }

    @PostMapping("/with-image")
    public TemplateDTO createWithImage(@RequestPart("template") TemplateDTO dto,
                                       @RequestPart("image") MultipartFile image) {
        return templateService.saveTemplateWithImage(dto, image);
    }

    @PutMapping("/{id}/with-image")
    public TemplateDTO updateWithImage(@PathVariable Long id,
                                       @RequestPart("template") TemplateDTO dto,
                                       @RequestPart("image") MultipartFile image) {
        return templateService.updateTemplateWithImage(id, dto, image);
    }
}
