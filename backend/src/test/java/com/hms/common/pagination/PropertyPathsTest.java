package com.hms.common.pagination;

import com.hms.modules.branch.entity.Branch;
import com.hms.modules.user.entity.User;
import org.junit.jupiter.api.Test;
import org.springframework.data.domain.Sort;
import org.springframework.test.util.ReflectionTestUtils;

import java.time.Instant;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

class PropertyPathsTest {

    @Test
    @SuppressWarnings("null")
    void resolvesNullablePropertyWithoutRequiringAnEntityValue() {
        var middleName = PropertyPaths.path(User::getMiddleName);

        assertEquals("middleName", middleName.toDotPath());
        assertNull(middleName.get(new User()));
    }

    @Test
    @SuppressWarnings("null")
    void resolvesInheritedGetterAndPreservesSortPriorityAndDirection() {
        var createdAt = PropertyPaths.path(Branch::getCreatedAt);
        Branch branch = new Branch();
        Instant timestamp = Instant.parse("2026-01-01T00:00:00Z");
        ReflectionTestUtils.setField(branch, "createdAt", timestamp);

        assertEquals(timestamp, createdAt.get(branch));

        Sort sort = Sort.by(Sort.Direction.DESC, createdAt)
                .and(Sort.by(Sort.Direction.ASC, PropertyPaths.path(Branch::getName)));
        assertEquals(List.of("createdAt", "name"), sort.stream()
                .map(Sort.Order::getProperty)
                .toList());
        assertEquals(List.of(Sort.Direction.DESC, Sort.Direction.ASC), sort.stream()
                .map(Sort.Order::getDirection)
                .toList());
    }
}
