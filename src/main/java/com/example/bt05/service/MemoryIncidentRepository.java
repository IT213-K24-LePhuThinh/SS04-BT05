package com.example.bt05.service;

import com.example.bt05.entity.IncidentReport;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicLong;

@Component
public class MemoryIncidentRepository implements IncidentRepository {

    private final List<IncidentReport> store = new ArrayList<>();
    private final AtomicLong idGen = new AtomicLong(1);

    @Override
    public IncidentReport save(IncidentReport entity) {
        if (entity.getId() == null) {
            entity.setId(idGen.getAndIncrement());
            store.add(entity);
        } else {
            // Update (merge) theo id, giống hành vi JpaRepository.save
            for (int i = 0; i < store.size(); i++) {
                if (store.get(i).getId().equals(entity.getId())) {
                    store.set(i, entity);
                    break;
                }
            }
        }
        return entity;
    }

    @Override
    public IncidentReport findById(Long id) {
        return store.stream()
                .filter(e -> e.getId().equals(id))
                .findFirst()
                .orElse(null);
    }
}