package com.ahd.backend.carcontracts.dropDownList.service;

import com.ahd.backend.carcontracts.dropDownList.model.OptionDropDown;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.Arrays;
import java.util.List;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.*;

/** Ordering of dropdown options (car models newest first, counts smallest first, words untouched). */
class DropDownSortTest {

    private final DropDownService service =
            new DropDownService(null, null, null, null, null);

    @SuppressWarnings("unchecked")
    private List<String> sortedLabels(String... labels) {
        List<OptionDropDown> options = Arrays.stream(labels)
                .map(l -> OptionDropDown.builder().label(l).value(l).build())
                .collect(Collectors.toList());
        List<OptionDropDown> out =
                (List<OptionDropDown>) ReflectionTestUtils.invokeMethod(service, "sortOptions", options);
        return out.stream().map(OptionDropDown::getLabel).collect(Collectors.toList());
    }

    @Test
    void carModelsAreNewestFirst() {
        // the reported problem: 2027 was added last and appeared at the bottom
        assertEquals(List.of("2027", "2026", "2025", "2024"), sortedLabels("2025", "2024", "2026", "2027"));
    }

    @Test
    void otherNumbersAreSmallestFirst() {
        assertEquals(List.of("2", "4", "5", "7"), sortedLabels("4", "7", "2", "5"));
        assertEquals(List.of("4", "6", "8", "12"), sortedLabels("8", "12", "4", "6"));
    }

    @Test
    void wordListsKeepTheirOrder() {
        assertEquals(List.of("أبيض", "أسود", "أحمر"), sortedLabels("أبيض", "أسود", "أحمر"));
        // a single non-numeric entry is enough to leave the whole list alone
        assertEquals(List.of("2025", "غير محدد", "2027"), sortedLabels("2025", "غير محدد", "2027"));
    }

    @Test
    void arabicIndicDigitsAreUnderstood() {
        assertEquals(List.of("٢٠٢٧", "2026", "٢٠٢٥"), sortedLabels("٢٠٢٥", "2026", "٢٠٢٧"));
    }

    @Test
    void shortAndEmptyListsAreReturnedAsIs() {
        assertEquals(List.of("2025"), sortedLabels("2025"));
        assertTrue(sortedLabels().isEmpty());
    }
}
