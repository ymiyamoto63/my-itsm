package com.example.backend.dataexport.application;

public interface TableWriter {

    void table(String name);

    void row(String json);
}
