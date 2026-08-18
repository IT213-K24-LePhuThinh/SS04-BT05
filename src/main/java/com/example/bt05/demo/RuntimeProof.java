package com.example.bt05.demo;

import com.example.bt05.dto.IncidentExtraction;
import com.example.bt05.entity.IncidentReport;
import com.example.bt05.service.IncidentETLService;
import com.example.bt05.service.IncidentRepository;
import org.springframework.boot.CommandLineRunner;
import org.springframework.stereotype.Component;

import java.io.FileWriter;
import java.io.PrintWriter;

/**
 * Chạy 2 trường hợp để chứng minh fault tolerance:
 *   Case 1: Phát thông báo THÀNH CÔNG (urgency HIGH, không giả lập lỗi)
 *           -> status cuối SUCCESS
 *   Case 2: Phát thông báo THẤT BẠI (giả lập lỗi thiết bị via failAlert=true)
 *           -> status cuối FAILED nhưng dữ liệu sự cố VẪN được lưu trong DB
 */
@Component
public class RuntimeProof implements CommandLineRunner {

    private final IncidentETLService etlService;
    private final IncidentRepository repository;

    public RuntimeProof(IncidentETLService etlService, IncidentRepository repository) {
        this.etlService = etlService;
        this.repository = repository;
    }

    @Override
    public void run(String... args) {
        try (PrintWriter pw = new PrintWriter(new FileWriter("proof.txt"))) {
            pw.println("=== BT05 - Emergency Workflow Runtime Proof ===");

            // Case 1: HIGH, alert thành công
            pw.println("CASE 1: Phat canh bao THANH CONG (urgency HIGH, alert success)");
            pw.println("-------------------------------------------------------------");
            IncidentExtraction extractSuccess = new IncidentExtraction(
                "ORD-0001", "51A-12345", "Tai nan xe", "HIGH",
                "Xe lat tai km12", "2026-08-18T14:30:00");
            IncidentReport r1 = etlService.processReport(extractSuccess, false);
            pw.println("Sau khi xu ly, status = " + r1.getNotificationStatus()
                + " (ID=" + r1.getId() + ", order=" + r1.getOrderCode() + ")");
            printSeparator(pw);

            // Case 2: HIGH, alert thất bại (giả lập lỗi)
            pw.println("CASE 2: Phat canh bao THAT BAI (urgency CRITICAL, alert fail)");
            pw.println("-------------------------------------------------------------");
            IncidentExtraction extractFail = new IncidentExtraction(
                "ORD-0002", "59B-99999", "Chay xe", "CRITICAL",
                "Xe boc chay tren cau", "2026-08-18T15:00:00");
            IncidentReport r2 = etlService.processReport(extractFail, true);
            pw.println("Sau khi xu ly, status = " + r2.getNotificationStatus()
                + " (ID=" + r2.getId() + ", order=" + r2.getOrderCode() + ")");

            // Kiểm chứng dữ liệu vẫn còn trong DB
            IncidentReport stored2 = repository.findById(r2.getId());
            String savedOrNot = (stored2 != null)
                ? "du lieu van ton tai trong DB voi status=" + stored2.getNotificationStatus()
                : "DU LIEU BI MAT!";
            pw.println("Kiem chung: " + savedOrNot);

            printSeparator(pw);

            // Case 3: LOW -> NOT_REQUIRED (kiểm tra urgency thấp bỏ qua alert)
            pw.println("CASE 3: Urgency LOW -> khong can phat canh bao");
            pw.println("-------------------------------------------------------------");
            IncidentExtraction extractLow = new IncidentExtraction(
                "ORD-0003", "29H-55555", "Ket xe nho", "LOW",
                "Ket xe tam 5 phut", "2026-08-18T16:00:00");
            IncidentReport r3 = etlService.processReport(extractLow, false);
            pw.println("Sau khi xu ly, status = " + r3.getNotificationStatus());

            pw.println("=== BT05 - Done ===");
        } catch (Exception e) {
            e.printStackTrace();
        }
    }

    private void printSeparator(PrintWriter pw) {
        pw.println("--------------------------------------------");
    }
}