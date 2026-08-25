package com.rikkeipay.assistant.dto;

public record TransactionDetails(
        String sender,
        String receiver,
        String bankCode,
        long amount,
        String description,
        String status
) {}
