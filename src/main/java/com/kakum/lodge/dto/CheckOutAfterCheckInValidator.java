package com.kakum.lodge.dto;

import jakarta.validation.ConstraintValidator;
import jakarta.validation.ConstraintValidatorContext;

/**
 * Checks {@link CheckOutAfterCheckIn}. Missing dates are left to {@code @NotNull}, so a client
 * gets one clear message per field.
 */
public class CheckOutAfterCheckInValidator
        implements ConstraintValidator<CheckOutAfterCheckIn, CabinBookingRequest> {

    @Override
    public boolean isValid(CabinBookingRequest request, ConstraintValidatorContext context) {
        if (request.checkIn() == null || request.checkOut() == null
                || request.checkOut().isAfter(request.checkIn())) {
            return true;
        }
        context.disableDefaultConstraintViolation();
        context.buildConstraintViolationWithTemplate(context.getDefaultConstraintMessageTemplate())
                .addPropertyNode("checkOut")
                .addConstraintViolation();
        return false;
    }
}
