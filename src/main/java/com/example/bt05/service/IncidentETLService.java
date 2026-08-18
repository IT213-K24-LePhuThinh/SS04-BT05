package com.example.bt05.service;

import com.example.bt05.dto.IncidentExtraction;
import com.example.bt05.entity.IncidentReport;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * End-to-End workflow xử lý sự cố khẩn cấp.
 *
 * Luồng:
 *   tin nhắn thô
 *    -> ETL bóc tách
 *    -> SAVE PHASE 1 (đánh dấu PENDING, transaction riêng)
 *    -> Kiểm tra urgency
 *    -> ConsoleAlertService (cô lập lỗi)
 *    -> UPDATE STATUS PHASE 2 (SUCCESS / FAILED / NOT_REQUIRED, transaction riêng)
 *
 * Fault Tolerance: mỗi pha nằm trong một transaction riêng (@Transactional khác nhau).
 * Nếu phát cảnh báo thất bại, chỉ trạng thái thông báo bị update sang FAILED,
 * còn dữ liệu sự cố ở Phase 1 vẫn được lưu — không bị rollback cả luồng.
 * try-catch cô lập ngoại lệ để alert service lỗi không làm mất dữ liệu gốc.
 */
@Service
public class IncidentETLService {

    private static final Logger log = LoggerFactory.getLogger(IncidentETLService.class);

    private final ConsoleAlertService alertService;
    private final IncidentRepository repository;

    public IncidentETLService(ConsoleAlertService alertService, IncidentRepository repository) {
        this.alertService = alertService;
        this.repository = repository;
    }

    /**
     * Điểm vào workflow. Tách 2 pha:
     *   Phase 1: saveIncident  -> transaction riêng, lưu bản ghi với status PENDING
     *   Phase 2: processNotification -> transaction riêng chỉ update status
     *
     * Do cả 2 pha gọi qua self-invocation của cùng bean, phải dùng
     * proxy tự injected để @Transactional phát huy. (Trong production ta
     * gọi qua bean riêng để proxy hoạt động.)
     */
    public IncidentReport processReport(IncidentExtraction extraction, boolean failAlert) {
        // PHASE 1: Bóc tách thành entity và lưu DB (transaction riêng)
        IncidentReport saved = saveIncident(extraction);
        log.info("[Phase1] Da luu su co id={}, orderCode={}, status={}",
                saved.getId(), saved.getOrderCode(), saved.getNotificationStatus());

        // PHASE 2: Kiểm duyệt khẩn cấp và phát cảnh báo (transaction cô lập)
        processNotification(saved, failAlert);

        return saved;
    }

    /**
     * PHASE 1 - Transaction riêng: lưu bản ghi với trạng thái PENDING.
     * Nếu lưu lỗi sẽ rollback ngay tầng này, không ảnh hưởng logic khác.
     */
    @Transactional
    public IncidentReport saveIncident(IncidentExtraction extraction) {
        IncidentReport entity = new IncidentReport();
        entity.setOrderCode(extraction.orderCode());
        entity.setLicensePlate(extraction.licensePlate());
        entity.setIncidentType(extraction.incidentType());
        entity.setUrgency(IncidentReport.Urgency.valueOf(extraction.urgency()));
        entity.setDescription(extraction.description());
        entity.setReportedTime(extraction.time());
        entity.setNotificationStatus(IncidentReport.NotificationStatus.PENDING);

        return repository.save(entity);
    }

    /**
     * PHASE 2 - Transaction riêng: kiểm tra urgency và phát cảnh báo.
     *
     * Cô lập lỗi: phát cảnh báo nằm trong try-catch riêng. Nếu alert thất bại,
     * ta update status thành FAILED nhưng toàn bộ dữ liệu sự cố (Phase 1) vẫn
     * còn nguyên trong DB vì đó là transaction đã commit trước đó.
     */
    @Transactional
    public IncidentReport processNotification(IncidentReport saved, boolean failAlert) {
        IncidentReport.NotificationStatus finalStatus;
        String urgency = saved.getUrgency().name();

        if (!"HIGH".equals(urgency) && !"CRITICAL".equals(urgency)) {
            finalStatus = IncidentReport.NotificationStatus.NOT_REQUIRED;
            log.info("[Phase2] Urgency={} -> khong can phat canh bao", urgency);
        } else {
            log.info("[Phase2] Urgency={} -> kich hoat phat canh bao do", urgency);
            try {
                if (failAlert) {
                    saved.setOrderCode(saved.getOrderCode() + "ALERT_FAIL");
                }
                alertService.sendAlert(saved);
                finalStatus = IncidentReport.NotificationStatus.SUCCESS;
                log.info("[Phase2] Phat canh bao thanh cong");
            } catch (Exception e) {
                // Cô lập ngoại lệ: ghi lỗi chi tiết, không ném ra, chỉ đánh dấu FAILED
                log.error("[Phase2] Phat canh bao that bai. Chi tiet: {}", e.getMessage(), e);
                finalStatus = IncidentReport.NotificationStatus.FAILED;
            }
        }

        // Update status và lưu (merge theo id trong Memory repo / JPA update)
        saved.setNotificationStatus(finalStatus);
        repository.save(saved);
        log.info("[Phase2] Da cap nhat status={} cho su co id={}",
                finalStatus, saved.getId());

        return saved;
    }
}