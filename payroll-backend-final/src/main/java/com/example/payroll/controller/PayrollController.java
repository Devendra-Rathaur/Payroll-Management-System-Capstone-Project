package com.example.payroll.controller;

import com.example.payroll.dto.PayrollItemDTO;
import com.example.payroll.dto.PayrollRunDTO;
import com.example.payroll.model.Employee;
import com.example.payroll.model.User;
import com.example.payroll.repository.EmployeeRepository;
import com.example.payroll.repository.PayrollItemRepository;
import com.example.payroll.repository.PayrollRunRepository;
import com.example.payroll.repository.UserRepository;
import com.example.payroll.service.PayrollService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/v1/payroll")
public class PayrollController {

    @Autowired
    private PayrollService svc;
    @Autowired
    private PayrollRunRepository runRepo;
    @Autowired
    private PayrollItemRepository itemRepo;
    @Autowired
    private EmployeeRepository employeeRepository;
    @Autowired
    private UserRepository userRepository;

    // === ADMIN ENDPOINTS ===
    @PostMapping("/runs")
    public Map<String, String> createRun(@RequestParam int year, @RequestParam int month) {
        svc.createRun(year, month);
        return Map.of("message", "Payroll run created successfully");
    }

    @PostMapping("/runs/{id}/process")
    public Map<String, String> process(@PathVariable Long id) {
        svc.processRun(id);
        return Map.of("message", "Payroll run processed successfully");
    }

    @PostMapping("/runs/{id}/lock")
    public Map<String, String> lock(@PathVariable Long id) {
        svc.lockRun(id);
        return Map.of("message", "Payroll run locked successfully");
    }

    @GetMapping("/runs/{id}/items")
    public List<PayrollItemDTO> items(@PathVariable Long id) {
        return svc.itemsForRun(id); // ✅ Already returns DTO list
    }

    // === EMPLOYEE SELF-SERVICE ===
    @GetMapping("/my/{year}/{month}")
    public PayrollItemDTO myPayroll(@PathVariable int year,
                                    @PathVariable int month,
                                    Authentication authentication) {

        String username = authentication.getName();

        User user = userRepository.findByUsername(username)
                .orElseThrow(() -> new RuntimeException("User not found"));

        Employee employee = employeeRepository.findByUser(user)
                .orElseThrow(() -> new RuntimeException("Employee profile not found"));

        return itemRepo.findAll().stream()
                .filter(i -> i.getPayrollRun().getYear() == year
                        && i.getPayrollRun().getMonth() == month
                        && i.getEmployee().getId().equals(employee.getId()))
                .findFirst()
                .map(item -> {
                    double[] salaryData = svc.getLatestSalaryStructure(employee.getId());
                    double basic = salaryData[0];
                    double hra = salaryData[1];
                    double allowances = salaryData[2];
                    double deductions = salaryData[3];

                    return new PayrollItemDTO(
                            employee.getFirstName() + " " + employee.getLastName(),
                            basic + hra,
                            allowances,
                            deductions,
                            item.getNetSalary()
                    );
                })
                .orElseThrow(() -> new RuntimeException("Payroll item not found"));
    }

    @GetMapping("/payroll-runs")
    public List<PayrollRunDTO> getAllPayrollRuns() {
        return runRepo.findAll().stream()
                .map(run -> new PayrollRunDTO(
                        run.getId(),
                        run.getYear(),
                        run.getMonth(),
                        run.isLocked(),
                        run.getProcessedAt()
                ))
                .toList();
    }

    // === ADMIN DASHBOARD SUMMARY ===
    @GetMapping("/payroll-runs/summary")
    public Map<String, Object> getPayrollRunSummary() {
        long count = runRepo.count();
        return Map.of("totalPayrollRuns", count);
    }
}
