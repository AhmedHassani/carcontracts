package com.ahd.backend.carcontracts.audit.archive;

import com.ahd.backend.carcontracts.audit.model.AuditLog;
import com.ahd.backend.carcontracts.audit.util.AuditSanitizer;
import org.junit.jupiter.api.Test;

import java.io.StringReader;
import java.io.StringWriter;
import java.time.LocalDate;
import java.time.LocalDateTime;

import static org.junit.jupiter.api.Assertions.*;

/** Plain unit tests (no Spring context, no database). */
class AuditArchiveUnitTest {

    private static final String BIG_BASE64 = "iVBORw0KGgo" + "A".repeat(5000);

    @Test
    void masksPasswordsAndTokens() {
        String in = "[{\"username\":\"ali\",\"password\":\"Secret123\"}]";
        String out = AuditSanitizer.sanitize(in);
        assertFalse(out.contains("Secret123"), out);
        assertTrue(out.contains("\"username\":\"ali\""), out);
        assertTrue(out.contains("\"password\":\"***\""), out);

        String res = AuditSanitizer.sanitize(
                "{\"accessToken\":\"eyJhbGciOi.abc.def\",\"refreshToken\":\"r1\",\"roles\":[\"ROLE_X\"],\"companyPassword\":\"p\"}");
        assertFalse(res.contains("eyJhbGciOi"), res);
        assertFalse(res.contains("\"r1\""), res);
        assertFalse(res.contains("\"p\""), res);
        assertTrue(res.contains("ROLE_X"), res);
    }

    @Test
    void keepsNonSecretFieldsAndNestedObjects() {
        String out = AuditSanitizer.sanitize(
                "{\"authorizationNumber\":15,\"user\":{\"fullName\":\"علي\",\"password\":\"$2a$10$hash\"}}");
        assertTrue(out.contains("\"authorizationNumber\":15"), out);
        assertTrue(out.contains("علي"), out);
        assertFalse(out.contains("$2a$10$hash"), out);
    }

    @Test
    void removesBase64Images() {
        String in = "[1,{\"name\":\"T\",\"fields\":[{\"kind\":\"IMAGE\",\"value\":\"data:image/png;base64," + BIG_BASE64
                + "\",\"src\":\"" + BIG_BASE64 + "\",\"x\":10}]}]";
        String out = AuditSanitizer.sanitize(in);
        assertTrue(out.length() < 500, "length=" + out.length());
        assertTrue(out.contains("[binary removed"), out);
        assertTrue(out.contains("\"x\":10"), out);
        assertTrue(out.contains("\"kind\":\"IMAGE\""), out);
    }

    @Test
    void handlesNonJsonText() {
        String in = "[unserializable] : x \"password\":\"abc\" data:image/png;base64," + BIG_BASE64;
        String out = AuditSanitizer.sanitize(in);
        assertFalse(out.contains("\"abc\""), out);
        assertFalse(out.contains(BIG_BASE64), "base64 still present");
        assertNull(AuditSanitizer.sanitize(null));
        assertEquals("", AuditSanitizer.sanitize(""));
        assertEquals("[\"[file]\",5]", AuditSanitizer.sanitize("[\"[file]\",5]"));
    }

    @Test
    void sanitizeIsIdempotent() {
        String once = AuditSanitizer.sanitize("{\"password\":\"x\",\"img\":\"" + BIG_BASE64 + "\"}");
        assertEquals(once, AuditSanitizer.sanitize(once));
    }

    @Test
    void quarterBoundaries() {
        assertEquals(LocalDate.of(2026, 1, 1), AuditArchiveService.quarterStart(LocalDate.of(2026, 3, 31)));
        assertEquals(LocalDate.of(2026, 4, 1), AuditArchiveService.quarterStart(LocalDate.of(2026, 4, 1)));
        assertEquals(LocalDate.of(2026, 10, 1), AuditArchiveService.quarterStart(LocalDate.of(2026, 11, 29)));
        assertEquals(3, AuditArchiveService.quarterOf(LocalDate.of(2026, 9, 30)));
        assertEquals(4, AuditArchiveService.quarterOf(LocalDate.of(2026, 10, 1)));
    }

    @Test
    void csvEscapingAndRecordCount() throws Exception {
        AuditLog a = new AuditLog();
        a.setId(7L);
        a.setTimestamp(LocalDateTime.of(2026, 8, 1, 10, 0));
        a.setOperation("تحديث, \"قالب\"");
        a.setMethod("m");
        a.setSuccess(true);
        a.setParams("{\"password\":\"x\",\"note\":\"line1\nline2\"}");

        StringWriter w = new StringWriter();
        AuditCsv.writeHeader(w);
        AuditCsv.writeRow(w, a);
        AuditCsv.writeRow(w, a);
        String csv = w.toString();

        assertEquals(3, AuditCsv.countRecords(new StringReader(csv)));
        assertTrue(csv.contains("\"تحديث, \"\"قالب\"\"\""), csv);
        assertFalse(csv.contains("\"password\":\"x\""), csv);
    }
}
