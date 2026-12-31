package com.stayinn.shared;

import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.time.Clock;
import lombok.RequiredArgsConstructor;
import org.slf4j.MDC;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ProblemDetail;
import org.springframework.web.ErrorResponse;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import tools.jackson.databind.ObjectMapper;

@RestControllerAdvice
@RequiredArgsConstructor
public class ApiErrors {
    private final Clock clock;
    private final ObjectMapper mapper;

    private ProblemDetail problem(int status, String code) {
        var error = ProblemDetail.forStatus(HttpStatus.valueOf(status));
        error.setDetail(switch (status) {
            case 400 -> "Check the supplied values.";
            case 401 -> "Sign in to continue.";
            case 403 -> "This request is not allowed.";
            case 404 -> "The requested resource was not found.";
            default -> "The request could not be completed.";
        });
        error.setProperty("code", code);
        error.setProperty("timestamp", clock.instant());
        error.setProperty("correlationId", MDC.get("correlationId"));
        return error;
    }

    public void write(HttpServletResponse response, int status, String code) throws IOException {
        response.setStatus(status);
        response.setContentType(MediaType.APPLICATION_PROBLEM_JSON_VALUE);
        mapper.writeValue(response.getOutputStream(), problem(status, code));
    }

    record InvalidField(String field, String code, String message) {}

    @ExceptionHandler(com.stayinn.auth.AuthFailure.class)
    ProblemDetail auth(com.stayinn.auth.AuthFailure failure) {
        var error = problem(failure.status, failure.getMessage());
        if (failure instanceof com.stayinn.inventory.MaintenanceConflict conflict) {
            error.setProperty("dates",conflict.dates);
            error.setProperty("references",conflict.references);
        }
        error.setDetail(switch (failure.getMessage()) {
            case "ACTIVE_BOOKINGS" -> "Complete or cancel active stays before deactivating this account.";
            case "DESK_NIGHTS" -> "Pay at Hotel is available for up to three nights.";
            case "PAYMENT_METHOD" -> "Choose a payment option for the amount due.";
            case "HOTEL_UNAVAILABLE" -> "This property is no longer accepting bookings.";
            case "SOLD_OUT" -> "These rooms sold out. Choose other rooms or dates.";
            case "PRICE_CHANGED" -> "The price has changed. Check the new total before you book.";
            case "GUEST_OVERLAP" -> "You already have a booking at this hotel for some of these dates. Check My Trips.";
            case "IDEMPOTENCY_CONFLICT" -> "This submission already created a different booking. Check My Trips.";
            case "PREVIEW_STALE" -> "Your cancellation details need updating. Check the charges again before you cancel.";
            case "INVALID_TRANSITION" -> "Cancellation is no longer available for this stay.";
            case "STAY_DATES" -> "Check your dates. For arrival today, book before 10 pm local hotel time.";
            case "INVALID_COUPON" -> "Check the code, discount, dates and limits.";
            case "COUPON_EXISTS" -> "That coupon code already exists.";
            case "COUPON_STALE" -> "This coupon changed. Refresh and review its latest terms.";
            case "COUPON_LOCKED" -> "Financial terms cannot change after the first reservation or use.";
            case "COUPON_LIMIT" -> "The limit must cover current reservations and consumed uses.";
            case "COUPON_UNAVAILABLE" -> ((com.stayinn.coupon.CouponTerms.Unavailable)failure).detail;
            case "ROOMS_UNAVAILABLE" -> "These rooms are no longer available for this stay. Review the current choices.";
            case "INVALID_RATE" -> "Enter a positive nightly rate with up to two decimal places.";
            case "RATE_DATES" -> "Choose one or more nights within the next 180 nights.";
            case "RATE_STALE" -> "Rates changed. Refresh availability and review the dates again.";
            case "RATE_CONFIRMATION" -> "Review the affected nights and confirm the change.";
            case "MAINTENANCE_CONFLICT" -> "The room is needed for an existing stay. Choose a different room or dates.";
            case "BLOCK_OVERLAP" -> "This room already has maintenance on the listed nights.";
            case "BLOCK_DATES" -> "Choose at least one night within the next 180 nights.";
            case "BLOCK_ENDED" -> "This maintenance interval has already ended.";
            case "ROOM_INACTIVE" -> "Choose an active room.";
            case "INVITATION_INVALID" -> "This invitation is invalid or expired. Ask an Admin for a new link.";
            case "INVITATION_DELIVERY_FAILED" -> "Unable to send the invitation. Try again in a minute.";
            case "ACCOUNT_STATE" -> "This account is no longer eligible. Refresh the account list.";
            case "APPLICATION_STATE" -> "This application has changed. Refresh before trying again.";
            case "RESET_INVALID" -> "This link is invalid or expired. Request a new link.";
            case "CURRENT_PASSWORD_INVALID" -> "The current password is incorrect.";
            case "PASSWORD_REUSED" -> "Choose a password different from your current password.";
            case "HOTEL_STATE" -> "This listing changed. Refresh before continuing.";
            case "HOTEL_DUPLICATE" -> "This submission was already received. Check My hotels.";
            case "OWNER_INACTIVE" -> "An active approved Partner account is required.";
            case "CITY_INACTIVE" -> "The city must be active before submission, approval or reactivation.";
            case "AMENITY_SCOPE" -> "Check the amenities selected for the hotel and each room type.";
            case "ROOM_COMMITTED" -> "This change would affect an assignment, maintenance block or reserved stay. Keep the existing room or capacity.";
            case "NUMBER_DUPLICATE" -> "Room numbers must be unique across the hotel.";
            case "TYPE_DUPLICATE" -> "Use a different name for each room type.";
            case "ROOM_LIMITS" -> "Check the price and occupancy limits for each room type.";
            case "IMAGE_INVALID" -> "Check image content, format, dimensions and selection.";
            case "IMAGE_STORAGE" -> "Photo storage is unavailable. Please try again.";
            case "CITY_EXISTS" -> "This city already exists in that state. Check inactive cities too.";
            case "AMENITY_EXISTS" -> "This amenity already exists. Edit its scope to change where it applies.";
            case "CATALOG_STALE" -> "This entry has changed. Refresh the list and review it again.";
            case "CITY_IN_USE" -> "An approved or suspended hotel depends on this city.";
            case "AMENITY_IN_USE" -> "The new scope excludes an existing assignment.";
            case "LOGIN_FAILED" -> "Incorrect email or password.";
            case "LOGIN_CODE_INVALID" -> "The code is incorrect or expired.";
            case "ACCOUNT_EXISTS" -> "An account already exists with this email.";
            case "CODE_INVALID" -> "The code is incorrect or expired.";
            case "REGISTRATION_EXPIRED" -> "Start registration again.";
            case "RATE_LIMITED" -> "Please wait before trying again.";
            case "DELIVERY_FAILED" -> "Unable to send a code. Try again in a minute.";
            default -> error.getDetail();
        });
        return error;
    }

    @ExceptionHandler(Exception.class)
    ProblemDetail handle(Exception cause) {
        int status = switch (cause) {
            case org.springframework.web.multipart.MaxUploadSizeExceededException ignored -> 413;
            case org.springframework.http.converter.HttpMessageNotReadableException ignored -> 400;
            case org.springframework.web.method.annotation.MethodArgumentTypeMismatchException ignored -> 400;
            case ErrorResponse web -> web.getStatusCode().value();
            default -> 500;
        };
        var error = problem(status, switch (status) {
            case 400 -> "VALIDATION_FAILED";
            case 404 -> "RESOURCE_NOT_FOUND";
            case 500 -> "INTERNAL_ERROR";
            default -> HttpStatus.valueOf(status).name();
        });
        if (cause instanceof MethodArgumentNotValidException invalid) {
            error.setProperty("fieldErrors", invalid.getFieldErrors().stream()
                .map(field -> new InvalidField(field.getField(), field.getCode(), "Check this value."))
                .toList());
        }
        return error;
    }
}
