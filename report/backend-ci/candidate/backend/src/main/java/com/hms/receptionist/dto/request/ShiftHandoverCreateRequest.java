package com.hms.modules.receptionist.dto.request;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.time.LocalDate;
import java.util.UUID;

public class ShiftHandoverCreateRequest {

    @NotNull
    private LocalDate shiftDate;

    private UUID handedOverTo;

    @Size(max = 3000)
    private String notes;

    private Integer openItemsCount = 0;

    public LocalDate getShiftDate() { return shiftDate; }
    public void setShiftDate(LocalDate shiftDate) { this.shiftDate = shiftDate; }
    public UUID getHandedOverTo() { return handedOverTo; }
    public void setHandedOverTo(UUID handedOverTo) { this.handedOverTo = handedOverTo; }
    public String getNotes() { return notes; }
    public void setNotes(String notes) { this.notes = notes; }
    public Integer getOpenItemsCount() { return openItemsCount; }
    public void setOpenItemsCount(Integer openItemsCount) { this.openItemsCount = openItemsCount; }
}
