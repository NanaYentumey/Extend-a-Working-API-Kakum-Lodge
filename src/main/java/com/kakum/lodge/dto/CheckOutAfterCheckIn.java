package com.kakum.lodge.dto;

import jakarta.validation.Constraint;
import jakarta.validation.Payload;
import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/** Requires a booking request's check-out to be after its check-in; reported on checkOut. */
@Documented
@Constraint(validatedBy = CheckOutAfterCheckInValidator.class)
@Target(ElementType.TYPE)
@Retention(RetentionPolicy.RUNTIME)
public @interface CheckOutAfterCheckIn {

    String message() default "must be after checkIn";

    Class<?>[] groups() default {};

    Class<? extends Payload>[] payload() default {};
}
