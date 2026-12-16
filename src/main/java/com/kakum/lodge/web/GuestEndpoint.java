package com.kakum.lodge.web;

import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * Marks a controller added for guests. On these controllers every error, including the ones
 * Spring would otherwise answer itself (an unreadable body, an id that is not a number), uses
 * the API's error shape. The existing endpoints are not marked, so their errors stay as they were.
 */
@Documented
@Target(ElementType.TYPE)
@Retention(RetentionPolicy.RUNTIME)
public @interface GuestEndpoint {
}
