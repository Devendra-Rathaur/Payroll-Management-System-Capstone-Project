package com.example.payroll.dto;

import java.time.LocalDate;

public record PayrollRunDTO(
        Long id,
        int year,
        int month,
        boolean locked,
        LocalDate processedAt
) {}
