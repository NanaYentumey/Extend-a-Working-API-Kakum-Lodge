package com.kakum.lodge.repository;

import com.kakum.lodge.model.IdempotencyKey;
import com.kakum.lodge.model.IdempotencyRecord;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import org.springframework.stereotype.Repository;

/** Stores the idempotency key of every guest booking that was created. */
@Repository
public class IdempotencyKeyRepository {

    private final Map<IdempotencyKey, IdempotencyRecord> records = new ConcurrentHashMap<>();

    /** Returns what the key was used for, if it has been used. */
    public Optional<IdempotencyRecord> findByKey(IdempotencyKey key) {
        return Optional.ofNullable(records.get(key));
    }

    /** Remembers that {@code record}'s key created its booking. */
    public void save(IdempotencyRecord record) {
        records.put(record.key(), record);
    }
}
