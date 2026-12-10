package com.example.warehouse360.exception;

public class InvalidOperationException
        extends RuntimeException {

    public InvalidOperationException(String message) {
        super(message);
    }
}