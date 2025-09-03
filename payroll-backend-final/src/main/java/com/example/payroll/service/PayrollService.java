package com.example.payroll.service;

import com.example.payroll.dto.PayrollItemDTO;
import com.example.payroll.model.*;
import com.example.payroll.repository.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.List;

@Service
public class PayrollService {
    @Autowired private PayrollRunRepository runRepo;
    @Autowired private PayrollItemRepository itemRepo;
    @Autowired private EmployeeRepository empRepo;
    @Autowired private SalaryStructureRepository salaryRepo;

    public PayrollRun createRun(int year, int month) {
        PayrollRun run = PayrollRun.builder()
                .year(year)
                .month(month)
                .locked(false)
                .processedAt(null)
                .build();
        return runRepo.save(run);
    }

    @Transactional
    public PayrollRun processRun(Long runId) {
        PayrollRun run = runRepo.findById(runId)
                .orElseThrow(() -> new RuntimeException("Run not found"));

        if (run.isLocked()) {
            throw new RuntimeException("Run locked");
        }

        List<Employee> employees = empRepo.findAll();
        for (Employee e : employees) {
            double[] salaryData = getLatestSalaryStructure(e.getId());
            double basic = salaryData[0];
            double hra = salaryData[1];
            double allowances = salaryData[2];
            double deductions = salaryData[3];

            double gross = basic + hra + allowances;
            double net = gross - deductions;

            PayrollItem item = PayrollItem.builder()
                    .payrollRun(run)
                    .employee(e)
                    .grossSalary(gross)
                    .totalDeductions(deductions)
                    .netSalary(net)
                    .build();

            itemRepo.save(item);
        }

        run.setProcessedAt(LocalDate.now());
        runRepo.save(run);
        return run;
    }

    // ✅ Helper method for salary fetching logic
    public double[] getLatestSalaryStructure(Long employeeId) {
        var list = salaryRepo.findByEmployeeIdOrderByEffectiveFromDesc(employeeId);
        double basic = list.isEmpty() ? 0.0 : (list.get(0).getBasicSalary() == null ? 0.0 : list.get(0).getBasicSalary());
        double hra = list.isEmpty() ? 0.0 : (list.get(0).getHra() == null ? 0.0 : list.get(0).getHra());
        double allowances = list.isEmpty() ? 0.0 : (list.get(0).getAllowances() == null ? 0.0 : list.get(0).getAllowances());
        double deductions = list.isEmpty() ? 0.0 : (list.get(0).getDeductions() == null ? 0.0 : list.get(0).getDeductions());
        return new double[]{basic, hra, allowances, deductions};
    }

    // ✅ Return DTO instead of entity to avoid circular references in JSON
    public List<PayrollItemDTO> itemsForRun(Long runId) {
        return itemRepo.findByPayrollRunId(runId).stream()
                .map(item -> {
                    double[] salaryData = getLatestSalaryStructure(item.getEmployee().getId());
                    double basic = salaryData[0];
                    double hra = salaryData[1];
                    double allowances = salaryData[2];
                    double deductions = salaryData[3];

                    return new PayrollItemDTO(
                            item.getEmployee().getFirstName() + " " + item.getEmployee().getLastName(),
                            basic + hra,
                            allowances,
                            deductions,
                            item.getNetSalary()
                    );
                })
                .toList();
    }

    public PayrollRun lockRun(Long runId) {
        PayrollRun run = runRepo.findById(runId)
                .orElseThrow(() -> new RuntimeException("Run not found"));
        run.setLocked(true);
        return runRepo.save(run);
    }
}
