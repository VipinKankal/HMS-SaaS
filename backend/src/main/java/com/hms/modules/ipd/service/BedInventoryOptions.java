package com.hms.modules.ipd.service;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import java.util.*;

/** Read-only server configuration; no price or procurement catalog is created. */
@Component
public class BedInventoryOptions {
    private final List<String> types;
    private final List<String> equipment;
    private final List<String> eligibility;
    public BedInventoryOptions(
            @Value("${hms.ipd.inventory.bed-types:STANDARD,ICU,HDU,PEDIATRIC,ISOLATION,ELECTRIC}") List<String> types,
            @Value("${hms.ipd.inventory.equipment:OXYGEN,PATIENT_MONITOR,VENTILATOR,ELECTRIC_BED,ISOLATION_SUPPORT}") List<String> equipment,
            @Value("${hms.ipd.inventory.eligibility:ANY,MALE,FEMALE,PEDIATRIC,MATERNITY}") List<String> eligibility) {
        this.types=java.util.stream.Stream.concat(
                List.of("STANDARD", "SEMI_PRIVATE", "PRIVATE", "ICU", "ELECTRIC").stream(),
                types.stream()).distinct().toList();
        this.equipment=List.copyOf(equipment); this.eligibility=List.copyOf(eligibility);
    }
    public record Option(String code, String label) { }
    public record Options(List<Option> bedTypes, List<Option> eligibility, List<Option> equipment,
                          List<Option> initialStatuses, List<String> availabilityStatuses) { }
    private static List<Option> options(List<String> codes) {
        return codes.stream().map(code -> new Option(code, code.replace('_', ' '))).toList();
    }
    public Options response() {
        return new Options(options(types), options(eligibility), options(equipment),
                options(List.of("AVAILABLE", "MAINTENANCE")),
                List.of("AVAILABLE", "MAINTENANCE", "OCCUPIED", "RESERVED", "CLEANING"));
    }
    public boolean validType(String code) {
        return types.contains(code);
    }
    public boolean validType(String code, boolean custom) {
        return custom
                ? code != null && code.length() <= 100 && code.matches("[A-Za-z0-9][A-Za-z0-9 _/-]*")
                : validType(code);
    }
    public boolean validEligibility(String code) { return eligibility.contains(code); }
    public boolean validEquipment(Set<String> codes) { return codes == null || equipment.containsAll(codes); }
}
