package com.hms.modules.ipd.dto.request;
import jakarta.validation.constraints.*;
import java.util.UUID;
public record RoomRequest(
        @NotNull UUID wardId,
        @NotBlank @Size(max = 50) @Pattern(regexp = "[A-Za-z0-9][A-Za-z0-9 _/-]*") String roomNumber,
        @NotBlank @Size(max = 100) @Pattern(regexp = "GENERAL|SEMI_PRIVATE|PRIVATE|DELUXE|ICU|HDU|ISOLATION") String roomType,
        @Pattern(regexp = "ACTIVE|INACTIVE") String status,
        @Size(max = 150) String roomName,
        @NotBlank @Size(max = 150) String location,
        @NotNull @Min(1) @Max(50)
        @tools.jackson.databind.annotation.JsonDeserialize(using = HttpCapacityDeserializer.class)
        @com.fasterxml.jackson.databind.annotation.JsonDeserialize(using = CapacityDeserializer.class) Integer capacity,
        @Pattern(regexp = "ANY|MALE|FEMALE|PEDIATRIC|MATERNITY") String eligibility,
        @Size(max = 250) String facilities,
        @Size(max = 2000) String notes,
        java.time.Instant expectedUpdatedAt
) {
    public RoomRequest { roomNumber = roomNumber == null ? null : roomNumber.trim(); }
    public RoomRequest(UUID wardId, String roomNumber, String roomType, String status,
                       String roomName, String location, Integer capacity, String eligibility,
                       String facilities, String notes) {
        this(wardId, roomNumber, roomType, status, roomName, location, capacity, eligibility, facilities, notes, null);
    }
    public RoomRequest(UUID wardId, String roomNumber, String roomType, String status) {
        this(wardId, roomNumber, roomType, status, null, null, null, null, null, null);
    }
    /** Reject fractional JSON numbers rather than allowing Jackson to truncate them. */
    public static class CapacityDeserializer extends com.fasterxml.jackson.databind.deser.std.StdDeserializer<Integer> {
        public CapacityDeserializer() { super(Integer.class); }
        @Override
        public Integer deserialize(com.fasterxml.jackson.core.JsonParser parser,
                                   com.fasterxml.jackson.databind.DeserializationContext context) throws java.io.IOException {
            if (!parser.hasToken(com.fasterxml.jackson.core.JsonToken.VALUE_NUMBER_INT))
                return (Integer) context.handleUnexpectedToken(Integer.class, parser);
            return parser.getIntValue();
        }
    }
    /** Spring MVC uses Jackson 3; the application also retains a Jackson 2 mapper. */
    public static class HttpCapacityDeserializer extends tools.jackson.databind.deser.std.StdDeserializer<Integer> {
        public HttpCapacityDeserializer() { super(Integer.class); }
        @Override
        public Integer deserialize(tools.jackson.core.JsonParser parser,
                                   tools.jackson.databind.DeserializationContext context) {
            if (!parser.hasToken(tools.jackson.core.JsonToken.VALUE_NUMBER_INT))
                return (Integer) context.handleUnexpectedToken(Integer.class, parser);
            return parser.getIntValue();
        }
    }
}
