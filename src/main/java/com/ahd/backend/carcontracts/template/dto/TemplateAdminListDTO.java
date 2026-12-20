package com.ahd.backend.carcontracts.template.dto;

import lombok.Value;

import java.time.LocalDateTime;

/** A template as the super admin sees it: which company owns it, and how big the design is. */
@Value
public class TemplateAdminListDTO {
    Long id;
    String name;
    Long companyId;
    String companyName;
    long fieldCount;
    LocalDateTime createdAt;
    LocalDateTime updatedAt;
}
