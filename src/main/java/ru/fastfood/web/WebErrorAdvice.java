package ru.fastfood.web;

import java.net.URI;

import jakarta.servlet.http.HttpServletRequest;

import org.springframework.beans.TypeMismatchException;
import org.springframework.web.bind.MissingServletRequestParameterException;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import ru.fastfood.purchasing.application.port.SupplierGateway;
import ru.fastfood.shared.application.ConcurrencyConflict;
import ru.fastfood.shared.application.NotFound;
import ru.fastfood.shared.domain.BusinessRuleViolation;

/**
 * Нарушение бизнес-правила не ломает страницу: пользователь возвращается туда,
 * откуда пришёл, и видит понятное сообщение вверху.
 */
@ControllerAdvice
public class WebErrorAdvice {

    @ExceptionHandler({BusinessRuleViolation.class, NotFound.class, ConcurrencyConflict.class,
            SupplierGateway.SupplierUnavailable.class, IllegalStateException.class})
    public String handleDomain(RuntimeException e, HttpServletRequest request, RedirectAttributes redirect) {
        return back(e.getMessage(), request, redirect);
    }

    @ExceptionHandler({TypeMismatchException.class, MissingServletRequestParameterException.class,
            IllegalArgumentException.class})
    public String handleBadInput(Exception e, HttpServletRequest request, RedirectAttributes redirect) {
        return back("Некорректные данные формы: проверьте значения полей", request, redirect);
    }

    private String back(String message, HttpServletRequest request, RedirectAttributes redirect) {
        redirect.addFlashAttribute("flashError", message == null ? "Операция не выполнена" : message);
        return "redirect:" + target(request);
    }

    /** Referer (только путь и параметры), а для GET-страницы, которая сама не открылась, — главная. */
    private String target(HttpServletRequest request) {
        String referer = request.getHeader("Referer");
        if (referer == null || referer.isBlank()) {
            return "/";
        }
        try {
            URI uri = URI.create(referer);
            String path = uri.getRawPath() == null || uri.getRawPath().isEmpty() ? "/" : uri.getRawPath();
            String full = uri.getRawQuery() == null ? path : path + "?" + uri.getRawQuery();
            if ("GET".equals(request.getMethod()) && path.equals(request.getRequestURI())) {
                return "/";
            }
            return full;
        } catch (IllegalArgumentException ex) {
            return "/";
        }
    }
}
