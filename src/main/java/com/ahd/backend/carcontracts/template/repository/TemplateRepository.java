package com.ahd.backend.carcontracts.template.repository;


import com.ahd.backend.carcontracts.template.dto.TemplateListDTO;
import com.ahd.backend.carcontracts.template.model.Template;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;
import java.util.List;
import java.util.Optional;

@Repository
public interface TemplateRepository extends JpaRepository<Template, Long> {
    // List all templates for a company
    List<Template> findByCompanyId(long companyId);

    // Same, but ordered (handy for "latest")
    List<Template> findByCompanyIdOrderByUpdatedAtDesc(long companyId);

    // Guard read/update/delete by company ownership
    Optional<Template> findByIdAndCompanyId(Long id, long companyId);
    @Query("""
        select new com.ahd.backend.carcontracts.template.dto.TemplateListDTO(
            t.id, t.name, t.createdAt, t.updatedAt
        )
        from Template t
        where t.company.id = :companyId
        order by t.updatedAt desc
    """)
    List<TemplateListDTO> findSummariesByCompanyId(@Param("companyId") Long companyId);

    /** Super admin: every template in the system, with the company that owns it. */
    @Query("""
        select new com.ahd.backend.carcontracts.template.dto.TemplateAdminListDTO(
            t.id, t.name, c.id, c.companyName, size(t.fields), t.createdAt, t.updatedAt
        )
        from Template t
        join t.company c
        order by c.companyName asc, t.updatedAt desc
    """)
    List<com.ahd.backend.carcontracts.template.dto.TemplateAdminListDTO> findAllForAdmin();
    // Optional: if you prefer just the newest one
    Optional<Template> findFirstByCompanyIdOrderByUpdatedAtDesc(long companyId);
 }
