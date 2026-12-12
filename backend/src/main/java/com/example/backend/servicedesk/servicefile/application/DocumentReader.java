package com.example.backend.servicedesk.servicefile.application;

public interface DocumentReader {

    int TEXT_LIMIT = 200_000;

    String textOf(String fileName, String contentType, byte[] content);
}
