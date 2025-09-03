package com.example.payroll.dto;

public record PayrollItemDTO(
    String employeeName,
    Double basicSalary,
    Double allowances,
    Double deductions,
    Double netSalary
) {}
