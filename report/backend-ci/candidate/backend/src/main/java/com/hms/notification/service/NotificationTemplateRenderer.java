package com.hms.modules.notification.service;

import org.springframework.stereotype.Component;

import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import com.hms.modules.notification.dto.request.NotificationPayload;
import com.hms.modules.notification.entity.NotificationTemplate;
@Component
public class NotificationTemplateRenderer {

    private static final Pattern PLACEHOLDER = Pattern.compile("\\{\\{([^}]+)}}");

    public NotificationPayload render(NotificationTemplate template, Map<String, Object> params) {
        if (template == null) {
            throw new IllegalArgumentException("template must not be null");
        }
        Map<String, Object> values = params == null ? Map.of() : params;
        String title = replace(template.getSubjectTemplate(), values);
        String body = replace(template.getBodyTemplate(), values);
        return new NotificationPayload(title, body, Map.copyOf(values));
    }

    private String replace(String templateText, Map<String, Object> values) {
        if (templateText == null || templateText.isBlank()) {
            return templateText;
        }
        Matcher matcher = PLACEHOLDER.matcher(templateText);
        StringBuilder sb = new StringBuilder();
        while (matcher.find()) {
            String key = matcher.group(1).trim();
            Object val = values.get(key);
            String replacement = val == null ? matcher.group(0) : String.valueOf(val);
            matcher.appendReplacement(sb, Matcher.quoteReplacement(replacement));
        }
        matcher.appendTail(sb);
        return sb.toString();
    }
}
