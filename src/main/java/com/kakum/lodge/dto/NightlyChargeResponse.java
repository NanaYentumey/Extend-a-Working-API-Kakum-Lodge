package com.kakum.lodge.dto;

import java.math.BigDecimal;
import java.time.LocalDate;

/** The rate charged for one night. */
public record NightlyChargeResponse(LocalDate date, BigDecimal rate) {
}
