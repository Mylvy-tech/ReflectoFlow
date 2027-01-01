package com.mylvy.reflectoflow.PresentationLayer.SubcontractorAvailability;

import jakarta.validation.constraints.NotNull;
import java.time.LocalDate;
import java.time.LocalTime;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class SubcontractorAvailabilityRequestModel {

    @NotNull(message = "availability.date.required")
    private LocalDate date;

    @NotNull(message = "availability.startTime.required")
    private LocalTime startTime;

    @NotNull(message = "availability.endTime.required")
    private LocalTime endTime;
}
