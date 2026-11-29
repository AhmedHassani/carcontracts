package com.ahd.backend.carcontracts.audit.archive;

import com.ahd.backend.carcontracts.audit.model.AuditLog;
import com.ahd.backend.carcontracts.audit.util.AuditSanitizer;

import java.io.IOException;
import java.io.Reader;
import java.io.Writer;

/** Minimal RFC 4180 CSV writing / record counting for audit log archives. */
final class AuditCsv {

    static final String[] HEADER = {
            "id", "timestamp", "company_id", "user_id", "operation", "method",
            "success", "error_msg", "params", "result"
    };

    private AuditCsv() {
    }

    static void writeHeader(Writer w) throws IOException {
        w.write('﻿'); // UTF-8 BOM so Excel shows Arabic correctly
        writeRecord(w, HEADER);
    }

    /** Writes one row; params/result/error are sanitized again so archives never contain secrets. */
    static void writeRow(Writer w, AuditLog a) throws IOException {
        writeRecord(w, new String[]{
                str(a.getId()),
                str(a.getTimestamp()),
                str(a.getCompanyId()),
                str(a.getUserId()),
                a.getOperation(),
                a.getMethod(),
                str(a.getSuccess()),
                AuditSanitizer.sanitize(a.getErrorMsg()),
                AuditSanitizer.sanitize(a.getParams()),
                AuditSanitizer.sanitize(a.getResult()),
        });
    }

    static void writeRecord(Writer w, String[] fields) throws IOException {
        for (int i = 0; i < fields.length; i++) {
            if (i > 0) w.write(',');
            w.write(escape(fields[i]));
        }
        w.write("\r\n");
    }

    static String escape(String v) {
        if (v == null) return "";
        boolean needsQuotes = v.indexOf(',') >= 0 || v.indexOf('"') >= 0
                || v.indexOf('\n') >= 0 || v.indexOf('\r') >= 0;
        if (!needsQuotes) return v;
        return '"' + v.replace("\"", "\"\"") + '"';
    }

    /** Counts CSV records (newlines outside quoted fields), header included. */
    static long countRecords(Reader r) throws IOException {
        long records = 0;
        boolean inQuotes = false;
        int c;
        while ((c = r.read()) != -1) {
            if (c == '"') inQuotes = !inQuotes;
            else if (c == '\n' && !inQuotes) records++;
        }
        return records;
    }

    private static String str(Object o) {
        return o == null ? "" : o.toString();
    }
}
