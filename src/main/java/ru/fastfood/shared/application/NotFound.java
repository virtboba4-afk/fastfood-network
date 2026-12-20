package ru.fastfood.shared.application;

public class NotFound extends RuntimeException {

    public NotFound(String message) {
        super(message);
    }
}
