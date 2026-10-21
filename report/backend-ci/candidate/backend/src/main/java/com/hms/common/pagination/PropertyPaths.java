package com.hms.common.pagination;

import org.jspecify.annotations.NonNull;
import org.springframework.data.core.PropertyReference;
import org.springframework.data.core.TypedPropertyPath;

/** Creates typed sort paths whose getter receives a non-null entity. */
public final class PropertyPaths {

    private PropertyPaths() {
    }

    /**
     * Resolves a getter without requiring its property value to be non-null.
     * The owner contract lets Java's null analysis safely accept entity method references.
     */
    public static <T, P> @NonNull TypedPropertyPath<@NonNull T, P> path(
            @NonNull PropertyReference<@NonNull T, P> reference) {
        return TypedPropertyPath.path(reference);
    }
}
