package com.hms.modules.timeline.dto;

import java.util.Map;

public record TimelineEntry(String timeline, String name, Map<String, Object> data) {}
