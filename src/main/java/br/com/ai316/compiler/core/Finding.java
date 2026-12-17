package br.com.ai316.compiler.core;

public record Finding(String code, Severity severity, String file, long line,
                      long column, String message, String recommendation) {
    public enum Severity { ERROR, WARNING, INFO }
}
