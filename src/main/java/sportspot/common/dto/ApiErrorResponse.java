package sportspot.common.dto;

import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;

public record ApiErrorResponse(
        int status,
        String code,
        String message,
        Object details
) {
    public ApiErrorResponse(HttpStatusCode status, String code, String message) {
        this(status.value(), code, message, null);
    }

    public static ApiErrorResponse forDomainCode(HttpStatusCode status, String code) {
        if (code == null) {
            return forStatus(status);
        }
        String message = switch (code) {
            case "INVALID_CREDENTIALS" -> "Невалиден имейл или парола.";
            case "INVALID_PASSWORD_LENGTH" -> "Паролата може да заема най-много 72 байта в UTF-8.";
            case "EMAIL_ALREADY_REGISTERED" -> "Имейлът вече е регистриран.";
            case "FACILITY_NOT_FOUND" -> "Обектът не е намерен";
            case "FACILITY_NOT_OWNED" -> "Обектът не е зачислен към вашия профил.";
            case "USER_NOT_FOUND" -> "Потребителят не е намерен.";
            case "BOOKING_NOT_FOUND" -> "Резервацията не е намерена.";
            case "BOOKING_NOT_PENDING" -> "Резервацията вече е обработена или е изтекла.";
            case "BLOCK_NOT_FOUND" -> "Външната блокировка не е намерена.";
            case "CALENDAR_OVERLAP" -> "Интервалът се припокрива с активен календарен запис.";
            case "INVALID_BLOCK_INTERVAL" -> "Посочете начало и край. Краят трябва да е след началото.";
            case "INVALID_TIME_PRECISION" -> "Посочете времето с точност до микросекунди.";
            case "REPORT_NOT_FOUND" -> "Сигналът не е намерен.";
            case "REPORT_ALREADY_REVIEWED" -> "Сигналът вече е обработен.";
            case "INVALID_REPORT_CORRECTION" -> "Посочете поле и допустима стойност за корекция.";
            case "REJECTION_REASON_REQUIRED" -> "Посочете мотив за отхвърлянето.";
            case "FACILITY_NOT_PUBLIC" -> "Сигнали могат да се подават само за обществени обекти.";
            case "ADMIN_ROLE_CONFLICT" -> "Администраторски акаунт не може да бъде активиран като собственик.";
            case "FACILITY_NOT_MANAGED" -> "Може да се зачисли само управляван обект.";
            case "OWNER_NOT_ACTIVE" -> "Зачисляването изисква активен собственик.";
            case "FORBIDDEN_ROLE" -> "Ролята ви не позволява тази операция.";
            case "INVALID_SEARCH_REQUEST" -> "Заявката за търсене не може да бъде празна.";
            case "SPORT_NOT_FOUND" -> "Избраният спорт не е намерен.";
            case "SPORT_REQUIRED" -> "Изборът на спорт е задължителен.";
            case "UNSUPPORTED_SPORT" -> "Избраният спорт не се поддържа.";
            case "SEARCH_TIME_REQUIRED" -> "Необходимо е да подадете startAt или дата, начален час и продължителност.";
            case "INVALID_DURATION" -> "Продължителността трябва да е между 30 и 480 минути.";
            case "CONFLICTING_SEARCH_TIME" -> "Подайте или startAt, или date и startTime, но не и двете.";
            case "PAST_SEARCH_TIME" -> "Началният час трябва да бъде в бъдещето.";
            case "FORECAST_HORIZON_EXCEEDED" -> "Търсенето е допустимо само в рамките на 5-дневния прогнозен хоризонт.";
            case "INVALID_COORDINATES" -> "Невалидни географски координати.";
            default -> null;
        };
        return message == null ? forStatus(status) : new ApiErrorResponse(status, code, message);
    }

    public static ApiErrorResponse forStatus(HttpStatusCode status) {
        return switch (status.value()) {
            case 400 -> new ApiErrorResponse(status, "BAD_REQUEST", "Невалидна заявка.");
            case 401 -> new ApiErrorResponse(status, "UNAUTHORIZED", "Изисква се валидна автентикация.");
            case 403 -> new ApiErrorResponse(status, "FORBIDDEN", "Нямате право да извършите тази операция.");
            case 404 -> new ApiErrorResponse(status, "RESOURCE_NOT_FOUND", "Ресурсът не е намерен.");
            case 405 -> new ApiErrorResponse(status, "METHOD_NOT_ALLOWED", "Методът не е разрешен за този ресурс.");
            case 409 -> new ApiErrorResponse(status, "CONFLICT", "Заявката е в конфликт с текущото състояние.");
            case 415 -> new ApiErrorResponse(status, "UNSUPPORTED_MEDIA_TYPE", "Форматът на заявката не се поддържа.");
            case 503 -> new ApiErrorResponse(status, "SERVICE_UNAVAILABLE", "Услугата временно е недостъпна.");
            default -> {
                HttpStatus known = HttpStatus.resolve(status.value());
                String code = known == null ? "HTTP_" + status.value() : known.name();
                String message = status.is5xxServerError()
                        ? "Възникна вътрешна грешка." : "Заявката не може да бъде обработена.";
                yield new ApiErrorResponse(status, code, message);
            }
        };
    }
}
