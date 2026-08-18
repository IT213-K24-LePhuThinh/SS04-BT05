package com.example.bt05.service;

import com.example.bt05.entity.IncidentReport;

/**
 * Abstrahng kho lưu IncidentReport.
 * Trong production có thể là JpaRepository; ở đây dùng MemoryIncidentRepository
 * để demo chạy được và thể hiện rõ luồng 2 pha transaction:
 *   Phase 1: save lần đầu với trạng thái PENDING
 *   Phase 2: update status sau khi phát cảnh báo
 */
public interface IncidentRepository {
    IncidentReport save(IncidentReport entity);
    IncidentReport findById(Long id);
}