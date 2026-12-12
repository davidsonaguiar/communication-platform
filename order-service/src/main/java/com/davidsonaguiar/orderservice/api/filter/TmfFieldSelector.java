package com.davidsonaguiar.orderservice.api.filter;

import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.json.JsonMapper;

import java.util.*;

@Component
public class TmfFieldSelector {

    private final JsonMapper jsonMapper;

    public TmfFieldSelector(JsonMapper jsonMapper) {
        this.jsonMapper = jsonMapper;
    }

    public Object applyFields(Object source, String fields) {
        if (!StringUtils.hasText(fields)) {
            return source;
        }

        Set<String> allowedFields = new LinkedHashSet<>();
        for (String raw : fields.split(",")) {
            String trimmed = raw.trim();
            if (!trimmed.isEmpty()) {
                allowedFields.add(trimmed);
            }
        }

        if (allowedFields.isEmpty()) {
            return source;
        }

        if (source instanceof List<?> list) {
            return list.stream()
                    .map(item -> filterSingleObject(item, allowedFields))
                    .toList();
        }

        return filterSingleObject(source, allowedFields);
    }

    private Map<String, Object> filterSingleObject(Object item, Set<String> allowedFields) {
        Map<String, Object> fullMap = jsonMapper.convertValue(item, new TypeReference<>() {});
        Map<String, Object> filtered = new LinkedHashMap<>();

        for (String field : allowedFields) {
            if (fullMap.containsKey(field)) {
                filtered.put(field, fullMap.get(field));
            }
        }
        return filtered;
    }
}