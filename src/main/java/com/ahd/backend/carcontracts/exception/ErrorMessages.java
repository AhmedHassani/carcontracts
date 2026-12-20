package com.ahd.backend.carcontracts.exception;

import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Turns the English messages thrown around the code into Arabic for the API response.
 *
 * Doing it here rather than at the ~150 places that throw keeps the translation in one file and
 * leaves the original English in the logs, where it is useful for debugging. Messages already
 * written in Arabic are passed through untouched.
 */
public final class ErrorMessages {

    private ErrorMessages() {
    }

    /** Arabic names for the things the code says are "not found" or "already exist". */
    private static final Map<String, String> ENTITIES = new LinkedHashMap<>();

    static {
        // longest first, so "payment plan" wins over "payment"
        ENTITIES.put("company authorization", "صلاحية الشركة");
        ENTITIES.put("owner user", "مالك الشركة");
        ENTITIES.put("company role", "دور الشركة");
        ENTITIES.put("payment plan", "خطة الدفع");
        ENTITIES.put("new buyer", "المشتري الجديد");
        ENTITIES.put("securedendpoint", "الصلاحية");
        ENTITIES.put("authorization", "الوكالة");
        ENTITIES.put("notification", "الإشعار");
        ENTITIES.put("installment", "القسط");
        ENTITIES.put("permission", "الصلاحية");
        ENTITIES.put("attachment", "المرفق");
        ENTITIES.put("dropdown", "القائمة");
        ENTITIES.put("template", "القالب");
        ENTITIES.put("contract", "العقد");
        ENTITIES.put("company", "الشركة");
        ENTITIES.put("payment", "الدفعة");
        ENTITIES.put("person", "الشخص");
        ENTITIES.put("branch", "الفرع");
        ENTITIES.put("option", "الخيار");
        ENTITIES.put("buyer", "المشتري");
        ENTITIES.put("seller", "البائع");
        ENTITIES.put("user", "المستخدم");
        ENTITIES.put("role", "الدور");
        ENTITIES.put("car", "السيارة");
    }

    /** Whole messages with a fixed translation. Keys are lower case. */
    private static final Map<String, String> EXACT = new LinkedHashMap<>();

    static {
        // auth / session
        EXACT.put("invalid username or password", "اسم المستخدم أو كلمة المرور غير صحيحة");
        EXACT.put("username already exists", "اسم المستخدم مستخدم مسبقاً");
        EXACT.put("invalid token", "رمز الدخول غير صالح");
        EXACT.put("invalid refresh token", "رمز التجديد غير صالح");
        EXACT.put("invalid refresh token provided", "رمز التجديد غير صالح");
        EXACT.put("session expired. please login again", "انتهت الجلسة، يرجى تسجيل الدخول مرة أخرى");
        EXACT.put("company expire or deleted", "انتهى اشتراك الشركة أو تم حذفها");
        EXACT.put("current user not found", "تعذر التعرف على المستخدم الحالي");
        EXACT.put("you are not associated with this company", "أنت غير مرتبط بهذه الشركة");
        EXACT.put("user is not associated with this company", "المستخدم غير مرتبط بهذه الشركة");
        EXACT.put("only company owner can create roles", "فقط مالك الشركة يمكنه إنشاء الأدوار");
        EXACT.put("cannot remove the company owner", "لا يمكن حذف مالك الشركة");
        EXACT.put("cannot change the company owner's role", "لا يمكن تغيير دور مالك الشركة");
        EXACT.put("the company owner's roles cannot be changed", "لا يمكن تغيير صلاحيات مالك الشركة");
        EXACT.put("this is a system-only permission", "هذه صلاحية خاصة بالنظام");
        EXACT.put("company roles cannot have system-only permissions",
                "لا يمكن منح أدوار الشركة صلاحيات خاصة بالنظام");

        // cars
        EXACT.put("car with this chassis number already exists", "يوجد سيارة بنفس رقم الشاصي");
        EXACT.put("car with this plate number already exists", "يوجد سيارة بنفس رقم اللوحة");
        EXACT.put("car not found or already deleted", "السيارة غير موجودة أو محذوفة مسبقاً");
        EXACT.put("cannot change current possessor of an active car",
                "لا يمكن تغيير الحائز لسيارة غير متاحة");

        // contracts / authorizations
        EXACT.put("you can't make the buyer and the seller be the same person",
                "لا يمكن أن يكون البائع والمشتري نفس الشخص");
        EXACT.put("authorizationnumber already exists", "رقم الوكالة مستخدم مسبقاً");
        EXACT.put("role already exists", "الدور موجود مسبقاً");
        EXACT.put("role with this name already exists in your company",
                "يوجد دور بنفس الاسم في شركتك");
        EXACT.put("unique field already exists", "القيمة مستخدمة مسبقاً");

        // payments
        EXACT.put("installment already paid", "القسط مدفوع مسبقاً");
        EXACT.put("installment amount is not set", "مبلغ القسط غير محدد");
        EXACT.put("paid amount must be positive", "المبلغ المدفوع يجب أن يكون أكبر من صفر");
        EXACT.put("total amount must be greater than 0", "المبلغ الإجمالي يجب أن يكون أكبر من صفر");
        EXACT.put("down payment cannot be negative", "الدفعة الأولى لا يمكن أن تكون بالسالب");
        EXACT.put("installment period must be at least 1 day", "مدة القسط يجب أن تكون يوماً واحداً على الأقل");

        // requests / files
        EXACT.put("at least one field must be provided", "يجب إرسال حقل واحد على الأقل");
        EXACT.put("update payload must contain at least one field", "يجب إرسال حقل واحد على الأقل للتعديل");
        EXACT.put("a non-empty file must be supplied", "يجب إرفاق ملف غير فارغ");
        EXACT.put("file is required", "الملف مطلوب");
        EXACT.put("permission ids list cannot be empty", "يجب اختيار صلاحية واحدة على الأقل");
        EXACT.put("some permission ids are invalid", "بعض الصلاحيات غير صحيحة");
        EXACT.put("invalid input", "البيانات المدخلة غير صحيحة");
        EXACT.put("invalid email format", "صيغة البريد الإلكتروني غير صحيحة");
        EXACT.put("missing content-type header", "نوع الملف غير محدد");

        // field validation (bean validation messages)
        EXACT.put("password is required", "كلمة المرور مطلوبة");
        EXACT.put("password must not be blank", "كلمة المرور مطلوبة");
        EXACT.put("username is required", "اسم المستخدم مطلوب");
        EXACT.put("username must not be blank", "اسم المستخدم مطلوب");
        EXACT.put("username must not contain arabic or non-ascii characters",
                "اسم المستخدم يجب أن يكون بالأحرف الإنجليزية فقط");
        EXACT.put("email is required", "البريد الإلكتروني مطلوب");
        EXACT.put("email must be a valid address", "البريد الإلكتروني غير صحيح");
        EXACT.put("email must be valid", "البريد الإلكتروني غير صحيح");
        EXACT.put("full name is required", "الاسم الكامل مطلوب");
        EXACT.put("fullname is required", "الاسم الكامل مطلوب");
        EXACT.put("full name must not be blank", "الاسم الكامل مطلوب");
        EXACT.put("full name must not exceed 50 characters", "الاسم الكامل يجب ألا يتجاوز 50 حرفاً");
        EXACT.put("full name must contain only letters and spaces (no special characters)",
                "الاسم الكامل يجب أن يحتوي على أحرف ومسافات فقط");
        EXACT.put("phone is required", "رقم الهاتف مطلوب");
        EXACT.put("phone number must not be blank", "رقم الهاتف مطلوب");
        EXACT.put("phone number must contain 10-15 digits", "رقم الهاتف يجب أن يكون بين 10 و15 رقماً");
        EXACT.put("phone number must be in international format (e.164)",
                "رقم الهاتف يجب أن يكون بالصيغة الدولية");
        EXACT.put("display name is required", "الاسم المعروض مطلوب");
        EXACT.put("ownername is required", "اسم المالك مطلوب");
        EXACT.put("toemail is required", "البريد الإلكتروني للمستلم مطلوب");
        EXACT.put("companyusername is required", "اسم المستخدم للشركة مطلوب");
        EXACT.put("companypassword is required", "كلمة المرور للشركة مطلوبة");
        EXACT.put("person id is required", "معرف الشخص مطلوب");
        EXACT.put("attachment id is required", "معرف المرفق مطلوب");
    }

    private static final Pattern NOT_FOUND = Pattern.compile(
            "^(?<entity>[A-Za-z][A-Za-z ']{0,30}?)\\s+(?:is\\s+)?not\\s+found\\b.*$",
            Pattern.CASE_INSENSITIVE);
    private static final Pattern ALREADY_EXISTS = Pattern.compile(
            "^(?<entity>[A-Za-z][A-Za-z ']{0,30}?)\\s+already\\s+exists\\b.*$",
            Pattern.CASE_INSENSITIVE);
    private static final Pattern REQUIRED = Pattern.compile(
            "^(?<field>[A-Za-z_][A-Za-z_ ]{0,30}?)\\s+(?:is\\s+required|must\\s+not\\s+be\\s+(?:blank|null|empty))\\b.*$",
            Pattern.CASE_INSENSITIVE);

    /** True when the text already reads as Arabic, so it must be left alone. */
    private static boolean isArabic(String text) {
        return text.codePoints().anyMatch(c -> c >= 0x0600 && c <= 0x06FF);
    }

    /**
     * The Arabic version of a message, or {@code fallback} when nothing matches.
     * Never returns null, and never throws.
     */
    public static String toArabic(String raw, String fallback) {
        try {
            if (raw == null || raw.isBlank()) {
                return fallback;
            }
            if (isArabic(raw)) {
                return raw; // already written in Arabic where it was thrown
            }
            String text = raw.trim();
            String key = text.toLowerCase(Locale.ROOT).replaceAll("[.\\s]+$", "");

            String exact = EXACT.get(key);
            if (exact != null) {
                return exact;
            }

            Matcher notFound = NOT_FOUND.matcher(text);
            if (notFound.matches()) {
                return "لم يتم العثور على " + entityName(notFound.group("entity"));
            }

            Matcher exists = ALREADY_EXISTS.matcher(text);
            if (exists.matches()) {
                return entityName(exists.group("entity")) + " موجود مسبقاً";
            }

            Matcher required = REQUIRED.matcher(text);
            if (required.matches()) {
                return "الحقل (" + required.group("field").trim() + ") مطلوب";
            }

            return fallback;
        } catch (Exception e) {
            return fallback;
        }
    }

    /** The Arabic name of an entity mentioned in a message, or the English word unchanged. */
    private static String entityName(String englishEntity) {
        String name = englishEntity.toLowerCase(Locale.ROOT).trim();
        String mapped = ENTITIES.get(name);
        if (mapped != null) {
            return mapped;
        }
        // "Role not found with id" style: fall back to the last known word in the phrase
        for (Map.Entry<String, String> entry : ENTITIES.entrySet()) {
            if (name.contains(entry.getKey())) {
                return entry.getValue();
            }
        }
        return "العنصر المطلوب";
    }
}
