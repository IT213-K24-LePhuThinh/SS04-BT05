package com.example.bt05.service;

import com.example.bt05.entity.IncidentReport;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

/**
 * Dịch vụ phát cảnh báo khẩn cấp ra Console Log.
 *
 * Chỉ kích hoạt khi urgency là HIGH hoặc CRITICAL.
 * Nếu phát cảnh báo gặp lỗi (giả lập thiết bị bận), hệ thống vẫn tiếp tục
 * lưu dữ liệu vào DB — fault tolerance được đảm bảo bằng try-catch cô lập.
 */
@Service
public class ConsoleAlertService {

    private static final Logger log = LoggerFactory.getLogger(ConsoleAlertService.class);

    /**
     * Phát cảnh báo đỏ ra console.
     * @param report thông tin sự cố cần cảnh báo
     * @throws RuntimeException nếu giả lập lỗi thiết bị (dùng cho test case 2)
     */
    public void sendAlert(IncidentReport report) {
        if (report == null) {
            log.warn("Khong co bao cao de phat canh bao");
            return;
        }

        String urgency = report.getUrgency().name();
        boolean isCritical = "HIGH".equals(urgency) || "CRITICAL".equals(urgency);

        if (!isCritical) {
            log.info("Urgency={} khong dam dieu kien phat canh bao -> bo qua", urgency);
            return;
        }

        log.info("=== CANH BAO KHOANG ===");
        log.info(">>> CAP DO: {}", urgency);
        log.info(">>> MA DON: {}", report.getOrderCode());
        log.info(">>> BIEN SO: {}", report.getLicensePlate());
        log.info(">>> LOAI SU CO: {}", report.getIncidentType());
        log.info(">>> MO TA: {}", report.getDescription());
        log.info(">>> THOI GIAN: {}", report.getReportedTime());
        log.info("=============== <<<");

        // Giả lập lỗi thiết bị phát tín hiệu (chỉ kích hoạt khi orderCode chứa "ALERT_FAIL")
        if (report.getOrderCode() != null && report.getOrderCode().contains("ALERT_FAIL")) {
            log.error("Thiet bi phat tinh hieu bi ban hoac loi");
            throw new RuntimeException("Canh bao that bai: thiet bi phat tinh hieu khong phan hoi");
        }

        log.info("Phat canh bao thanh cong vao luc {}", java.time.LocalDateTime.now());
    }
}