package com.kakum.lodge.dto;

import java.math.BigDecimal;
import java.util.List;

/** The price of a stay: one charge per night, in date order, and their total. */
public record PriceResponse(List<NightlyChargeResponse> nightlyCharges, BigDecimal total) {
}
