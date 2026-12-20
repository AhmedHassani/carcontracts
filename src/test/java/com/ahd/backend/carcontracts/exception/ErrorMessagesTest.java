package com.ahd.backend.carcontracts.exception;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class ErrorMessagesTest {

    private static final String FALLBACK = "تعذر إتمام العملية";

    @Test
    void translatesKnownMessages() {
        assertEquals("اسم المستخدم أو كلمة المرور غير صحيحة",
                ErrorMessages.toArabic("Invalid username or password", FALLBACK));
        assertEquals("انتهى اشتراك الشركة أو تم حذفها",
                ErrorMessages.toArabic("Company expire or deleted", FALLBACK));
        assertEquals("لا يمكن أن يكون البائع والمشتري نفس الشخص",
                ErrorMessages.toArabic("you can't make the buyer and the seller be the same person", FALLBACK));
        // trailing dot and different casing still match
        assertEquals("انتهت الجلسة، يرجى تسجيل الدخول مرة أخرى",
                ErrorMessages.toArabic("Session expired. Please login again.", FALLBACK));
    }

    @Test
    void translatesNotFoundForEachEntity() {
        assertEquals("لم يتم العثور على السيارة", ErrorMessages.toArabic("Car not found: 12", FALLBACK));
        assertEquals("لم يتم العثور على الشخص",
                ErrorMessages.toArabic("Person not found with id: 7", FALLBACK));
        assertEquals("لم يتم العثور على القالب", ErrorMessages.toArabic("Template not found", FALLBACK));
        assertEquals("لم يتم العثور على العقد",
                ErrorMessages.toArabic("Contract not found with id 3", FALLBACK));
        assertEquals("لم يتم العثور على خطة الدفع",
                ErrorMessages.toArabic("Payment plan not found with id: 9", FALLBACK));
        assertEquals("لم يتم العثور على المشتري الجديد",
                ErrorMessages.toArabic("New buyer not found: 4", FALLBACK));
    }

    @Test
    void translatesAlreadyExists() {
        assertEquals("الدور موجود مسبقاً", ErrorMessages.toArabic("Role already exists", FALLBACK));
        assertEquals("اسم المستخدم مستخدم مسبقاً",
                ErrorMessages.toArabic("Username already exists", FALLBACK));
    }

    @Test
    void translatesFieldRules() {
        assertEquals("كلمة المرور مطلوبة", ErrorMessages.toArabic("Password is required", FALLBACK));
        assertEquals("البريد الإلكتروني غير صحيح",
                ErrorMessages.toArabic("Email must be a valid address", FALLBACK));
        assertEquals("رقم الهاتف يجب أن يكون بين 10 و15 رقماً",
                ErrorMessages.toArabic("Phone number must contain 10-15 digits", FALLBACK));
    }

    @Test
    void leavesArabicMessagesAlone() {
        String arabic = "ليس لديك صلاحية للقيام بهذه العملية";
        assertEquals(arabic, ErrorMessages.toArabic(arabic, FALLBACK));
    }

    @Test
    void usesTheFallbackForAnythingElse() {
        assertEquals(FALLBACK, ErrorMessages.toArabic("Some internal detail nobody mapped", FALLBACK));
        assertEquals(FALLBACK, ErrorMessages.toArabic(null, FALLBACK));
        assertEquals(FALLBACK, ErrorMessages.toArabic("   ", FALLBACK));
    }

    @Test
    void unknownEntityStillReadsAsArabic() {
        assertEquals("لم يتم العثور على العنصر المطلوب",
                ErrorMessages.toArabic("Widget not found: 1", FALLBACK));
    }
}
