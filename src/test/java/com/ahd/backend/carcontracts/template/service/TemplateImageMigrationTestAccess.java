package com.ahd.backend.carcontracts.template.service;

/** Exposes package-private helpers of TemplateImageMigration to tests in other packages. */
public final class TemplateImageMigrationTestAccess {
    private TemplateImageMigrationTestAccess() {
    }

    public static boolean isDataUri(String s) {
        return TemplateImageMigration.isDataUri(s);
    }
}
