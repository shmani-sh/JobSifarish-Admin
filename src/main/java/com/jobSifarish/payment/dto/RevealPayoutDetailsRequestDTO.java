package com.jobSifarish.payment.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class RevealPayoutDetailsRequestDTO {

    /** Why support needs the full details (for example, a support ticket number). Saved in the audit log. */
    @NotBlank(message = "A reason is required")
    @Size(min = 10, max = 500, message = "Give a reason of 10 to 500 characters")
    private String reason;
}
