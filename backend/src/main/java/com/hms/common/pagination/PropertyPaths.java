package com.hms.common.pagination;

import org.springframework.data.core.PropertyReference;
import org.springframework.data.core.TypedPropertyPath;

/** Creates typed sort paths while preserving Spring Data's nullable property type. */
public final class PropertyPaths {

    private PropertyPaths() {
    }

    public static <T, P> TypedPropertyPath<T, P> path(PropertyReference<T, P> reference) {
        return TypedPropertyPath.path(reference);
    }
}
